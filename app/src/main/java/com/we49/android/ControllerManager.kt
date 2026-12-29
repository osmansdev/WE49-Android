package com.we49.android

import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent

/** Bluetooth / USB pads. Physical events are consumed here before any view sees them. */
class ControllerManager(private val mixer: InputMixer, private val deadzone: Float, private val curve: Float) {
    private val keys = mapOf(
        KeyEvent.KEYCODE_BUTTON_A to Pad.CROSS, KeyEvent.KEYCODE_BUTTON_B to Pad.CIRCLE,
        KeyEvent.KEYCODE_BUTTON_X to Pad.SQUARE, KeyEvent.KEYCODE_BUTTON_Y to Pad.TRIANGLE,
        KeyEvent.KEYCODE_BUTTON_L1 to Pad.L1, KeyEvent.KEYCODE_BUTTON_R1 to Pad.R1,
        KeyEvent.KEYCODE_BUTTON_L2 to Pad.L2, KeyEvent.KEYCODE_BUTTON_R2 to Pad.R2,
        KeyEvent.KEYCODE_BUTTON_THUMBL to Pad.L3, KeyEvent.KEYCODE_BUTTON_THUMBR to Pad.R3,
        KeyEvent.KEYCODE_BUTTON_START to Pad.START, KeyEvent.KEYCODE_BUTTON_SELECT to Pad.SELECT,
        KeyEvent.KEYCODE_DPAD_UP to Pad.UP, KeyEvent.KEYCODE_DPAD_DOWN to Pad.DOWN,
        KeyEvent.KEYCODE_DPAD_LEFT to Pad.LEFT, KeyEvent.KEYCODE_DPAD_RIGHT to Pad.RIGHT,
    )

    private fun fromPad(source: Int) =
        source and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK

    fun onKey(event: KeyEvent): Boolean {
        val pad = keys[event.keyCode] ?: return false
        if (!fromPad(event.source)) return false
        if (event.repeatCount == 0) mixer.device(pad, if (event.action == KeyEvent.ACTION_DOWN) 1f else 0f)
        return true
    }

    fun onMotion(event: MotionEvent): Boolean {
        if (!fromPad(event.source) || event.actionMasked != MotionEvent.ACTION_MOVE) return false
        fun axis(a: Int) = event.getAxisValue(a)
        val (lx, ly) = shapeStick(axis(MotionEvent.AXIS_X), axis(MotionEvent.AXIS_Y), deadzone, curve)
        val (rx, ry) = shapeStick(axis(MotionEvent.AXIS_Z), axis(MotionEvent.AXIS_RZ), deadzone, curve)
        mixer.device(Pad.LX, lx); mixer.device(Pad.LY, ly); mixer.device(Pad.RX, rx); mixer.device(Pad.RY, ry)
        val hx = axis(MotionEvent.AXIS_HAT_X)
        val hy = axis(MotionEvent.AXIS_HAT_Y)
        mixer.device(Pad.LEFT, if (hx < -0.5f) 1f else 0f)
        mixer.device(Pad.RIGHT, if (hx > 0.5f) 1f else 0f)
        mixer.device(Pad.UP, if (hy < -0.5f) 1f else 0f)
        mixer.device(Pad.DOWN, if (hy > 0.5f) 1f else 0f)
        val l2 = maxOf(axis(MotionEvent.AXIS_LTRIGGER), axis(MotionEvent.AXIS_BRAKE))
        val r2 = maxOf(axis(MotionEvent.AXIS_RTRIGGER), axis(MotionEvent.AXIS_GAS))
        mixer.device(Pad.L2, if (l2 > 0.3f) 1f else 0f)
        mixer.device(Pad.R2, if (r2 > 0.3f) 1f else 0f)
        return true
    }
}
