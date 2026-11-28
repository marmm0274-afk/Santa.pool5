package com.santa.pool5

import android.content.Context
import android.graphics.Color

/** Persistent drawing and toolbar preferences. */
data class OverlaySettings(
    var marginLeftDp: Float = 18f,
    var marginRightDp: Float = 18f,
    var marginTopDp: Float = 72f,
    var marginBottomDp: Float = 72f,
    var lineWidthPx: Float = 3.0f,
    var circleRadiusPx: Float = 10f,
    var circleStrokeWidthPx: Float = 2f,
    var frameStrokeWidthPx: Float = 2f,
    var opacity: Float = 0.92f,
    var bounceCount: Int = 1,
    var sideLineColor: Int = Color.CYAN,
    var centerLineColor: Int = Color.MAGENTA,
    var circleColor: Int = Color.WHITE,
    var borderColor: Int = Color.YELLOW,
    var toolbarRight: Boolean = true,
    var toolbarScale: Float = 0.78f,
    var toolbarX: Int = 0,
    var toolbarY: Int = 0,
    var mainAnchorX: Float = 0f,
    var mainAnchorY: Float = 0f,
    var activeProfile: Int = 1
) {
    fun normalize() {
        marginLeftDp=marginLeftDp.coerceIn(0f,300f);marginRightDp=marginRightDp.coerceIn(0f,300f)
        marginTopDp=marginTopDp.coerceIn(0f,400f);marginBottomDp=marginBottomDp.coerceIn(0f,400f)
        lineWidthPx=lineWidthPx.coerceIn(.5f,24f);circleRadiusPx=circleRadiusPx.coerceIn(2f,48f)
        circleStrokeWidthPx=circleStrokeWidthPx.coerceIn(.5f,12f);frameStrokeWidthPx=frameStrokeWidthPx.coerceIn(.5f,12f)
        opacity=opacity.coerceIn(.1f,1f);bounceCount=bounceCount.coerceIn(1,3)
        toolbarScale=toolbarScale.coerceIn(.55f,1.35f);activeProfile=activeProfile.coerceIn(1,5)
    }
    fun save(context:Context) {
        normalize();val e=context.getSharedPreferences("overlay_settings",Context.MODE_PRIVATE).edit()
        e.putFloat("marginLeftDp",marginLeftDp).putFloat("marginRightDp",marginRightDp).putFloat("marginTopDp",marginTopDp).putFloat("marginBottomDp",marginBottomDp)
            .putFloat("lineWidthPx",lineWidthPx).putFloat("circleRadiusPx",circleRadiusPx).putFloat("circleStrokeWidthPx",circleStrokeWidthPx).putFloat("frameStrokeWidthPx",frameStrokeWidthPx)
            .putFloat("opacity",opacity).putInt("bounceCount",bounceCount).putInt("sideLineColor",sideLineColor).putInt("centerLineColor",centerLineColor)
            .putInt("circleColor",circleColor).putInt("borderColor",borderColor).putBoolean("toolbarRight",toolbarRight).putFloat("toolbarScale",toolbarScale)
            .putInt("toolbarX",toolbarX).putInt("toolbarY",toolbarY).putFloat("mainAnchorX",mainAnchorX).putFloat("mainAnchorY",mainAnchorY).putInt("activeProfile",activeProfile).apply()
    }
    fun copyFrom(o:OverlaySettings) {
        marginLeftDp=o.marginLeftDp;marginRightDp=o.marginRightDp;marginTopDp=o.marginTopDp;marginBottomDp=o.marginBottomDp
        lineWidthPx=o.lineWidthPx;circleRadiusPx=o.circleRadiusPx;circleStrokeWidthPx=o.circleStrokeWidthPx;frameStrokeWidthPx=o.frameStrokeWidthPx
        opacity=o.opacity;bounceCount=o.bounceCount;sideLineColor=o.sideLineColor;centerLineColor=o.centerLineColor
        circleColor=o.circleColor;borderColor=o.borderColor;toolbarRight=o.toolbarRight;toolbarScale=o.toolbarScale
        toolbarX=o.toolbarX;toolbarY=o.toolbarY;mainAnchorX=o.mainAnchorX;mainAnchorY=o.mainAnchorY;activeProfile=o.activeProfile
    }
    companion object {
        fun load(context:Context):OverlaySettings {
            val p=context.getSharedPreferences("overlay_settings",Context.MODE_PRIVATE)
            return OverlaySettings(
                marginLeftDp=p.getFloat("marginLeftDp",18f),marginRightDp=p.getFloat("marginRightDp",18f),marginTopDp=p.getFloat("marginTopDp",72f),marginBottomDp=p.getFloat("marginBottomDp",72f),
                lineWidthPx=p.getFloat("lineWidthPx",3f),circleRadiusPx=p.getFloat("circleRadiusPx",10f),circleStrokeWidthPx=p.getFloat("circleStrokeWidthPx",2f),frameStrokeWidthPx=p.getFloat("frameStrokeWidthPx",2f),
                opacity=p.getFloat("opacity",.92f),bounceCount=p.getInt("bounceCount",1),sideLineColor=p.getInt("sideLineColor",Color.CYAN),centerLineColor=p.getInt("centerLineColor",Color.MAGENTA),
                circleColor=p.getInt("circleColor",Color.WHITE),borderColor=p.getInt("borderColor",Color.YELLOW),toolbarRight=p.getBoolean("toolbarRight",true),
                toolbarScale=p.getFloat("toolbarScale",.78f),toolbarX=p.getInt("toolbarX",0),toolbarY=p.getInt("toolbarY",0),mainAnchorX=p.getFloat("mainAnchorX",0f),mainAnchorY=p.getFloat("mainAnchorY",0f),activeProfile=p.getInt("activeProfile",1)
            ).also{it.normalize()}
        }
    }
}
object ProfileStore {
    private const val PREFS="overlay_profiles_v1"
    const val SLOT_COUNT=5
    fun defaultName(slot:Int)="بروفايل $slot"
    fun exists(context:Context,slot:Int)=prefs(context).contains(key(slot,"lineWidthPx"))
    fun getName(context:Context,slot:Int)=prefs(context).getString(key(slot,"name"),defaultName(slot))?:defaultName(slot)
    fun save(context:Context,slot:Int,s:OverlaySettings,name:String=getName(context,slot)) {
        val e=prefs(context).edit().putString(key(slot,"name"),name.ifBlank{defaultName(slot)})
        e.putFloat(key(slot,"marginLeftDp"),s.marginLeftDp).putFloat(key(slot,"marginRightDp"),s.marginRightDp).putFloat(key(slot,"marginTopDp"),s.marginTopDp).putFloat(key(slot,"marginBottomDp"),s.marginBottomDp)
            .putFloat(key(slot,"lineWidthPx"),s.lineWidthPx).putFloat(key(slot,"circleRadiusPx"),s.circleRadiusPx).putFloat(key(slot,"circleStrokeWidthPx"),s.circleStrokeWidthPx).putFloat(key(slot,"frameStrokeWidthPx"),s.frameStrokeWidthPx)
            .putFloat(key(slot,"opacity"),s.opacity).putInt(key(slot,"bounceCount"),s.bounceCount).putInt(key(slot,"sideLineColor"),s.sideLineColor).putInt(key(slot,"centerLineColor"),s.centerLineColor)
            .putInt(key(slot,"circleColor"),s.circleColor).putInt(key(slot,"borderColor"),s.borderColor).putBoolean(key(slot,"toolbarRight"),s.toolbarRight)
            .putFloat(key(slot,"toolbarScale"),s.toolbarScale).putInt(key(slot,"toolbarX"),s.toolbarX).putInt(key(slot,"toolbarY"),s.toolbarY).putFloat(key(slot,"mainAnchorX"),s.mainAnchorX).putFloat(key(slot,"mainAnchorY"),s.mainAnchorY).apply()
    }
    fun load(context:Context,slot:Int,target:OverlaySettings):Boolean {
        val p=prefs(context);if(!p.contains(key(slot,"lineWidthPx")))return false
        target.marginLeftDp=p.getFloat(key(slot,"marginLeftDp"),target.marginLeftDp);target.marginRightDp=p.getFloat(key(slot,"marginRightDp"),target.marginRightDp)
        target.marginTopDp=p.getFloat(key(slot,"marginTopDp"),target.marginTopDp);target.marginBottomDp=p.getFloat(key(slot,"marginBottomDp"),target.marginBottomDp)
        target.lineWidthPx=p.getFloat(key(slot,"lineWidthPx"),target.lineWidthPx);target.circleRadiusPx=p.getFloat(key(slot,"circleRadiusPx"),target.circleRadiusPx)
        target.circleStrokeWidthPx=p.getFloat(key(slot,"circleStrokeWidthPx"),target.circleStrokeWidthPx);target.frameStrokeWidthPx=p.getFloat(key(slot,"frameStrokeWidthPx"),target.frameStrokeWidthPx)
        target.opacity=p.getFloat(key(slot,"opacity"),target.opacity);target.bounceCount=p.getInt(key(slot,"bounceCount"),target.bounceCount)
        target.sideLineColor=p.getInt(key(slot,"sideLineColor"),target.sideLineColor);target.centerLineColor=p.getInt(key(slot,"centerLineColor"),target.centerLineColor)
        target.circleColor=p.getInt(key(slot,"circleColor"),target.circleColor);target.borderColor=p.getInt(key(slot,"borderColor"),target.borderColor)
        target.toolbarRight=p.getBoolean(key(slot,"toolbarRight"),target.toolbarRight);target.toolbarScale=p.getFloat(key(slot,"toolbarScale"),target.toolbarScale)
        target.toolbarX=p.getInt(key(slot,"toolbarX"),target.toolbarX);target.toolbarY=p.getInt(key(slot,"toolbarY"),target.toolbarY);target.mainAnchorX=p.getFloat(key(slot,"mainAnchorX"),target.mainAnchorX);target.mainAnchorY=p.getFloat(key(slot,"mainAnchorY"),target.mainAnchorY)
        target.activeProfile=slot;target.normalize();return true
    }
    private fun prefs(c:Context)=c.getSharedPreferences(PREFS,Context.MODE_PRIVATE)
    private fun key(slot:Int,name:String)="${slot}_$name"
}
