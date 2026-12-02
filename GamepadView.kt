package com.phonepad

import android.content.Context
import android.graphics.*
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.MotionEvent
import android.view.View
import kotlin.math.*

class GamepadView(ctx: Context) : View(ctx) {
    // 0 A(Jump) 1 B 2 X 3 Y 4 L1 5 R1 6 L2 7 R2 8 Select 9 Start 10 L3(Sprint) 11 R3 | 100-103 dpad | 200 theme
    private class Btn(val id: Int, val label: String, val hint: String = "", var cx: Float = 0f, var cy: Float = 0f, var r: Float = 0f)
    private val btns = listOf(
        Btn(0, "A", "Jump"), Btn(1, "B"), Btn(2, "X"), Btn(3, "Y"),
        Btn(4, "L1"), Btn(5, "R1"), Btn(6, "L2"), Btn(7, "R2"),
        Btn(8, "SEL"), Btn(9, "START"), Btn(10, "L3", "Sprint"), Btn(11, "R3", "Camera"),
        Btn(100, "▲"), Btn(101, "▶"), Btn(102, "▼"), Btn(103, "◀"),
        Btn(200, "🎨")
    )
    private var lc = PointF(); private var rc = PointF(); private var sr = 0f
    private var lPtr = -1; private var rPtr = -1
    private var lx = 0f; private var ly = 0f; private var rx = 0f; private var ry = 0f
    private val down = HashSet<Int>()
    private var prevDown: Set<Int> = emptySet()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val vib = ctx.getSystemService(Vibrator::class.java)
    private var theme = 0
    private var showCover = true
    private val hues = floatArrayOf(220f, 280f, 150f, 20f)

