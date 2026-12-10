package com.campus.assistant
import org.junit.Assert.*
import org.junit.Test
class TeachingSessionTest {
    @Test fun refreshesWithinTwoMinutesOfExpiration() {
        assertFalse(shouldRefreshTeachingSession(121001L,1000L))
        assertTrue(shouldRefreshTeachingSession(121000L,1000L))
        assertTrue(shouldRefreshTeachingSession(1000L,1000L))
    }
}
