package com.example.incremental.core.engine

import com.example.incremental.core.economy.Economy
import com.example.incremental.core.model.GameSnapshot

object OfflineEarningsCalculator {
    fun calculate(snapshot: GameSnapshot, nowUnixMs: Long): Double {
        if (snapshot.lastSavedUnixMs <= 0L) return 0.0
        val elapsedMs = nowUnixMs - snapshot.lastSavedUnixMs
        if (elapsedMs < 1000L) return 0.0
        val cap = Economy.offlineCapSeconds(snapshot)
        val elapsedSeconds = (elapsedMs / 1000L).coerceAtMost(cap)
        return Economy.productionPerSecond(snapshot) * elapsedSeconds
    }
}
