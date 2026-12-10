package com.example.chessera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChesseraAuthValidationTest {

    @Test
    fun pkceVerifierAndChallenge_followRfc7636S256Format() {
        val verifier = LichessAuthManager.generateCodeVerifier()
        assertEquals(64, verifier.length)
        assertTrue(verifier.matches(Regex("^[A-Za-z0-9\\-._~]{64}$")))

        val challenge = LichessAuthManager.computeCodeChallenge(verifier)
        assertFalse(challenge.contains("="))
        assertFalse(challenge.contains("+"))
        assertFalse(challenge.contains("/"))
        assertEquals(43, challenge.length)

        // RFC 7636 Appendix B known vector
        val rfcVerifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        val expectedChallenge = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
        assertEquals(expectedChallenge, LichessAuthManager.computeCodeChallenge(rfcVerifier))

        val state1 = LichessAuthManager.generateStateNonce()
        val state2 = LichessAuthManager.generateStateNonce()
        assertNotEquals(state1, state2)
        assertFalse(state1.contains("="))

        assertEquals(
            "board:play challenge:write follow:read follow:write",
            LichessAuthManager.SCOPE
        )
        assertEquals(
            "io.github.tarunme.chessera://lichess-auth/callback",
            LichessAuthManager.REDIRECT_URI
        )
    }

    @Test
    fun lichessFriendsSorting_placesOnlineThenInGameThenOffline() {
        val offline = LichessFriendManager.FriendEntry("alice", "Alice", 1500, 1600, 1550, false, false)
        val inGame = LichessFriendManager.FriendEntry("bob", "Bob", 1700, 1750, 1720, true, true)
        val online = LichessFriendManager.FriendEntry("charlie", "Charlie", 1650, 1700, 1680, true, false)

        val list = mutableListOf(offline, inGame, online)
        LichessFriendManager.sortFriendsByPresence(list)

        assertEquals("Charlie", list[0].username)
        assertEquals("Bob", list[1].username)
        assertEquals("Alice", list[2].username)
        assertEquals("tarun1221", LichessFriendManager.cleanUsername("  @tarun1221 "))
    }

    @Test
    fun lichessRoomCode_encodesDecodesAndInvertsColorCorrectly() {
        val encoded = LichessRoomManager.encodeRoomCode(
            "@tarun1221",
            300,
            3,
            "white",
            true
        )
        assertTrue(encoded.roomCode.startsWith("CH-"))
        assertEquals("io.github.tarunme.chessera://room?code=${encoded.roomCode}", encoded.deepLinkUri)

        val decodedDirect = LichessRoomManager.decodeRoomCode(encoded.roomCode)
        assertNotNull(decodedDirect)
        assertEquals("tarun1221", decodedDirect!!.hostUsername)
        assertEquals(300, decodedDirect.clockLimitSeconds)
        assertEquals(3, decodedDirect.clockIncrementSeconds)
        assertEquals("white", decodedDirect.hostColor)
        assertTrue(decodedDirect.rated)

        val decodedFromLink = LichessRoomManager.decodeRoomCode("Join match: ${encoded.deepLinkUri}")
        assertNotNull(decodedFromLink)
        assertEquals(encoded.roomCode, decodedFromLink!!.roomCode)

        assertNull(LichessRoomManager.decodeRoomCode("BAD-CODE"))
        assertEquals("black", LichessRoomManager.invertColorForJoiner("white"))
        assertEquals("white", LichessRoomManager.invertColorForJoiner("black"))
        assertEquals("random", LichessRoomManager.invertColorForJoiner("random"))

        val matchingInvite = LichessChallengeManager.IncomingChallenge(
            "cid_1", "friendA", 1600, 300, 3, "5+3", true, "black", "blitz", "standard"
        )
        assertTrue(LichessRoomManager.matchesHostedRoom(encoded, matchingInvite))

        val mismatchedInvite = LichessChallengeManager.IncomingChallenge(
            "cid_2", "friendA", 1600, 600, 0, "10+0", true, "black", "rapid", "standard"
        )
        assertFalse(LichessRoomManager.matchesHostedRoom(encoded, mismatchedInvite))
    }

    @Test
    fun lichessMoveDiff_extractsOnlyUnappliedUciMovesSequentially() {
        assertEquals(emptyList<String>(), LichessBoardClient.extractNewUciMoves("", 0))
        assertEquals(
            listOf("e2e4", "e7e5"),
            LichessBoardClient.extractNewUciMoves("e2e4 e7e5", 0)
        )
        assertEquals(
            listOf("g1f3", "b8c6"),
            LichessBoardClient.extractNewUciMoves("e2e4 e7e5 g1f3 b8c6", 2)
        )
        assertEquals(
            emptyList<String>(),
            LichessBoardClient.extractNewUciMoves("e2e4 e7e5", 2)
        )
    }

    @Test
    fun lichessStatusAndResultMapping_handlesTerminalStates() {
        assertFalse(LichessBoardClient.isTerminalLichessStatus("created"))
        assertFalse(LichessBoardClient.isTerminalLichessStatus("started"))
        assertTrue(LichessBoardClient.isTerminalLichessStatus("mate"))
        assertTrue(LichessBoardClient.isTerminalLichessStatus("resign"))
        assertTrue(LichessBoardClient.isTerminalLichessStatus("abort"))
        assertTrue(LichessBoardClient.isTerminalLichessStatus("outoftime"))

        assertEquals("1-0", LichessBoardClient.mapLichessOutcomeToResult("mate", "white"))
        assertEquals("0-1", LichessBoardClient.mapLichessOutcomeToResult("resign", "black"))
        assertEquals("1/2-1/2", LichessBoardClient.mapLichessOutcomeToResult("draw", ""))
        assertTrue(LichessBoardClient.computeBackoffMs(0) >= 5_000L)
        assertTrue(LichessBoardClient.computeBackoffMs(4) <= 60_000L)
        assertTrue(LichessChallengeManager.computeBackoffMs(4) <= 60_000L)
    }

    @Test
    fun localProfileAndHistoryFormatting_workDeterministically() {
        assertEquals("Player", LocalProfileManager.sanitizeDisplayName(null))
        assertEquals("Player", LocalProfileManager.sanitizeDisplayName("   "))
        assertEquals("Magnus Carlsen", LocalProfileManager.sanitizeDisplayName("  Magnus   Carlsen "))
        assertEquals("MC", LocalProfileManager.computeInitials("Magnus Carlsen"))
        assertEquals("PL", LocalProfileManager.computeInitials("Player"))
        assertEquals(LocalProfileManager.BOARD_MODE_3D, LocalProfileManager.normalizeBoardMode("3d"))
        assertEquals(LocalProfileManager.BOARD_MODE_2D, LocalProfileManager.normalizeBoardMode("invalid"))

        assertEquals("e2e4 e7e5 g1f3", LocalHistoryDb.normalizeUciMovesString("  e2e4   e7e5  g1f3 "))
    }
}
