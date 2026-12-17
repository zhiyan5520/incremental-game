package com.example.incremental.core

import com.example.incremental.core.economy.Economy
import com.example.incremental.core.engine.Accumulator
import com.example.incremental.core.engine.GameEngine
import com.example.incremental.core.model.GameSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineTest {

    @Test
    fun `accumulator accumulates fractional frames without drift`() {
        val acc = Accumulator(0.1)
        var steps = 0
        repeat(30) { steps += acc.addElapsed(1.0 / 30.0) }
        assertEquals(10, steps)
    }

    @Test
    fun `buy miner grows cost exponentially`() {
        var s = GameSnapshot.initial(1_000L).copy(gold = 1000.0)
        s = GameEngine.buyMiner(s)
        assertEquals(990.0, s.gold, 1e-6)
        assertEquals(11.5, Economy.minerNextCost(1), 1e-6)
    }

    @Test
    fun `buy miner insufficient gold does nothing`() {
        val s = GameSnapshot.initial(1_000L).copy(gold = 5.0)
        val after = GameEngine.buyMiner(s)
        assertEquals(s, after)
    }

    @Test
    fun `buy upgrade doubles production and cannot be bought twice`() {
        var s = GameSnapshot.initial(1_000L).copy(gold = 500.0, minerCount = 2)
        s = GameEngine.buyUpgrade(s)
        assertEquals(400.0, s.gold, 1e-6)
        assertEquals(4.0, Economy.productionPerSecond(s), 1e-6)
        val again = GameEngine.buyUpgrade(s)
        assertEquals(s, again)
        assertEquals(400.0, again.gold, 1e-6)
    }

    @Test
    fun `offline earnings capped at 8 hours`() {
        val start = 1_000_000L
        val s = GameSnapshot.initial(start).copy(minerCount = 1)
        val tenHoursLater = start + 10L * 3600L * 1000L
        val settlement = GameEngine.applyOfflineEarnings(s, tenHoursLater)
        assertEquals(28800.0, settlement.earnedGold, 1e-6)
        assertTrue(settlement.timeAdvanced)
        assertEquals(tenHoursLater, settlement.snapshot.lastSavedUnixMs)
    }

    @Test
    fun `offline under 1 second does not advance timestamp`() {
        val start = 1_000_000L
        val s = GameSnapshot.initial(start).copy(minerCount = 1)
        val settlement = GameEngine.applyOfflineEarnings(s, start + 500L)
        assertFalse(settlement.timeAdvanced)
        assertEquals(0.0, settlement.earnedGold, 1e-6)
        assertEquals(start, settlement.snapshot.lastSavedUnixMs)
    }

    @Test
    fun `zero miners offline advances timestamp without earnings`() {
        val start = 1_000_000L
        val s = GameSnapshot.initial(start).copy(minerCount = 0)
        val settlement = GameEngine.applyOfflineEarnings(s, start + 60_000L)
        assertTrue(settlement.timeAdvanced)
        assertEquals(0.0, settlement.earnedGold, 1e-6)
        assertEquals(start + 60_000L, settlement.snapshot.lastSavedUnixMs)
    }

    @Test
    fun `clock rollback returns zero earnings`() {
        val start = 2_000_000L
        val s = GameSnapshot.initial(start).copy(minerCount = 3)
        val settlement = GameEngine.applyOfflineEarnings(s, start - 10_000L)
        assertEquals(0.0, settlement.earnedGold, 1e-6)
        assertFalse(settlement.timeAdvanced)
    }
}
