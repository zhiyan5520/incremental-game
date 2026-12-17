package com.example.incremental.ui

import java.util.Locale

object NumberFormatter {
    private val UNITS = listOf("", "K", "M", "B", "T", "Qa", "Qi", "Sx", "Sp", "Oc", "No", "Dc")

    fun format(value: Double): String {
        if (!value.isFinite()) return "0"
        if (value < 0) return "-" + format(-value)
        if (value < 1000.0) {
            return if (value < 10.0) String.format(Locale.US, "%.1f", value)
            else value.toLong().toString()
        }
        var v = value
        var idx = 0
        while (v >= 1000.0 && idx < UNITS.lastIndex) {
            v /= 1000.0
            idx++
        }
        return if (v >= 100.0) {
            String.format(Locale.US, "%.0f%s", v, UNITS[idx])
        } else {
            String.format(Locale.US, "%.2f%s", v, UNITS[idx])
        }
    }
}
