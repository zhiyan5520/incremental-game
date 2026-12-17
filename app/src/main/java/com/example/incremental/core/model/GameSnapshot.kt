package com.example.incremental.core.model

data class GameSnapshot(
    val version: Int = CURRENT_VERSION,
    val gold: Double = 0.0,
    val minerCount: Int = 0,
    val upgradePurchased: Boolean = false,
    val lastSavedUnixMs: Long = 0L
) {
    companion object {
        const val CURRENT_VERSION = 2

        fun initial(nowUnixMs: Long, initialGold: Double = 10.0): GameSnapshot = GameSnapshot(
            version = CURRENT_VERSION,
            gold = initialGold,
            minerCount = 0,
            upgradePurchased = false,
            lastSavedUnixMs = nowUnixMs
        )
    }
}
