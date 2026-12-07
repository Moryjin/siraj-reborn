package com.app.sirajmessenger.data.qr

import com.app.sirajmessenger.data.model.normalizeSirajHandle
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

sealed class ParsedSirajInvite {
    data class Handle(val handle: String) : ParsedSirajInvite()
    data class LanRoom(val host: String, val port: Int, val code: String) : ParsedSirajInvite()
    data class GroupInvite(val code: String) : ParsedSirajInvite()
    data object Invalid : ParsedSirajInvite()
}

object QrCodeUtils {

    fun buildHandleInviteUri(handle: String): String {
        val clean = normalizeSirajHandle(handle).removePrefix("@")
        return "siraj://add/$clean"
    }

    fun buildLanInviteUri(host: String, port: Int, code: String): String {
        val cleanHost = host.trim()
        val cleanCode = code.trim().uppercase()
        return "siraj://lan?host=$cleanHost&port=$port&code=$cleanCode"
    }

    fun buildGroupInviteUri(code: String): String {
        val cleanCode = code.trim().uppercase().replace(Regex("[^A-Z0-9-]"), "")
        return "siraj://group/$cleanCode"
    }

    fun parseInvite(rawInput: String): ParsedSirajInvite {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ParsedSirajInvite.Invalid

        if (trimmed.startsWith("siraj://lan", ignoreCase = true)) {
            val query = trimmed.substringAfter("?", "")
            val params = query.split("&").mapNotNull { pair ->
                val parts = pair.split("=", limit = 2)
                if (parts.size == 2) parts[0].lowercase() to parts[1] else null
            }.toMap()
            val host = params["host"].orEmpty().trim()
            val port = params["port"]?.toIntOrNull() ?: 41234
            val code = params["code"].orEmpty().trim().uppercase()
            return if (host.isNotBlank() && code.isNotBlank() && port in 1..65535) {
                ParsedSirajInvite.LanRoom(host, port, code)
            } else {
                ParsedSirajInvite.Invalid
            }
        }

        if (trimmed.startsWith("siraj://group/", ignoreCase = true)) {
            val rawCode = trimmed.substringAfter("siraj://group/", "").substringBefore("?").trim().uppercase()
            val cleanCode = rawCode.replace(Regex("[^A-Z0-9-]"), "")
            return if (cleanCode.length >= 4) ParsedSirajInvite.GroupInvite(cleanCode) else ParsedSirajInvite.Invalid
        }

        if (trimmed.startsWith("siraj://add/", ignoreCase = true)) {
            val rawHandle = trimmed.substringAfter("siraj://add/", "").substringBefore("?").trim()
            val norm = normalizeSirajHandle(rawHandle)
            return if (norm.isNotEmpty()) ParsedSirajInvite.Handle(norm) else ParsedSirajInvite.Invalid
        }

        val handle = normalizeSirajHandle(trimmed)
        return if (handle.isNotEmpty()) ParsedSirajInvite.Handle(handle) else ParsedSirajInvite.Invalid
    }

    /**
     * Generates a square boolean matrix (true = dark module) for Compose Canvas QR rendering.
     */
    fun generateMatrix(content: String, sizeHint: Int = 256): List<BooleanArray> {
        if (content.isBlank()) return emptyList()
        val hints = mapOf(
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
            EncodeHintType.MARGIN to 1,
        )
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints)
        val width = bitMatrix.width
        val height = bitMatrix.height
        return List(height) { y ->
            BooleanArray(width) { x -> bitMatrix.get(x, y) }
        }
    }
}
