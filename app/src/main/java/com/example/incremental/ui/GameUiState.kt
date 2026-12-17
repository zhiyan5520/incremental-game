package com.example.incremental.ui

data class GameUiState(
    val gold: Double = 0.0,
    val goldPerSecond: Double = 0.0,
    val minerOwned: Int = 0,
    val minerNextCost: Double = 10.0,
    val canBuyMiner: Boolean = false,
    val upgradePurchased: Boolean = false,
    val upgradeCost: Double = 100.0,
    val canBuyUpgrade: Boolean = false,
    val offlineEarningsPopup: Double? = null
)
