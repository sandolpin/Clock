package com.sandolpin.clock.ui.widget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sandolpin.clock.data.settings.SettingsRepository
import com.sandolpin.clock.data.weather.LocationRepository
import com.sandolpin.clock.data.weather.WeatherData
import com.sandolpin.clock.data.weather.WeatherRepository
import com.sandolpin.clock.domain.GeoLocation
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import kotlin.time.Duration.Companion.minutes

enum class WeatherStatus {
    /** 取得中(まだ一度も成功していない) */
    LOADING,
    OK,
    /** 現在地も指定地域も使えない */
    NO_LOCATION,
    /** 直近の取得に失敗した。data には前回成功したデータが残っている場合がある */
    ERROR,
}

data class WeatherUiState(
    /** 日の出/日の入りの計算に使う場所。天気の取得前や、オフラインでも求められる */
    val location: GeoLocation? = null,
    val data: WeatherData? = null,
    val status: WeatherStatus = WeatherStatus.LOADING,
)

/** 取得の途中経過。これを順に畳み込んで WeatherUiState を作る。 */
internal sealed interface WeatherUpdate {
    data object NoLocation : WeatherUpdate
    data class Located(val location: GeoLocation) : WeatherUpdate
    data class Loaded(val data: WeatherData) : WeatherUpdate
    data object Failed : WeatherUpdate
}

internal fun WeatherUiState.reduce(update: WeatherUpdate): WeatherUiState = when (update) {
    WeatherUpdate.NoLocation ->
        WeatherUiState(location = null, data = null, status = WeatherStatus.NO_LOCATION)
    is WeatherUpdate.Located -> {
        // 場所が変わったら、前の場所のデータは捨てる
        val sameData = data?.takeIf { it.location == update.location }
        copy(
            location = update.location,
            data = sameData,
            status = if (sameData != null) status else WeatherStatus.LOADING,
        )
    }
    is WeatherUpdate.Loaded -> copy(data = update.data, status = WeatherStatus.OK)
    WeatherUpdate.Failed -> copy(status = WeatherStatus.ERROR)
}

/**
 * 天気を30分ごとに取得して、画面に流す。
 *
 * 画面が見えている間だけ動く(最後の購読者が消えて5秒後に停止、戻ると再開)。
 * 失敗したときは1分後に再試行する。
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class WeatherViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    private val weatherRepository: WeatherRepository,
    private val locationRepository: LocationRepository,
) : ViewModel() {

    val state: StateFlow<WeatherUiState> = combine(
        // 天気に関係する設定が変わったとき、または権限の結果が出たときに、最初からやり直す
        settingsRepository.settings.map { it.locationMode to it.region }.distinctUntilChanged(),
        locationRepository.permissionVersion,
    ) { target, _ -> target }
        .flatMapLatest { (mode, region) -> updates(mode, region) }
        .runningFold(WeatherUiState()) { previous, update -> previous.reduce(update) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = WeatherUiState(),
        )

    fun hasLocationPermission(): Boolean = locationRepository.hasPermission()

    /** 位置情報の権限ダイアログの結果が出たとき。取得をやり直す。 */
    fun onPermissionResult() = locationRepository.notifyPermissionChanged()

    private fun updates(
        mode: com.sandolpin.clock.data.settings.LocationMode,
        region: com.sandolpin.clock.data.settings.Region?,
    ): Flow<WeatherUpdate> = flow {
        while (true) {
            var succeeded = false
            val location = weatherRepository.resolveLocation(mode, region)
            if (location == null) {
                emit(WeatherUpdate.NoLocation)
            } else {
                emit(WeatherUpdate.Located(location))
                try {
                    emit(WeatherUpdate.Loaded(weatherRepository.fetch(location)))
                    succeeded = true
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    emit(WeatherUpdate.Failed)
                }
            }
            delay(if (succeeded) REFRESH_INTERVAL else RETRY_INTERVAL)
        }
    }

    private companion object {
        val REFRESH_INTERVAL = 30.minutes
        val RETRY_INTERVAL = 1.minutes
    }
}
