package com.katoaapps.openminilaunch

import com.katoaapps.openminilaunch.ui.widgets.shouldRestoreWidgetHierarchy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetHierarchyRestorePolicyTest {
    @Test fun restoresScrollStateWhenProviderContentDidNotChange() {
        assertTrue(
            shouldRestoreWidgetHierarchy(
                snapshotRevision = 4L,
                providerContentRevision = 4L,
            ),
        )
    }

    @Test fun preservesNewProviderContentInsteadOfRestoringAnOldSnapshot() {
        assertFalse(
            shouldRestoreWidgetHierarchy(
                snapshotRevision = 4L,
                providerContentRevision = 5L,
            ),
        )
    }
}
