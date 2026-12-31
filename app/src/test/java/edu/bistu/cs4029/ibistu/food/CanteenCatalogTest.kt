package edu.bistu.cs4029.ibistu.food

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CanteenCatalogTest {

    @Test
    fun defaultCatalog_containsBothCanteensAndAllFloors() {
        val c1Floors = defaultCanteenStalls.filter { it.canteen == CANTEEN_ONE }.map { it.floor }.toSet()
        val c2Floors = defaultCanteenStalls.filter { it.canteen == CANTEEN_TWO }.map { it.floor }.toSet()
        assertEquals(setOf(1, 2, 3), c1Floors)
        assertEquals(setOf(1, 2, 3, 4), c2Floors)
        assertTrue(defaultCanteenStalls.size >= 34)
    }

    @Test
    fun filterCanteenStalls_filtersByCanteenAndFloor() {
        val c2f4 = filterCanteenStalls(defaultCanteenStalls, CANTEEN_TWO, 4)
        assertTrue(c2f4.isNotEmpty())
        assertTrue(c2f4.all { it.canteen == CANTEEN_TWO && it.floor == 4 })
        assertEquals("第二食堂 · 4楼", c2f4.first().locationBadge)
        assertEquals("二食4F", c2f4.first().shortTag)

        val allF2 = filterCanteenStalls(defaultCanteenStalls, null, 2)
        assertTrue(allF2.any { it.canteen == CANTEEN_ONE })
        assertTrue(allF2.any { it.canteen == CANTEEN_TWO })
    }

    @Test
    fun serializeAndLoad_roundTripsStalls() {
        val sample = listOf(
            CanteenStall("1", "黄焖鸡", CANTEEN_ONE, 2, "微辣"),
            CanteenStall("2", "55号小碗菜", CANTEEN_TWO, 4, "")
        )
        val raw = serializeCanteenStalls(sample)
        val restored = loadCanteenStalls(raw)
        assertEquals(sample, restored)
    }
}
