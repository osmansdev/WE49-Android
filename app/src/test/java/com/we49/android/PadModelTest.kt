package com.we49.android

import org.junit.Assert.assertEquals
import org.junit.Test

class PadModelTest {
    private val state = FloatArray(Pad.entries.size)
    private val mixer = InputMixer { i, v -> state[i] = v }
    private val tracker = TouchTracker(mixer).apply { controls = footballLayout(2000f, 1000f, 1f, false, emptyMap()) }
    private fun at(id: String) = tracker.controls.first { it.id == id }
    private fun down(pointer: Int, id: String) = tracker.down(pointer, at(id).x, at(id).y)
    private fun value(pad: Pad) = state[pad.ordinal]

    @Test fun independentPointers() {
        down(0, "CROSS"); down(1, "R1")
        tracker.up(0)
        assertEquals(0f, value(Pad.CROSS)); assertEquals(1f, value(Pad.R1))
    }

    @Test fun slidingBetweenButtonsReleasesTheOldOne() {
        down(0, "CROSS")
        tracker.move(0, at("CIRCLE").x, at("CIRCLE").y)
        assertEquals(0f, value(Pad.CROSS)); assertEquals(1f, value(Pad.CIRCLE))
        tracker.move(0, 1000f, 500f)
        assertEquals(0f, value(Pad.CIRCLE))
    }

    @Test fun twoFingersOnOneButton() {
        down(0, "CROSS"); down(1, "CROSS")
        tracker.up(0)
        assertEquals(1f, value(Pad.CROSS))
        tracker.up(1)
        assertEquals(0f, value(Pad.CROSS))
    }

    @Test fun stickKeepsItsPointerWhenDraggedOutside() {
        down(0, "STICK")
        tracker.move(0, at("CROSS").x, at("STICK").y)
        assertEquals(1f, value(Pad.LX), 0.001f); assertEquals(0f, value(Pad.CROSS))
        tracker.up(0)
        assertEquals(0f, value(Pad.LX))
    }

    @Test fun dpadDiagonal() {
        val d = at("DPAD")
        tracker.down(0, d.x + d.radius * 0.7f, d.y - d.radius * 0.7f)
        assertEquals(1f, value(Pad.UP)); assertEquals(1f, value(Pad.RIGHT)); assertEquals(0f, value(Pad.LEFT))
        tracker.cancel()
        assertEquals(0f, value(Pad.UP))
    }

    @Test fun releasingTouchKeepsGamepadPress() {
        mixer.device(Pad.CROSS, 1f); down(0, "CROSS"); tracker.up(0)
        assertEquals(1f, value(Pad.CROSS))
        mixer.clear()
        assertEquals(0f, value(Pad.CROSS))
    }

    @Test fun deadzoneAndCurve() {
        assertEquals(0f to 0f, shapeStick(0.1f, 0f, 0.12f, 1f))
        assertEquals(1f, shapeStick(1f, 0f, 0.12f, 2f).first, 0.001f)
        assertEquals(0.25f, shapeStick(0.5f, 0f, 0f, 2f).first, 0.001f)
    }

    @Test fun leftHandedMirrorsButKeepsFaceDiamond() {
        val c = footballLayout(2000f, 1000f, 1f, true, emptyMap()).associateBy { it.id }
        assert(c.getValue("STICK").x > 1000f && c.getValue("CROSS").x < 1000f)
        assert(c.getValue("SQUARE").x < c.getValue("CIRCLE").x)
    }

    @Test fun layoutControlsDoNotOverlap() {
        val c = tracker.controls
        for (i in c.indices) for (j in i + 1 until c.size) {
            val distance = kotlin.math.hypot(c[i].x - c[j].x, c[i].y - c[j].y)
            assert(distance >= c[i].radius + c[j].radius) { "${c[i].id} overlaps ${c[j].id}" }
        }
    }
}
