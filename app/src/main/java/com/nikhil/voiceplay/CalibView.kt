package com.nikhil.voiceplay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View

/** Full-screen translucent layer. The user touches the real position of each game control. */
class CalibView(
    ctx: Context,
    private val onPick: (String, Float, Float) -> Unit,
    private val onClose: () -> Unit
) : View(ctx) {

    private var index = 0
    private val items = Store.items
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val loc = IntArray(2)
    private val prevR = RectF()
    private val skipR = RectF()
    private val closeR = RectF()
    private val d = resources.displayMetrics.density

    override fun onDraw(c: Canvas) {
        c.drawColor(0x99000000.toInt())
        getLocationOnScreen(loc)
        val w = width.toFloat()
        val h = height.toFloat()

        // saved points
        paint.textAlign = Paint.Align.LEFT
        paint.textSize = 12f * d
        for ((i, it) in items.withIndex()) {
            val pt = Store.get(context, it.id) ?: continue
            val x = pt.x - loc[0]
            val y = pt.y - loc[1]
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f * d
            paint.color = if (i == index) 0xFFFFEB3B.toInt() else 0xFF4CAF50.toInt()
            c.drawCircle(x, y, 20f * d, paint)
            paint.style = Paint.Style.FILL
            c.drawText(it.id, x + 24f * d, y + 4f * d, paint)
        }

        // header
        val cur = items[index.coerceIn(0, items.size - 1)]
        paint.style = Paint.Style.FILL
        paint.color = 0xFFFFFFFF.toInt()
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 20f * d
        c.drawText("Step " + (index + 1) + "/" + items.size + ":  " + cur.title, w / 2f, 40f * d, paint)
        paint.textSize = 14f * d
        c.drawText(cur.hint, w / 2f, 64f * d, paint)
        c.drawText("Touch the exact spot on screen. Use SKIP if the control is not needed.", w / 2f, 86f * d, paint)

        // buttons
        val bw = 110f * d
        val bh = 44f * d
        val top = h - bh - 16f * d
        prevR.set(w / 2f - bw * 1.7f, top, w / 2f - bw * 0.7f, top + bh)
        skipR.set(w / 2f - bw / 2f, top, w / 2f + bw / 2f, top + bh)
        closeR.set(w / 2f + bw * 0.7f, top, w / 2f + bw * 1.7f, top + bh)
        drawBtn(c, prevR, "BACK")
        drawBtn(c, skipR, "SKIP")
        drawBtn(c, closeR, "CLOSE")
    }

    private fun drawBtn(c: Canvas, r: RectF, label: String) {
        paint.style = Paint.Style.FILL
        paint.color = 0xDD333333.toInt()
        c.drawRoundRect(r, 10f * d, 10f * d, paint)
        paint.color = 0xFFFFFFFF.toInt()
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 15f * d
        c.drawText(label, r.centerX(), r.centerY() + 5f * d, paint)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_UP) {
            val lx = e.x
            val ly = e.y
            when {
                prevR.contains(lx, ly) -> {
                    index = (index - 1).coerceAtLeast(0)
                    invalidate()
                }
                skipR.contains(lx, ly) -> next()
                closeR.contains(lx, ly) -> onClose()
                else -> {
                    onPick(items[index].id, e.rawX, e.rawY)
                    next()
                }
            }
        }
        return true
    }

    private fun next() {
        index++
        if (index >= items.size) {
            onClose()
        } else {
            invalidate()
        }
    }
}
