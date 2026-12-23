package com.coupleboxing

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.util.Base64
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.*

class FightView(context: Context, private val host: Boolean, private val send: (String)->Unit, private val exitGame: ()->Unit): View(context) {
 private val p=Paint(Paint.ANTI_ALIAS_FLAG)
 private val redFace by lazy { decode(MALE) }; private val blueFace by lazy { decode(FEMALE) }
 private var redHp=100; private var blueHp=100
 private var redX=.30f; private var redY=.52f; private var blueX=.70f; private var blueY=.52f
 private var redCrouch=false; private var blueCrouch=false
 private var redGuard=false; private var blueGuard=false
 private var redPunch=0f; private var bluePunch=0f; private var hitFlash=0f
 private var specialReady=true; private var roundOver=false; private var peerLeft=false
 private var joyX=0f; private var joyY=0f; private var joyActive=false; private var lastMove=0L
 private var crouch=false; private var defend=false
 private var impactText=""; private var impactColor=Color.WHITE
 private val localRed get()=host
 private fun decode(s:String):Bitmap { val b=Base64.decode(s,Base64.DEFAULT); return BitmapFactory.decodeByteArray(b,0,b.size) }
 private fun animate(block:(Float)->Unit) { ValueAnimator.ofFloat(1f,0f).apply { duration=320; interpolator=DecelerateInterpolator(); addUpdateListener { block(it.animatedValue as Float); invalidate() }; start() } }
 private fun say(t:String,color:Int=Color.WHITE) { impactText=t; impactColor=color; animate { hitFlash=it } }
 private fun clamp(v:Float,a:Float,b:Float)=v.coerceIn(a,b)
 private fun localX()=if(localRed)redX else blueX
 private fun localY()=if(localRed)redY else blueY
 private fun setLocal(x:Float,y:Float) { if(localRed){redX=x;redY=y}else{blueX=x;blueY=y} }
 private fun remoteX()=if(localRed)blueX else redX
 private fun remoteY()=if(localRed)blueY else redY
 private fun sendMove() { val now=SystemClock.elapsedRealtime(); if(now-lastMove>35){lastMove=now;send("MOVE|"+localX()+"|"+localY()+"|"+(if(crouch)1 else 0))} }
 private fun attack(d:Int,sp:Boolean=false) {
  if(roundOver)return
  if(localRed)animate{redPunch=it}else animate{bluePunch=it}
  val blocked=if(localRed)blueGuard else redGuard
  if(!blocked){if(localRed)blueHp=max(0,blueHp-d) else redHp=max(0,redHp-d);say(if(sp)"ضربه ویژه!" else "ضربه!",if(sp)0xffffd15b.toInt() else Color.WHITE)}
  else say("دفاع موفق!",0xff66eaff.toInt())
  send("ATTACK|$d|"+(if(sp)1 else 0))
  if(redHp==0||blueHp==0){roundOver=true;send("ROUND_END")}
  performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);invalidate()
 }
 fun receive(line:String) {
  val a=line.split("|")
  when(a[0]){
   "MOVE"->{val x=a.getOrNull(1)?.toFloatOrNull();val y=a.getOrNull(2)?.toFloatOrNull();if(x!=null&&y!=null){if(localRed){blueX=clamp(x,.12f,.88f);blueY=clamp(y,.34f,.68f);blueCrouch=a.getOrNull(3)=="1"}else{redX=clamp(x,.12f,.88f);redY=clamp(y,.34f,.68f);redCrouch=a.getOrNull(3)=="1"}}}
   "ATTACK"->{val d=a.getOrNull(1)?.toIntOrNull()?.coerceIn(1,30)?:8;val sp=a.getOrNull(2)=="1";val blocked=if(localRed)redGuard else blueGuard
    if(localRed)animate{bluePunch=it}else animate{redPunch=it}
    if(!blocked){if(localRed)redHp=max(0,redHp-d) else blueHp=max(0,blueHp-d);say(if(sp)"ضربه ویژه خوردی!" else "ضربه خوردی!",0xffff625c.toInt())}else say("دفاع کردی!",0xff66eaff.toInt())
    if(redHp==0||blueHp==0)roundOver=true}
   "DEFEND_ON"->{if(localRed)blueGuard=true else redGuard=true}
   "DEFEND_OFF"->{if(localRed)blueGuard=false else redGuard=false}
   "CROUCH"->{if(localRed)blueCrouch=a.getOrNull(1)=="1" else redCrouch=a.getOrNull(1)=="1"}
   "ROUND_END"->{roundOver=true}
   "RESET"->{reset(false)}
   "EXIT"->{peerLeft=true;roundOver=true}
  };invalidate()
 }
 private fun reset(notify:Boolean){redHp=100;blueHp=100;redX=.30f;blueX=.70f;redY=.52f;blueY=.52f;redCrouch=false;blueCrouch=false;redGuard=false;blueGuard=false;redPunch=0f;bluePunch=0f;roundOver=false;peerLeft=false;specialReady=true;if(notify)send("RESET");invalidate()}
 override fun onDraw(c:Canvas){
  super.onDraw(c);val w=width.toFloat();val h=height.toFloat();c.drawColor(0xff081020.toInt())
  p.shader=LinearGradient(0f,0f,w,h,0xff263c63.toInt(),0xff10192c.toInt(),Shader.TileMode.CLAMP);c.drawRoundRect(w*.025f,h*.09f,w*.975f,h*.76f,32f,32f,p);p.shader=null
  p.color=0xff405477.toInt();p.strokeWidth=3f;p.style=Paint.Style.STROKE
  for(i in 0..4)c.drawOval(w*(.12f+i*.12f),h*(.27f+i*.025f),w*(.88f-i*.12f),h*(.65f-i*.025f),p)
  p.style=Paint.Style.FILL;p.color=0xffa93c4d.toInt();c.drawRect(w*.08f,h*.24f,w*.92f,h*.255f,p)
  p.color=Color.WHITE;p.textAlign=Paint.Align.CENTER;p.typeface=Typeface.create("sans-serif-black",Typeface.BOLD);p.textSize=h*.045f;c.drawText("مشت‌زنی دونفره",w/2,h*.06f,p)
  bar(c,w*.06f,h*.15f,w*.34f,redHp,0xffe34b59.toInt(),if(host)"قرمز • شما" else "قرمز • حریف")
  bar(c,w*.60f,h*.15f,w*.34f,blueHp,0xff3189f0.toInt(),if(host)"آبی • حریف" else "آبی • شما")
  val scale=w*.20f
  fighter(c,w*redX,h*redY,0xffe34b59.toInt(),redFace,redGuard,redPunch,redCrouch,true,scale)
  fighter(c,w*blueX,h*blueY,0xff3189f0.toInt(),blueFace,blueGuard,bluePunch,blueCrouch,false,scale)
  // Controls: thumb joystick on the left, action pads on the right.
  val cx=w*.17f;val cy=h*.875f;val rr=min(w*.105f,h*.105f)
  p.color=0x664c6385;p.style=Paint.Style.FILL;c.drawCircle(cx,cy,rr,p);p.color=0xffa8bfdc.toInt();p.style=Paint.Style.STROKE;p.strokeWidth=4f;c.drawCircle(cx,cy,rr,p);p.style=Paint.Style.FILL
  p.color=0xffdce9ff.toInt();c.drawCircle(cx+joyX*rr*.62f,cy+joyY*rr*.62f,rr*.34f,p)
  button(c,w*.36f,h*.81f,w*.48f,h*.94f,"نشستن",0xff586b8c.toInt())
  button(c,w*.50f,h*.81f,w*.64f,h*.94f,if(defend)"دفاع ✓" else "دفاع",0xff2877c7.toInt())
  button(c,w*.68f,h*.81f,w*.82f,h*.94f,"مشت",0xffbb354b.toInt())
  button(c,w*.84f,h*.81f,w*.98f,h*.94f,if(specialReady)"ویژه" else "شارژ",0xffd17a20.toInt())
  p.color=0xffdce6f7.toInt();p.textSize=h*.021f;p.textAlign=Paint.Align.CENTER;c.drawText("جوی‌استیک: چپ/راست • جلو/عقب",w*.17f,h*.985f,p)
  if(roundOver){
   p.color=0xee050914.toInt();c.drawRoundRect(w*.22f,h*.28f,w*.78f,h*.70f,28f,28f,p)
   p.color=Color.WHITE;p.textSize=h*.052f;c.drawText(if(peerLeft)"حریف از بازی خارج شد" else if(redHp==0){if(host)"پریسا برنده شد!" else "شما برنده شدید!"} else {if(host)"شما برنده شدید!" else "شما باختید"},w/2,h*.39f,p)
   p.textSize=h*.03f;c.drawText(if(peerLeft)"برای خروج لمس کنید" else "این راند تمام شد",w/2,h*.47f,p)
   if(peerLeft) button(c,w*.34f,h*.53f,w*.66f,h*.62f,"بازگشت",0xff247d56.toInt()) else { button(c,w*.27f,h*.53f,w*.55f,h*.62f,"بازی جدید",0xff247d56.toInt()); button(c,w*.58f,h*.53f,w*.73f,h*.62f,"خروج",0xff8e3545.toInt()) }
  }
 }
 private fun bar(c:Canvas,x:Float,y:Float,w:Float,hp:Int,color:Int,label:String){p.color=0xff30394c.toInt();c.drawRoundRect(x,y,x+w,y+height*.027f,12f,12f,p);p.color=color;c.drawRoundRect(x,y,x+w*hp/100f,y+height*.027f,12f,12f,p);p.color=Color.WHITE;p.textAlign=Paint.Align.LEFT;p.textSize=height*.022f;c.drawText("$label  $hp%",x,y-height*.012f,p)}
 private fun fighter(c:Canvas,x:Float,y:Float,color:Int,face:Bitmap,guard:Boolean,punch:Float,duck:Boolean,facesRight:Boolean,scale:Float){
  val k=if(duck).76f else 1f;val dir=if(facesRight)1f else -1f;val bodyW=scale*.30f;val head=scale*.17f
  p.color=0x55000000;c.drawOval(x-bodyW*.8f,y+scale*.30f,x+bodyW*.8f,y+scale*.38f,p)
  p.color=color
  val torso=RectF(x-bodyW*.52f,y-scale*.05f*k,x+bodyW*.52f,y+scale*.24f*k);c.drawRoundRect(torso,bodyW*.35f,bodyW*.35f,p)
  p.color=0xffffd7bd.toInt();c.drawCircle(x,y-scale*.18f*k,head,p)
  val faceRect=RectF(x-head*.88f,y-scale*.18f*k-head*.88f,x+head*.88f,y-scale*.18f*k+head*.88f)
  val save=c.save();val clip=Path().apply{addOval(faceRect,Path.Direction.CW)};c.clipPath(clip);c.drawBitmap(face,null,faceRect,p);c.restoreToCount(save)
  p.color=color;p.strokeWidth=scale*.095f;p.strokeCap=Paint.Cap.ROUND
  val shoulderY=y+scale*.015f*k;val shoulderX=x+dir*bodyW*.42f
  val fistX=if(guard)x+dir*scale*.38f else x+dir*(scale*.24f+scale*.48f*punch)
  val fistY=if(guard)y-scale*.19f*k else shoulderY-scale*.02f*punch
  c.drawLine(shoulderX,shoulderY,fistX,fistY,p);p.color=0xffffd7bd.toInt();c.drawCircle(fistX,fistY,scale*.075f,p)
  p.color=color;c.drawLine(x-dir*bodyW*.42f,shoulderY,x-dir*scale*.30f,y+scale*.16f*k,p);c.drawLine(x-bodyW*.24f,y+scale*.22f*k,x-dir*scale*.25f,y+scale*.34f*k,p);c.drawLine(x+bodyW*.24f,y+scale*.22f*k,x+dir*scale*.22f,y+scale*.34f*k,p)
  p.color=0xff1a2437.toInt();p.strokeWidth=scale*.07f;c.drawLine(x-dir*scale*.25f,y+scale*.34f*k,x-dir*scale*.34f,y+scale*.36f*k,p);c.drawLine(x+dir*scale*.22f,y+scale*.34f*k,x+dir*scale*.32f,y+scale*.36f*k,p)
  if(guard){p.color=0x9933ddff.toInt();p.style=Paint.Style.STROKE;p.strokeWidth=scale*.025f;c.drawCircle(x+dir*scale*.24f,y-scale*.05f,scale*.30f,p);p.style=Paint.Style.FILL}
 }
 private fun button(c:Canvas,l:Float,t:Float,r:Float,b:Float,s:String,color:Int){p.color=color;c.drawRoundRect(l,t,r,b,18f,18f,p);p.color=Color.WHITE;p.textAlign=Paint.Align.CENTER;p.textSize=height*.027f;p.typeface=Typeface.DEFAULT_BOLD;c.drawText(s,(l+r)/2,(t+b)/2+height*.009f,p)}
 override fun onTouchEvent(e:MotionEvent):Boolean{
  val w=width.toFloat();val h=height.toFloat();val cx=w*.17f;val cy=h*.875f;val rr=min(w*.105f,h*.105f)
  if(roundOver&&e.action==MotionEvent.ACTION_DOWN){if(e.y>h*.50f&&e.y<h*.66f){if(peerLeft){exitGame()}else if(e.x>w*.25f&&e.x<w*.56f){reset(true)}else if(e.x>w*.57f&&e.x<w*.75f){send("EXIT");exitGame()}};return true}
  if(roundOver)return true
  when(e.action){
   MotionEvent.ACTION_DOWN,MotionEvent.ACTION_MOVE->{
    if(e.x<w*.30f&&e.y>h*.73f){joyActive=true;joyX=clamp((e.x-cx)/rr,-1f,1f);joyY=clamp((e.y-cy)/rr,-1f,1f);setLocal(clamp(localX()+joyX*.018f,.12f,.88f),clamp(localY()+joyY*.012f,.34f,.68f));sendMove();invalidate()}
    else if(e.action==MotionEvent.ACTION_DOWN&&e.y>h*.78f){
     when{e.x in (w*.36f)..(w*.48f)->{crouch=!crouch;send("CROUCH|"+(if(crouch)1 else 0));sendMove();invalidate()}
      e.x in (w*.50f)..(w*.64f)->{defend=!defend;send(if(defend)"DEFEND_ON" else "DEFEND_OFF");invalidate()}
      e.x in (w*.68f)..(w*.82f)->attack(8)
      e.x>=w*.84f&&specialReady->{specialReady=false;attack(18,true);postDelayed({specialReady=true;invalidate()},4000L)}
     }
    }
   }
   MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{if(joyActive){joyActive=false;joyX=0f;joyY=0f;sendMove();invalidate()}}
  };return true
 }
 companion object { private const val MALE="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"; private const val FEMALE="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" }
}
