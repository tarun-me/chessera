package com.example.chessera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SettingsAndLogoFeaturesTest {

    @Test
    fun resolveLogoBgForBoardStyle_mapsAllBoardThemesValidly() {
        val mapped = (0 until ChessPieceVectorRenderer.BOARD_STYLE_COUNT).map { style ->
            SoundAndSettingsManager.resolveLogoBgForBoardStyle(style)
        }
        mapped.forEach { bgId ->
            assertTrue("Banner bg out of 0..7 range: $bgId", bgId in 0..7)
        }
        // All 8 board styles map distinctly so every board theme produces a distinct logo background
        assertEquals(ChessPieceVectorRenderer.BOARD_STYLE_COUNT, mapped.toSet().size)
    }

    @Test
    fun faceToFaceRotationMode_matchesExpectedConstant() {
        assertEquals(2, SoundAndSettingsManager.ROTATION_MODE_FACE_TO_FACE)
    }

    @Test
    fun settingsBackupCodec_roundTripsTypesEscapesAndNegativeArgb() {
        val settings = linkedMapOf<String, Any>(
            "soundEnabled" to true,
            "soundVolume" to 72,
            "woodStyle" to ChessPieceVectorRenderer.BOARD_OCEAN_BLUE,
            "pieceStyle" to ChessPieceVectorRenderer.PIECE_STYLE_ROYAL_GOLD,
            "board3DRotationMode" to SoundAndSettingsManager.ROTATION_MODE_FACE_TO_FACE,
            "selectedEngineId" to "stockfish_19",
            "appLogoSyncWithBoard" to true
        )
        val profile = linkedMapOf<String, Any>(
            "displayName" to "Alex \"GM\" \\ Test",
            "accentColorArgb" to LocalProfileManager.ACCENT_PALETTE[0],
            "preferredBoardMode" to LocalProfileManager.BOARD_MODE_3D
        )

        val json = SettingsBackupCodec.encodeJson(settings, profile, 1735689600000L)
        val parsed = SettingsBackupCodec.decodeJson(json)

        assertEquals(SettingsBackupCodec.FORMAT_V1, parsed.format)
        assertEquals(true, parsed.settings["soundEnabled"])
        assertEquals(72, parsed.settings["soundVolume"])
        assertEquals(ChessPieceVectorRenderer.BOARD_OCEAN_BLUE, parsed.settings["woodStyle"])
        assertEquals(ChessPieceVectorRenderer.PIECE_STYLE_ROYAL_GOLD, parsed.settings["pieceStyle"])
        assertEquals(SoundAndSettingsManager.ROTATION_MODE_FACE_TO_FACE, parsed.settings["board3DRotationMode"])
        assertEquals("stockfish_19", parsed.settings["selectedEngineId"])
        assertEquals(true, parsed.settings["appLogoSyncWithBoard"])

        assertNotNull(parsed.localProfile)
        assertEquals("Alex \"GM\" \\ Test", parsed.localProfile!!["displayName"])
        assertEquals(LocalProfileManager.ACCENT_PALETTE[0], parsed.localProfile!!["accentColorArgb"])
        assertEquals(LocalProfileManager.BOARD_MODE_3D, parsed.localProfile!!["preferredBoardMode"])
    }

    @Test
    fun settingsBackupCodec_rejectsInvalidOrWrongFormatJson() {
        val invalidPayloads = listOf(
            "",
            "   ",
            "{}",
            "{\"format\":\"other_app_v1\",\"settings\":{}}",
            "{\"format\":\"chessera_settings_v1\"}",
            "{\"format\":\"chessera_settings_v1\",\"settings\":{}} trailing"
        )
        for (payload in invalidPayloads) {
            try {
                SettingsBackupCodec.decodeJson(payload)
                fail("Expected IllegalArgumentException for payload: $payload")
            } catch (expected: IllegalArgumentException) {
                assertTrue(expected.message != null && expected.message!!.isNotEmpty())
            }
        }
    }
}
