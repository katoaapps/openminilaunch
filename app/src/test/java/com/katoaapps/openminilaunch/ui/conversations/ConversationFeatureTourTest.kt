package com.katoaapps.openminilaunch.ui.conversations

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ConversationFeatureTourTest {
    @Test
    fun fullWalkthroughDoesNotReuseTheReleasedSliderCompletionKey() {
        assertNotEquals("conversation_feature_tour_v1", CONVERSATION_FEATURE_TOUR_ID)
    }

    @Test
    fun tourFollowsTheVisibleConversationCenterTabs() {
        assertEquals(
            listOf(
                ConversationSection.MESSAGES,
                ConversationSection.FAVORITES,
                ConversationSection.SHORTCUTS,
            ),
            conversationTourSteps.map(ConversationTourStep::section).distinct(),
        )
    }

    @Test
    fun everyWalkthroughStepOwnsOneStableSpotlightTarget() {
        assertEquals(
            conversationTourSteps.size,
            conversationTourSteps.map(ConversationTourStep::target).distinct().size,
        )
    }

    @Test
    fun everyWalkthroughStepHasItsOwnExplanation() {
        assertEquals(
            conversationTourSteps.size,
            conversationTourSteps.map(ConversationTourStep::descriptionRes).distinct().size,
        )
    }

    @Test
    fun walkthroughUsesDeterministicMayWongContent() {
        assertEquals("May Wong", ConversationTourFixtures.CONTACT_NAME)
        assertEquals("Did you order the photos?", ConversationTourFixtures.MESSAGE)
        assertEquals("Google Messages", ConversationTourFixtures.GOOGLE_MESSAGES)
    }

    @Test
    fun helpCardUsesTheSideThatFitsItsMeasuredHeight() {
        val screenHeight = 500f
        val cardHeight = 180f
        val margin = 18f
        val gap = 12f

        assertEquals(
            212f,
            conversationTourCardTop(
                target = Rect(0f, 100f, 100f, 200f),
                screenHeightPx = screenHeight,
                cardHeightPx = cardHeight,
                edgeMarginPx = margin,
                targetGapPx = gap,
            ),
            0f,
        )
        assertEquals(
            138f,
            conversationTourCardTop(
                target = Rect(0f, 330f, 100f, 400f),
                screenHeightPx = screenHeight,
                cardHeightPx = cardHeight,
                edgeMarginPx = margin,
                targetGapPx = gap,
            ),
            0f,
        )
    }

    @Test
    fun helpCardStaysInsideCompactConversationCenter() {
        val top = conversationTourCardTop(
            target = Rect(0f, 130f, 100f, 210f),
            screenHeightPx = 300f,
            cardHeightPx = 180f,
            edgeMarginPx = 18f,
            targetGapPx = 12f,
        )

        assertTrue(top >= 18f)
        assertTrue(top + 180f <= 282f)
    }
}
