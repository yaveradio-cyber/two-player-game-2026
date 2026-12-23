package com.coupleboxing
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.util.Base64
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.max
class FightView(context:Context, private val host:Boolean, private val send:(String)->Unit):View(context){
 private val p=Paint(Paint.ANTI_ALIAS_FLAG)
 private val redFace by lazy{face("MAN_B64")}; private val blueFace by lazy{face("WOMAN_B64")}
 private var myHp=100; private var enemyHp=100; private var defending=false; private var enemyDefending=false
 private var myPunch=0f; private var enemyPunch=0f; private var myHurt=0f; private var enemyHurt=0f
 private var impact=0f; private var impactText=""; private var impactColor=Color.WHITE
 private var specialReady=true; private var specialAt=0L; private var roundOver=false
 private fun face(s:String):Bitmap{val b=Base64.decode(s,Base64.DEFAULT);return BitmapFactory.decodeByteArray(b,0,b.size)}
 private fun anim(block:(Float)->Unit){ValueAnimator.ofFloat(1f,0f).apply{duration=340;interpolator=DecelerateInterpolator();addUpdateListener{block(it.animatedValue as Float);invalidate()};start()}}
 private fun effect(t:String,color:Int){impactText=t;impactColor=color;anim{impact=it}}
 private fun attack(d:Int,special:Boolean){
  anim{myPunch=it};if(!enemyDefending){enemyHp=max(0,enemyHp-d);anim{enemyHurt=it}}
  effect(if(special)"ضربه ویژه!" else "مشت!",if(special)0xffffc247.toInt() else Color.WHITE)
  send("ATTACK|"+d+"|"+(if(special)1 else 0));if(enemyHp==0)roundOver=true
  performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
 }
 fun receive(line:String){
  val a=line.trim().split("|")
  when(a[0]){
   "ATTACK"->{val d=a.getOrNull(1)?.toIntOrNull()?.coerceIn(1,30)?:8;val sp=a.getOrNull(2)=="1";anim{enemyPunch=it}
    if(defending)effect("دفاع کردی!",Color.CYAN)else{myHp=max(0,myHp-d);anim{myHurt=it};effect(if(sp)"ضربه ویژه خوردی!" else "ضربه خوردی!",0xffff625c.toInt())}
    if(myHp==0)roundOver=true}
   "HIT","SPECIAL"->{val d=a.getOrNull(1)?.toIntOrNull()?.coerceIn(1,30)?:8;anim{enemyPunch=it};if(!defending){myHp=max(0,myHp-d);anim{myHurt=it};effect("ضربه خوردی!",0xffff625c.toInt())};if(myHp==0)roundOver=true}
   "DEFEND_ON"->enemyDefending=true
   "DEFEND_OFF"->enemyDefending=false
   "RESET"->reset(false)
  };invalidate()
 }
 private fun reset(notify:Boolean){myHp=100;enemyHp=100;defending=false;enemyDefending=false;myPunch=0f;enemyPunch=0f;myHurt=0f;enemyHurt=0f;impact=0f;specialReady=true;specialAt=0L;roundOver=false;if(notify)send("RESET");invalidate()}
 override fun onDraw(c:Canvas){
  super.onDraw(c);val w=width.toFloat();val h=height.toFloat();c.drawColor(0xff080e20.toInt())
  p.shader=LinearGradient(0f,0f,w,h,0xff1a315b.toInt(),0xff10182d.toInt(),Shader.TileMode.CLAMP);c.drawRoundRect(w*.02f,h*.12f,w*.98f,h*.80f,28f,28f,p);p.shader=null
  p.color=0xffa92f47.toInt();p.strokeWidth=h*.008f;p.style=Paint.Style.STROKE;for(i in 0..3)c.drawLine(0f,h*(.58f+i*.055f),w,h*(.58f+i*.055f),p);p.style=Paint.Style.FILL
  p.color=Color.WHITE;p.textAlign=Paint.Align.CENTER;p.typeface=Typeface.create("sans-serif-black",Typeface.BOLD);p.textSize=h*.052f;c.drawText("مشت‌زنی دونفره",w/2,h*.065f,p)
  val lh=if(host)myHp else enemyHp;val rh=if(host)enemyHp else myHp
  bar(c,w*.055f,h*.17f,w*.39f,lh,0xffe34b59.toInt(),"قرمز")
  bar(c,w*.555f,h*.17f,w*.39f,rh,0xff3189f0.toInt(),"آبی")
  fighter(c,w*.28f,h*.54f,0xffe34b59.toInt(),redFace,if(host)defending else enemyDefending,if(host)myPunch else enemyPunch,if(host)myHurt else enemyHurt,true)
  fighter(c,w*.72f,h*.54f,0xff3189f0.toInt(),blueFace,if(host)enemyDefending else defending,if(host)enemyPunch else myPunch,if(host)enemyHurt else myHurt,false)
  p.color=Color.WHITE;p.textSize=h*.029f;c.drawText(if(host)"شما • قرمز" else "حریف • قرمز",w*.28f,h*.755f,p);c.drawText(if(host)"حریف • آبی" else "شما • آبی",w*.72f,h*.755f,p)
  if(impact>0f){p.color=impactColor;p.textSize=h*(.05f+.012f*impact);p.setShadowLayer(12f,0f,0f,impactColor);c.drawText(impactText,w/2,h*.40f,p);p.clearShadowLayer()}
  button(c,w*.045f,h*.82f,w*.32f,h*.975f,"👊 مشت",0xffbd3549.toInt())
  button(c,w*.385f,h*.82f,w*.615f,h*.975f,if(defending)"دفاع فعال" else "🛡 دفاع",0xff286fc3.toInt())
  button(c,w*.68f,h*.82f,w*.955f,h*.975f,if(specialReady)"⚡ ضربه ویژه" else "در حال شارژ",0xffd17a20.toInt())
  if(roundOver){p.color=0xee050914.toInt();c.drawRoundRect(w*.2f,h*.32f,w*.8f,h*.62f,24f,24f,p);p.color=Color.WHITE;p.textSize=h*.06f;c.drawText(if(myHp==0)"شما باختید" else "شما برنده شدید",w/2,h*.45f,p);p.textSize=h*.03f;c.drawText("برای شروع دوباره لمس کنید",w/2,h*.54f,p)}
 }
 private fun bar(c:Canvas,x:Float,y:Float,w:Float,hp:Int,color:Int,label:String){p.color=0xff30394c.toInt();c.drawRoundRect(x,y,x+w,y+height*.03f,12f,12f,p);p.color=color;c.drawRoundRect(x,y,x+w*hp/100f,y+height*.03f,12f,12f,p);p.color=Color.WHITE;p.textAlign=Paint.Align.LEFT;p.textSize=height*.022f;c.drawText("$label  $hp%",x,y-height*.012f,p)}
 private fun fighter(c:Canvas,x:Float,y:Float,color:Int,bm:Bitmap,guard:Boolean,punch:Float,hurt:Float,left:Boolean){
  val dir=if(left)1f else -1f;val px=x-dir*width*.035f*hurt;p.color=color;c.drawRoundRect(px-width*.075f,y-height*.04f,px+width*.075f,y+height*.17f,25f,25f,p)
  p.color=0xffffd4b8.toInt();c.drawCircle(px,y-height*.17f,width*.075f,p)
  val r=RectF(px-width*.073f,y-height*.245f,px+width*.073f,y-height*.095f);val path=Path().apply{addOval(r,Path.Direction.CW)};val save=c.save();c.clipPath(path);c.drawBitmap(bm,null,r,p);c.restoreToCount(save)
  p.color=color;p.strokeWidth=height*.038f;p.strokeCap=Paint.Cap.ROUND;val sx=px+dir*width*.05f;val sy=y-height*.035f
  val gx=if(guard)px+dir*width*.11f else sx+dir*width*(.07f+.22f*punch);val gy=if(guard)y-height*.21f else sy-height*.05f*punch
  c.drawLine(sx,sy,gx,gy,p);c.drawCircle(gx,gy,width*.046f,p);val ox=px-dir*width*.055f;val oy=if(guard)y-height*.19f else y+height*.035f
  c.drawLine(px-dir*width*.035f,sy,ox,oy,p);c.drawCircle(ox,oy,width*.04f,p)
  if(guard){p.color=0x9933ddff.toInt();p.style=Paint.Style.STROKE;p.strokeWidth=height*.012f;c.drawCircle(px+dir*width*.10f,y-height*.13f,width*.13f,p);p.style=Paint.Style.FILL}
  if(hurt>0f){p.color=Color.argb((110*hurt).toInt(),255,255,255);c.drawCircle(px,y-height*.1f,width*.12f*hurt,p)}
 }
 private fun button(c:Canvas,l:Float,t:Float,r:Float,b:Float,s:String,color:Int){p.color=color;c.drawRoundRect(l,t,r,b,22f,22f,p);p.color=Color.WHITE;p.textAlign=Paint.Align.CENTER;p.textSize=height*.036f;p.typeface=Typeface.DEFAULT_BOLD;c.drawText(s,(l+r)/2,(t+b)/2+height*.012f,p)}
 override fun onTouchEvent(e:MotionEvent):Boolean{
  if(e.action==MotionEvent.ACTION_DOWN&&roundOver){reset(true);return true}
  if(e.action==MotionEvent.ACTION_DOWN&&e.y>=height*.80f&&!roundOver)when{
   e.x<width*.35f->attack(8,false)
   e.x<width*.65f->{if(!defending){defending=true;send("DEFEND_ON");invalidate()}}
   else->{val now=SystemClock.elapsedRealtime();if(specialReady&&now-specialAt>=4000L){attack(18,true);specialReady=false;specialAt=now;postDelayed({specialReady=true;invalidate()},4000L)}}
  }
  if((e.action==MotionEvent.ACTION_UP||e.action==MotionEvent.ACTION_CANCEL)&&defending){defending=false;send("DEFEND_OFF");invalidate()}
  return true
 }
}
