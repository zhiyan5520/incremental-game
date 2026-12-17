package com.example.incremental.core.model

data class GameSnapshot(
    val version: Int = CURRENT_VERSION,
    val gold: Double = 0.0,
    val totalGoldEarned: Double = 0.0,
    val prestigePoints: Int = 0,
    val generators: Map<String, Int> = emptyMap(),
    val upgrades: Map<String, Int> = emptyMap(),
    val lastSavedUnixMs: Long = 0L
) {
    companion object {
        const val CURRENT_VERSION = 3

        fun initial(nowUnixMs: Long, initialGold: Double = 15.0): GameSnapshot = GameSnapshot(
            version = CURRENT_VERSION,
            gold = initialGold,
            totalGoldEarned = 0.0,
            prestigePoints = 0,
            generators = emptyMap(),
            upgrades = emptyMap(),
            lastSavedUnixMs = nowUnixMs
        )
    }
}
