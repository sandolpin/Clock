package com.sandolpin.clock.data.quake

import com.sandolpin.clock.data.network.NetworkMonitor
import com.sandolpin.clock.data.network.getString
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

enum class QuakeStatus { LOADING, OK, ERROR }

data class QuakeUiState(
    /** 最新の地震。まだ無い(または取得できていない)ときは null */
    val quake: QuakeInfo? = null,
    val status: QuakeStatus = QuakeStatus.LOADING,
    /** 最後に、最新の状態を確認できた時刻(端末の時刻、ミリ秒)。オフライン時の「最終更新」に使う */
    val lastUpdatedMillis: Long? = null,
)

/** 震度速報を受け取った、という知らせ。maxScale は P2P地震情報の値(10〜70)。 */
data class QuakeAlert(val maxScale: Int)

/**
 * P2P地震情報から地震情報を受け取る。
 *
 * 【ハイブリッド方式】
 *  - 普段は WebSocket でつなぎっぱなしにして、地震が起きたらすぐ受け取る(速い)。
 *  - WebSocket が切れている間は、REST API(/history)を30秒ごとに呼んで補う(確実)。
 *  - つなぎ直せたとき、切れていた間に来た情報を REST で取り直す(取りこぼし防止)。
 *
 * 【ネットワーク】オフラインの間は何もせず、オンラインに戻ったら自動でやり直す。
 * 【重複】WebSocket と REST で同じ情報が来るので、id で見分けて1回だけ処理する。
 *
 * run() を呼んでいる間だけ動く(MainViewModel が、地震ページが表示オンの間だけ呼ぶ)。
 */
