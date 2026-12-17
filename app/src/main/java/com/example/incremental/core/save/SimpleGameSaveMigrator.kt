package com.example.incremental.core.save

import com.example.incremental.core.model.GameSnapshot

class SimpleGameSaveMigrator {
    fun migrate(raw: String): GameSnapshot {
        val parsed = GameSaveCodec.deserialize(raw)
            ?: throw IllegalArgumentException("Invalid save format")

        return when (parsed.version) {
            1 -> parsed.copy(
                version = GameSnapshot.CURRENT_VERSION,
                minerCount = 0,
                upgradePurchased = false
            )
            GameSnapshot.CURRENT_VERSION -> parsed
            else -> throw IllegalArgumentException("Unsupported version: ${parsed.version}")
        }
    }
}
