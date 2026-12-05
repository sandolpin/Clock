package com.sandolpin.clock.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sandolpin.clock.data.settings.LocationMode
import com.sandolpin.clock.data.settings.Region
import com.sandolpin.clock.data.settings.SettingsRepository
import com.sandolpin.clock.data.weather.GeocodingApi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 検索結果の状態。 */
sealed interface RegionSearchState {
    /** 2文字未満で、まだ検索していない */
    data object Idle : RegionSearchState
    data object Loading : RegionSearchState
    data class Results(val regions: List<Region>) : RegionSearchState
    /** 通信エラーなど */
    data object Error : RegionSearchState
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class RegionSearchViewModel @Inject constructor(
    private val geocodingApi: GeocodingApi,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    companion object {
        const val MAX_HISTORY = 10
        const val MIN_QUERY_LENGTH = 2
    }

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query

    val history: StateFlow<List<Region>> = settingsRepository.settings
        .map { it.regionHistory }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** 入力が止まって0.3秒たってから検索する(1文字ごとに通信しないため)。 */
    val searchState: StateFlow<RegionSearchState> = _query
        .map { it.trim() }
        .debounce(300)
        .distinctUntilChanged()
        .flatMapLatest { text ->
            flow {
                if (text.length < MIN_QUERY_LENGTH) {
                    emit(RegionSearchState.Idle)
                } else {
                    emit(RegionSearchState.Loading)
                    try {
                        emit(RegionSearchState.Results(geocodingApi.search(text)))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        emit(RegionSearchState.Error)
                    }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RegionSearchState.Idle)

    fun onQueryChange(text: String) {
        _query.value = text
    }

    /**
     * 地域を選ぶ。設定を「指定した地域を使う」に切り替え、履歴の先頭に追加する(最大10件)。
     * 保存が終わってから onDone を呼ぶ(画面を閉じる前に処理が中断されないようにするため)。
     */
    fun select(region: Region, onDone: () -> Unit) {
        viewModelScope.launch {
            settingsRepository.update { s ->
                s.copy(
                    region = region,
                    locationMode = LocationMode.SPECIFIED,
                    regionHistory = (listOf(region) + s.regionHistory.filterNot { it.isSameAs(region) })
                        .take(MAX_HISTORY),
                )
            }
            onDone()
        }
    }

    fun clearHistory() {
        viewModelScope.launch { settingsRepository.update { it.copy(regionHistory = emptyList()) } }
    }
}
