package com.sonharf.game.data

import io.github.jan.supabase.postgrest.result.PostgrestResult

/** Scalar json/jsonb RPC responses are objects; table-returning RPCs keep their list decoders. */
internal inline fun <reified T> PostgrestResult.decodeObjectRpc(): T = decodeAs()
