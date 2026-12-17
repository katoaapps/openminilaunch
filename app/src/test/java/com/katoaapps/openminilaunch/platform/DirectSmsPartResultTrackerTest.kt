package com.katoaapps.openminilaunch.platform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DirectSmsPartResultTrackerTest {
    @Test fun singlePartRequiresAConfirmedSuccess() {
        val tracker = DirectSmsPartResultTracker(partCount = 1)

        assertEquals(DirectSmsSentResult.SENT, tracker.record(0, successful = true))
    }

    @Test fun multipartSmsIsNotSentUntilEveryPartSucceeds() {
        val tracker = DirectSmsPartResultTracker(partCount = 3)

        assertNull(tracker.record(1, successful = true))
        assertNull(tracker.record(0, successful = true))
        assertEquals(DirectSmsSentResult.SENT, tracker.record(2, successful = true))
    }

    @Test fun anyFailedPartFailsTheSmsAttempt() {
        val tracker = DirectSmsPartResultTracker(partCount = 2)

        assertNull(tracker.record(0, successful = true))
        assertEquals(DirectSmsSentResult.FAILED, tracker.record(1, successful = false))
    }

    @Test fun duplicateAndInvalidPartCallbacksCannotCompleteAnAttempt() {
        val tracker = DirectSmsPartResultTracker(partCount = 2)

        assertNull(tracker.record(-1, successful = true))
        assertNull(tracker.record(0, successful = true))
        assertNull(tracker.record(0, successful = true))
        assertEquals(DirectSmsSentResult.SENT, tracker.record(1, successful = true))
    }
}
