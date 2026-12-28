package com.sonharf.game

import org.junit.Assert.*
import org.junit.Test

class AccountCacheSessionTest {
    @Test fun restoresOnlyOwnersUnexpiredDeadline() {
        val login=AccountCacheSession("a")
        assertEquals(123L,login.restoredDeadline("a",123,100))
        assertEquals(0L,login.restoredDeadline("b",123,100))
        assertEquals(0L,login.restoredDeadline(null,123,100))
        assertEquals(0L,login.restoredDeadline("a",100,100))
    }
    @Test fun oldReplyCannotOverwriteNewLoginEvenWithSameId() {
        val first=AccountCacheSession("a")
        assertTrue(first.accepts(first,"a"))
        assertFalse(first.accepts(null,"a"))
        assertFalse(first.accepts(first,null))
        assertFalse(first.accepts(first,"b"))
        assertFalse(first.accepts(AccountCacheSession("a"),"a"))
        assertFalse(first.accepts(AccountCacheSession("b"),"b"))
    }
}
