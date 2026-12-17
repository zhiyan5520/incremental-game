package com.example.incremental.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun MainGameScreen(viewModel: GameViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var lastNanos = withFrameNanos { it }
            while (isActive) {
                withFrameNanos { now ->
                    val dt = (now - lastNanos) / 1_000_000_000.0
                    lastNanos = now
                    viewModel.onTick(dt)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            delay(10_000L)
            viewModel.saveNow()
        }
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "金币：${NumberFormatter.format(state.gold)}",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "每秒产出：${NumberFormatter.format(state.goldPerSecond)}",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "累计收益：${NumberFormatter.format(state.totalGoldEarned)}  |  转生点：${state.prestigePoints}",
                style = MaterialTheme.typography.bodyMedium
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BuyMode.values().forEach { mode ->
                    if (state.buyMode == mode) {
                        Button(
                            onClick = { viewModel.onBuyModeChange(mode) },
                            modifier = Modifier.weight(1f)
                        ) { Text(mode.label) }
                    } else {
                        OutlinedButton(
                            onClick = { viewModel.onBuyModeChange(mode) },
                            modifier = Modifier.weight(1f)
                        ) { Text(mode.label) }
                    }
                }
            }

            HorizontalDivider()
            Text("建筑", style = MaterialTheme.typography.titleLarge)

            state.generators.forEach { item ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("${item.name}  (已有 ${item.owned})", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "产出：${NumberFormatter.format(item.productionPerSecond)} /秒",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (!item.unlocked) {
                            Text(item.unlockHint, style = MaterialTheme.typography.bodySmall)
                        }
                        Button(
                            onClick = { viewModel.onBuyGenerator(item.id) },
                            enabled = item.canBuy,
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                        ) {
                            val qtyText = if (state.buyMode == BuyMode.MAX) "MAX(${item.displayQuantity})" else "x${item.displayQuantity}"
                            Text("购买 $qtyText - ${NumberFormatter.format(item.cost)}")
                        }
                    }
                }
            }

            HorizontalDivider()
            Text("升级", style = MaterialTheme.typography.titleLarge)

            state.upgrades.forEach { item ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("${item.name} (Lv.${item.level}/${item.maxLevel})", style = MaterialTheme.typography.titleMedium)
                        Text(item.description, style = MaterialTheme.typography.bodySmall)
                        if (!item.unlocked) {
                            Text(item.unlockHint, style = MaterialTheme.typography.bodySmall)
                        }
                        val label = when {
                            item.level >= item.maxLevel -> "已满级"
                            else -> "升级 - ${NumberFormatter.format(item.cost)}"
                        }
                        Button(
                            onClick = { viewModel.onBuyUpgrade(item.id) },
                            enabled = item.canBuy,
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                        ) { Text(label) }
                    }
                }
            }

            HorizontalDivider()
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("转生", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "重置当前进度，每点转生永久提供 +25% 全局产出。累计收益达到 10K 后可转生。",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = viewModel::onPrestige,
                        enabled = state.canPrestige,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                    ) {
                        Text(if (state.canPrestige) "转生获得 +${state.prestigeReward} 点" else "暂不可转生")
                    }
                }
            }
        }
    }

    state.offlineEarningsPopup?.let { earnings ->
        AlertDialog(
            onDismissRequest = viewModel::onOfflinePopupDismissed,
            title = { Text("离线收益") },
            text = { Text("离线期间获得了 ${NumberFormatter.format(earnings)} 金币。") },
            confirmButton = {
                TextButton(onClick = viewModel::onOfflinePopupDismissed) { Text("收下") }
            }
        )
    }
}
