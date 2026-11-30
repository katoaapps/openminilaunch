package com.katoaapps.openminilaunch.ui.keyboard

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class SplitKeyboardGeometryTest {
    @Test fun centerGapAndCascadeStayBoundedAcrossWidths() {
        val compact = resolveSplitKeyboardGeometry(320.dp)
        val regular = resolveSplitKeyboardGeometry(800.dp)
        val large = resolveSplitKeyboardGeometry(1_600.dp)

        assertEquals(72.dp, compact.centerGap)
        assertEquals(14.dp, compact.homeRowOuterInset)
        assertEquals(144.dp, regular.centerGap)
        assertEquals(20.dp, regular.homeRowOuterInset)
        assertEquals(180.dp, large.centerGap)
        assertEquals(32.dp, large.homeRowOuterInset)
    }

    @Test fun onlyTheHomeLetterRowReceivesTheCascadeInset() {
        val geometry = resolveSplitKeyboardGeometry(800.dp)

        assertEquals(0.dp, geometry.letterRowOuterInset(rowIndex = 0))
        assertEquals(20.dp, geometry.letterRowOuterInset(rowIndex = 1))
        assertEquals(0.dp, geometry.letterRowOuterInset(rowIndex = 2))
    }

    @Test fun centeredSpacebarUsesSymmetricUtilitySides() {
        val geometry = resolveSplitKeyboardGeometry(800.dp)
        val totalWeight = geometry.utilitySideWeight * 2f + geometry.utilitySpacebarWeight
        val spacebarCenter = (
            geometry.utilitySideWeight + geometry.utilitySpacebarWeight / 2f
            ) / totalWeight

        assertEquals(.5f, spacebarCenter, .0001f)
    }
}
