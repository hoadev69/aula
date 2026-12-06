package com.aula.devicestudio.protocol.v9proplus

import com.aula.devicestudio.protocol.DeviceRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V9ProPlusDriverTest {

    @Test
    fun buildPacket_formatsReport04AndStripsCleanly() {
        val pkt = V9ProPlusStubDriver.buildPacket(
            cmd = V9ProPlusStubDriver.CMD_WRITE_CFG,
            lenOrSub = 0x18,
            offset = 0x30,
            data = byteArrayOf(0xAA.toByte(), 0x55)
        )
        assertEquals(64, pkt.size)
        assertEquals(0x04.toByte(), pkt[0])
        assertEquals(0x06.toByte(), pkt[3])
        assertEquals(0x18.toByte(), pkt[4])
        assertEquals(0x30.toByte(), pkt[5])
        assertEquals(0xAA.toByte(), pkt[8])
        assertEquals(0x55.toByte(), pkt[9])

        val stripped = V9ProPlusStubDriver.stripReportId(pkt)
        assertEquals(63, stripped.size)
        assertEquals(0x06.toByte(), stripped[2])
    }

    @Test
    fun registry_matchesV9ProPlusOnInterface1() {
        val matches = DeviceRegistry.matchDevice(0x320F, 0x22BA, "AULA-V9Pro+")
        assertTrue(matches.isNotEmpty())
        val (driver, rule) = matches.first()
        assertEquals("v9proplus", driver.profile.id)
        assertEquals(1, rule.preferredInterface)
        assertEquals(0xFF1C, rule.preferredUsagePage)
    }
}
