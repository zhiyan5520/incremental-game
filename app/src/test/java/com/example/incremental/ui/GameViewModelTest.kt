package com.example.incremental.ui

import com.example.incremental.core.save.SimpleGameSaveMigrator
import com.example.incremental.data.GameRepository
import com.example.incremental.data.SaveStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

private class MemoryStore(var stored: String? = null) : SaveStore {
    override fun load(): String? = stored
    override fun save(raw: String) { stored = raw }
}

class GameViewModelTest {

    @Test
    fun `offline popup shows when earnings positive`() {
        val repo = GameRepository(MemoryStore(), SimpleGameSaveMigrator())
        val t0 = 1_000_000L
        repo.save(
            repo.load(t0).copy(
                gold = 0.0,
                generators = mapOf("miner" to 1),
                lastSavedUnixMs = t0
            )
        )

        val t1 = t0 + 3_600_000L
        val vm = GameViewModel(repo, nowProvider = { t1 })
        assertNotNull(vm.uiState.value.offlineEarningsPopup)
        assertEquals(3600.0, vm.uiState.value.offlineEarningsPopup!!, 0.1)
    }

    @Test
    fun `first launch does not show offline popup`() {
        val repo = GameRepository(MemoryStore(), SimpleGameSaveMigrator())
        val vm = GameViewModel(repo, nowProvider = { 2_000_000L })
        assertNull(vm.uiState.value.offlineEarningsPopup)
    }

    @Test
    fun `buy miner updates state`() {
        val repo = GameRepository(MemoryStore(), SimpleGameSaveMigrator())
        val t = 3_000_000L
        repo.save(repo.load(t).copy(gold = 100.0))
        val vm = GameViewModel(repo, nowProvider = { t })
        vm.onBuyGenerator("miner")
        assertEquals(1, vm.uiState.value.generators.first { it.id == "miner" }.owned)
        assertEquals(90.0, vm.uiState.value.gold, 1e-6)
    }

    @Test
    fun `background and foreground settles offline time`() {
        val repo = GameRepository(MemoryStore(), SimpleGameSaveMigrator())
        var now = 4_000_000L
        repo.save(repo.load(now).copy(gold = 10.0))
        val vm = GameViewModel(repo, nowProvider = { now })
        vm.onBuyGenerator("miner")
        assertEquals(1, vm.uiState.value.generators.first { it.id == "miner" }.owned)

        vm.onAppBackground()
        now += 60_000L
        vm.onAppForeground()
        assertEquals(60.0, vm.uiState.value.offlineEarningsPopup!!, 0.1)
    }
}
