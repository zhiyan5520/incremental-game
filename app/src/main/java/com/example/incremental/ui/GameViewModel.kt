package com.example.incremental.ui

import androidx.lifecycle.ViewModel
import com.example.incremental.core.economy.Economy
import com.example.incremental.core.engine.Accumulator
import com.example.incremental.core.engine.GameEngine
import com.example.incremental.core.model.GameSnapshot
import com.example.incremental.data.GameRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class GameViewModel(
    private val repository: GameRepository,
    private val nowProvider: () -> Long = { System.currentTimeMillis() }
) : ViewModel() {

    private val accumulator = Accumulator(stepSeconds = 0.1)
    private var snapshot: GameSnapshot = GameSnapshot.initial(nowProvider())
    private var initialized = false

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    init {
        val now = nowProvider()
        snapshot = repository.load(now)
        val earned = settleOfflineAt(now)
        initialized = true
        publishState(offlinePopup = earned.takeIf { it > 0.0 })
    }

    fun onTick(elapsedSeconds: Double) {
        if (!initialized) return
        val steps = accumulator.addElapsed(elapsedSeconds)
        if (steps <= 0) return
        snapshot = GameEngine.tick(snapshot, steps * accumulator.stepSeconds)
        publishState()
    }

    fun onBuyModeChange(mode: BuyMode) {
        publishState(buyMode = mode)
    }

    fun onBuyGenerator(id: String) {
        snapshot = when (_uiState.value.buyMode) {
            BuyMode.ONE -> GameEngine.buyGenerator(snapshot, id, 1)
            BuyMode.TEN -> GameEngine.buyGenerator(snapshot, id, 10)
            BuyMode.MAX -> GameEngine.buyMaxGenerator(snapshot, id)
        }
        publishState()
    }

    fun onBuyUpgrade(id: String) {
        snapshot = GameEngine.buyUpgrade(snapshot, id)
        publishState()
    }

    fun onPrestige() {
        val reward = Economy.prestigeReward(snapshot)
        if (reward <= 0) return
        accumulator.reset()
        snapshot = GameEngine.prestige(snapshot, nowProvider())
        repository.save(snapshot)
        publishState(offlinePopup = null)
    }

    fun onOfflinePopupDismissed() {
        publishState(offlinePopup = null)
    }

    fun onAppBackground() {
        if (!initialized) return
        accumulator.reset()
        snapshot = snapshot.copy(lastSavedUnixMs = nowProvider())
        repository.save(snapshot)
        publishState()
    }

    fun onAppForeground() {
        if (!initialized) return
        accumulator.reset()
        val earned = settleOfflineAt(nowProvider())
        val popup = if (earned > 0.0) earned else _uiState.value.offlineEarningsPopup
        publishState(offlinePopup = popup)
    }

    fun saveNow() {
        if (!initialized) return
        snapshot = snapshot.copy(lastSavedUnixMs = nowProvider())
        repository.save(snapshot)
        publishState()
    }

    private fun settleOfflineAt(now: Long): Double {
        val settlement = GameEngine.applyOfflineEarnings(snapshot, now)
        snapshot = settlement.snapshot
        if (settlement.timeAdvanced) {
            repository.save(snapshot)
        }
        return settlement.earnedGold
    }

    private fun publishState(
        offlinePopup: Double? = _uiState.value.offlineEarningsPopup,
        buyMode: BuyMode = _uiState.value.buyMode
    ) {
        val gensUi = Economy.GENERATORS.map { cfg ->
            val owned = Economy.generatorOwned(snapshot, cfg.id)
            val unlocked = Economy.isGeneratorUnlocked(snapshot, cfg)
            val maxAffordable = if (buyMode == BuyMode.MAX) {
                Economy.maxAffordableQuantity(snapshot, cfg)
            } else 0
            val displayQty = when (buyMode) {
                BuyMode.ONE -> 1
                BuyMode.TEN -> 10
                BuyMode.MAX -> if (maxAffordable > 0) maxAffordable else 1
            }
            val cost = Economy.costForQuantity(cfg, owned, displayQty)
            val canBuy = unlocked && if (buyMode == BuyMode.MAX) {
                maxAffordable > 0
            } else {
                snapshot.gold + 1e-9 >= cost
            }
            val reqName = cfg.requiredGeneratorId?.let { Economy.generatorConfig(it)?.name } ?: ""
            val hint = if (!unlocked) "需要 ${cfg.requiredCount} 个${reqName}" else ""
            GeneratorUiItem(
                id = cfg.id,
                name = cfg.name,
                owned = owned,
                cost = cost,
                displayQuantity = displayQty,
                canBuy = canBuy,
                unlocked = unlocked,
                productionPerSecond = Economy.generatorProductionPerSecond(snapshot, cfg.id),
                unlockHint = hint
            )
        }

        val upsUi = Economy.UPGRADES.map { cfg ->
            val level = Economy.upgradeLevel(snapshot, cfg.id)
            val unlocked = Economy.isUpgradeUnlocked(snapshot, cfg)
            val maxed = level >= cfg.maxLevel
            val cost = if (maxed) 0.0 else Economy.upgradeCost(cfg, level)
            val reqName = cfg.requiredGeneratorId?.let { Economy.generatorConfig(it)?.name } ?: ""
            val hint = if (!unlocked) "需要 ${cfg.requiredCount} 个${reqName}" else ""
            UpgradeUiItem(
                id = cfg.id,
                name = cfg.name,
                description = cfg.description,
                level = level,
                maxLevel = cfg.maxLevel,
                cost = cost,
                canBuy = unlocked && !maxed && snapshot.gold + 1e-9 >= cost,
                unlocked = unlocked,
                unlockHint = hint
            )
        }

        val reward = Economy.prestigeReward(snapshot)
        _uiState.value = GameUiState(
            gold = snapshot.gold,
            goldPerSecond = Economy.productionPerSecond(snapshot),
            totalGoldEarned = snapshot.totalGoldEarned,
            prestigePoints = snapshot.prestigePoints,
            prestigeReward = reward,
            canPrestige = reward > 0,
            buyMode = buyMode,
            generators = gensUi,
            upgrades = upsUi,
            offlineEarningsPopup = offlinePopup
        )
    }
}
EOFcat > app/src/main/java/com/example/incremental/ui/MainGameScreen.kt << 'EOF'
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
EOFcat > app/src/test/java/com/example/incremental/core/GameEngineTest.kt << 'EOF'
package com.example.incremental.core

