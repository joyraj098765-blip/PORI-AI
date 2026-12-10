package com.poriai.app

import org.junit.Assert.assertEquals
import org.junit.Test

class PoriAdaptiveLayoutSpecTest {
    @Test fun compactPhoneUsesTwoColumns() {
        assertEquals(2, PoriAdaptiveLayoutSpec.columnsForWidth(320))
        assertEquals(2, PoriAdaptiveLayoutSpec.columnsForWidth(359))
    }

    @Test fun regularPhoneUsesThreeColumns() {
        assertEquals(3, PoriAdaptiveLayoutSpec.columnsForWidth(360))
        assertEquals(3, PoriAdaptiveLayoutSpec.columnsForWidth(599))
    }

    @Test fun foldableAndSmallTabletUseFourColumns() {
        assertEquals(4, PoriAdaptiveLayoutSpec.columnsForWidth(600))
        assertEquals(4, PoriAdaptiveLayoutSpec.columnsForWidth(839))
    }

    @Test fun expandedTabletUsesFiveColumns() {
        assertEquals(5, PoriAdaptiveLayoutSpec.columnsForWidth(840))
        assertEquals(5, PoriAdaptiveLayoutSpec.columnsForWidth(1200))
    }

    @Test fun avatarScalesAcrossWindowClasses() {
        assertEquals(188, PoriAdaptiveLayoutSpec.avatarHeightForWidth(393))
        assertEquals(230, PoriAdaptiveLayoutSpec.avatarHeightForWidth(700))
        assertEquals(260, PoriAdaptiveLayoutSpec.avatarHeightForWidth(900))
        assertEquals(156, PoriAdaptiveLayoutSpec.avatarSizeForWidth(320))
        assertEquals(224, PoriAdaptiveLayoutSpec.avatarSizeForWidth(900))
    }
}
