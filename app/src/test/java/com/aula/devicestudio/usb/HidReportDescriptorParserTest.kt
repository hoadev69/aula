package com.aula.devicestudio.usb

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HidReportDescriptorParserTest {

    @Test
    fun `detects 64-byte feature report interface`() {
        val desc = byteArrayOf(
            0x06, 0x00, 0xFF.toByte(), // Usage Page (Vendor 0xFF00)
            0x09, 0x01,                // Usage (0x01)
            0xA1.toByte(), 0x01,       // Collection (Application)
            0x75, 0x08,                // Report Size (8)
            0x95.toByte(), 0x40,       // Report Count (64)
            0xB1.toByte(), 0x02,       // Feature (Data, Var, Abs)
            0xC0.toByte()              // End Collection
        )
        val hints = HidReportDescriptorParser.parse(desc)
        assertTrue(hints.hasFeature64)
        assertFalse(hints.hasOutput32)
        assertFalse(hints.isTftScreen)
    }

    @Test
    fun `detects 32-byte dongle input and output interface`() {
        val desc = byteArrayOf(
            0x06, 0x00, 0xFF.toByte(),
            0x09, 0x01,
            0xA1.toByte(), 0x01,
            0x75, 0x08,
            0x95.toByte(), 0x20,
            0x81.toByte(), 0x02, // Input 32B
            0x91.toByte(), 0x02, // Output 32B
            0xC0.toByte()
        )
        val hints = HidReportDescriptorParser.parse(desc)
        assertTrue(hints.hasInput32)
        assertTrue(hints.hasOutput32)
        assertFalse(hints.hasFeature64)
    }

    @Test
    fun `detects TFT screen UsagePage 0x1001 and Notify 0xFFFF`() {
        val tft = byteArrayOf(
            0x06, 0x01, 0x10, // Usage Page (0x1001)
            0x09, 0x01,
            0xA1.toByte(), 0x01,
            0xC0.toByte()
        )
        assertTrue(HidReportDescriptorParser.parse(tft).isTftScreen)

        val notify = byteArrayOf(
            0x06, 0xFF.toByte(), 0xFF.toByte(), // Usage Page (0xFFFF)
            0x09, 0x01,                         // Usage (0x01)
            0xA1.toByte(), 0x01,
            0xC0.toByte()
        )
        assertTrue(HidReportDescriptorParser.parse(notify).isNotify)
    }
}
