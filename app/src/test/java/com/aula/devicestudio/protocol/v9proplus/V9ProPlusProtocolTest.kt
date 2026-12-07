package com.aula.devicestudio.protocol.v9proplus

import com.aula.devicestudio.protocol.DeviceRegistry
import com.aula.devicestudio.protocol.LinkRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V9ProPlusProtocolTest {

    @Test
    fun `buildPacket computes 16-bit LE additive checksum over bytes 3 to 63`() {
        val payload = byteArrayOf(0x11, 0x22, 0x33)
        val pkt = V9ProPlusProfile.buildPacket(
            opcode = V9ProPlusProfile.Op.WRITE_MEM,
            p1 = 3,
            p2 = 0x60,
            p3 = 0x00,
            payload = payload,
            payloadLen = 3
        )
        assertEquals(64, pkt.size)
        assertEquals(0x04, pkt[0].toInt() and 0xFF)
        assertEquals(0x06, pkt[3].toInt() and 0xFF)
        assertEquals(0x60, pkt[5].toInt() and 0xFF)
        assertEquals(0x11, pkt[8].toInt() and 0xFF)
        assertTrue(V9ProPlusProfile.verifyChecksum(pkt))
    }

    @Test
    fun `profile 75-byte block round-trips DPI, polling rate, and performance fields`() {
        val block = ByteArray(V9ProPlusProfile.PROFILE_BLOCK_LEN)
        block[0x00] = 1
        V9ProPlusProfile.writePollingRate(block, 4000)
        V9ProPlusProfile.writeDpiStages(
            cfg = block,
            dpiStages = listOf(400, 800, 1600, 3200, 6400, 26000),
            dpiColors = List(6) { Triple(255, 90, 31) },
            activeStage = 2,
            stageCount = 5
        )
        V9ProPlusProfile.writePerformance(
            cfg = block,
            liftOffMm = 20,
            motionSync = true,
            angleSnapping = true,
            rippleControl = false,
            clickDebounceMs = 2,
            sleepSeconds = 600
        )

        val parsed = V9ProPlusProfile.parseProfileBlock(block, LinkRole.DONGLE)
        assertEquals(1, parsed.profileIndex)
        assertEquals(4000, parsed.pollingRateHz)
        assertEquals(2, parsed.activeDpiStage)
        assertEquals(5, parsed.dpiStageCount)
        assertEquals(listOf(400, 800, 1600, 3200, 6400, 26000), parsed.dpiStages)
        assertEquals(20, parsed.liftOffMm)
        assertEquals(true, parsed.motionSync)
        assertEquals(true, parsed.angleSnapping)
        assertEquals(false, parsed.rippleControl)
        assertEquals(2, parsed.clickDebounceMs)
        assertEquals(600, parsed.sleepSeconds)
    }

    @Test
    fun `button assignments encode and decode 3-byte codes`() {
        val assignments = mapOf(1 to "dpi", 3 to "fwd", 4 to "back")
        val encoded = V9ProPlusProfile.encodeButtonAssignments(assignments, buttonCount = 6)
        assertEquals(18, encoded.size)
        val decoded = V9ProPlusProfile.decodeButtonAssignments(encoded)
        assertEquals(assignments, decoded)
    }

    @Test
    fun `DeviceRegistry matches V9 Pro Plus USB and 8K Dongle VID PIDs`() {
        val usbMatches = DeviceRegistry.matchDevice(0x320F, 0x22B7, "AULA-V9Pro+")
        assertEquals(1, usbMatches.size)
        assertEquals("v9proplus", usbMatches[0].first.profile.id)
        assertTrue(usbMatches[0].first.profile.verified)
        assertEquals(LinkRole.USB, usbMatches[0].second.role)

        val dongleMatches = DeviceRegistry.matchDevice(0x320F, 0x22A0, "AULA-8K Dongle")
        assertEquals(1, dongleMatches.size)
        assertEquals(LinkRole.DONGLE, dongleMatches[0].second.role)
    }
}
