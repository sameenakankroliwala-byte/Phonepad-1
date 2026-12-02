package com.phonepad

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import kotlin.math.*

class GamepadView(ctx: Context) : View(ctx) {
    // Buttons: 0 A,1 B,2 X,3 Y,4 L1,5 R1,6 L2,7 R2,8 Select,9 Start; 100-103 dpad U,R,D,L
    private class Btn(val id: Int, val label: String, var cx: Float = 0f, var cy: Float = 0f, var r: Float = 0f)
    private val btns = listOf(
        Btn(0, "A"), Btn(1, "B"), Btn(2, "X"), Btn(3, "Y"),
        Btn(4, "L1"), Btn(5, "R1"), Btn(6, "L2"), Btn(7, "R2"),
        Btn(8, "SEL"), Btn(9, "START"),
        Btn(100, "▲"), Btn(101, "▶"), Btn(102, "▼"), Btn(103, "◀")
    )
    private var lc = PointF(); private var rc = PointF(); private var sr = 0f
    private var lPtr = -1; private var rPtr = -1
    private var lx = 0f; private var ly = 0f; private var rx = 0f; private var ry = 0f
    private val down = HashSet<Int>()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    /** axes -127..127 (lx,ly,rx,ry), hat 0-8, buttons bitmask(12 bits) */
    var onState: ((Int, Int, Int, Int, Int, Int) -> Unit)? = null

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        val u = h / 100f
        sr = 20 * u
        lc.set(w * 0.16f, h * 0.62f); rc.set(w * 0.66f, h * 0.74f)
        fun s(id: Int, x: Float, y: Float, r: Float) = btns.first { it.id == id }.apply { cx = x; cy = y; this.r = r }
        val fx = w * 0.86f; val fy = h * 0.58f; val d = 15 * u; val br = 9 * u
        s(0, fx, fy + d, br); s(1, fx + d, fy, br); s(2, fx - d, fy, br); s(3, fx, fy - d, br)
        s(4, w * 0.08f, 9 * u, 8 * u); s(6, w * 0.20f, 9 * u, 8 * u)
        s(5, w * 0.92f, 9 * u, 8 * u); s(7, w * 0.80f, 9 * u, 8 * u)
        s(8, w * 0.44f, 12 * u, 6 * u); s(9, w * 0.56f, 12 * u, 6 * u)
        val dx = w * 0.40f; val dy = h * 0.76f; val dd = 12 * u; val dr = 8 * u
        s(100, dx, dy - dd, dr); s(102, dx, dy + dd, dr); s(103, dx - dd, dy, dr); s(101, dx + dd, dy, dr)
    }

    override fun onDraw(c: Canvas) {
        c.drawColor(Color.rgb(18, 18, 24))
        p.style = Paint.Style.FILL
        for ((ctr, ax, ay) in listOf(Triple(lc, lx, ly), Triple(rc, rx, ry))) {
            p.color = Color.argb(70, 255, 255, 255); c.drawCircle(ctr.x, ctr.y, sr, p)
            p.color = Color.argb(200, 90, 160, 255); c.drawCircle(ctr.x + ax * sr, ctr.y + ay * sr, sr * 0.45f, p)
        }
        p.textAlign = Paint.Align.CENTER
        for (b in btns) {
            p.color = if (b.id in down) Color.rgb(90, 160, 255) else Color.argb(90, 255, 255, 255)
            c.drawCircle(b.cx, b.cy, b.r, p)
            p.color = Color.WHITE; p.textSize = b.r * 0.8f
            c.drawText(b.label, b.cx, b.cy + b.r * 0.28f, p)
        }
    }

    private fun stick(ptr: Int, x: Float, y: Float, ctr: PointF): Pair<Float, Float> {
        var dx = (x - ctr.x) / sr; var dy = (y - ctr.y) / sr
        val m = hypot(dx, dy); if (m > 1f) { dx /= m; dy /= m }
        return dx to dy
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val act = e.actionMasked; val idx = e.actionIndex
        if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_POINTER_DOWN) {
            val id = e.getPointerId(idx); val x = e.getX(idx); val y = e.getY(idx)
            if (hypot(x - lc.x, y - lc.y) < sr * 1.6f && lPtr < 0) lPtr = id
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
                lPtr -> stick(id, x, y, lc).let { lx = it.first; ly = it.second }
                rPtr -> stick(id, x, y, rc).let { rx = it.first; ry = it.second }
                else -> btns.forEach { if (hypot(x - it.cx, y - it.cy) < it.r * 1.3f) down.add(it.id) }
            }
        }
        if (ending) { lx = 0f; ly = 0f; rx = 0f; ry = 0f }
        push(); invalidate()
        return true
    }

    private fun push() {
        val u = 100 in down; val r = 101 in down; val d = 102 in down; val l = 103 in down
        val hat = when {
            u && r -> 1; r && d -> 3; d && l -> 5; l && u -> 7
            u -> 0; r -> 2; d -> 4; l -> 6; else -> 8
        }
        var mask = 0
        for (i in 0..9) if (i in down) mask = mask or (1 shl i)
        fun a(v: Float) = (v * 127).roundToInt().coerceIn(-127, 127)
        onState?.invoke(a(lx), a(ly), a(rx), a(ry), hat, mask)
    }
}
