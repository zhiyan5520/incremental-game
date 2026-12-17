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

    fun onBuyMiner() {
        snapshot = GameEngine.buyMiner(snapshot)
        publishState()
    }

    fun onBuyUpgrade() {
        snapshot = GameEngine.buyUpgrade(snapshot)
        publishState()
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
        offlinePopup: Double? = _uiState.value.offlineEarningsPopup
    ) {
        val nextCost = Economy.minerNextCost(snapshot.minerCount)
        _uiState.value = GameUiState(
            gold = snapshot.gold,
            goldPerSecond = Economy.productionPerSecond(snapshot),
            minerOwned = snapshot.minerCount,
            minerNextCost = nextCost,
            canBuyMiner = snapshot.gold + 1e-9 >= nextCost,
            upgradePurchased = snapshot.upgradePurchased,
            upgradeCost = Economy.UPGRADE_COST,
            canBuyUpgrade = !snapshot.upgradePurchased &&
                snapshot.gold + 1e-9 >= Economy.UPGRADE_COST,
            offlineEarningsPopup = offlinePopup
        )
    }
}
