package com.hongguo.android

import java.io.File
import kotlin.io.path.createTempDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeFeedCacheTest {
    private fun card(id: Int) = DramaCard("73000000000000$id", "剧$id", "https://example.com/$id.jpg", id, "简介$id")
    private fun dir(): File = createTempDirectory("home-cache").toFile()

    @Test fun roundTripsCardsPerOwner() {
        val cache = HomeFeedCache(dir())
        cache.write("a", listOf(card(1), card(2)))
        cache.write(null, listOf(card(3)))
        assertEquals(listOf(card(1), card(2)), cache.read("a"))
        assertEquals(listOf(card(3)), cache.read(null))
        assertTrue(cache.read("b").isEmpty())
    }

    @Test fun survivesANewInstanceOnTheSameDirectory() {
        val directory = dir()
        HomeFeedCache(directory).write("a", listOf(card(1)))
        assertEquals(listOf(card(1)), HomeFeedCache(directory).read("a"))
    }

    @Test fun emptyWriteKeepsThePreviousCards() {
        val cache = HomeFeedCache(dir())
        cache.write("a", listOf(card(1)))
        cache.write("a", emptyList())
        assertEquals(listOf(card(1)), cache.read("a"))
    }

    @Test fun corruptFileReadsAsEmptyAndCanBeOverwritten() {
        val directory = dir()
        File(directory, "home-guess-v1.json").writeText("{not json")
        val cache = HomeFeedCache(directory)
        assertTrue(cache.read("a").isEmpty())
        cache.write("a", listOf(card(1)))
        assertEquals(listOf(card(1)), cache.read("a"))
    }

    @Test fun limitsCardsAndOwners() {
        val cache = HomeFeedCache(dir())
        cache.write("a", (1..30).map(::card))
        assertEquals(HomeFeedCache.LIMIT, cache.read("a").size)
        listOf("b", "c", "d", "e").forEach { cache.write(it, listOf(card(1))) }
        assertTrue("最旧的 owner 被淘汰", cache.read("a").isEmpty())
        assertEquals(1, cache.read("e").size)
    }
}
