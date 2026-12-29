package com.we49.android

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View

/** Plain View: no recomposition while playing. In edit mode controls are dragged, not pressed. */
@SuppressLint("ViewConstructor")
class PadView(context: Context, private val settings: Settings, mixer: InputMixer, private val editMode: Boolean) : View(context) {
    private val tracker = TouchTracker(mixer).apply { deadzone = settings.deadzone; curve = settings.curve }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private var dragged: String? = null
    private var lastX = 0f
    private var lastY = 0f

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = relayout()

    private fun relayout() {
        tracker.cancel()
        tracker.controls = footballLayout(width.toFloat(), height.toFloat(), settings.buttonScale, settings.leftHanded, settings.offsets())
        invalidate()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (editMode) return edit(event)
        val i = event.actionIndex
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN ->
                tracker.down(event.getPointerId(i), event.getX(i), event.getY(i))
            MotionEvent.ACTION_MOVE ->
                for (p in 0 until event.pointerCount) tracker.move(event.getPointerId(p), event.getX(p), event.getY(p))
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> tracker.up(event.getPointerId(i))
            MotionEvent.ACTION_CANCEL -> tracker.cancel()
        }
        invalidate()
        return true
    }

    private fun edit(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> dragged = tracker.controls
                .minByOrNull { (it.x - event.x) * (it.x - event.x) + (it.y - event.y) * (it.y - event.y) }?.id
            MotionEvent.ACTION_MOVE -> dragged?.let {
                settings.moveControl(it, (event.x - lastX) / width, (event.y - lastY) / height)
                relayout()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> dragged = null
        }
        lastX = event.x
        lastY = event.y
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val alpha = (settings.opacity * 255).toInt()
        for (c in tracker.controls) {
            paint.style = Paint.Style.FILL
            paint.color = if (tracker.isActive(c)) 0xFFE61C24.toInt() else 0xFF121212.toInt()
            paint.alpha = alpha
            canvas.drawCircle(c.x, c.y, c.radius, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f
            paint.color = 0xFF00D2FF.toInt()
            paint.alpha = alpha
            canvas.drawCircle(c.x, c.y, c.radius, paint)
            paint.style = Paint.Style.FILL
            paint.color = -1
            paint.alpha = alpha
            paint.textSize = c.radius * 0.6f
            val label = when (c.id) {
                "CROSS" -> "✕"; "CIRCLE" -> "○"; "SQUARE" -> "□"; "TRIANGLE" -> "△"
                "STICK" -> "L"; "DPAD" -> "✚"; else -> c.id
            }
            if (label.length > 3) paint.textSize = c.radius * 0.45f
            canvas.drawText(label, c.x, c.y + paint.textSize / 3, paint)
        }
    }
}
