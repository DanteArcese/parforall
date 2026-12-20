package app.parforall.update

/**
 * A dotted numeric version such as `0.1.42`. Tags like `v0.1.42` and suffixes like `-debug`
 * are tolerated. Missing parts count as zero, so `0.1` == `0.1.0`.
 */
data class AppVersion(val parts: List<Int>) : Comparable<AppVersion> {
    override fun compareTo(other: AppVersion): Int {
        val n = maxOf(parts.size, other.parts.size)
        for (i in 0 until n) {
            val c = parts.getOrElse(i) { 0 }.compareTo(other.parts.getOrElse(i) { 0 })
            if (c != 0) return c
        }
        return 0
    }

    override fun toString() = parts.joinToString(".")

    companion object {
        private val pattern = Regex("""^[vV]?(\d+(?:\.\d+)*)""")

        fun parse(text: String): AppVersion? {
            val m = pattern.find(text.trim()) ?: return null
            val parts = m.groupValues[1].split('.').map { it.toIntOrNull() ?: return null }
            return AppVersion(parts)
        }
    }
}
