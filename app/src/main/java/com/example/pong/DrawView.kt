package com.example.pong

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import java.util.Locale
import kotlin.math.abs

enum class GameRole { SERVER, CLIENT }

class DrawView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null, defStyle: Int = 0
) : View(context, attrs, defStyle) {

    var role: GameRole = GameRole.SERVER
    @Volatile var isConnected: Boolean = false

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

    @Synchronized
    fun exportServerState(): String {
        if (width == 0 || height == 0) return "0;0.5;0.5;0;0;0;0"
        return String.format(
            Locale.US, "%.4f;%.4f;%.4f;%.5f;%.5f;%d;%d",
            topX / width, bX / width, bY / height,
            vX / width, vY / height, topScore, botScore
        )
    }

    @Synchronized
    fun importServerState(data: String) {
        if (width == 0 || height == 0) return
        val p = data.split(";")
        if (p.size < 7) return
        try {
            topX = p[0].toFloat() * width
            bX = p[1].toFloat() * width
            bY = p[2].toFloat() * height
            vX = p[3].toFloat() * width
            vY = p[4].toFloat() * height
            topScore = p[5].toInt()
            botScore = p[6].toInt()
        } catch (_: NumberFormatException) {}
    }

    @Synchronized
    fun exportClientPaddle(): String {
        if (width == 0) return "0.5"
        return String.format(Locale.US, "%.4f", botX / width)
    }

    @Synchronized
    fun importClientPaddle(data: String) {
        if (width == 0) return
        data.toFloatOrNull()?.let { botX = it * width }
    }

    @Synchronized
    private fun updatePhysics() {
        if (!isConnected) return

        if (role == GameRole.SERVER) {
            vX += if (vX > 0) 0.05f else -0.05f
            vY += if (vY > 0) 0.05f else -0.05f
            bX += vX
            bY += vY

            if (bX - r < 0f || bX + r > width) vX = -vX

            val topY = 80f
            val botY = height - 80f - pH

            if (bY - r <= topY + pH && bY >= topY && bX in topX..(topX + pW)) vY = abs(vY)
            if (bY + r >= botY && bY <= botY + pH && bX in botX..(botX + pW)) vY = -abs(vY)

            if (bY < 0f) { botScore++; resetBall() }
            if (bY > height) { topScore++; resetBall() }
        } else {
            bX += vX
            bY += vY
            if (bX - r < 0f || bX + r > width) vX = -vX
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        updatePhysics()

        val topY = 80f
        val botY = height - 80f - pH

        paint.color = Color.BLUE
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)

        paint.color = Color.WHITE
        paint.textSize = 80f
        canvas.drawText("$topScore", width / 2f - 20f, height / 2f - 40f, paint)
        canvas.drawText("$botScore", width / 2f - 20f, height / 2f + 100f, paint)

        synchronized(this) {
            canvas.drawRect(topX, topY, topX + pW, topY + pH, paint)
            canvas.drawRect(botX, botY, botX + pW, botY + pH, paint)
            paint.color = Color.RED
            canvas.drawCircle(bX, bY, r, paint)
        }

        if (!isConnected) {
            paint.color = Color.YELLOW
            paint.textSize = 50f
            paint.textAlign = Paint.Align.CENTER
            val msg = if (role == GameRole.SERVER) {
                "Czekam na przeciwnika"
            } else {
                "Łączenie z serwerem"
            }
            canvas.drawText(msg, width / 2f, height / 2f + 20f, paint)
            paint.textAlign = Paint.Align.LEFT
        }

        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        synchronized(this) {
            if (role == GameRole.SERVER) {
                topX = (x - pW / 2f).coerceIn(0f, width - pW)
            } else {
                botX = (x - pW / 2f).coerceIn(0f, width - pW)
            }
        }
        return true
    }
}