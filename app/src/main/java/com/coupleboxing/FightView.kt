package com.coupleboxing

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import kotlin.math.max

/**
 * Local-first combat view.
 * Protocol:
 *   HIT|damage
 *   SPECIAL|damage
 *   DEFEND_ON
 *   DEFEND_OFF
 *   RESET
 */
class FightView(
    context: Context,
    private val host: Boolean,
    private val send: (String) -> Unit
) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var myHp = 100
    private var enemyHp = 100
    private var myAction = "آماده"
    private var enemyAction = "آماده"
    private var defending = false
    private var specialReady = true
    private var specialAt = 0L
    private var roundOver = false
    private val bg = Paint().apply { color = Color.rgb(10, 17, 43) }

    fun receive(line: String) {
        val p = line.trim().split("|")
        when (p.firstOrNull()) {
            "HIT", "SPECIAL" -> {
                val damage = p.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 30) ?: 0
                if (!roundOver && damage > 0) {
                    if (!defending) myHp = max(0, myHp - damage)
                    myAction = if (defending) "دفاع موفق!" else if (p[0] == "SPECIAL") "ضربه ویژه خوردی!" else "ضربه خوردی!"
                    if (myHp == 0) roundOver = true
                }
            }
            "DEFEND_ON" -> enemyAction = "در حال دفاع"
            "DEFEND_OFF" -> enemyAction = "آماده"
            "RESET" -> {
                myHp = 100; enemyHp = 100; roundOver = false
                myAction = "آماده"; enemyAction = "آماده"
            }
        }
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val w = width.toFloat()
        val h = height.toFloat()
        c.drawRect(0f, 0f, w, h, bg)
        paint.color = Color.rgb(30, 48, 96)
        c.drawRoundRect(w*.035f, h*.13f, w*.965f, h*.91f, 28f, 28f, paint)
        paint.color = Color.rgb(190, 45, 65)
        paint.strokeWidth = h*.012f
        paint.style = Paint.Style.STROKE
        for (i in 0..2) c.drawLine(0f, h*(.60f+i*.09f), w, h*(.60f+i*.09f), paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
        paint.textSize = h*.055f
        c.drawText("مشت‌زنی دونفره", w*.5f, h*.075f, paint)
        paint.textSize = h*.032f
        c.drawText(if (host) "بازیکن ۱" else "بازیکن ۲", w*.25f, h*.12f, paint)
        c.drawText(if (host) "بازیکن ۲" else "بازیکن ۱", w*.75f, h*.12f, paint)
        drawBar(c, w*.06f, h*.17f, w*.38f, myHp, Color.rgb(229,57,53), "سلامتی شما")
        drawBar(c, w*.56f, h*.17f, w*.38f, enemyHp, Color.rgb(67,160,71), "سلامتی حریف")
        drawFighter(c, w*.28f, h*.56f, Color.rgb(210,45,58), true, defending)
        drawFighter(c, w*.72f, h*.56f, Color.rgb(35,110,220), false, enemyAction.contains("دفاع"))
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = h*.034f
        c.drawText(myAction, w*.28f, h*.77f, paint)
        c.drawText(enemyAction, w*.72f, h*.77f, paint)
        drawButton(c, w*.055f, h*.83f, w*.32f, h*.97f, "مشت", Color.rgb(198,45,55))
        drawButton(c, w*.385f, h*.83f, w*.615f, h*.97f, if (defending) "دفاع فعال" else "دفاع", Color.rgb(35,105,205))
        drawButton(c, w*.68f, h*.83f, w*.945f, h*.97f, if (specialReady) "ضربه ویژه" else "در حال شارژ", Color.rgb(230,130,20))
        if (roundOver) {
            paint.color = 0xdd050914.toInt()
            c.drawRoundRect(w*.22f,h*.34f,w*.78f,h*.63f,24f,24f,paint)
            paint.color = Color.WHITE
            paint.textSize = h*.075f
            c.drawText(if (myHp == 0) "شما باختید!" else "شما برنده شدید!", w*.5f, h*.46f, paint)
            paint.textSize = h*.035f
            c.drawText("برای شروع دوباره لمس کنید", w*.5f, h*.55f, paint)
        }
        paint.textAlign = Paint.Align.LEFT
    }

    private fun drawBar(c: Canvas, x: Float, y: Float, w: Float, hp: Int, color: Int, label: String) {
        paint.color = Color.DKGRAY
        c.drawRoundRect(x, y, x+w, y+height*.035f, 12f, 12f, paint)
        paint.color = color
        c.drawRoundRect(x, y, x+w*hp/100f, y+height*.035f, 12f, 12f, paint)
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.LEFT
        paint.textSize = height*.027f
        c.drawText("$label  $hp", x, y-height*.012f, paint)
    }

    private fun drawFighter(c: Canvas, x: Float, y: Float, color: Int, left: Boolean, guard: Boolean) {
        paint.color = color
        c.drawRoundRect(x-width*.065f, y-height*.08f, x+width*.065f, y+height*.16f, 22f, 22f, paint)
        paint.color = Color.rgb(255, 211, 177)
        c.drawCircle(x, y-height*.16f, width*.052f, paint)
        paint.color = Color.rgb(45, 30, 25)
        c.drawArc(x-width*.05f,y-height*.215f,x+width*.05f,y-height*.12f,180f,180f,false,paint)
        paint.color = color
        val gloveY = if (guard) y-height*.20f else y-height*.07f
        c.drawCircle(x+(if(left) 1 else -1)*width*.09f, gloveY, width*.043f, paint)
        c.drawCircle(x+(if(left) -1 else 1)*width*.08f, y+height*.015f, width*.043f, paint)
    }

    private fun drawButton(c: Canvas, l: Float, t: Float, r: Float, b: Float, label: String, color: Int) {
        paint.color = color
        c.drawRoundRect(l,t,r,b,22f,22f,paint)
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = height*.038f
        c.drawText(label,(l+r)/2,(t+b)/2+height*.013f,paint)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val x = e.x
        val y = e.y
        if (roundOver && e.action == MotionEvent.ACTION_DOWN) {
            myHp = 100; enemyHp = 100; roundOver = false
            myAction = "آماده"; enemyAction = "آماده"
            send("RESET")
            invalidate()
            return true
        }
        if (e.action == MotionEvent.ACTION_DOWN && y >= height*.80f && !roundOver) {
            when {
                x < width*.35f -> {
                    val damage = 8
                    if (!enemyAction.contains("دفاع")) enemyHp = max(0, enemyHp-damage)
                    myAction = if (enemyAction.contains("دفاع")) "حریف دفاع کرد!" else "مشت زدی!"
                    send("HIT|$damage")
                    if (enemyHp == 0) roundOver = true
                }
                x < width*.65f -> {
                    defending = true
                    myAction = "دفاع"
                    send("DEFEND_ON")
                }
                else -> {
                    val now = System.currentTimeMillis()
                    if (specialReady && now-specialAt >= 4000L) {
                        val damage = 18
                        if (!enemyAction.contains("دفاع")) enemyHp = max(0, enemyHp-damage)
                        myAction = if (enemyAction.contains("دفاع")) "ضربه مهار شد!" else "ضربه ویژه!"
                        send("SPECIAL|$damage")
                        specialReady = false
                        specialAt = now
                        postDelayed({ specialReady = true; invalidate() }, 4000L)
                        if (enemyHp == 0) roundOver = true
                    } else myAction = "ضربه ویژه شارژ می‌شود"
                }
            }
            invalidate()
            return true
        }
        if (e.action == MotionEvent.ACTION_UP || e.action == MotionEvent.ACTION_CANCEL) {
            if (defending) {
                defending = false
                send("DEFEND_OFF")
                invalidate()
            }
            return true
        }
        return true
    }
}
