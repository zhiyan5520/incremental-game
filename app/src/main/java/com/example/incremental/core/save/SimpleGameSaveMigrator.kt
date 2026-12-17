package com.example.incremental.core.save

import com.example.incremental.core.model.GameSnapshot

class SimpleGameSaveMigrator {
    fun migrate(raw: String): GameSnapshot {
        val lines = raw.lineSequence().filter { it.contains('=') }.associate { line ->
            val idx = line.indexOf('=')
            line.substring(0, idx).trim() to line.substring(idx + 1).trim()
        }
        val version = lines["version"]?.toIntOrNull()
            ?: throw IllegalArgumentException("Invalid save format")

        return when (version) {
            1, 2 -> {
                val gold = lines["gold"]?.toDoubleOrNull() ?: 0.0
                val minerCount = lines["minerCount"]?.toIntOrNull() ?: 0
                val upgradePurchased = lines["upgradePurchased"]?.toBooleanStrictOrNull() ?: false
                val last = lines["lastSavedUnixMs"]?.toLongOrNull() ?: 0L
                val gens = if (minerCount > 0) mapOf("miner" to minerCount) else emptyMap()
                val ups = if (upgradePurchased) mapOf("miner_boost" to 1) else emptyMap()
                GameSnapshot(
                    version = GameSnapshot.CURRENT_VERSION,
                    gold = gold,
                    totalGoldEarned = gold,
                    prestigePoints = 0,
                    generators = gens,
                    upgrades = ups,
                    lastSavedUnixMs = last
                )
            }
            3 -> GameSaveCodec.deserialize(raw)
                ?: throw IllegalArgumentException("Invalid v3 save")
            else -> throw IllegalArgumentException("Unsupported version: $version")
        }
    }
}
EOFcat > app/src/main/java/com/example/incremental/ui/GameUiState.kt << 'EOF'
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
