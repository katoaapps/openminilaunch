package com.katoaapps.openminilaunch.ui.launcher.home

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeTodoFeedbackTest {
    @Test fun `flight selects the Todo mini app without also showing a snackbar`() {
        val state = HomeTodoFeedbackState()
        state.onTodoAdded("first", useFlight = true) { error("Flight has its own feedback") }
        state.onTodoAdded("second", useFlight = true) { error("Flight has its own feedback") }

        assertEquals(2, state.jumpToken)
        assertEquals("second", state.pendingFlight)
        assertNull(state.visibleFlight)
    }

    @Test fun `without the Todo mini app snackbar does not jump or queue an animation`() {
        val state = HomeTodoFeedbackState()
        var snackbars = 0
        state.onTodoAdded("item", useFlight = false) { snackbars++ }

        assertEquals(1, snackbars)
        assertEquals(0, state.jumpToken)
        assertNull(state.pendingFlight)
    }

    @Test fun `animation waits for both anchors then clears while retaining the jump token`() {
        val state = HomeTodoFeedbackState()
        val frames = mutableListOf<String?>()
        val clock = object : MonotonicFrameClock {
            private var time = 0L

            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
                frames += state.visibleFlight
                time += 650_000_000L
                return onFrame(time)
            }
        }

        runBlocking(clock) {
            state.onTodoAdded("item", useFlight = true) { error("Flight has its own feedback") }
            val flight = launch(start = CoroutineStart.UNDISPATCHED) { state.animatePendingFlight() }
            state.updateDestination(Offset(40f, 60f))
            Snapshot.sendApplyNotifications()
            yield()

            assertFalse(state.flightAnchorsReady)
            assertTrue(frames.isEmpty())
            assertNull(state.visibleFlight)

            state.updateSource(Offset(20f, 30f))
            Snapshot.sendApplyNotifications()
            withTimeout(5_000) { flight.join() }

            assertTrue(state.flightAnchorsReady)
            assertTrue(frames.isNotEmpty())
            assertTrue(frames.all { it == "item" })
            assertNull(state.pendingFlight)
            assertNull(state.visibleFlight)
            assertEquals(1, state.jumpToken)
        }
    }
}
