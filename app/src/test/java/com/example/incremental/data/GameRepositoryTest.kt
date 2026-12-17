package com.example.incremental.data

import com.example.incremental.core.model.GameSnapshot
import com.example.incremental.core.save.SimpleGameSaveMigrator
import org.junit.Assert.assertEquals
import org.junit.Test

private class FakeSaveStore(var stored: String? = null) : SaveStore {
    override fun load(): String? = stored
    override fun save(raw: String) { stored = raw }
}

class GameRepositoryTest {

    @Test
    fun `first launch returns initial with now timestamp`() {
        val repo = GameRepository(FakeSaveStore(), SimpleGameSaveMigrator())
        val now = 5_000_000L
        val s = repo.load(now)
        assertEquals(now, s.lastSavedUnixMs)
        assertEquals(10.0, s.gold, 1e-6)
    }

    @Test
    fun `save and load round trip`() {
        val store = FakeSaveStore()
        val repo = GameRepository(store, SimpleGameSaveMigrator())
        val original = GameSnapshot.initial(1_000L).copy(
            gold = 123.45,
            minerCount = 7,
            upgradePurchased = true
        )
        repo.save(original)
        val loaded = repo.load(2_000L)
        assertEquals(123.45, loaded.gold, 1e-6)
        assertEquals(7, loaded.minerCount)
        assertEquals(true, loaded.upgradePurchased)
    }

    @Test
    fun `v1 save migrates to current version`() {
        val store = FakeSaveStore(
            """
            version=1
            gold=50.0
            lastSavedUnixMs=1000000
            """.trimIndent()
        )
        val repo = GameRepository(store, SimpleGameSaveMigrator())
        val loaded = repo.load(2_000_000L)
        assertEquals(GameSnapshot.CURRENT_VERSION, loaded.version)
        assertEquals(50.0, loaded.gold, 1e-6)
        assertEquals(0, loaded.minerCount)
    }

    @Test
    fun `corrupted save falls back to initial`() {
        val repo = GameRepository(FakeSaveStore("garbage"), SimpleGameSaveMigrator())
        val s = repo.load(9_000L)
        assertEquals(9_000L, s.lastSavedUnixMs)
        assertEquals(10.0, s.gold, 1e-6)
    }
}
