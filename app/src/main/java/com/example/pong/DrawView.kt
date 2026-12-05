package com.example.pong

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

class DrawView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyle: Int = 0
) : View(context, attrs, defStyle) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var pW = 0f
    private var pH = 30f
    private var topX = 0f
    private var botX = 0f
    private var bX = 0f
    private var bY = 0f
    private var vX = 7f
    private var vY = 7f
    private var r = 25f
    private var topScore = 0
    private var botScore = 0

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        pW = w * 0.25f
        topX = (w - pW) / 2f
        botX = (w - pW) / 2f
        resetBall()
    }

    private fun resetBall() {
        bX = width / 2f
        bY = height / 2f
        vX = if (Math.random() > 0.5) 7f else -7f
        vY = if (Math.random() > 0.5) 7f else -7f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        vX += if (vX > 0) 0.01f else -0.01f
        vY += if (vY > 0) 0.01f else -0.01f
        bX += vX
        bY += vY

        if (bX - r < 0f || bX + r > width) vX = -vX

        val topY = 80f
        val botY = height - 80f - pH

        if (bY - r <= topY + pH && bY >= topY && bX in topX..(topX + pW)) vY = abs(vY)
        if (bY + r >= botY && bY <= botY + pH && bX in botX..(botX + pW)) vY = -abs(vY)

        if (bY < 0f) { botScore++; resetBall() }
        if (bY > height) { topScore++; resetBall() }

        paint.color = Color.BLACK
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)

        paint.color = Color.WHITE
        paint.textSize = 80f
        canvas.drawText("$topScore", width / 2f - 20f, height / 2f - 40f, paint)
        canvas.drawText("$botScore", width / 2f - 20f, height / 2f + 100f, paint)

        canvas.drawRect(topX, topY, topX + pW, topY + pH, paint)
        canvas.drawRect(botX, botY, botX + pW, botY + pH, paint)
        canvas.drawCircle(bX, bY, r, paint)

        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        for (i in 0 until event.pointerCount) {
            val x = event.getX(i)
            val y = event.getY(i)
            if (y < height / 2f) topX = (x - pW / 2f).coerceIn(0f, width - pW)
            else botX = (x - pW / 2f).coerceIn(0f, width - pW)
        }
        return true
    }
}