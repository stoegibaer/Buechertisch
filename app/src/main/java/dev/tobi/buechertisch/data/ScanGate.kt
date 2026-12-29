package dev.tobi.buechertisch.data

/**
 * Decides whether a code seen by the camera is a new scan. A code has to be out of view for
 * [pauseMs] before it counts again. Tracked per code, so two books lying side by side in the
 * picture are not counted over and over.
 */
class ScanGate(private val pauseMs: Long = 2_000) {
    private val lastSeen = mutableMapOf<String, Long>()

    fun accept(code: String, now: Long): Boolean {
        val before = lastSeen.put(code, now)
        return before == null || now - before >= pauseMs
    }

    /** After the camera was off: nothing scanned before counts again just because it still lies there. */
    fun resume(now: Long) = lastSeen.entries.forEach { it.setValue(now) }

    /** Everything seen recently stays blocked for another full pause. */
    fun hold(now: Long) = lastSeen.entries.forEach { if (now - it.value < pauseMs) it.setValue(now) }
}
