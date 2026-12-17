package com.example.incremental.ui

data class GeneratorUiItem(
    val id: String,
    val name: String,
    val owned: Int,
    val cost: Double,
    val displayQuantity: Int,
    val canBuy: Boolean,
    val unlocked: Boolean,
    val productionPerSecond: Double,
    val unlockHint: String
)

data class UpgradeUiItem(
    val id: String,
    val name: String,
    val description: String,
    val level: Int,
    val maxLevel: Int,
    val cost: Double,
    val canBuy: Boolean,
    val unlocked: Boolean,
    val unlockHint: String
)

enum class BuyMode(val label: String) {
    ONE("x1"),
    TEN("x10"),
    MAX("MAX")
}

data class GameUiState(
    val gold: Double = 0.0,
    val goldPerSecond: Double = 0.0,
    val totalGoldEarned: Double = 0.0,
    val prestigePoints: Int = 0,
    val prestigeReward: Int = 0,
    val canPrestige: Boolean = false,
    val buyMode: BuyMode = BuyMode.ONE,
    val generators: List<GeneratorUiItem> = emptyList(),
    val upgrades: List<UpgradeUiItem> = emptyList(),
    val offlineEarningsPopup: Double? = null
)
