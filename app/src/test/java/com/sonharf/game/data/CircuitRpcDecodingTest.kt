package com.sonharf.game.data

import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.result.PostgrestResult
import io.ktor.http.Headers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class CircuitRpcDecodingTest {
    private val client = createSupabaseClient("https://circuit-test.invalid", "test-public-key") { install(Postgrest) }
    @After fun closeClient() = runBlocking { client.close() }

    @Test fun arenaObjectKeepsPlayersDeadlineAndAcceptedMove() {
        val json = """{"id":"room-qa","code":"QA123","format":"mind","language":"tr","status":"playing","phase":"mind","server_time":"2026-12-26T10:00:00Z","ends_at":"2026-12-26T10:01:00Z","my_side":0,"accepted":true,"players":[{"id":"one","name":"QA","side":0}],"words":[{"user_id":"one","word":"kalem","round":1,"phase":"mind","points":50}]}"""
        val result = PostgrestResult(json, Headers.Empty, client.postgrest).decodeCircuitRpc<CircuitRoom>()
        assertEquals("QA123", result.code)
        assertEquals(true, result.accepted)
        assertEquals("2026-12-26T10:01:00Z", result.endsAt)
        assertEquals("one", result.players.single().id)
        assertEquals(50, result.words.single().points)
    }
    @Test fun clubWarMapObjectDecodesWithoutAnyRowsWrapper() {
        val json = """{"week":"2026-12-21","resets_at":"2026-12-28T00:00:00Z","regions":[{"region":4,"owner":null,"name":"Merkez"}],"standings":[{"id":"qa","name":"QA","trophies":12}]}"""
        val map = PostgrestResult(json, Headers.Empty, client.postgrest).decodeCircuitRpc<CircuitWarMap>()
        assertEquals(4, map.regions.single().region)
        assertNull(map.regions.single().owner)
        assertEquals(12, map.standings.single().trophies)
    }


    @Test fun clubThroneOwnerAndHistoryAreClubObjectsNotPlayerObjects() {
        val json = """{"week":"2026-12-28","starts_week":"2026-12-21","server_time":"2026-12-28T01:00:00Z","resets_at":"2027-01-03T21:00:00Z","my_club_id":"north","owner":{"club_id":"north","name":"North","tag":"N","wins":4,"regions":3,"war_week":"2026-12-21"},"state":"crowned","standings":[{"club_id":"south","name":"South","tag":"S","wins":2,"regions":1,"rank":1}],"history":[{"war_week":"2026-12-21","club_id":null,"club_name":"Old Club","outcome":"crowned","wins":4,"regions":3}]}"""
        val state = PostgrestResult(json, Headers.Empty, client.postgrest).decodeCircuitRpc<ClubThroneState>()
        assertEquals("north", state.owner?.clubId)
        assertEquals(state.myClubId, state.owner?.clubId)
        assertEquals("south", state.standings.single().clubId)
        assertEquals(1L, state.standings.single().rank)
        assertNull(state.history.single().clubId)
        val vacant = PostgrestResult("""{"week":"2026-12-28","starts_week":"2026-12-28","server_time":"2026-12-28T01:00:00Z","resets_at":"2027-01-03T21:00:00Z","owner":null,"state":"contested","standings":[]}""", Headers.Empty, client.postgrest).decodeCircuitRpc<ClubThroneState>()
        assertNull(vacant.owner)
        assertEquals("contested", vacant.state)
    }
    @Test fun turnAndReconnectClockObjectsKeepTheirServerMilliseconds() {
        val turn = PostgrestResult("""{"remaining_ms":12345,"server_now":"2026-12-26T10:00:00Z","turn_deadline":"2026-12-26T10:00:12.345Z"}""", Headers.Empty, client.postgrest).decodeObjectRpc<PremierTurnClockDto>()
        val reconnect = PostgrestResult("""{"remaining_ms":6500,"reconnect_deadline":"2026-12-26T10:00:06.500Z"}""", Headers.Empty, client.postgrest).decodeObjectRpc<PremierReconnectClockDto>()
        assertEquals(12345L, turn.remainingMs)
        assertEquals(6500L, reconnect.remainingMs)
    }
    @Test fun existingBoosterEntitlementsAndRemainingCountsSurviveObjectDecoding() {
        val status = PostgrestResult("""{"hint_count":2,"swap_count":1,"multiplier_count":3,"multiplier_armed":true,"my_turn":true}""", Headers.Empty, client.postgrest).decodeObjectRpc<PremierBoosterStatusDto>()
        val hint = PostgrestResult("""{"success":true,"whisper":"K…M","word_length":5,"remaining":1}""", Headers.Empty, client.postgrest).decodeObjectRpc<PremierHintResultDto>()
        val swap = PostgrestResult("""{"success":true,"required_override":"K","remaining":0}""", Headers.Empty, client.postgrest).decodeObjectRpc<PremierSwapResultDto>()
        val multiplier = PostgrestResult("""{"success":true,"multiplier_armed":true,"remaining":2}""", Headers.Empty, client.postgrest).decodeObjectRpc<PremierMultiplierResultDto>()
        assertEquals(2, status.hintCount); assertEquals(3, status.multiplierCount)
        assertTrue(status.multiplierArmed); assertTrue(status.myTurn)
        assertEquals(1, hint.remaining); assertEquals(5, hint.wordLength)
        assertEquals("K", swap.requiredOverride); assertTrue(multiplier.multiplierArmed)
    }
}
