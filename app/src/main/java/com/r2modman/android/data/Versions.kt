package com.r2modman.android.data

/** Semver-ish comparison for Thunderstore version strings such as `2.0.5` or `1.2.3-beta`. */
object Versions {

    private fun parts(version: String): List<Int> {
        val core = version.trim().substringBefore('-').substringBefore('+')
        if (core.isEmpty()) return emptyList()
        return core.split('.').map { segment ->
            segment.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
        }
    }

    /** Returns a negative number when [a] is older than [b], 0 when equal, positive when newer. */
    fun compare(a: String, b: String): Int {
        val left = parts(a)
        val right = parts(b)
        val size = maxOf(left.size, right.size)
        for (index in 0 until size) {
            val l = left.getOrElse(index) { 0 }
            val r = right.getOrElse(index) { 0 }
            if (l != r) return l - r
        }
        return 0
    }

    /** True when [available] is strictly newer than [installed]. Unparsable versions never update. */
    fun isNewer(installed: String, available: String): Boolean {
        val installedParts = parts(installed)
        val availableParts = parts(available)
        if (installedParts.isEmpty() || availableParts.isEmpty()) return false
        return compare(available, installed) > 0
    }
}
