package com.sonharf.game

import org.junit.Assert.assertEquals
import org.junit.Test

class ConversationFlowTest {
    @Test fun initialFeedAndRepeatedPollAreQuiet() {
        val feed=listOf("c","b","a")
        assertEquals(0,newConversationLines(emptyList(),feed))
        assertEquals(0,newConversationLines(feed,feed))
        assertEquals(0,newConversationLines(feed,listOf("b","a")))
    }
    @Test fun unreadCountsOnlyNewLeadingMessages() {
        assertEquals(2,newConversationLines(listOf("c","b","a"),listOf("e","d","d","c")))
        assertEquals(1,newConversationLines(listOf("b","a"),listOf("d","a")))
    }
}
