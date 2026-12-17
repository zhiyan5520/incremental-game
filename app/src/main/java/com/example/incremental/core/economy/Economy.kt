package com.example.incremental.core.economy

import com.example.incremental.core.model.GameSnapshot
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sqrt

data class GeneratorConfig(
    val id: String,
    val name: String,
    val baseCost: Double,
    val costGrowth: Double,
    val baseProduction: Double,
    val requiredGeneratorId: String? = null,
    val requiredCount: Int = 0
)

data class UpgradeConfig(
    val id: String,
    val name: String,
    val description: String,
    val baseCost: Double,
    val costGrowth: Double,
    val maxLevel: Int,
    val targetGeneratorId: String? = null,
    val multiplierPerLevel: Double = 2.0,
    val requiredGeneratorId: String? = null,
    val requiredCount: Int = 0,
    val specialEffect: String? = null
)

object Economy {
    val GENERATORS = listOf(
        GeneratorConfig("miner", "矿工", 10.0, 1.15, 1.0),
        GeneratorConfig("drill", "钻机", 250.0, 1.18, 15.0, "miner", 10),
        GeneratorConfig("mine", "矿场", 6000.0, 1.20, 200.0, "drill", 10),
        GeneratorConfig("starship", "星际采矿船", 150000.0, 1.22, 3000.0, "mine", 10)
    )

    val UPGRADES = listOf(
        UpgradeConfig("miner_boost", "强化镐", "矿工产出 ×2（可升5级）", 100.0, 5.0, 5, "miner", 2.0, "miner", 1),
        UpgradeConfig("drill_boost", "涡轮钻头", "钻机产出 ×2（可升5级）", 2500.0, 5.0, 5, "drill", 2.0, "drill", 1),
        UpgradeConfig("mine_boost", "深层爆破", "矿场产出 ×2（可升5级）", 60000.0, 5.0, 5, "mine", 2.0, "mine", 1),
        UpgradeConfig("global_boost", "自动化蓝图", "全局产出 ×1.5（可升10级）", 1000.0, 4.0, 10, null, 1.5, "miner", 10, "global_boost"),
        UpgradeConfig("offline_cap", "离线扩容", "离线结算上限 +4 小时（可升5级）", 500.0, 4.0, 5, null, 1.0, "miner", 5, "offline_cap")
    )

    const val BASE_OFFLINE_CAP_SECONDS = 8L * 3600L
    const val PRESTIGE_MIN_EARNED = 10_000.0
    const val PRESTIGE_MULTIPLIER_PER_POINT = 0.25

    fun generatorConfig(id: String): GeneratorConfig? = GENERATORS.find { it.id == id }
    fun upgradeConfig(id: String): UpgradeConfig? = UPGRADES.find { it.id == id }

    fun generatorOwned(snapshot: GameSnapshot, id: String): Int = snapshot.generators[id] ?: 0
    fun upgradeLevel(snapshot: GameSnapshot, id: String): Int = snapshot.upgrades[id] ?: 0

    fun isGeneratorUnlocked(snapshot: GameSnapshot, config: GeneratorConfig): Boolean {
        val reqId = config.requiredGeneratorId ?: return true
        return generatorOwned(snapshot, reqId) >= config.requiredCount
    }

    fun isUpgradeUnlocked(snapshot: GameSnapshot, config: UpgradeConfig): Boolean {
        val reqId = config.requiredGeneratorId ?: return true
        return generatorOwned(snapshot, reqId) >= config.requiredCount
    }

    fun costForQuantity(config: GeneratorConfig, owned: Int, quantity: Int): Double {
        if (quantity <= 0) return 0.0
        val start = config.baseCost * config.costGrowth.pow(owned.toDouble())
        if (config.costGrowth == 1.0) return start * quantity
        return start * (config.costGrowth.pow(quantity.toDouble()) - 1.0) / (config.costGrowth - 1.0)
    }

    fun maxAffordableQuantity(snapshot: GameSnapshot, config: GeneratorConfig, gold: Double = snapshot.gold): Int {
        val owned = generatorOwned(snapshot, config.id)
        if (costForQuantity(config, owned, 1) > gold + 1e-9) return 0
        var hi = 1
        while (hi < 100_000 && costForQuantity(config, owned, hi) <= gold + 1e-9) {
            hi *= 2
        }
        var l = 1
        var r = hi - 1
        var ans = 1
        while (l <= r) {
            val mid = (l + r) / 2
            if (costForQuantity(config, owned, mid) <= gold + 1e-9) {
                ans = mid
                l = mid + 1
            } else {
                r = mid - 1
            }
        }
        return ans
    }

    fun upgradeCost(config: UpgradeConfig, currentLevel: Int): Double =
        config.baseCost * config.costGrowth.pow(currentLevel.toDouble())

    fun generatorMultiplier(snapshot: GameSnapshot, generatorId: String): Double {
        var mult = 1.0
        for (cfg in UPGRADES) {
            if (cfg.specialEffect == null && cfg.targetGeneratorId == generatorId) {
                val level = upgradeLevel(snapshot, cfg.id)
                if (level > 0) mult *= cfg.multiplierPerLevel.pow(level.toDouble())
            }
        }
        return mult
    }

    fun globalMultiplier(snapshot: GameSnapshot): Double {
        var mult = 1.0 + PRESTIGE_MULTIPLIER_PER_POINT * snapshot.prestigePoints
        val globalLevel = upgradeLevel(snapshot, "global_boost")
        if (globalLevel > 0) mult *= 1.5.pow(globalLevel.toDouble())
        return mult
    }

    fun generatorProductionPerSecond(snapshot: GameSnapshot, id: String): Double {
        val cfg = generatorConfig(id) ?: return 0.0
        val owned = generatorOwned(snapshot, id)
        return cfg.baseProduction * owned * generatorMultiplier(snapshot, id) * globalMultiplier(snapshot)
    }

    fun productionPerSecond(snapshot: GameSnapshot): Double {
        return GENERATORS.sumOf { generatorProductionPerSecond(snapshot, it.id) }
    }

    fun offlineCapSeconds(snapshot: GameSnapshot): Long {
        val level = upgradeLevel(snapshot, "offline_cap")
        return BASE_OFFLINE_CAP_SECONDS + level * 4L * 3600L
    }

    fun prestigeReward(snapshot: GameSnapshot): Int {
        if (snapshot.totalGoldEarned < PRESTIGE_MIN_EARNED) return 0
        return floor(sqrt(snapshot.totalGoldEarned / PRESTIGE_MIN_EARNED)).toInt()
    }
}
