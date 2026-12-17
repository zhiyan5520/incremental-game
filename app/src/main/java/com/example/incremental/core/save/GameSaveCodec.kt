package com.example.incremental.core.save

import com.example.incremental.core.model.GameSnapshot

object GameSaveCodec {

    fun serialize(snapshot: GameSnapshot): String = buildString {
        append("version=").append(snapshot.version).append('\n')
        append("gold=").append(snapshot.gold).append('\n')
        append("totalGoldEarned=").append(snapshot.totalGoldEarned).append('\n')
        append("prestigePoints=").append(snapshot.prestigePoints).append('\n')
        append("lastSavedUnixMs=").append(snapshot.lastSavedUnixMs).append('\n')
        snapshot.generators.forEach { (id, count) ->
            append("generator.").append(id).append('=').append(count).append('\n')
        }
        snapshot.upgrades.forEach { (id, level) ->
            append("upgrade.").append(id).append('=').append(level).append('\n')
        }
    }

    fun deserialize(raw: String): GameSnapshot? {
        if (raw.isBlank()) return null
        val lines = raw.lineSequence().filter { it.contains('=') }.associate { line ->
            val idx = line.indexOf('=')
            line.substring(0, idx).trim() to line.substring(idx + 1).trim()
        }
        val version = lines["version"]?.toIntOrNull() ?: return null
        if (version != GameSnapshot.CURRENT_VERSION) return null
        val gold = lines["gold"]?.toDoubleOrNull() ?: return null
        val total = lines["totalGoldEarned"]?.toDoubleOrNull() ?: gold
        val prestige = lines["prestigePoints"]?.toIntOrNull() ?: 0
        val last = lines["lastSavedUnixMs"]?.toLongOrNull() ?: 0L
        val gens = mutableMapOf<String, Int>()
        val ups = mutableMapOf<String, Int>()
        for ((k, v) in lines) {
            when {
                k.startsWith("generator.") -> v.toIntOrNull()?.let { gens[k.removePrefix("generator.")] = it }
                k.startsWith("upgrade.") -> v.toIntOrNull()?.let { ups[k.removePrefix("upgrade.")] = it }
            }
        }
        return GameSnapshot(
            version = version,
            gold = gold,
            totalGoldEarned = total,
            prestigePoints = prestige,
            generators = gens,
            upgrades = ups,
            lastSavedUnixMs = last
        )
    }
}
