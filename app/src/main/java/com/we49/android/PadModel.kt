package com.we49.android

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sign

// No Android imports: this file is unit tested on a plain JVM.

/** Ordinals match PS2::CControllerInfo::BUTTON in the core. Do not reorder. */
enum class Pad {
    LX, LY, RX, RY, UP, DOWN, LEFT, RIGHT, SELECT, START, SQUARE, TRIANGLE, CIRCLE, CROSS, L1, L2, L3, R1, R2, R3
}

/** Radial deadzone plus response curve (curve 1.0 = linear). */
fun shapeStick(x: Float, y: Float, deadzone: Float, curve: Float): Pair<Float, Float> {
    val length = hypot(x, y)
    if (length <= deadzone || length == 0f) return 0f to 0f
    val scaled = ((length - deadzone) / (1f - deadzone)).coerceAtMost(1f).pow(curve)
    return (x / length * scaled) to (y / length * scaled)
}

/** Merges touch and gamepad so releasing one source never cancels a button held by the other. */
class InputMixer(private val sink: (Int, Float) -> Unit) {
    private val touch = FloatArray(Pad.entries.size)
    private val device = FloatArray(Pad.entries.size)
    private val sent = FloatArray(Pad.entries.size)

    fun touch(pad: Pad, value: Float) = update(touch, pad, value)
    fun device(pad: Pad, value: Float) = update(device, pad, value)

    fun clear() {
        Pad.entries.forEach { touch(it, 0f); device(it, 0f) }
    }

    private fun update(source: FloatArray, pad: Pad, value: Float) {
        val i = pad.ordinal
        source[i] = value
        val merged = if (abs(touch[i]) >= abs(device[i])) touch[i] else device[i]
        if (merged != sent[i]) {
            sent[i] = merged
            sink(i, merged)
        }
    }
}

enum class Kind { BUTTON, DPAD, STICK }

data class Control(val id: String, val kind: Kind, val pad: Pad?, val x: Float, val y: Float, val radius: Float)

/**
 * Each pointer owns at most one control. A pointer that started on a button may slide to another
 * button; a pointer that started on the stick or d-pad stays with it until lifted.
 */
class TouchTracker(private val mixer: InputMixer) {
    var controls: List<Control> = emptyList()
    var deadzone = 0.12f
    var curve = 1f
    private val owners = HashMap<Int, Control>()

    fun down(id: Int, x: Float, y: Float) {
        val control = hit(x, y) ?: return
        if (control.kind != Kind.BUTTON && owners.values.any { it.id == control.id }) return
        owners[id] = control
        apply(control, x, y)
    }

    fun move(id: Int, x: Float, y: Float) {
        val current = owners[id]
        if (current != null && current.kind != Kind.BUTTON) {
            apply(current, x, y)
            return
        }
        val next = hit(x, y)?.takeIf { it.kind == Kind.BUTTON }
        if (next?.id == current?.id) return
        if (current != null) {
            owners.remove(id)
            release(current)
        }
        if (next != null) {
            owners[id] = next
            apply(next, x, y)
        }
    }

    fun up(id: Int) {
        val control = owners.remove(id) ?: return
        release(control)
    }

    fun cancel() = owners.keys.toList().forEach { up(it) }

    fun isActive(control: Control) = owners.values.any { it.id == control.id }

    private fun hit(x: Float, y: Float): Control? =
        controls.map { it to hypot(x - it.x, y - it.y) / it.radius }
            .filter { it.second <= 1.15f }
            .minByOrNull { it.second }?.first

    private fun release(control: Control) {
        if (owners.values.any { it.id == control.id }) return // another finger still holds it
        when (control.kind) {
            Kind.BUTTON -> mixer.touch(control.pad!!, 0f)
            Kind.STICK -> { mixer.touch(Pad.LX, 0f); mixer.touch(Pad.LY, 0f) }
            Kind.DPAD -> listOf(Pad.UP, Pad.DOWN, Pad.LEFT, Pad.RIGHT).forEach { mixer.touch(it, 0f) }
        }
    }

    private fun apply(control: Control, x: Float, y: Float) {
        val dx = (x - control.x) / control.radius
        val dy = (y - control.y) / control.radius
        when (control.kind) {
            Kind.BUTTON -> mixer.touch(control.pad!!, 1f)
            Kind.STICK -> {
                val (sx, sy) = shapeStick(dx.coerceIn(-1f, 1f), dy.coerceIn(-1f, 1f), deadzone, curve)
                mixer.touch(Pad.LX, sx)
                mixer.touch(Pad.LY, sy)
            }
            Kind.DPAD -> {
                val t = 0.3f // diagonals allowed
                val active = hypot(dx, dy) > 0.2f && (abs(dx) > t || abs(dy) > t)
                mixer.touch(Pad.LEFT, if (active && dx.sign < 0 && abs(dx) > t) 1f else 0f)
                mixer.touch(Pad.RIGHT, if (active && dx > t) 1f else 0f)
                mixer.touch(Pad.UP, if (active && dy < -t) 1f else 0f)
                mixer.touch(Pad.DOWN, if (active && dy > t) 1f else 0f)
            }
        }
    }
}

/** Football preset. Positions are fractions of the screen; radius is a fraction of its height. */
fun footballLayout(width: Float, height: Float, scale: Float, leftHanded: Boolean, offsets: Map<String, Pair<Float, Float>>): List<Control> {
    fun c(id: String, kind: Kind, pad: Pad?, fx: Float, fy: Float, r: Float): Control {
        val mirrored = if (leftHanded && id !in setOf("L1", "L2", "R1", "R2", "SELECT", "START")) 1f - fx else fx
        val offset = offsets[id] ?: (0f to 0f)
        return Control(id, kind, pad, (mirrored + offset.first) * width, (fy + offset.second) * height, r * height * scale)
    }
    // Face buttons keep their diamond shape when mirrored, so they are placed around one centre.
    val faceX = if (leftHanded) 0.14f else 0.86f
    val dx = 0.115f * height * scale / width
    fun face(id: String, pad: Pad, x: Float, y: Float): Control {
        val offset = offsets[id] ?: (0f to 0f)
        return Control(id, Kind.BUTTON, pad, (x + offset.first) * width, (y + offset.second) * height, 0.075f * height * scale)
    }
    return listOf(
        c("STICK", Kind.STICK, null, 0.14f, 0.70f, 0.17f),
        c("DPAD", Kind.DPAD, null, 0.27f, 0.42f, 0.12f),
        face("CROSS", Pad.CROSS, faceX, 0.82f),
        face("TRIANGLE", Pad.TRIANGLE, faceX, 0.56f),
        face("SQUARE", Pad.SQUARE, faceX - dx, 0.69f),
        face("CIRCLE", Pad.CIRCLE, faceX + dx, 0.69f),
        c("L2", Kind.BUTTON, Pad.L2, 0.07f, 0.09f, 0.075f),
        c("L1", Kind.BUTTON, Pad.L1, 0.07f, 0.26f, 0.075f),
        c("R2", Kind.BUTTON, Pad.R2, 0.93f, 0.09f, 0.075f),
        c("R1", Kind.BUTTON, Pad.R1, 0.93f, 0.26f, 0.075f),
        c("SELECT", Kind.BUTTON, Pad.SELECT, 0.42f, 0.92f, 0.055f),
        c("START", Kind.BUTTON, Pad.START, 0.58f, 0.92f, 0.055f),
    )
}
