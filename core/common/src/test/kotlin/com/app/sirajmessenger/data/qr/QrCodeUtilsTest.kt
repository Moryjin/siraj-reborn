package com.app.sirajmessenger.data.qr

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QrCodeUtilsTest {

    @Test
    fun buildsAndParsesHandleAndLanInvites() {
        val handleUri = QrCodeUtils.buildHandleInviteUri("@Siraj.User")
        assertEquals("siraj://add/siraj.user", handleUri)
        assertEquals(ParsedSirajInvite.Handle("@siraj.user"), QrCodeUtils.parseInvite(handleUri))

        val lanUri = QrCodeUtils.buildLanInviteUri("192.168.1.50", 41234, "siraj-7a9b")
        assertEquals(
            ParsedSirajInvite.LanRoom("192.168.1.50", 41234, "SIRAJ-7A9B"),
            QrCodeUtils.parseInvite(lanUri),
        )
        assertEquals(ParsedSirajInvite.Invalid, QrCodeUtils.parseInvite("siraj://lan?host=192.168.1.1&port=99999&code=ABC"))

        val groupUri = QrCodeUtils.buildGroupInviteUri("grp-99aa22")
        assertEquals("siraj://group/GRP-99AA22", groupUri)
        assertEquals(ParsedSirajInvite.GroupInvite("GRP-99AA22"), QrCodeUtils.parseInvite(groupUri))
    }

    @Test
    fun generatesNonEmptySquareQrMatrix() {
        val matrix = QrCodeUtils.generateMatrix("siraj://add/siraj.user")
        assertTrue(matrix.size >= 21)
        assertEquals(matrix.size, matrix.first().size)
    }
}
