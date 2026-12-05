package com.sandolpin.clock.ui.clock

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import java.time.ZonedDateTime

/**
 * 現在時刻を、intervalMillis ごとの「区切りのよい時刻ちょうど」に更新して返す。
 * 例: 1000 なら毎秒0ミリ秒に更新するので、秒の表示がずれない。
 *
 * 画面が見えている間(STARTED)だけ動く。画面を閉じたりアプリが裏に回ったら止まり、
 * 戻ってきたら自動で再開する(電池の無駄遣いを防ぐ)。
 */
@Composable
fun rememberNow(intervalMillis: Long): State<ZonedDateTime> {
    val now = remember { mutableStateOf(ZonedDateTime.now()) }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(intervalMillis, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                now.value = ZonedDateTime.now()
                // 次の区切りまで待つ(1 〜 intervalMillis ミリ秒)
                delay(intervalMillis - System.currentTimeMillis() % intervalMillis)
            }
        }
    }
    return now
}
