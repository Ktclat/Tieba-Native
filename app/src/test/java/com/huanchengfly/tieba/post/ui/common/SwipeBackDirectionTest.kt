package com.huanchengfly.tieba.post.ui.common

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SwipeBackDirectionTest {
    @Test fun standardPagesLeaveTheSystemEdgeAndThePagerBodyAvailable() {
        assertFalse(backGestureStart(16f, 400, 24f, 56f, wide = false))
        assertTrue(backGestureStart(50f, 400, 24f, 56f, wide = false))
        assertFalse(backGestureStart(170f, 400, 24f, 56f, wide = false))
        assertTrue(backGestureStart(170f, 400, 24f, 56f, wide = true))
    }

    @Test fun verticalAndLeftwardDragsDoNotArbitrateBack() {
        assertFalse(isBackDrag(60f, -80f, 12f))
        assertTrue(isDifferentDrag(60f, -80f, 12f))
        assertFalse(isBackDrag(-120f, 0f, 12f))
        assertTrue(isDifferentDrag(-120f, 0f, 12f))
        assertTrue(isBackDrag(98f, 30f, 84f))
    }
}
