package com.hongguo.android

import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Debug-only timing of the home 推荐 round: one line per HTTP round trip plus the round total. Numbers only (host
 * index, milliseconds, bytes, server code); no URLs, identities or response text, so it is safe to show and copy.
 */
internal object HomeTiming {
    private val steps = CopyOnWriteArrayList<String>()
    private var roundStart = 0L
    private val mutableSummary = MutableStateFlow("")
    val summary: StateFlow<String> = mutableSummary.asStateFlow()

    /** Only the debug build records; release builds pay nothing but a flag check. */
    @Volatile var enabled: Boolean = false

    fun beginRound() {
        if (!enabled) return
        steps.clear()
        roundStart = System.nanoTime()
        mutableSummary.value = "推荐计时中…"
    }

    /** One server round trip: [hostIndex] in the host list, [signed] form, [bytes] read, server [code] (-1 unknown). */
    fun step(hostIndex: Int, signed: Boolean, millis: Long, bytes: Int, code: Int, note: String = "") {
        if (!enabled) return
        steps += "主机${hostIndex + 1}${if (signed) "签" else "明"} ${millis}ms ${bytes / 1024}KB c$code$note"
    }

    fun endRound(cards: Int, failed: Boolean) {
        if (!enabled) return
        val total = (System.nanoTime() - roundStart) / 1_000_000
        mutableSummary.value = "推荐 ${total}ms · ${steps.size}次请求 · ${cards}张${if (failed) " · 失败" else ""}\n" +
            steps.joinToString("\n")
    }
}
