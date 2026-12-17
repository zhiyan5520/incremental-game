package com.example.incremental.core.economy

import com.example.incremental.core.model.GameSnapshot
import kotlin.math.pow

object Economy {
    const val MINER_BASE_COST = 10.0
    const val MINER_COST_GROWTH = 1.15
    const val MINER_BASE_PRODUCTION_PER_SECOND = 1.0
    const val UPGRADE_COST = 100.0
    const val UPGRADE_MULTIPLIER = 2.0
    const val MAX_OFFLINE_SECONDS = 8L * 3600L

    fun minerNextCost(owned: Int): Double =
        MINER_BASE_COST * MINER_COST_GROWTH.pow(owned.toDouble())

    fun productionPerSecond(snapshot: GameSnapshot): Double {
        val base = snapshot.minerCount * MINER_BASE_PRODUCTION_PER_SECOND
        return if (snapshot.upgradePurchased) base * UPGRADE_MULTIPLIER else base
    }
}
