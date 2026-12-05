package com.sandolpin.clock.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sandolpin.clock.data.font.FontImportResult
import com.sandolpin.clock.data.font.FontInfo
import com.sandolpin.clock.data.font.FontRepository
import com.sandolpin.clock.data.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 時計フォントの取り込み・初期化を担当する(デジタル時計の設定画面で使う)。 */
@HiltViewModel
class FontViewModel @Inject constructor(
    private val fontRepository: FontRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _message = MutableStateFlow<String?>(null)

    /** 取り込みに失敗したときの説明。閉じたら null に戻す */
    val message: StateFlow<String?> = _message

    private val _importing = MutableStateFlow(false)
    val importing: StateFlow<Boolean> = _importing

    fun importFont(uri: Uri) {
        if (_importing.value) return
        viewModelScope.launch {
            _importing.value = true
            when (val result = fontRepository.import(uri)) {
                is FontImportResult.Success -> {
                    settingsRepository.update { s ->
                        s.copy(
                            fontFileName = result.fileName,
                            fontDisplayName = result.displayName,
                            // バリアブルフォントの太さの範囲に収める(範囲外の値のままだと、見た目が意図と変わる)
                            textWeight = result.info.takeIf { it.hasWeightAxis }
                                ?.let { s.textWeight.coerceIn(it.weightMin, it.weightMax) }
                                ?: s.textWeight,
                        )
                    }
                    fontRepository.deleteAllExcept(result.fileName)
                }
                is FontImportResult.Failure -> _message.value = result.message
            }
            _importing.value = false
        }
    }

    /** 標準フォントに戻す。 */
    fun resetFont() {
        viewModelScope.launch {
            settingsRepository.update { it.copy(fontFileName = null, fontDisplayName = null) }
            fontRepository.deleteAllExcept(null)
        }
    }

    suspend fun inspect(fileName: String?): FontInfo? = fontRepository.inspect(fileName)

    fun dismissMessage() {
        _message.value = null
    }
}
