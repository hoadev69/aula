package com.aula.devicestudio.protocol.s75pro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class S75ProProtocolTest {

    @Test
    fun `emptyMacroBlock produces 8 packets with FF table and AA 55 tag`() {
        val (data, packets) = S75ProProfile.emptyMacroBlock()
        assertEquals(8, packets)
        assertEquals(512, data.size)
        for (i in 0 until 400) {
            assertEquals(0xFF, data[i].toInt() and 0xFF)
        }
        assertEquals(0xAA, data[data.size - 2].toInt() and 0xFF)
        assertEquals(0x55, data[data.size - 1].toInt() and 0xFF)
    }

    @Test
    fun `macroBlock encodes key and delay steps matching aula04 spec`() {
        val macro = S75ProProfile.MacroDef(
            steps = listOf(
                S75ProProfile.MacroStep("KEY_DOWN", code = 0xE0),
                S75ProProfile.MacroStep("DELAY", ms = 40),
                S75ProProfile.MacroStep("KEY_UP", code = 0xE0)
            )
        )
        val (data, packets) = S75ProProfile.macroBlock(listOf(macro))
        assertTrue(packets >= 8)
        // Entry 0 points to offset 400 (0x90 0x01)
        assertEquals(0x90, data[0].toInt() and 0xFF)
        assertEquals(0x01, data[1].toInt() and 0xFF)
        // Entry 1 is empty (FF FF FF FF)
        assertEquals(0xFF, data[4].toInt() and 0xFF)
        // Body at 400: stepCount = 3
        assertEquals(3, data[400].toInt() and 0xFF)
        assertEquals(0, data[401].toInt() and 0xFF)
        // Step 0 at 408: 00 00 E0 B0
        assertEquals(0xE0, data[408 + 2].toInt() and 0xFF)
        assertEquals(0xB0, data[408 + 3].toInt() and 0xFF)
        // Step 1 at 412: 28 00 00 50 (40ms)
        assertEquals(40, data[412].toInt() and 0xFF)
        assertEquals(0x50, data[412 + 3].toInt() and 0xFF)
        // Step 2 at 416: 00 00 E0 30
        assertEquals(0xE0, data[416 + 2].toInt() and 0xFF)
        assertEquals(0x30, data[416 + 3].toInt() and 0xFF)
        // Terminator
        assertEquals(0xAA, data[data.size - 2].toInt() and 0xFF)
        assertEquals(0x55, data[data.size - 1].toInt() and 0xFF)
    }

    @Test
    fun `dongleMacroChunks splits wireless macro payload with valid checksums`() {
        val macro = S75ProProfile.MacroDef(
            steps = listOf(S75ProProfile.MacroStep("KEY_DOWN", code = 0x04))
        )
        val frames = S75ProProfile.dongleMacroChunks(listOf(macro))
        assertTrue(frames.size >= 15)
        frames.forEachIndexed { idx, f ->
            assertEquals(32, f.size)
            assertEquals(S75ProProfile.DongleCmd.MACRO, f[0].toInt() and 0xFF)
            assertEquals(idx, f[2].toInt() and 0xFF)
            val expectedSum = (0 until 31).sumOf { f[it].toInt() and 0xFF } and 0xFF
            assertEquals(expectedSum, f[31].toInt() and 0xFF)
        }
    }

    @Test
    fun `liveLightBlock is 512 bytes without AA 55 tag`() {
        val block = S75ProProfile.liveLightBlock(mapOf(0x29 to Triple(10, 20, 30)))
        assertEquals(512, block.size)
        // Esc is first key in LAYOUT with light = 1
        assertEquals(1, block[0].toInt() and 0xFF)
        assertEquals(10, block[1].toInt() and 0xFF)
        assertEquals(20, block[2].toInt() and 0xFF)
        assertEquals(30, block[3].toInt() and 0xFF)
        assertEquals(0, block[510].toInt() and 0xFF)
        assertEquals(0, block[511].toInt() and 0xFF)
    }
}
