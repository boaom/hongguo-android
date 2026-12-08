package com.hongguo.android

import com.hongguo.api.util.Json
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/**
 * Last shown 推荐 cards per hashed owner, so the home page can paint immediately on cold start while the
 * network round runs. Only public card fields are stored (id, title, cover, episode count, summary); no
 * credentials or server sessions. A missing or corrupt file simply means no cache.
 */
internal class HomeFeedCache(private val directory: File) {
    private val file = File(directory, "home-guess-v1.json")

    @Synchronized fun read(owner: String?): List<DramaCard> {
        try {
            if (!file.exists() || file.length() > MAX_BYTES) return emptyList()
            val root = Json.parseObject(file.readText())
            val row = Json.optObj(root[key(owner)]) ?: return emptyList()
            return Json.optArr(row["cards"]).mapNotNull { value ->
                val card = Json.optObj(value) ?: return@mapNotNull null
                val id = Json.optStr(card["id"])
                if (id.isBlank()) return@mapNotNull null
                DramaCard(id, Json.optStr(card["title"]), Json.optStr(card["cover"]),
                    Json.optInt(card["episodes"], 0), Json.optStr(card["summary"]))
            }.take(LIMIT)
        } catch (_: Exception) {
            return emptyList()
        }
    }

    @Synchronized fun write(owner: String?, cards: List<DramaCard>) {
        if (cards.isEmpty()) return
        var temporary: File? = null
        try {
            val current = try {
                if (file.exists() && file.length() <= MAX_BYTES) Json.parseObject(file.readText()) else emptyMap()
            } catch (_: Exception) { emptyMap<String, Any?>() }
            val next = LinkedHashMap<String, Any?>()
            // Keep at most a few owners; the newest write goes last.
            current.entries.filter { it.key != key(owner) }.takeLast(MAX_OWNERS - 1).forEach { next[it.key] = it.value }
            next[key(owner)] = mapOf("cards" to cards.take(LIMIT).map {
                mapOf("id" to it.id, "title" to it.title, "cover" to it.cover,
                    "episodes" to it.episodeCount, "summary" to it.summary.take(SUMMARY_LIMIT))
            })
            check(directory.isDirectory || directory.mkdirs())
            temporary = File.createTempFile("home-guess-", ".tmp", directory)
            temporary.writeText(Json.stringify(next))
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: Exception) { /* Optional cache: ignore storage failures. */ }
        finally { temporary?.delete() }
    }

    private fun key(owner: String?) = MessageDigest.getInstance("SHA-256")
        .digest((owner ?: "anonymous").toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }

    companion object {
        const val LIMIT = 12
        const val SUMMARY_LIMIT = 200
        const val MAX_OWNERS = 4
        const val MAX_BYTES = 256 * 1024L
    }
}
