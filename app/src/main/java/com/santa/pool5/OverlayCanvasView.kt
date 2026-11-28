package com.santa.pool5

import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import kotlin.math.*

class OverlayCanvasView(context:Context,private var settings:OverlaySettings):View(context){
    enum class Mode{MAIN,FREE_Q,BANK,PASS_THROUGH}
    data class Segment(val start:PointF,val end:PointF)
    private val frame=RectF()
    private val aimEnds=Array(6){PointF()}
    private val qSegments=mutableListOf<Segment>()
    private val bankPath=mutableListOf<PointF>()
    private val bankBounces=mutableListOf<PointF>()
    private val bankExtraSegments=mutableListOf<Segment>()
    private var mode=Mode.MAIN
    private var mainAnchor=PointF()
    private var anchorReady=false
    private var mainVisible=true
    private var aimingLinesVisible=true
    private var linesMovable=false
    private var activeSource=-1
    private var selectedSource=-1
    private var qStart:PointF?=null
    private var qEnd:PointF?=null
    private var qMoved=false
    private var bankStart:PointF?=null
    private var bankAim:PointF?=null
    private var bankGesture=false
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val density=resources.displayMetrics.density
    private val minGesturePx=5f*density
    private var profileName=""
    private var profileSlot=1
    var onGeometryChanged:(()->Unit)?=null
    init{isClickable=true;setLayerType(LAYER_TYPE_HARDWARE,null)}
    fun setSettings(value:OverlaySettings){settings=value;if(settings.mainAnchorX<=0f||settings.mainAnchorY<=0f)anchorReady=false;updateGeometry(width,height);invalidate()}
    fun getMode()=mode
    fun toggleLinesMovable(){aimingLinesVisible=true;linesMovable=!linesMovable;invalidate()}
    fun areLinesMovable()=linesMovable
    fun setLinesMovable(value:Boolean){aimingLinesVisible=true;linesMovable=value;invalidate()}
    fun resetMainAnchor(){mainAnchor.set(frame.centerX(),frame.centerY());settings.mainAnchorX=mainAnchor.x;settings.mainAnchorY=mainAnchor.y;onGeometryChanged?.invoke();invalidate()}
    fun hideAimingLines(){aimingLinesVisible=false;invalidate()}
    fun setMode(value:Mode){mode=value;activeSource=-1;invalidate()}
    fun hideMainInterface(){mainVisible=false;invalidate()}
    fun showMainInterface(){mainVisible=true;invalidate()}
    fun clearBankDrawing(){clearBankInternal();invalidate()}
    fun clearDrawings(){qSegments.clear();clearBankInternal();mainVisible=true;invalidate()}
    fun refreshBankRebounds(){rebuildBankPath(bankStart,bankAim);invalidate()}
    fun refreshProfileName(name:String,slot:Int){profileName=name;profileSlot=slot;invalidate()}
    fun startExtraLine():Boolean{
        val s=qSegments.lastOrNull()?:return false
        val dx=s.end.x-s.start.x;val dy=s.end.y-s.start.y;val len=hypot(dx,dy);if(len<1f)return false
        val gap=settings.circleRadiusPx*2f;val a=PointF(s.end.x+dx/len*gap,s.end.y+dy/len*gap)
        qSegments.add(Segment(a,PointF(a.x+dx,a.y+dy)));if(qSegments.size>24)qSegments.removeAt(0);invalidate();return true
    }
    fun startBankExtraLine():Boolean{
        val s=bankExtraSegments.lastOrNull()?:if(bankPath.size>=2)Segment(bankPath[bankPath.size-2],bankPath.last())else null?:return false
        val dx=s.end.x-s.start.x;val dy=s.end.y-s.start.y;val len=hypot(dx,dy);if(len<1f)return false
        val gap=settings.circleRadiusPx*2f;val a=PointF(s.end.x+dx/len*gap,s.end.y+dy/len*gap)
        bankExtraSegments.add(Segment(a,PointF(a.x+dx,a.y+dy)));invalidate();return true
    }
    fun undoLastQLine():Boolean{if(qSegments.isEmpty())return false;qSegments.removeAt(qSegments.lastIndex);invalidate();return true}
    fun undoLastBankLine():Boolean{if(bankExtraSegments.isNotEmpty())bankExtraSegments.removeAt(bankExtraSegments.lastIndex)else if(bankPath.isNotEmpty())clearBankInternal()else return false;invalidate();return true}
    fun nudgeActivePoint(dx:Float,dy:Float):Boolean{
        when(mode){
            Mode.MAIN->{
                if(selectedSource in 0..5){
                    val point=aimEnds[selectedSource];point.offset(dx,dy)
                    point.x=point.x.coerceIn(frame.left,frame.right);point.y=point.y.coerceIn(frame.top,frame.bottom)
                }else{
                    mainAnchor.offset(dx,dy);mainAnchor.x=mainAnchor.x.coerceIn(frame.left,frame.right);mainAnchor.y=mainAnchor.y.coerceIn(frame.top,frame.bottom)
                }
            }
            Mode.FREE_Q->{val s=qSegments.lastOrNull()?:return false;s.end.offset(dx,dy)}
            Mode.BANK->{val p=bankAim?:return false;p.offset(dx,dy);rebuildBankPath(bankStart,p)}
            else->return false
        };settings.mainAnchorX=mainAnchor.x;settings.mainAnchorY=mainAnchor.y;onGeometryChanged?.invoke();invalidate();return true
    }
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){super.onSizeChanged(w,h,oldw,oldh);updateGeometry(w,h)}
    private fun updateGeometry(w:Int,h:Int){
        if(w<=0||h<=0)return
        val l=settings.marginLeftDp*density;val r=w-settings.marginRightDp*density
        val t=settings.marginTopDp*density;val b=h-settings.marginBottomDp*density
        frame.set(l,t,max(l+1f,r),max(t+1f,b))
        val xs=floatArrayOf(frame.left,frame.centerX(),frame.right)
        for(i in 0..2){aimEnds[i].set(xs[i],frame.top);aimEnds[i+3].set(xs[i],frame.bottom)}
        if(!anchorReady){val ax=settings.mainAnchorX;val ay=settings.mainAnchorY;if(ax>0f&&ay>0f){mainAnchor.set(ax.coerceIn(frame.left,frame.right),ay.coerceIn(frame.top,frame.bottom))}else mainAnchor.set(frame.centerX(),frame.centerY());anchorReady=true;settings.mainAnchorX=mainAnchor.x;settings.mainAnchorY=mainAnchor.y}
    }
    private fun alpha(color:Int,highlight:Boolean=false):Int{val opacity=if(highlight)1f else settings.opacity;return Color.argb((Color.alpha(color)*opacity).roundToInt().coerceIn(0,255),Color.red(color),Color.green(color),Color.blue(color))}
    private fun drawLine(c:Canvas,a:PointF,b:PointF,color:Int,width:Float=settings.lineWidthPx){
        paint.reset();paint.isAntiAlias=true;paint.color=alpha(color,linesMovable);paint.strokeWidth=width*(if(linesMovable)1.35f else 1f);paint.strokeCap=Paint.Cap.ROUND;paint.strokeJoin=Paint.Join.ROUND;paint.style=Paint.Style.STROKE;c.drawLine(a.x,a.y,b.x,b.y,paint)
    }
    private fun drawCircle(c:Canvas,p:PointF,color:Int,r:Float=settings.circleRadiusPx,fill:Boolean=false){
        paint.reset();paint.isAntiAlias=true;paint.color=alpha(color);paint.style=if(fill)Paint.Style.FILL else Paint.Style.STROKE;paint.strokeWidth=settings.circleStrokeWidthPx;c.drawCircle(p.x,p.y,r,paint)
    }
    override fun onDraw(c:Canvas){
        super.onDraw(c);if(width<=0||height<=0||!mainVisible)return
        paint.reset();paint.isAntiAlias=true;paint.color=alpha(settings.borderColor);paint.style=Paint.Style.STROKE;paint.strokeWidth=settings.frameStrokeWidthPx
        c.drawRoundRect(frame,2f*density,2f*density,paint)
        aimEnds.forEach{drawCircle(c,it,settings.circleColor)}
        if(aimingLinesVisible)when(mode){
            Mode.MAIN->drawMain(c)
            Mode.FREE_Q->{drawMain(c);drawQ(c)}
            Mode.BANK->drawBank(c)
            Mode.PASS_THROUGH->Unit
        }
        if(profileName.isNotBlank()){paint.reset();paint.isAntiAlias=true;paint.color=alpha(settings.centerLineColor);paint.textSize=12f*density;c.drawText("$profileSlot · $profileName",frame.left,frame.top-8f*density,paint)}
    }
    private fun drawMain(c:Canvas){
        // Three pocket-to-pocket paths, each rendered as three parallel guides.
        // The middle-pocket pair stays horizontal; only the two diagonal pairs cross.
        val spacing=max(settings.circleRadiusPx*2f,8f*density)
        val shiftX=mainAnchor.x-frame.centerX()
        val shiftY=mainAnchor.y-frame.centerY()
        fun drawLane(from:PointF,to:PointF){
            val dx=to.x-from.x
            val dy=to.y-from.y
            val length=hypot(dx,dy)
            if(length<1f)return
            val nx=-dy/length
            val ny=dx/length
            // Pocket-side origins stay fixed. The center handle shifts the
            // far ends of every guide, changing the aim while preserving anchors.
            val a=PointF(from.x,from.y)
            val b=PointF(to.x+shiftX,to.y+shiftY)
            for(offset in floatArrayOf(-spacing,0f,spacing)){
                val color=if(offset==0f)settings.centerLineColor else settings.sideLineColor
                // All three guides begin at the exact pocket anchor. Their
                // separation is introduced only along the far end of the path.
                val start=PointF(from.x,from.y)
                val end=PointF(b.x+nx*offset,b.y+ny*offset)
                drawLine(c,start,end,color)
            }
        }
        c.save()
        c.clipRect(frame)
        // Left-to-right diagonal: upper-left pocket to lower-right pocket.
        drawLane(aimEnds[0],aimEnds[5])
        // Middle lane: middle-left pocket to middle-right pocket (no crossing).
        drawLane(aimEnds[1],aimEnds[4])
        // Opposite diagonal: upper-right pocket to lower-left pocket.
        drawLane(aimEnds[2],aimEnds[3])
        c.restore()
        // Keep all six pocket markers visually clear and fixed in place.
        aimEnds.forEach{drawCircle(c,it,settings.circleColor)}
        drawCircle(c,mainAnchor,settings.centerLineColor,settings.circleRadiusPx+2f)
    }
    private fun drawQ(c:Canvas){qSegments.forEach{drawLine(c,it.start,it.end,settings.centerLineColor);drawCircle(c,it.start,settings.circleColor,settings.circleRadiusPx*.45f,true);drawCircle(c,it.end,settings.circleColor)};val a=qStart;val b=qEnd;if(a!=null&&b!=null)drawLine(c,a,b,settings.centerLineColor)}
    private fun drawBank(c:Canvas){
        for(i in 0 until bankPath.size-1)drawLine(c,bankPath[i],bankPath[i+1],settings.sideLineColor)
        bankBounces.forEach{drawCircle(c,it,settings.borderColor,settings.circleRadiusPx*.75f,true)}
        bankExtraSegments.forEach{drawLine(c,it.start,it.end,settings.centerLineColor);drawCircle(c,it.end,settings.circleColor)}
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        if(mode==Mode.PASS_THROUGH)return false
        val p=PointF(e.x,e.y)
        when(mode){
            Mode.MAIN->when(e.actionMasked){
                MotionEvent.ACTION_DOWN->{
                    // Start a drag only when the user touches the center handle.
                    // All other touches pass through to the game and toolbar.
                    activeSource=if(linesMovable&&dist2(p,mainAnchor)<=settings.circleRadiusPx.pow(2)*25f)6 else -1
                    if(activeSource!=6)return false
                    parent?.requestDisallowInterceptTouchEvent(true)
                    return true
                }
                MotionEvent.ACTION_MOVE->{
                    if(activeSource==6){
                        val index=e.findPointerIndex(e.getPointerId(0)).coerceAtLeast(0)
                        val x=e.getX(index).coerceIn(frame.left,frame.right)
                        val y=e.getY(index).coerceIn(frame.top,frame.bottom)
                        if(x!=mainAnchor.x||y!=mainAnchor.y){mainAnchor.set(x,y);invalidate()}
                    }
                }
                MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{
                    if(activeSource==6){settings.mainAnchorX=mainAnchor.x;settings.mainAnchorY=mainAnchor.y;onGeometryChanged?.invoke()}
                    activeSource=-1
                    parent?.requestDisallowInterceptTouchEvent(false)
                }
            }
            Mode.FREE_Q->when(e.actionMasked){
                MotionEvent.ACTION_DOWN->{qStart=PointF(p.x,p.y);qEnd=PointF(p.x,p.y);qMoved=false}
                MotionEvent.ACTION_MOVE->{qEnd=PointF(p.x,p.y);val a=qStart;if(a!=null&&dist2(a,p)>minGesturePx*minGesturePx)qMoved=true}
                MotionEvent.ACTION_UP->{val a=qStart;if(a!=null&&qMoved){qSegments.add(Segment(a,PointF(p.x,p.y)));if(qSegments.size>24)qSegments.removeAt(0)};qStart=null;qEnd=null;qMoved=false}
                MotionEvent.ACTION_CANCEL->{qStart=null;qEnd=null}
            }
            Mode.BANK->when(e.actionMasked){
                MotionEvent.ACTION_DOWN->{bankGesture=true;bankStart=PointF(p.x,p.y);bankAim=PointF(p.x,p.y);bankPath.clear();bankBounces.clear()}
                MotionEvent.ACTION_MOVE->{if(bankGesture){bankAim=PointF(p.x,p.y);rebuildBankPath(bankStart,bankAim)}}
                MotionEvent.ACTION_UP->{if(bankGesture){bankAim=PointF(p.x,p.y);rebuildBankPath(bankStart,bankAim);bankGesture=false}}
                MotionEvent.ACTION_CANCEL->{bankGesture=false}
            }
            else->return false
        };invalidate();return true
    }
    private fun findSource(p:PointF):Int{var best=-1;var d=Float.MAX_VALUE;for(i in aimEnds.indices){val v=dist2(p,aimEnds[i]);if(v<d&&v<settings.circleRadiusPx.pow(2)*16){d=v;best=i}};return best}
    private fun dist2(a:PointF,b:PointF)=(a.x-b.x).pow(2)+(a.y-b.y).pow(2)
    private fun clearBankInternal(){bankPath.clear();bankBounces.clear();bankExtraSegments.clear();bankStart=null;bankAim=null}
    private fun rebuildBankPath(start:PointF?,aim:PointF?){
        bankPath.clear();bankBounces.clear();if(start==null||aim==null)return
        var x=start.x;var y=start.y;var dx=aim.x-start.x;var dy=aim.y-start.y;val len=hypot(dx,dy);if(len<1f)return
        dx/=len;dy/=len;bankPath.add(PointF(x,y))
        for(b in 0..settings.bounceCount){
            var t=Float.POSITIVE_INFINITY;var side=-1
            if(dx>0f){t=(frame.right-x)/dx;side=1}else if(dx<0f){t=(frame.left-x)/dx;side=0}
            val ty=if(dy>0f)(frame.bottom-y)/dy else if(dy<0f)(frame.top-y)/dy else Float.POSITIVE_INFINITY
            if(ty<t){t=ty;side=if(dy>0f)3 else 2}
            if(!t.isFinite()||t<0f)break
            x+=dx*t;y+=dy*t;val hit=PointF(x,y);bankPath.add(hit)
            if(b>=settings.bounceCount)break
            bankBounces.add(hit);if(side==0||side==1)dx=-dx else dy=-dy
            x+=dx*.5f;y+=dy*.5f
        }
    }
}
