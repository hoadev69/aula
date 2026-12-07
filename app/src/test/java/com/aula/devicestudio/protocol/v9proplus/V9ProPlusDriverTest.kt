package com.aula.devicestudio.protocol.v9proplus

import com.aula.devicestudio.protocol.DeviceRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V9ProPlusDriverTest {

    @Test
    fun buildPacket_computes16BitAdditiveChecksumAndStripsReportId() {
        val pkt = V9ProPlusStubDriver.buildPacket(
            opcode = V9ProPlusStubDriver.CMD_WRITE_MEM,
            lenOrP1 = 0x18,
            addrLo = 0x30,
            addrHi = 0x00,
            data = byteArrayOf(0xAA.toByte(), 0x55)
        )
        assertEquals(64, pkt.size)
        assertEquals(0x04.toByte(), pkt[0])
        assertEquals(0x06.toByte(), pkt[3])
        assertEquals(0x18.toByte(), pkt[4])
        assertEquals(0x30.toByte(), pkt[5])
        assertEquals(0xAA.toByte(), pkt[8])
        assertEquals(0x55.toByte(), pkt[9])

        val expectedSum = 0x06 + 0x18 + 0x30 + 0xAA + 0x55
        val actualSum = (pkt[1].toInt() and 0xFF) or ((pkt[2].toInt() and 0xFF) shl 8)
        assertEquals(expectedSum, actualSum)

        val stripped = V9ProPlusStubDriver.stripReportId(pkt)
        assertEquals(63, stripped.size)
        assertEquals(0x06.toByte(), stripped[2])
    }

    @Test
    fun registry_matchesAllV9ProPlusAnd8KDonglePids() {
        for (pid in listOf(0x22B7, 0x22BA, 0x22A0, 0x22B8)) {
            val matches = DeviceRegistry.matchDevice(0x320F, pid, "AULA-V9Pro+")
            assertTrue("Expected match for 0x320F:0x%04X".format(pid), matches.isNotEmpty())
            val (driver, rule) = matches.first()
            assertEquals("v9proplus", driver.profile.id)
            assertEquals(1, rule.preferredInterface)
            assertEquals(0xFF1C, rule.preferredUsagePage)
        }
    }
}
