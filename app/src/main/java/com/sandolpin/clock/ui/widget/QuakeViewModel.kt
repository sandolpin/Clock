package com.sandolpin.clock.ui.widget

import androidx.lifecycle.ViewModel
import com.sandolpin.clock.data.quake.QuakeRepository
import com.sandolpin.clock.data.quake.QuakeUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/**
 * 地震ページに、最新の地震情報を渡す。
 * 通信そのものは QuakeRepository が行い、MainViewModel が開始する(割り込みの判断も MainViewModel)。
 */
@HiltViewModel
class QuakeViewModel @Inject constructor(
    quakeRepository: QuakeRepository,
) : ViewModel() {
    val state: StateFlow<QuakeUiState> = quakeRepository.state
}
