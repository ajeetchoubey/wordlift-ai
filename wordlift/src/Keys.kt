package `in`.wordlift.offline
import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.*
import android.view.inputmethod.*
import android.widget.*
import android.graphics.Color
import android.graphics.drawable.StateListDrawable
import android.content.Intent
import android.content.res.Configuration
import android.os.*

class Keys:InputMethodService(){
    private lateinit var root:LinearLayout
    private var shift=false
    private var symbols=false
    private var session=0
    private var safe=false
    private var running=false
    private val dark get()=(resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES
    private val compact get()=resources.configuration.orientation==Configuration.ORIENTATION_LANDSCAPE
    private val base get()=if(dark)0xff14191e.toInt() else 0xffe7ebef.toInt()
    private val face get()=if(dark)0xff32383f.toInt() else Color.WHITE
    private val secondary get()=if(dark)0xff414c56.toInt() else 0xffd2dde7.toInt()
    private val textColor get()=if(dark)0xfff1f5f9.toInt() else 0xff192631.toInt()
    private val accent get()=if(dark)0xff9be4ce.toInt() else pine
    private val contrast get()=if(dark)0xff00382c.toInt() else Color.WHITE
    private val height get()=if(compact)35 else 49
    private val gap get()=if(compact)2 else 5
    private var message=""
    private var missing=false
    private var suppress=false

    override fun onEvaluateFullscreenMode()=false
    override fun onCreateInputView():View{
        root=col(5)
        root.setOnApplyWindowInsetsListener{v,i->
            val pad=if(Build.VERSION.SDK_INT>=30)i.getInsets(WindowInsets.Type.navigationBars()).bottom else i.systemWindowInsetBottom
            v.setPadding(dp(5),dp(3),dp(5),maxOf(dp(if(compact)6 else 24),pad)+dp(4))
            i
        }
        render()
        return root
    }
    override fun onStartInput(info:EditorInfo?,restarting:Boolean){
        super.onStartInput(info,restarting)
        session++;shift=false;message="";missing=false
        val type=info?.inputType?:0
        symbols=(type and 15)==InputType.TYPE_CLASS_NUMBER
        safe=(type and 15)==InputType.TYPE_CLASS_TEXT && (type and 0xff0) in listOf(0,0x30,0x40,0x50,0xa0) &&
            (info!!.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)==0 &&
            !Regex("otp|password|passcode|card|pin|cvv|payment|verification",RegexOption.IGNORE_CASE).containsMatchIn("${info.hintText} ${info.fieldName}")
        if(::root.isInitialized)render()
    }
    override fun onStartInputView(info:EditorInfo?,restarting:Boolean){
        super.onStartInputView(info,restarting)
        if(::root.isInitialized){render();root.requestApplyInsets()}
    }
    override fun onFinishInputView(finishingInput:Boolean){
        session++;message="";missing=false
        if(::root.isInitialized)root.removeAllViews()
        super.onFinishInputView(finishingInput)
    }
    override fun onFinishInput(){session++;safe=false;if(::root.isInitialized)root.removeAllViews();super.onFinishInput()}
    override fun onDestroy(){session++;safe=false;super.onDestroy()}
    private fun key(s:String,bg:Int=face,fg:Int=textColor,font:Int=20,round:Int=7,action:()->Unit):Button{
        val view=btn(s,bg,fg,action)
        view.textSize=font.toFloat();view.setPadding(0,0,0,0);view.isSingleLine=true
        view.background=StateListDrawable().apply{
            addState(intArrayOf(android.R.attr.state_pressed),shape(if(bg==accent)secondary else accent,round))
            addState(intArrayOf(),shape(bg,round))
        }
        view.setOnClickListener{
            it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            action()
        }
        return view
    }
    private fun LinearLayout.addKey(v:View,weight:Float=1f,h:Int=height){
        item(v,h,0,0,weight,if(childCount==0)0 else 4)
    }
    private fun insert(s:String){
        currentInputConnection?.commitText(s,1)
        if(shift||message.isNotBlank()){shift=false;message="";missing=false;render()}
    }
    private fun backspace(){
        currentInputConnection?.let{
            if(it.getSelectedText(0).isNullOrEmpty())it.deleteSurroundingTextInCodePoints(1,0)
            else it.commitText("",1)
        }
    }
    private fun backKey():Button{
        val b=key("⌫",secondary,textColor,23,15){if(!suppress)backspace()}
        b.contentDescription="Backspace"
        val repeat=object:Runnable{
            override fun run(){if(b.isPressed && b.isAttachedToWindow){suppress=true;backspace();b.postDelayed(this,70)}}
        }
        b.setOnTouchListener{_,e->
            when(e.actionMasked){
                MotionEvent.ACTION_DOWN->{suppress=false;b.postDelayed(repeat,400)}
                MotionEvent.ACTION_CANCEL,MotionEvent.ACTION_UP->b.removeCallbacks(repeat)
            };false
        }
        return b
    }
    private fun render(){
        root.removeAllViews()
        root.setBackgroundColor(base)
        if(safe){
            val bar=row()
            if(message.isEmpty()){
                for((title,mode) in listOf("✦  Fix" to "Fix grammar","Professional" to "Professional","English" to "English")){
                    bar.addKey(key(title,base,accent,15,16){edit(mode)},if(mode=="Professional")1.5f else 1f,40)
                }
            }else{
                bar.item(label(message,13,textColor,true).apply{accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE},-2,0,0,1f,6)
                if(missing)bar.item(key("Get writer",accent,contrast,13,16){
                    startActivity(Intent(this,Main::class.java).putExtra("writer",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                },38,0,94)
                bar.item(key("×",base,textColor,22){message="";missing=false;render()}.apply{contentDescription="Dismiss"},40,0,38)
            }
            root.item(bar)
        }
        val lines=if(symbols)listOf("1234567890","@#₹%&*-+()","!?/:;'_") else
            (if(compact)emptyList() else listOf("1234567890"))+listOf("qwertyuiop","asdfghjkl","zxcvbnm")
        for(line in lines){
            val r=row()
            if(line.length==9){val pad=resources.displayMetrics.widthPixels/20;r.setPadding(pad,0,pad,0)}
            if(line.length==7){
                r.addKey(if(symbols)key("ABC",secondary,textColor,14,15){symbols=false;render()}
                    else key("⇧",if(shift)accent else secondary,if(shift)contrast else textColor,25,15){shift=!shift;render()}.apply{contentDescription="Shift"},1.5f)
            }
            val digits=line.first()=='1'
            for(ch in line){
                val str=if(shift)ch.uppercase() else ch.toString()
                r.addKey(key(str,face,textColor,if(digits)16 else 21){insert(str)},1f,if(digits&&!compact)38 else height)
            }
            if(line.length==7)r.addKey(backKey(),1.5f)
            root.item(r,-2,gap)
        }
        val bottom=row()
        bottom.addKey(key(if(symbols)"ABC" else "?123",secondary,textColor,15,18){symbols=!symbols;shift=false;render()},1.5f)
        bottom.addKey(key(","){insert(",")})
        bottom.addKey(key("EN",secondary,textColor,14,18){getSystemService(InputMethodManager::class.java).showInputMethodPicker()}.apply{contentDescription="Switch keyboard"},1.1f)
        bottom.addKey(key("WordLift",face,textColor,13,18){insert(" ")}.apply{contentDescription="Space"},4.1f)
        bottom.addKey(key("."){insert(".")})
        bottom.addKey(key("↵",accent,contrast,25,23){if(!sendDefaultEditorAction(true))sendKeyChar('\n')}.apply{contentDescription="Enter"},1.5f)
        root.item(bottom,-2,gap)
    }
    private fun notice(msg:String,needsWriter:Boolean=false){
        message=msg;missing=needsWriter;render()
    }
    private fun readDraft(ic:InputConnection):Draft{
        val req=ExtractedTextRequest().apply{hintMaxChars=LIMIT+1;hintMaxLines=100}
        val e=ic.getExtractedText(req,0)
        if(e!=null && e.text!=null && e.startOffset==0 && e.partialStartOffset<0){
            val d=draftOf(e.text.toString(),e.selectionStart,e.selectionEnd)
            if(!d.selected){
                val before=ic.getTextBeforeCursor(LIMIT+1,0)?.toString()
                val after=ic.getTextAfterCursor(LIMIT+1,0)?.toString()
                check(before!=null && after!=null && before+after==d.message){"Select the text and retry."}
            }
            return d
        }
        val selected=ic.getSelectedText(0)?.toString()
        check(!selected.isNullOrBlank()){"This field needs a selection. Tap Select all."}
        return draftOf(selected,0,selected.length)
    }
    private fun edit(mode:String){
        if(!safe)return
        if(running)return notice("Previous request is finishing. Try again shortly.")
        if(!Engine.ready(this))return notice("A writer is required. Open WordLift 0.2 to download it.",true)
        val ic=currentInputConnection?:return notice("Tap the message box again.")
        val d=try{readDraft(ic)}catch(e:Exception){return notice(e.message?:"Select text and try again.")}
        val id=++session
        running=true
        val started=SystemClock.elapsedRealtime()
        val panelHeight=root.height-root.paddingTop-root.paddingBottom
        root.removeAllViews()
        val panel=col(14).apply{gravity=Gravity.CENTER}
        val line=row()
        line.item(ProgressBar(this),30,0,30)
        val progress=label("Rewriting on device…",16,textColor,true).apply{accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE}
        line.item(progress,-2,0,0,1f,12)
        panel.item(line)
        panel.item(label(if(d.selected)"Using selected text" else "Using the full draft",14,accent),-2,12)
        panel.item(key("Cancel",secondary,textColor,16,18){session++;notice("Preview cancelled. Your draft is unchanged.")},44,18)
        root.item(panel, if(panelHeight>0)(panelHeight/resources.displayMetrics.density).toInt() else 260)
        progress.postDelayed(object:Runnable{override fun run(){
            if(id!=session||!running||!progress.isAttachedToWindow)return
            val t=(SystemClock.elapsedRealtime()-started)/1000
            progress.text="Rewriting on device…  ${t}s"
            progress.postDelayed(this,1000)
        }},1000)
        Engine.run({Engine.rewrite(applicationContext,d.source,mode)}){out,err->
            running=false
            if(id!=session||!safe)return@run
            if(out==null){notice(err?:"Please try again.");return@run}
            root.removeAllViews()
            root.item(label(warning(d.source,out),14,accent,true),-2,9)
            val text=label(out,18,textColor).apply{setPadding(dp(12),dp(10),dp(12),dp(10))}
            root.item(ScrollView(this).apply{background=shape(face,14);addView(text)},if(compact)92 else 160,10)
            val bar=row()
            bar.addKey(key("Cancel",secondary,textColor,15,18){notice("")})
            bar.addKey(key("Copy",secondary,textColor,15,18){
                getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("WordLift",out))
                notice("Copied. Paste where you want it.")
            })
            bar.addKey(key("Replace",accent,contrast,15,18){applyDraft(id,d,out)},1.2f)
            root.item(bar,-2,10)
        }
    }
    private fun applyDraft(id:Int,d:Draft,out:String){
        val ic=currentInputConnection
        if(ic==null||!safe||session!=id)return notice("Message changed. Try again.")
        try{
            if(!d.matches(readDraft(ic)))return notice("Draft changed. Rewrite again.")
            ic.beginBatchEdit()
            try{
                if(!d.selected && !ic.setSelection(d.start,d.end))return notice("Select all and try again.")
                if(ic.getSelectedText(0)?.toString()!=d.source)return notice("Selection changed. Please retry.")
                if(!ic.commitText(out,1))return notice("Cannot replace here. Try Copy.")
            }finally{ic.endBatchEdit()}
            notice("")
        }catch(e:Exception){notice("Could not verify the draft. Select all and retry.")}
    }
}