    var onState: ((Int, Int, Int, Int, Int, Int) -> Unit)? = null

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val u = h / 100f
        sr = 20 * u
        lc.set(w * 0.16f, h * 0.64f); rc.set(w * 0.66f, h * 0.74f)
        fun s(id: Int, x: Float, y: Float, r: Float) = btns.first { it.id == id }.apply { cx = x; cy = y; this.r = r }
        val fx = w * 0.86f; val fy = h * 0.56f; val d = 15 * u; val br = 10 * u
        s(0, fx, fy + d, br); s(1, fx + d, fy, br); s(2, fx - d, fy, br); s(3, fx, fy - d, br)
        s(4, w * 0.08f, 9 * u, 8 * u); s(6, w * 0.20f, 9 * u, 8 * u)
        s(5, w * 0.92f, 9 * u, 8 * u); s(7, w * 0.80f, 9 * u, 8 * u)
        s(8, w * 0.44f, 12 * u, 6 * u); s(9, w * 0.56f, 12 * u, 6 * u)
        s(200, w * 0.50f, 30 * u, 6 * u)
        s(10, w * 0.16f, 31 * u, 7 * u); s(11, w * 0.66f, 43 * u, 7 * u)
        val dx = w * 0.40f; val dy = h * 0.76f; val dd = 12 * u; val dr = 8 * u
        s(100, dx, dy - dd, dr); s(102, dx, dy + dd, dr); s(103, dx - dd, dy, dr); s(101, dx + dd, dy, dr)
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        val t = System.currentTimeMillis()
        val hue = (hues[theme] + 30f * sin(t / 3000.0).toFloat() + 360f) % 360f
        val c1 = Color.HSVToColor(floatArrayOf(hue, 0.7f, 0.24f))
        val c2 = Color.HSVToColor(floatArrayOf((hue + 50f) % 360f, 0.8f, 0.09f))
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, 0f, w, h, c1, c2, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p); p.shader = null
        for (i in 0 until 18) {
            val x = ((i * 37 % 100) / 100f * w + t * 0.015f * (1 + i % 3)) % w
            val y = (i * 61 % 100) / 100f * h + 18f * sin(t / 1000.0 + i).toFloat()
            p.color = Color.HSVToColor(55, floatArrayOf((hue + i * 12f) % 360f, 0.5f, 1f))
            c.drawCircle(x, y, h / 100f * (1 + i % 4), p)
        }
        if (showCover) { drawCover(c, t, hue); postInvalidateOnAnimation(); return }
        for ((ctr, ax, ay) in listOf(Triple(lc, lx, ly), Triple(rc, rx, ry))) {
            p.color = Color.argb(60, 255, 255, 255); c.drawCircle(ctr.x, ctr.y, sr, p)
            p.color = Color.argb(210, 120, 180, 255); c.drawCircle(ctr.x + ax * sr, ctr.y + ay * sr, sr * 0.45f, p)
        }
        p.textAlign = Paint.Align.CENTER
        for (b in btns) {
            p.color = if (b.id in down) Color.rgb(110, 180, 255) else Color.argb(90, 255, 255, 255)
            c.drawCircle(b.cx, b.cy, b.r, p)
            p.color = Color.WHITE; p.textSize = b.r * 0.8f
            c.drawText(b.label, b.cx, b.cy + b.r * 0.28f, p)
            if (b.hint.isNotEmpty()) {
                p.color = Color.argb(200, 255, 255, 255); p.textSize = b.r * 0.5f
                c.drawText(b.hint, b.cx, b.cy + b.r + b.r * 0.6f, p)
            }
        }
        postInvalidateOnAnimation()
    }


    private fun drawCover(c: Canvas, t: Long, hue: Float) {
        val w = width.toFloat(); val u = height / 100f
        val cx = w / 2; val cy = 34 * u + 1.5f * u * sin(t / 600.0).toFloat()
        p.style = Paint.Style.FILL
        p.color = Color.argb(235, 255, 255, 255)
        c.drawRoundRect(RectF(cx - 30 * u, cy - 13 * u, cx + 30 * u, cy + 13 * u), 13 * u, 13 * u, p)
        c.drawCircle(cx - 24 * u, cy + 14 * u, 10 * u, p); c.drawCircle(cx + 24 * u, cy + 14 * u, 10 * u, p)
        p.color = Color.HSVToColor(floatArrayOf(hue, 0.8f, 0.35f))
        val dx = cx - 18 * u
        c.drawRoundRect(RectF(dx - 5 * u, cy - 1.7f * u, dx + 5 * u, cy + 1.7f * u), u, u, p)
        c.drawRoundRect(RectF(dx - 1.7f * u, cy - 5 * u, dx + 1.7f * u, cy + 5 * u), u, u, p)
        val bx = cx + 18 * u
        for ((ox, oy) in listOf(0f to -4f, 4f to 0f, 0f to 4f, -4f to 0f)) c.drawCircle(bx + ox * u, cy + oy * u, 1.8f * u, p)
        c.drawCircle(cx - 8 * u, cy + 6 * u, 3.5f * u, p); c.drawCircle(cx + 8 * u, cy + 6 * u, 3.5f * u, p)
        p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.DEFAULT_BOLD; p.color = Color.WHITE; p.textSize = 11 * u
        c.drawText("PhonePad", w / 2, 66 * u, p)
        p.typeface = Typeface.DEFAULT; p.textSize = 4.2f * u; p.color = Color.argb(210, 255, 255, 255)
        c.drawText("Turn your phone into a TV gamepad", w / 2, 74 * u, p)
        p.textSize = 5 * u; p.color = Color.argb((150 + 100 * sin(t / 400.0)).toInt(), 255, 255, 255)
        c.drawText("TAP TO START", w / 2, 83 * u, p)
    }

    private fun stick(x: Float, y: Float, ctr: PointF): Pair<Float, Float> {
        var dx = (x - ctr.x) / sr; var dy = (y - ctr.y) / sr
        val m = hypot(dx, dy); if (m > 1f) { dx /= m; dy /= m }
        return dx to dy
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (showCover) { if (e.actionMasked == MotionEvent.ACTION_DOWN) showCover = false; return true }
        val act = e.actionMasked; val idx = e.actionIndex
        if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_POINTER_DOWN) {
            val id = e.getPointerId(idx); val x = e.getX(idx); val y = e.getY(idx)
            val tb = btns.first { it.id == 200 }
            if (hypot(x - tb.cx, y - tb.cy) < tb.r * 1.3f) theme = (theme + 1) % hues.size
            else if (hypot(x - lc.x, y - lc.y) < sr * 1.6f && lPtr < 0) lPtr = id
            else if (hypot(x - rc.x, y - rc.y) < sr * 1.6f && rPtr < 0) rPtr = id
        }
        if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_POINTER_UP || act == MotionEvent.ACTION_CANCEL) {
            val id = e.getPointerId(idx)
            if (act == MotionEvent.ACTION_CANCEL || act == MotionEvent.ACTION_UP) { lPtr = -1; rPtr = -1 }
            if (id == lPtr) { lPtr = -1; lx = 0f; ly = 0f }
            if (id == rPtr) { rPtr = -1; rx = 0f; ry = 0f }
        }
        down.clear()
        val ending = act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL
        for (i in 0 until e.pointerCount) {
            if (ending || (act == MotionEvent.ACTION_POINTER_UP && i == idx)) continue
            val id = e.getPointerId(i); val x = e.getX(i); val y = e.getY(i)
            when (id) {
                lPtr -> stick(x, y, lc).let { lx = it.first; ly = it.second }
                rPtr -> stick(x, y, rc).let { rx = it.first; ry = it.second }
                else -> btns.forEach { if (hypot(x - it.cx, y - it.cy) < it.r * 1.3f) down.add(it.id) }
            }
        }
        if (ending) { lx = 0f; ly = 0f; rx = 0f; ry = 0f }
        push()
        return true
    }

    private fun push() {
        if (down.any { it !in prevDown && it != 200 }) {
            try { vib?.vibrate(VibrationEffect.createOneShot(14, 90)) } catch (_: Exception) {}
        }
        prevDown = HashSet(down)
        val u = 100 in down; val r = 101 in down; val d = 102 in down; val l = 103 in down
        val hat = when {
            u && r -> 1; r && d -> 3; d && l -> 5; l && u -> 7
            u -> 0; r -> 2; d -> 4; l -> 6; else -> 8
        }
        var mask = 0
        for (i in 0..11) if (i in down) mask = mask or (1 shl i)
        fun a(v: Float) = (v * 127).roundToInt().coerceIn(-127, 127)
        onState?.invoke(a(lx), a(ly), a(rx), a(ry), hat, mask)
    }
}
