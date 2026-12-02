package io.github.hoadev69.aulaandroid.backup

import android.content.Context
import android.net.Uri
import io.github.hoadev69.aulaandroid.protocol.LinkRole
import io.github.hoadev69.aulaandroid.protocol.OnboardConfigSnapshot
import io.github.hoadev69.aulaandroid.protocol.s75pro.S75ProProfile
import io.github.hoadev69.aulaandroid.usb.UsbHostManager
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SavedBackupResult(
    val jsonFile: File,
    val binFile: File?,
    val totalRawBytes: Int
)

/**
 * Quản lý sao lưu, xuất (export) và khôi phục cấu hình onboard cho mọi thiết bị trong AulaDeviceStudio.
 */
class ConfigBackupManager(private val context: Context) {

    private val stampFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)

    fun getBackupDirectory(): File {
        val dir = File(context.getExternalFilesDir(null) ?: context.filesDir, "backups")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun listBackupFiles(): List<File> {
        return getBackupDirectory()
            .listFiles { file ->
                file.isFile && (file.extension.equals("json", ignoreCase = true) ||
                    file.extension.equals("bin", ignoreCase = true))
            }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    fun saveSnapshot(snapshot: OnboardConfigSnapshot): SavedBackupResult {
        val dir = getBackupDirectory()
        val stamp = stampFormat.format(Date())
        val base = "${snapshot.modelId}_${snapshot.vendorIdHex.removePrefix("0x")}_${snapshot.productIdHex.removePrefix("0x")}_$stamp"

        val jsonFile = File(dir, "$base.json")
        val rawStream = ByteArrayOutputStream()
        val rawJson = JSONObject()

        snapshot.rawBlocks.forEach { (blockName, bytes) ->
            rawStream.write(bytes)
            rawJson.put(blockName, UsbHostManager.toHexString(bytes))
        }

        val root = JSONObject().apply {
            put("modelId", snapshot.modelId)
            put("protocolName", snapshot.protocolName)
            put("timestampIso", snapshot.timestampIso)
            put("vendorIdHex", snapshot.vendorIdHex)
            put("productIdHex", snapshot.productIdHex)
            put("linkRole", snapshot.linkRole.name)
            put("rawBlocks", rawJson)
            put("parsedJson", toJsonValue(snapshot.parsedJson))
            put("notes", JSONArray(snapshot.notes))
        }
        jsonFile.writeText(root.toString(2), Charsets.UTF_8)

        val rawBytes = rawStream.toByteArray()
        val binFile = if (rawBytes.isNotEmpty()) {
            File(dir, "$base.bin").also { it.writeBytes(rawBytes) }
        } else {
            null
        }

        return SavedBackupResult(
            jsonFile = jsonFile,
            binFile = binFile,
            totalRawBytes = rawBytes.size
        )
    }

    fun loadFromFile(file: File): OnboardConfigSnapshot {
        val bytes = file.readBytes()
        return parseBytes(file.name, bytes)
    }

    fun loadFromUri(uri: Uri, displayName: String): OnboardConfigSnapshot {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Không thể mở file từ đường dẫn đã chọn")
        return parseBytes(displayName, bytes)
    }

    fun exportFileToUri(sourceFile: File, targetUri: Uri) {
        val bytes = sourceFile.readBytes()
        context.contentResolver.openOutputStream(targetUri)?.use { out ->
            out.write(bytes)
            out.flush()
        } ?: error("Không thể ghi ra URI đích")
    }

    private fun parseBytes(name: String, bytes: ByteArray): OnboardConfigSnapshot {
        val looksLikeJson = name.endsWith(".json", ignoreCase = true) ||
            bytes.firstOrNull { !it.toInt().toChar().isWhitespace() } == '{'.code.toByte()

        if (looksLikeJson) {
            val root = JSONObject(bytes.toString(Charsets.UTF_8))
            val rawJson = root.optJSONObject("rawBlocks") ?: JSONObject()
            val rawBlocks = linkedMapOf<String, ByteArray>()
            val keys = rawJson.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val hex = rawJson.optString(key)
                if (hex.isNotBlank()) {
                    rawBlocks[key] = UsbHostManager.parseHexString(hex)
                }
            }
            val parsedObj = root.optJSONObject("parsedJson")
            val parsedMap = if (parsedObj != null) jsonObjectToMap(parsedObj) else emptyMap()
            val notesArr = root.optJSONArray("notes")
            val notes = mutableListOf<String>()
            if (notesArr != null) {
                for (i in 0 until notesArr.length()) {
                    notes.add(notesArr.optString(i))
                }
            }
            val roleStr = root.optString("linkRole", LinkRole.USB.name)
            val role = runCatching { LinkRole.valueOf(roleStr) }.getOrDefault(LinkRole.USB)
            return OnboardConfigSnapshot(
                modelId = root.optString("modelId", "s75pro"),
                protocolName = root.optString("protocolName", "aula04"),
                timestampIso = root.optString("timestampIso", ""),
                vendorIdHex = root.optString("vendorIdHex", "0x0C45"),
                productIdHex = root.optString("productIdHex", "0x800A"),
                linkRole = role,
                rawBlocks = rawBlocks,
                parsedJson = parsedMap,
                notes = notes
            )
        }

        require(bytes.isNotEmpty()) { "File .bin đang rỗng" }
        val blockName = if (bytes.size == S75ProProfile.BLOCK_BYTES) "perKeyLedBlock_576B" else "rawBinary"
        return OnboardConfigSnapshot(
            modelId = "s75pro",
            protocolName = "aula04",
            timestampIso = "",
            vendorIdHex = "0x0C45",
            productIdHex = "0x800A",
            linkRole = LinkRole.USB,
            rawBlocks = mapOf(blockName to bytes),
            parsedJson = mapOf("sourceFile" to name, "size" to bytes.size),
            notes = listOf("Nạp từ file nhị phân $name (${bytes.size} bytes)")
        )
    }

    private fun toJsonValue(value: Any?): Any {
        return when (value) {
            null -> JSONObject.NULL
            is Map<*, *> -> JSONObject().apply {
                value.forEach { (k, v) -> if (k != null) put(k.toString(), toJsonValue(v)) }
            }
            is Iterable<*> -> JSONArray().apply {
                value.forEach { put(toJsonValue(it)) }
            }
            is Boolean, is Number, is String -> value
            else -> value.toString()
        }
    }

    private fun jsonObjectToMap(obj: JSONObject): Map<String, Any?> {
        val map = linkedMapOf<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = obj.get(k)
            map[k] = when (v) {
                JSONObject.NULL -> null
                is JSONObject -> jsonObjectToMap(v)
                is JSONArray -> (0 until v.length()).map { idx -> v.get(idx) }
                else -> v
            }
        }
        return map
    }
}
