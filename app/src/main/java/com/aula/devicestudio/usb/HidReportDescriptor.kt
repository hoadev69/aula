package com.aula.devicestudio.usb

data class HidDescriptorHints(
    val hasFeature64: Boolean = false,
    val hasOutput32: Boolean = false,
    val hasInput32: Boolean = false,
    val isTftScreen: Boolean = false, // Usage Page 0x1001
    val isNotify: Boolean = false,    // Usage Page 0xFFFF, Usage 0x0001
    val usagePages: Set<Int> = emptySet()
)

/**
 * Minimal HID Report Descriptor short-item scanner matching DeviceDriver.exe (sub_44F980)
 * classification rules: Feature 64B, Output/Input 32B, UsagePage 0x1001 (TFT), UsagePage 0xFFFF/0x01 (Notify).
 */
object HidReportDescriptorParser {

    fun parse(descriptor: ByteArray): HidDescriptorHints {
        var i = 0
        var usagePage = 0
        var firstUsage = -1
        var reportSize = 0
        var reportCount = 0

        var hasFeature64 = false
        var hasOutput32 = false
        var hasInput32 = false
        var isTftScreen = false
        var isNotify = false
        val usagePages = linkedSetOf<Int>()

        while (i < descriptor.size) {
            val prefix = descriptor[i].toInt() and 0xFF
            if (prefix == 0xFE) {
                // Long item: bSize at i+1
                if (i + 1 >= descriptor.size) break
                val longLen = descriptor[i + 1].toInt() and 0xFF
                i += 3 + longLen
                continue
            }

            val sizeCode = prefix and 0x03
            val dataLen = when (sizeCode) {
                3 -> 4
                else -> sizeCode
            }
            val type = (prefix ushr 2) and 0x03 // 0=Main, 1=Global, 2=Local
            val tag = (prefix ushr 4) and 0x0F

            if (i + 1 + dataLen > descriptor.size) break
            var value = 0
            for (b in 0 until dataLen) {
                value = value or ((descriptor[i + 1 + b].toInt() and 0xFF) shl (8 * b))
            }

            when (type) {
                1 -> when (tag) { // Global
                    0 -> {
                        usagePage = value
                        usagePages.add(usagePage)
                        if (usagePage == 0x1001) isTftScreen = true
                    }
                    7 -> reportSize = value
                    9 -> reportCount = value
                }
                2 -> when (tag) { // Local
                    0 -> if (firstUsage < 0) firstUsage = value
                }
                0 -> when (tag) { // Main
                    8 -> { // Input (0x81)
                        if (reportSize == 8 && reportCount == 32) hasInput32 = true
                        firstUsage = -1
                    }
                    9 -> { // Output (0x91)
                        if (reportSize == 8 && reportCount == 32) hasOutput32 = true
                        firstUsage = -1
                    }
                    11 -> { // Feature (0xB1)
                        if (reportSize == 8 && reportCount == 64) hasFeature64 = true
                        firstUsage = -1
                    }
                    10 -> { // Collection (0xA1)
                        if (usagePage == 0xFFFF && firstUsage == 0x0001) isNotify = true
                        firstUsage = -1
                    }
                    12 -> firstUsage = -1 // End Collection
                }
            }
            i += 1 + dataLen
        }

        if (usagePage == 0xFFFF && firstUsage == 0x0001) isNotify = true

        return HidDescriptorHints(
            hasFeature64 = hasFeature64,
            hasOutput32 = hasOutput32,
            hasInput32 = hasInput32,
            isTftScreen = isTftScreen,
            isNotify = isNotify,
            usagePages = usagePages
        )
    }
}
