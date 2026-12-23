package com.coupleboxing

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.max

/** Two-player boxing screen. Network protocol remains HIT|damage, SPECIAL|damage,
 * DEFEND_ON, DEFEND_OFF and RESET for compatibility with the current peer build.
 */
class FightView(context: Context, private val host: Boolean, private val send: (String) -> Unit) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var myHp = 100
    private var enemyHp = 100
    private var myAction = "آماده"
    private var enemyAction = "آماده"
    private var defending = false
    private var enemyDefending = false
    private var specialReady = true
    private var specialAt = 0L
    private var roundOver = false
    private var myPunch = 0f
    private var enemyPunch = 0f
    private var myHurt = 0f
    private var enemyHurt = 0f
    private var impact = 0f
    private var impactX = 0f
    private var impactY = 0f
    private var impactLabel = ""
    private var impactColor = Color.YELLOW
    private var shake = 0f
    private val bg = Paint().apply { color = Color.rgb(9, 13, 29) }

    private fun animate(property: (Float) -> Unit) {
        ValueAnimator.ofFloat(1f, 0f).apply {
            duration = 360
            interpolator = DecelerateInterpolator()
            addUpdateListener { property(it.animatedValue as Float); invalidate() }
            start()
        }
    }

    private fun punch(isMine: Boolean, special: Boolean = false) {
        if (isMine) animate { myPunch = it } else animate { enemyPunch = it }
        impactLabel = if (special) "ضربه ویژه!" else "ضربه!"
        impactColor = if (special) Color.rgb(255, 190, 40) else Color.WHITE
        impactX = width * .50f
        impactY = height * .48f
        animate { impact = it; shake = it }
        performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
    }

    private fun hurt(isMine: Boolean, blocked: Boolean = false) {
        if (!blocked) {
            if (isMine) animate { myHurt = it } else animate { enemyHurt = it }
            impactLabel = if (blocked) "صد شد!" else "ضربه خورد!"
            impactColor = if (blocked) Color.CYAN else Color.rgb(255, 75, 65)
            impactX = if (isMine) width * .28f else width * .72f
            impactY = height * .39f
            animate { impact = it; shake = it }
            performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
        } else {
            impactLabel = "دفاع موفق!"
            impactColor = Color.CYAN
            impactX = if (isMine) width * .28f else width * .72f
            impactY = height * .39f
            animate { impact = it }
        }
    }

    fun receive(line: String) {
        val parts = line.trim().split("|")
        when (parts.firstOrNull()) {
            "HIT", "SPECIAL" -> {
                val damage = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 30) ?: 0
                if (!roundOver && damage > 0) {
                    if (defending) {
                        myAction = "دفاع موفق!"
                        hurt(true, true)
                    } else {
                        myHp = max(0, myHp - damage)
                        myAction = if (parts[0] == "SPECIAL") "ضربه ویژه خوردی! -$damage" else "ضربه خوردی! -$damage"
                        hurt(true)
                    }
                    if (myHp == 0) roundOver = true
                }
            }
            "DEFEND_ON" -> { enemyDefending = true; enemyAction = "در حال دفاع" }
            "DEFEND_OFF" -> { enemyDefending = false; enemyAction = "آماده" }
            "RESET" -> resetRound(false)
        }
        invalidate()
    }

    private fun resetRound(notify: Boolean) {
        myHp = 100; enemyHp = 100; roundOver = false
        myAction = "آماده"; enemyAction = "آماده"
        defending = false; enemyDefending = false
        specialReady = true; specialAt = 0L
        myPunch = 0f; enemyPunch = 0f; myHurt = 0f; enemyHurt = 0f; impact = 0f
        if (notify) send("RESET")
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val w = width.toFloat(); val h = height.toFloat()
        val save = c.save()
        if (shake > 0f) c.translate((Math.random().toFloat() - .5f) * w * .012f * shake, (Math.random().toFloat() - .5f) * h * .012f * shake)
        c.drawRect(0f, 0f, w, h, bg)
        p.color = Color.rgb(27, 38, 70)
        c.drawRoundRect(w*.025f,h*.12f,w*.975f,h*.80f,28f,28f,p)
        p.color = Color.rgb(170,40,58); p.strokeWidth = h*.008f; p.style = Paint.Style.STROKE
        for (i in 0..2) c.drawLine(0f,h*(.59f+i*.075f),w,h*(.59f+i*.075f),p)
        p.style = Paint.Style.FILL
        p.color = Color.WHITE; p.textAlign = Paint.Align.CENTER
        p.typeface = Typeface.create("sans-serif-black",Typeface.BOLD)
        p.textSize = h*.052f; c.drawText("مشت‌زنی دونفره",w*.5f,h*.065f,p)
        p.textSize = h*.029f
        c.drawText(if(host) "بازیکن ۱ - شما" else "بازیکن ۲ - شما",w*.25f,h*.105f,p)
        c.drawText(if(host) "بازیکن ۲ - حریف" else "بازیکن ۱ - حریف",w*.75f,h*.105f,p)
        drawBar(c,w*.055f,h*.155f,w*.39f,myHp,Color.rgb(230,55,65),"سلامتی شما")
        drawBar(c,w*.555f,h*.155f,w*.39f,enemyHp,Color.rgb(45,190,115),"سلامتی حریف")
        drawFighter(c,w*.28f,h*.53f,Color.rgb(220,48,62),true,defending,myPunch,myHurt)
        drawFighter(c,w*.72f,h*.53f,Color.rgb(38,125,235),false,enemyDefending,enemyPunch,enemyHurt)
        if (impact > 0f) {
            p.color = impactColor; p.textAlign = Paint.Align.CENTER
            p.textSize = h*(.052f + .012f*impact); p.setShadowLayer(10f,0f,0f,impactColor)
            c.drawText(impactLabel,impactX,impactY-h*.10f*impact,p); p.clearShadowLayer()
            if (impactLabel.contains("ضربه")) {
                p.style = Paint.Style.STROKE; p.strokeWidth = h*.008f
                c.drawCircle(impactX,impactY,h*(.035f+.055f*(1f-impact)),p)
                p.style = Paint.Style.FILL
            }
        }
        p.color = Color.WHITE; p.textSize = h*.029f; p.textAlign = Paint.Align.CENTER
        c.drawText(myAction,w*.28f,h*.755f,p); c.drawText(enemyAction,w*.72f,h*.755f,p)
        drawButton(c,w*.045f,h*.82f,w*.32f,h*.975f,"👊  مشت",Color.rgb(190,42,55))
        drawButton(c,w*.385f,h*.82f,w*.615f,h*.975f,if(defending)"دفاع فعال" else "🛡 دفاع",Color.rgb(35,100,200))
        drawButton(c,w*.68f,h*.82f,w*.955f,h*.975f,if(specialReady)"⚡ ضربه ویژه" else "شارژ ویژه...",Color.rgb(210,112,15))
        if (roundOver) {
            p.color = 0xee050914.toInt(); c.drawRoundRect(w*.2f,h*.32f,w*.8f,h*.64f,24f,24f,p)
            p.color = Color.WHITE; p.textSize = h*.07f
            c.drawText(if(myHp==0)"شما باختید!" else "شما برنده شدید!",w*.5f,h*.45f,p)
            p.textSize = h*.033f; c.drawText("برای شروع دوباره لمس کنید",w*.5f,h*.55f,p)
        }
        p.textAlign = Paint.Align.LEFT
        c.restoreToCount(save)
    }

    private fun drawBar(c: Canvas,x:Float,y:Float,w:Float,hp:Int,color:Int,label:String) {
        p.color = Color.DKGRAY; c.drawRoundRect(x,y,x+w,y+height*.032f,12f,12f,p)
        p.color = color; c.drawRoundRect(x,y,x+w*hp/100f,y+height*.032f,12f,12f,p)
        p.color = Color.WHITE; p.textAlign = Paint.Align.LEFT; p.textSize = height*.025f
        c.drawText("$label  $hp%",x,y-height*.012f,p)
    }

    private fun drawFighter(c:Canvas,x:Float,y:Float,color:Int,left:Boolean,guard:Boolean,punch:Float,hurt:Float) {
        val dir = if(left) 1f else -1f
        val recoil = hurt * -dir * width*.055f
        val px = x + recoil
        p.color = color
        c.drawRoundRect(px-width*.066f,y-height*.075f,px+width*.066f,y+height*.16f,22f,22f,p)
        p.color = Color.rgb(255,211,177); c.drawCircle(px,y-height*.16f,width*.052f,p)
        p.color = Color.rgb(45,30,25); c.drawArc(px-width*.05f,y-height*.215f,px+width*.05f,y-height*.12f,180f,180f,false,p)
        p.color = color
        val shoulderX = px + dir*width*.045f
        val shoulderY = y-height*.045f
        val gloveX = if(guard) px+dir*width*.10f else shoulderX+dir*width*(.075f+.19f*punch)
        val gloveY = if(guard) y-height*.20f else shoulderY-height*.035f*punch
        p.strokeWidth = height*.035f; p.strokeCap = Paint.Cap.ROUND
        c.drawLine(shoulderX,shoulderY,gloveX,gloveY,p)
        c.drawCircle(gloveX,gloveY,width*.045f,p)
        val otherX = px-dir*width*.055f
        val otherY = if(guard) y-height*.19f else y+height*.015f
        c.drawLine(px-dir*width*.035f,shoulderY,otherX,otherY,p)
        c.drawCircle(otherX,otherY,width*.04f,p)
        if(hurt>0f) {
            p.color = Color.argb((130*hurt).toInt(),255,255,255)
            c.drawCircle(px,y-height*.08f,width*.10f*hurt,p)
        }
    }

    private fun drawButton(c:Canvas,l:Float,t:Float,r:Float,b:Float,label:String,color:Int) {
        p.color = color; c.drawRoundRect(l,t,r,b,22f,22f,p)
        p.color = Color.WHITE; p.textAlign = Paint.Align.CENTER; p.textSize = height*.036f
        c.drawText(label,(l+r)/2,(t+b)/2+height*.012f,p)
    }

    override fun onTouchEvent(e:MotionEvent):Boolean {
        val x=e.x; val y=e.y
        if(roundOver && e.action==MotionEvent.ACTION_DOWN) { resetRound(true); return true }
        if(e.action==MotionEvent.ACTION_DOWN && y>=height*.80f && !roundOver) {
            when {
                x<width*.35f -> {
                    val damage=8
                    punch(true)
                    if(!enemyDefending) { enemyHp=max(0,enemyHp-damage); hurt(false) }
                    myAction=if(enemyDefending)"ضربه به دفاع حریف خورد!" else "مشت زدی! -$damage"
                    send("HIT|$damage")
                    if(enemyHp==0) roundOver=true
                }
                x<width*.65f -> {
                    if(!defending) { defending=true; myAction="دفاع فعال؛ نگه دار"; send("DEFEND_ON"); invalidate() }
                }
                else -> {
                    val now=SystemClock.elapsedRealtime()
                    if(specialReady && now-specialAt>=4000L) {
                        val damage=18
                        punch(true,true)
                        if(!enemyDefending) { enemyHp=max(0,enemyHp-damage); hurt(false) }
                        myAction=if(enemyDefending)"ضربه ویژه مهار شد!" else "ضربه ویژه! -$damage"
                        send("SPECIAL|$damage")
                        specialReady=false; specialAt=now
                        postDelayed({specialReady=true;invalidate()},4000L)
                        if(enemyHp==0) roundOver=true
                    } else myAction="ضربه ویژه هنوز شارژ نشده"
                }
            }
            invalidate(); return true
        }
        if(e.action==MotionEvent.ACTION_UP || e.action==MotionEvent.ACTION_CANCEL) {
            if(defending) { defending=false; send("DEFEND_OFF"); invalidate() }
            return true
        }
        return true
    }
}