import com.example.incremental.core.economy.Economy
import com.example.incremental.core.engine.Accumulator
import com.example.incremental.core.engine.GameEngine
import com.example.incremental.core.model.GameSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineTest {

    @Test
    fun `accumulator accumulates fractional frames without drift`() {
        val acc = Accumulator(0.1)
        var steps = 0
        repeat(30) { steps += acc.addElapsed(1.0 / 30.0) }
        assertEquals(10, steps)
    }

    @Test
    fun `buy miner grows cost exponentially`() {
        var s = GameSnapshot.initial(1_000L).copy(gold = 1000.0)
        s = GameEngine.buyGenerator(s, "miner", 1)
        assertEquals(990.0, s.gold, 1e-6)
        val cfg = Economy.generatorConfig("miner")!!
        assertEquals(11.5, Economy.costForQuantity(cfg, 1, 1), 1e-6)
    }

    @Test
    fun `buy miner insufficient gold does nothing`() {
        val s = GameSnapshot.initial(1_000L).copy(gold = 5.0)
        val after = GameEngine.buyGenerator(s, "miner", 1)
        assertEquals(s, after)
    }

    @Test
    fun `buy upgrade doubles production and respects max level`() {
        var s = GameSnapshot.initial(1_000L).copy(
            gold = 100_000.0,
            generators = mapOf("miner" to 2)
        )
        val before = Economy.productionPerSecond(s)
        s = GameEngine.buyUpgrade(s, "miner_boost")
        assertEquals(before * 2.0, Economy.productionPerSecond(s), 1e-6)

        repeat(10) { s = GameEngine.buyUpgrade(s, "miner_boost") }
        assertEquals(5, Economy.upgradeLevel(s, "miner_boost"))
    }

    @Test
    fun `offline earnings capped at 8 hours`() {
        val start = 1_000_000L
        val s = GameSnapshot.initial(start).copy(
            gold = 0.0,
            generators = mapOf("miner" to 1)
        )
        val tenHoursLater = start + 10L * 3600L * 1000L
        val settlement = GameEngine.applyOfflineEarnings(s, tenHoursLater)
        assertEquals(28800.0, settlement.earnedGold, 1e-6)
        assertTrue(settlement.timeAdvanced)
    }

    @Test
    fun `offline under 1 second does not advance timestamp`() {
        val start = 1_000_000L
        val s = GameSnapshot.initial(start).copy(generators = mapOf("miner" to 1))
        val settlement = GameEngine.applyOfflineEarnings(s, start + 500L)
        assertFalse(settlement.timeAdvanced)
        assertEquals(0.0, settlement.earnedGold, 1e-6)
    }

    @Test
    fun `clock rollback returns zero earnings`() {
        val start = 2_000_000L
        val s = GameSnapshot.initial(start).copy(generators = mapOf("miner" to 3))
        val settlement = GameEngine.applyOfflineEarnings(s, start - 10_000L)
        assertEquals(0.0, settlement.earnedGold, 1e-6)
        assertFalse(settlement.timeAdvanced)
    }
}
