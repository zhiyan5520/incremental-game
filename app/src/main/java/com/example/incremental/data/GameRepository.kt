package com.example.incremental.data

import com.example.incremental.core.model.GameSnapshot
import com.example.incremental.core.save.GameSaveCodec
import com.example.incremental.core.save.SimpleGameSaveMigrator

class GameRepository(
    private val saveStore: SaveStore,
    private val migrator: SimpleGameSaveMigrator
) {

    fun load(nowUnixMs: Long): GameSnapshot {
        val raw = saveStore.load()
        if (raw.isNullOrBlank()) {
            return GameSnapshot.initial(nowUnixMs)
        }
        return runCatching {
            migrator.migrate(raw)
        }.getOrElse {
            GameSnapshot.initial(nowUnixMs)
        }
    }

    fun save(snapshot: GameSnapshot) {
        saveStore.save(GameSaveCodec.serialize(snapshot))
    }
}
