package com.sandolpin.clock.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sandolpin.clock.data.settings.Region

/**
 * 天気の地域を検索する画面。
 * 入力中は候補を、入力がないときは過去に選んだ地域(履歴)を表示する。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegionSearchScreen(
    onBack: () -> Unit,
    viewModel: RegionSearchViewModel = hiltViewModel(),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val focusRequester = remember { FocusRequester() }
    val onSelect: (Region) -> Unit = { region -> viewModel.select(region, onDone = onBack) }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("地域を検索") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "戻る")
                    }
                },
            )
        },
    ) { innerPadding ->
        androidx.compose.foundation.layout.Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize(),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::onQueryChange,
                placeholder = { Text("地名を入力(例: 前橋)") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onQueryChange("") }) {
                            Icon(Icons.Filled.Clear, contentDescription = "入力を消す")
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .focusRequester(focusRequester),
            )

            if (query.isBlank()) {
                HistoryList(history = history, onSelect = onSelect, onClear = viewModel::clearHistory)
            } else {
                SearchResults(state = searchState, query = query.trim(), onSelect = onSelect)
            }
        }
    }
}

@Composable
private fun HistoryList(history: List<Region>, onSelect: (Region) -> Unit, onClear: () -> Unit) {
    if (history.isEmpty()) {
        Message("履歴はありません")
        return
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "履歴",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onClear) { Text("すべて消す") }
    }
    LazyColumn {
        items(history) { region -> RegionItem(region, isHistory = true, onSelect) }
    }
}

@Composable
private fun SearchResults(state: RegionSearchState, query: String, onSelect: (Region) -> Unit) {
    when (state) {
        RegionSearchState.Idle ->
            Message(if (query.length < RegionSearchViewModel.MIN_QUERY_LENGTH) "2文字以上入力してください" else "")
        RegionSearchState.Loading -> Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) {
            CircularProgressIndicator()
        }
        RegionSearchState.Error -> Message("検索できませんでした。通信状態を確認してください")
        is RegionSearchState.Results ->
            if (state.regions.isEmpty()) {
                Message("見つかりませんでした")
            } else {
                LazyColumn {
                    items(state.regions) { region -> RegionItem(region, isHistory = false, onSelect) }
                }
            }
    }
}

@Composable
private fun RegionItem(region: Region, isHistory: Boolean, onSelect: (Region) -> Unit) {
    ListItem(
        headlineContent = { Text(region.name) },
        supportingContent = region.description().takeIf { it.isNotEmpty() }?.let { { Text(it) } },
        leadingContent = {
            Icon(if (isHistory) Icons.Filled.History else Icons.Filled.Place, contentDescription = null)
        },
        modifier = Modifier.clickable { onSelect(region) },
    )
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
