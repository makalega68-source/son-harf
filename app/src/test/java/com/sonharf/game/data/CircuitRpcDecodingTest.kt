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
}
