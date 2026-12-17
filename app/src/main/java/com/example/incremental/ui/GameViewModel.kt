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
