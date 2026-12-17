package com.example.incremental.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "金币：${NumberFormatter.format(state.gold)}",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "每秒产出：${NumberFormatter.format(state.goldPerSecond)}",
                style = MaterialTheme.typography.titleMedium
            )

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = viewModel::onBuyMiner,
                enabled = state.canBuyMiner,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "购买矿工（已有 ${state.minerOwned}）- ${NumberFormatter.format(state.minerNextCost)}"
                )
            }

            Button(
                onClick = viewModel::onBuyUpgrade,
                enabled = state.canBuyUpgrade,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (state.upgradePurchased) {
                        "强化镐：已购买（产出 ×2）"
                    } else {
                        "强化镐（产出 ×2）- ${NumberFormatter.format(state.upgradeCost)}"
                    }
                )
            }
        }
    }

    state.offlineEarningsPopup?.let { earnings ->
        AlertDialog(
            onDismissRequest = viewModel::onOfflinePopupDismissed,
            title = { Text("离线收益") },
            text = {
                Text("离线期间矿工获得了 ${NumberFormatter.format(earnings)} 金币（最多结算 8 小时）。")
            },
            confirmButton = {
                TextButton(onClick = viewModel::onOfflinePopupDismissed) {
                    Text("收下")
                }
            }
        )
    }
}
