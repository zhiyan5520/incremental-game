package com.example.incremental.core.engine

class Accumulator(val stepSeconds: Double = 0.1) {
    private var remainder = 0.0

    fun addElapsed(elapsedSeconds: Double): Int {
        if (elapsedSeconds <= 0.0) return 0
        remainder += elapsedSeconds
        val steps = (remainder / stepSeconds).toInt()
        if (steps > 0) {
            remainder -= steps * stepSeconds
            if (remainder < 0.0) remainder = 0.0
        }
        return steps
    }

    fun reset() {
        remainder = 0.0
    }
}