@Singleton
class QuakeRepository @Inject constructor(
    private val client: OkHttpClient,
    private val json: Json,
    private val networkMonitor: NetworkMonitor,
) {
    private val _state = MutableStateFlow(QuakeUiState())
    val state: StateFlow<QuakeUiState> = _state.asStateFlow()

    private val _alerts = MutableSharedFlow<QuakeAlert>(extraBufferCapacity = 8)
    val alerts: SharedFlow<QuakeAlert> = _alerts.asSharedFlow()

    private val lock = Any()
    private val received = LinkedHashMap<String, QuakeDto>()

    /** WebSocket 用のクライアント。読み取り時間の制限を外し(待ち続けるため)、30秒ごとに生存確認(ping)を送る。 */
    private val webSocketClient: OkHttpClient by lazy {
        client.newBuilder()
            .readTimeout(0, TimeUnit.SECONDS)
            .callTimeout(0, TimeUnit.SECONDS)
            .pingInterval(30, TimeUnit.SECONDS)
            .build()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun run() {
        // オンラインになるたびに接続し、オフラインになったら切る(collectLatest が前の接続を止める)
        networkMonitor.isOnline.collectLatest { online ->
            if (online) connectionLoop()
        }
    }

    private suspend fun connectionLoop() = coroutineScope {
        val connected = MutableStateFlow(false)

        // REST 側。「つながった瞬間」と「切れた瞬間」に1回取得(つなぎ目の取りこぼし防止)。
        // 切れている間は、30秒ごとに取得し続ける(WebSocket の代わり)
        launch {
            connected.collectLatest { isConnected ->
                fetchHistory()
                if (!isConnected) {
                    while (true) {
                        delay(POLL_INTERVAL_MILLIS)
                        fetchHistory()
                    }
                }
            }
        }

        // WebSocket 側。切れたら、間を空けてつなぎ直す
        var failures = 0
        while (true) {
            var opened = false
            try {
                webSocketEvents().collect { event ->
                    when (event) {
                        WsEvent.Opened -> {
                            opened = true
                            connected.value = true
                            markUpdated()
                        }
                        is WsEvent.Message -> handleWebSocketMessage(event.text)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 接続の失敗。下で待ってからやり直す
            }
            connected.value = false

            // 一度つながったあとの切断(サーバーは10分で切る)は、すぐつなぎ直す。
            // つながらなかったときは、2秒→4秒→…→最大60秒と間隔を延ばす
            failures = if (opened) 0 else failures + 1
            delay(
                if (opened) RECONNECT_MILLIS
                else (BACKOFF_BASE_MILLIS shl (failures - 1).coerceAtMost(5)).coerceAtMost(BACKOFF_MAX_MILLIS),
            )
        }
    }

    // ---------------- WebSocket ----------------

    private sealed interface WsEvent {
        data object Opened : WsEvent
        data class Message(val text: String) : WsEvent
    }

    /**
     * WebSocket の出来事を Flow にする。接続が閉じる・失敗すると Flow が終わる(失敗は例外)。
     * Flow の購読をやめる(キャンセルされる)と、接続も切る。
     */
    private fun webSocketEvents(): Flow<WsEvent> = callbackFlow {
        val request = Request.Builder().url(WS_URL).build()
        val socket = webSocketClient.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    trySend(WsEvent.Opened)
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    trySend(WsEvent.Message(text))
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(1000, null)
                    close()
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    close()
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    close(t)
                }
            },
        )
        awaitClose { socket.cancel() }
    }

    private fun handleWebSocketMessage(text: String) {
        val dto = try {
            val obj = json.parseToJsonElement(text).jsonObject
            // 地震情報(551)以外(緊急地震速報など)は使わない
            if (obj["code"]?.jsonPrimitive?.int != CODE_JMA_QUAKE) return
            json.decodeFromJsonElement<QuakeDto>(obj)
        } catch (e: Exception) {
            return
        }
        ingest(listOf(dto), fromWebSocket = true)
        markUpdated()
    }

    // ---------------- REST ----------------

    private suspend fun fetchHistory() {
        try {
            val url = HISTORY_URL.toHttpUrl().newBuilder()
                .addQueryParameter("codes", CODE_JMA_QUAKE.toString())
                .addQueryParameter("limit", "30")
                .build()
            val array = json.parseToJsonElement(client.getString(url)) as? JsonArray
                ?: throw IllegalStateException("not an array")
            // 1件が壊れていても、ほかの件は使う
            val list = array.mapNotNull { element -> decodeOrNull(element) }
            ingest(list, fromWebSocket = false)
            markUpdated()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _state.update { if (it.status == QuakeStatus.LOADING) it.copy(status = QuakeStatus.ERROR) else it }
        }
    }

    private fun decodeOrNull(element: JsonElement): QuakeDto? = try {
        json.decodeFromJsonElement<QuakeDto>(element as JsonObject)
    } catch (e: Exception) {
        null
    }

    // ---------------- 受け取った情報の整理 ----------------

    /**
     * 受け取った情報を取り込む。すでに処理した id は無視する(WebSocket と REST の重複対策)。
     * 震度速報(ScalePrompt)が新しく届いたときは、割り込みの知らせを出す。
     * ただし REST で取り直した古い情報では出さない(3分以内のものだけ)。
     */
    private fun ingest(dtos: List<QuakeDto>, fromWebSocket: Boolean) {
        val alerts = mutableListOf<QuakeAlert>()
        val latest: QuakeInfo?
        synchronized(lock) {
            for (dto in dtos) {
                if (dto.code != CODE_JMA_QUAKE || dto.id.isEmpty() || dto.id in received) continue
                received[dto.id] = dto

                if (dto.issue.type == "ScalePrompt" && (fromWebSocket || isFresh(dto.time))) {
                    val scale = dto.earthquake.maxScale.takeIf { it > 0 }
                        ?: dto.points.maxOfOrNull { it.scale } ?: -1
                    if (scale > 0) alerts += QuakeAlert(scale)
                }
            }
            // 溜めすぎない(古い順に捨てる)
            if (received.size > MAX_KEPT) {
                received.values.sortedBy { it.time }.take(received.size - MAX_KEPT)
                    .forEach { received.remove(it.id) }
            }
            latest = computeLatest()
        }
        _state.update { it.copy(quake = latest) }
        alerts.forEach { _alerts.tryEmit(it) }
    }

    /**
     * 受け取った情報を古い順に並べ、同じ地震の情報は重ねて、いちばん新しい地震を返す。
     * (震度速報 → 震源に関する情報 → 各地の震度、と段階的に届く情報が、1件にまとまる)
     */
    private fun computeLatest(): QuakeInfo? =
        received.values
            .sortedBy { it.time }
            .mapNotNull { it.toInfoOrNull() }
            .fold(null as QuakeInfo?) { acc, next ->
                if (acc != null && acc.isSameQuakeAs(next)) acc.mergedWith(next) else next
            }

    private fun isFresh(receivedTime: String): Boolean {
        val time = parseQuakeTime(receivedTime) ?: return false
        val now = ZonedDateTime.now(JST).toLocalDateTime()
        val minutes = Duration.between(time, now).toMinutes()
        return minutes in -1..3
    }

    private fun markUpdated() {
        _state.update { it.copy(status = QuakeStatus.OK, lastUpdatedMillis = System.currentTimeMillis()) }
    }

    private companion object {
        /**
         * true にすると、テスト用のサーバー(sandbox)につなぐ。
         * 実際の地震を待たずに、割り込みなどの動作を試すためのもの。リリース版では false にする。
         */
        const val USE_SANDBOX = false

        val HISTORY_URL = if (USE_SANDBOX) "https://api-v2-sandbox.p2pquake.net/v2/history"
        else "https://api.p2pquake.net/v2/history"
        val WS_URL = if (USE_SANDBOX) "wss://api-realtime-sandbox.p2pquake.net/v2/ws"
        else "wss://api.p2pquake.net/v2/ws"

        const val CODE_JMA_QUAKE = 551
        const val POLL_INTERVAL_MILLIS = 30_000L
        const val RECONNECT_MILLIS = 1_000L
        const val BACKOFF_BASE_MILLIS = 2_000L
        const val BACKOFF_MAX_MILLIS = 60_000L
        const val MAX_KEPT = 200
        val JST: ZoneId = ZoneId.of("Asia/Tokyo")
    }
}
