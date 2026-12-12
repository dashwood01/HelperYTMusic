package com.dashwood.helperforytmusic.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ButtonAlphaTest {
    @Test fun darkRoomIsDimButVisible() = assertEquals(0.25f, buttonAlpha(0f), 0.001f)
    @Test fun sunlightIsFullyOpaque() = assertEquals(1f, buttonAlpha(80_000f), 0.001f)
    @Test fun negativeLuxClamped() = assertEquals(0.25f, buttonAlpha(-5f), 0.001f)
    @Test fun brighterNeverDimmer() {
        val a = listOf(0f, 10f, 300f, 2_000f, 10_000f).map(::buttonAlpha)
        assertTrue(a.zipWithNext().all { (x, y) -> y >= x })
    }
}
