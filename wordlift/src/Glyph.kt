package `in`.wordlift.offline

import android.content.Context
import android.graphics.*
import android.widget.Button

// Draw control icons consistently even when an OEM font replaces symbols with emoji.
class Glyph(c:Context,private val kind:String,private val tint:Int):Button(c){
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply{
        color=tint;strokeJoin=Paint.Join.ROUND;strokeCap=Paint.Cap.ROUND;strokeWidth=2f
    }
    private val outline=Path()
    init{
        stateListAnimator=null
        minWidth=0;minimumWidth=0;minHeight=0;minimumHeight=0
        setPadding(0,0,0,0)
        contentDescription=kind
    }
    private fun Canvas.poly(vararg xy:Float){
        outline.reset();outline.moveTo(xy[0],xy[1])
        for(i in 2 until xy.size step 2)outline.lineTo(xy[i],xy[i+1])
        drawPath(outline,pen)
    }
    override fun onDraw(canvas:Canvas)=with(canvas){
        val k=minOf(width,height,context.dp(if(kind=="Microphone")20 else 24))/24f
        save()
        translate(width/2f-12*k,height/2f-12*k)
        scale(k,k)
        pen.style=Paint.Style.STROKE
        when(kind){
            "Writing tools"->{
                pen.style=Paint.Style.FILL
                for(x in listOf(3f,13.5f))for(y in listOf(3f,13.5f))drawRoundRect(x,y,x+8,y+8,2f,2f,pen)
            }
            "Microphone"->{
                drawArc(5f,3f,19f,17f,0f,180f,false,pen)
                drawLine(12f,17f,12f,21f,pen)
                pen.style=Paint.Style.FILL
                drawRoundRect(8.5f,1f,15.5f,14f,3.5f,3.5f,pen)
            }
            "Shift","Caps lock"->{
                poly(2f,13f,12f,2f,22f,13f,16f,13f,16f,21f,8f,21f,8f,13f,2f,13f)
                if(kind=="Caps lock")drawLine(9f,17f,15f,17f,pen)
            }
            "Backspace"->{
                poly(2f,12f,8f,3.5f,22f,3.5f,22f,20.5f,8f,20.5f,2f,12f)
                drawLine(11f,9f,17f,15f,pen);drawLine(17f,9f,11f,15f,pen)
            }
            "Emoji"->{
                drawCircle(12f,12f,9f,pen)
                pen.style=Paint.Style.FILL
                for(x in listOf(8.5f,15.5f))drawCircle(x,9f,1.5f,pen)
                drawArc(6.5f,8f,17.5f,17f,12f,156f,false,pen)
            }
            "Enter"->{
                poly(8f,6f,2f,12f,8f,18f)
                poly(3f,12f,21f,12f,21f,7f)
            }
            "Paste"->{
                drawRoundRect(5f,4f,19f,22f,1f,1f,pen)
                drawCircle(12f,3f,2f,pen)
                for(y in listOf(9f,13f,17f))drawLine(9f,y,if(y==17f)12f else 15f,y,pen)
            }
        }
        restore()
    }
}
