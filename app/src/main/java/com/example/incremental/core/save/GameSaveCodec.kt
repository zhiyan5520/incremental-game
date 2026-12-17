package com.example.incremental.core.save

import com.example.incremental.core.model.GameSnapshot

object GameSaveCodec {

    fun serialize(snapshot: GameSnapshot): String = buildString {
        append("version=").append(snapshot.version).append('\n')
        append("gold=").append(snapshot.gold).append('\n')
        append("minerCount=").append(snapshot.minerCount).append('\n')
        append("upgradePurchased=").append(snapshot.upgradePurchased).append('\n')
        append("lastSavedUnixMs=").append(snapshot.lastSavedUnixMs)
    }

    fun deserialize(raw: String): GameSnapshot? {
        if (raw.isBlank()) return null
        val map = raw.lineSequence()
            .filter { it.contains('=') }
            .associate { line ->
                val idx = line.indexOf('=')
                line.substring(0, idx).trim() to line.substring(idx + 1).trim()
            }
        val version = map["version"]?.toIntOrNull() ?: return null
        val gold = map["gold"]?.toDoubleOrNull() ?: return null
        val minerCount = map["minerCount"]?.toIntOrNull() ?: 0
        val upgradePurchased = map["upgradePurchased"]?.toBooleanStrictOrNull() ?: false
        val lastSaved = map["lastSavedUnixMs"]?.toLongOrNull() ?: 0L
        return GameSnapshot(
            version = version,
            gold = gold,
            minerCount = minerCount,
            upgradePurchased = upgradePurchased,
            lastSavedUnixMs = lastSaved
        )
    }
}
