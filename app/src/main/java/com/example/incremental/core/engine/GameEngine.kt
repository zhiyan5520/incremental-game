package com.example.incremental.core.engine

import com.example.incremental.core.economy.Economy
import com.example.incremental.core.model.GameSnapshot

data class OfflineSettlement(
    val snapshot: GameSnapshot,
    val earnedGold: Double,
    val timeAdvanced: Boolean
)

object GameEngine {

    fun tick(snapshot: GameSnapshot, dtSeconds: Double): GameSnapshot {
        if (dtSeconds <= 0.0) return snapshot
        val gain = Economy.productionPerSecond(snapshot) * dtSeconds
        return snapshot.copy(gold = snapshot.gold + gain)
    }

    fun buyMiner(snapshot: GameSnapshot): GameSnapshot {
        val cost = Economy.minerNextCost(snapshot.minerCount)
        if (snapshot.gold + 1e-9 < cost) return snapshot
        return snapshot.copy(
            gold = (snapshot.gold - cost).coerceAtLeast(0.0),
            minerCount = snapshot.minerCount + 1
        )
    }

    fun buyUpgrade(snapshot: GameSnapshot): GameSnapshot {
        if (snapshot.upgradePurchased) return snapshot
        if (snapshot.gold + 1e-9 < Economy.UPGRADE_COST) return snapshot
        return snapshot.copy(
            gold = (snapshot.gold - Economy.UPGRADE_COST).coerceAtLeast(0.0),
            upgradePurchased = true
        )
    }

    fun applyOfflineEarnings(snapshot: GameSnapshot, nowUnixMs: Long): OfflineSettlement {
        val elapsedMs = nowUnixMs - snapshot.lastSavedUnixMs
        if (snapshot.lastSavedUnixMs <= 0L || elapsedMs < 1000L) {
            return OfflineSettlement(snapshot, 0.0, false)
        }
        val elapsedSeconds = (elapsedMs / 1000L).coerceAtMost(Economy.MAX_OFFLINE_SECONDS)
        val earned = Economy.productionPerSecond(snapshot) * elapsedSeconds
        val updated = snapshot.copy(
            gold = snapshot.gold + earned,
            lastSavedUnixMs = nowUnixMs
        )
        return OfflineSettlement(updated, earned, true)
    }
}
