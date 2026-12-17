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
        if (gain <= 0.0) return snapshot
        return snapshot.copy(
            gold = snapshot.gold + gain,
            totalGoldEarned = snapshot.totalGoldEarned + gain
        )
    }

    fun buyGenerator(snapshot: GameSnapshot, id: String, quantity: Int): GameSnapshot {
        val cfg = Economy.generatorConfig(id) ?: return snapshot
        if (!Economy.isGeneratorUnlocked(snapshot, cfg) || quantity <= 0) return snapshot
        val owned = Economy.generatorOwned(snapshot, id)
        val cost = Economy.costForQuantity(cfg, owned, quantity)
        if (snapshot.gold + 1e-9 < cost) return snapshot
        return snapshot.copy(
            gold = (snapshot.gold - cost).coerceAtLeast(0.0),
            generators = snapshot.generators + (id to owned + quantity)
        )
    }

    fun buyMaxGenerator(snapshot: GameSnapshot, id: String): GameSnapshot {
        val cfg = Economy.generatorConfig(id) ?: return snapshot
        if (!Economy.isGeneratorUnlocked(snapshot, cfg)) return snapshot
        val qty = Economy.maxAffordableQuantity(snapshot, cfg)
        if (qty <= 0) return snapshot
        return buyGenerator(snapshot, id, qty)
    }

    fun buyUpgrade(snapshot: GameSnapshot, id: String): GameSnapshot {
        val cfg = Economy.upgradeConfig(id) ?: return snapshot
        if (!Economy.isUpgradeUnlocked(snapshot, cfg)) return snapshot
        val level = Economy.upgradeLevel(snapshot, id)
        if (level >= cfg.maxLevel) return snapshot
        val cost = Economy.upgradeCost(cfg, level)
        if (snapshot.gold + 1e-9 < cost) return snapshot
        return snapshot.copy(
            gold = (snapshot.gold - cost).coerceAtLeast(0.0),
            upgrades = snapshot.upgrades + (id to level + 1)
        )
    }

    fun prestige(snapshot: GameSnapshot, nowUnixMs: Long): GameSnapshot {
        val reward = Economy.prestigeReward(snapshot)
        if (reward <= 0) return snapshot
        return GameSnapshot(
            version = GameSnapshot.CURRENT_VERSION,
            gold = 0.0,
            totalGoldEarned = 0.0,
            prestigePoints = snapshot.prestigePoints + reward,
            generators = emptyMap(),
            upgrades = emptyMap(),
            lastSavedUnixMs = nowUnixMs
        )
    }

    fun applyOfflineEarnings(snapshot: GameSnapshot, nowUnixMs: Long): OfflineSettlement {
        val elapsedMs = nowUnixMs - snapshot.lastSavedUnixMs
        if (snapshot.lastSavedUnixMs <= 0L || elapsedMs < 1000L) {
            return OfflineSettlement(snapshot, 0.0, false)
        }
        val cap = Economy.offlineCapSeconds(snapshot)
        val elapsedSeconds = (elapsedMs / 1000L).coerceAtMost(cap)
        val earned = Economy.productionPerSecond(snapshot) * elapsedSeconds
        val updated = snapshot.copy(
            gold = snapshot.gold + earned,
            totalGoldEarned = snapshot.totalGoldEarned + earned,
            lastSavedUnixMs = nowUnixMs
        )
        return OfflineSettlement(updated, earned, true)
    }
}
