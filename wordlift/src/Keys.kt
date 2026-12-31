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
    private val rowDp get()=rowSize(resources.configuration.screenHeightDp,compact,Engine.pref(this).getInt("scale",100))
    private val gap get()=if(compact)3 else 5
    private val stripDp get()=if(compact)38 else 48
    private var message=""
    private var missing=false
    private var suppress=false
    private var emoji=-1
    private var extra=false
    private var caps=false
    private var lastShift=0L
    private var pending:InlineEdit?=null
    private var loading=false
    private var started=0L
    private lateinit var strip:LinearLayout
    private var navBottom=0

    override fun onEvaluateFullscreenMode()=false
    private fun pad(){
        root.setPadding(dp(5),dp(2),dp(5),maxOf(dp(if(compact)6 else 24),navBottom)+dp(5))
    }
    override fun onCreateInputView():View{
        root=col()
        pad()
        root.setOnApplyWindowInsetsListener{_,i->
            navBottom=if(Build.VERSION.SDK_INT>=30)i.getInsets(WindowInsets.Type.navigationBars()).bottom else i.systemWindowInsetBottom
            pad()
            i
        }
        render()
        return root
    }
    override fun onStartInput(info:EditorInfo?,restarting:Boolean){
        super.onStartInput(info,restarting)
        session++;loading=false;pending=null;shift=false;caps=false;message="";missing=false;emoji=-1;extra=false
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
    private fun leave(){
        if(pending!=null)resolve(false)
        session++;loading=false;pending=null;message="";missing=false
        if(::root.isInitialized)root.removeAllViews()
    }
    override fun onFinishInputView(finishingInput:Boolean){leave();super.onFinishInputView(finishingInput)}
    override fun onFinishInput(){leave();safe=false;super.onFinishInput()}
    override fun onDestroy(){session++;safe=false;pending=null;super.onDestroy()}
    private fun key(s:String,bg:Int=face,fg:Int=textColor,font:Int=21,round:Int=7,action:()->Unit):Button{
        val v=btn(s,bg,fg,action)
        v.textSize=font.toFloat();v.setPadding(0,0,0,0);v.isSingleLine=true
        v.background=StateListDrawable().apply{
            addState(intArrayOf(android.R.attr.state_pressed),shape(secondary,round))
            addState(intArrayOf(),shape(bg,round))
        }
        v.setOnClickListener{it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);action()}
        return v
    }
    private fun LinearLayout.addKey(v:View,weight:Float=1f,h:Int=rowDp){
        item(v,h,0,0,weight,if(childCount==0)0 else 4)
    }
    private fun beforeKey():Boolean{
        if(pending!=null){notice("Tap ✓ to keep or × to restore first.");return false}
        if(loading){session++;loading=false;notice("Rewrite cancelled because you typed.")}
        else if(message.isNotBlank())notice("")
        return true
    }
    private fun insert(s:String){
        if(!beforeKey())return
        currentInputConnection?.commitText(s,1)
        if(shift && !caps){shift=false;render()}
    }
    private fun backspace(){
        if(!beforeKey())return
        currentInputConnection?.let{
            if(it.getSelectedText(0).isNullOrEmpty())it.deleteSurroundingTextInCodePoints(1,0) else it.commitText("",1)
        }
    }
    private fun backKey():Button{
        val b=key("⌫",secondary,textColor,23,16){if(!suppress)backspace()}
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
    private fun updateBar(){
        if(!safe||!::strip.isInitialized)return
        strip.removeAllViews()
        fun caption(s:String)=label(s,14,accent,true).apply{
            maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END
            accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        fun cross(desc:String,f:()->Unit){
            strip.item(key("×",secondary,textColor,26,24,f).apply{contentDescription=desc},stripDp-2,0,52,0f,6)
        }
        when{
            loading->{
                strip.item(ProgressBar(this).apply{indeterminateTintList=android.content.res.ColorStateList.valueOf(accent)},22,0,22,0f,8)
                val progress=caption("Rewriting…")
                strip.item(progress,-2,0,0,1f,10)
                cross("Cancel rewrite"){session++;loading=false;notice("")}
                val id=session
                progress.postDelayed(object:Runnable{override fun run(){
                    if(id!=session||!loading||!progress.isAttachedToWindow)return
                    progress.text="Rewriting…  ${(SystemClock.elapsedRealtime()-started)/1000}s"
                    progress.postDelayed(this,1000)
                }},1000)
            }
            pending!=null->{
                strip.item(caption(message.ifBlank{"Review in the text box"}),-2,0,0,1f,7)
                cross("Reject and restore original"){resolve(false)}
                strip.item(key("✓",accent,contrast,25,24){resolve(true)}.apply{contentDescription="Accept rewrite"},stripDp-2,0,58,0f,6)
            }
            message.isNotEmpty()->{
                strip.item(caption(message),-2,0,0,1f,6)
                if(missing)strip.item(key("Get writer",accent,contrast,13,18){
                    startActivity(Intent(this,Main::class.java).putExtra("writer",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                },38,0,94)
                cross("Dismiss"){notice("")}
            }
            else->for((title,mode) in listOf("✦  Fix" to "Fix grammar","Professional" to "Professional","English" to "English")){
                strip.addKey(key(title,base,accent,15,20){edit(mode)},if(mode=="Professional")1.55f else 1f,stripDp)
            }
        }
    }
    private fun render(){
        root.removeAllViews();root.setBackgroundColor(base)
        if(safe){strip=row();root.item(strip,stripDp);updateBar()}
        if(emoji>=0){emojiPanel();return}
        val lines=when{
            symbols && extra->listOf("~`|•√π÷×¶∆","£¢€¥₹^°={}","\\©®™[]<>","_…±≠∞§✓")
            symbols->listOf("1234567890","@#₹%&-+()$","*\"':;!?/","_.,=<>~")
            else->listOf("1234567890","qwertyuiop","asdfghjkl","zxcvbnm")
        }.let{if(compact && !symbols)it.drop(1) else it}
        for((index,line) in lines.withIndex()){
            val r=row()
            val last=index==lines.lastIndex
            if(line.length in 8..9 && !last){val p=resources.displayMetrics.widthPixels*(10-line.length)/20;r.setPadding(p,0,p,0)}
            if(last){
                val fn=if(symbols)key(if(extra)"1/2" else "2/2",secondary,textColor,15,16){extra=!extra;render()}
                    else key(if(caps)"⇪" else "⇧",if(shift)accent else secondary,if(shift)contrast else textColor,26,16){
                        val now=SystemClock.elapsedRealtime()
                        caps=!caps&&shift&&now-lastShift<400;shift=caps||!shift;lastShift=now;render()
                    }.apply{contentDescription="Shift. Double tap for caps lock"}
                r.addKey(fn,1.5f)
            }
            for(ch in line){
                val str=if(shift)ch.uppercase() else ch.toString()
                val digit=ch.isDigit()
                r.addKey(key(str,face,textColor,if(digit)17 else 21){insert(str)},1f,if(index==0&&!compact)rowDp-7 else rowDp)
            }
            if(last)r.addKey(backKey(),1.5f)
            root.item(r,-2,gap)
        }
        val bottom=row()
        bottom.addKey(key(if(symbols)"ABC" else "?123",secondary,textColor,15,22){symbols=!symbols;extra=false;shift=false;caps=false;render()},1.5f)
        bottom.addKey(key(","){insert(",")})
        bottom.addKey(key("😊",secondary,textColor,19,18){emoji=0;render()}.apply{contentDescription="Emoji"},1.1f)
        val space=key("English",face,textColor,14,20){insert(" ")}.apply{
            contentDescription="Space. Hold to switch keyboards"
            setOnLongClickListener{getSystemService(InputMethodManager::class.java).showInputMethodPicker();true}
        }
        bottom.addKey(space,4.2f)
        bottom.addKey(key("."){insert(".")})
        bottom.addKey(key("↵",accent,contrast,27,28){if(beforeKey()&&!sendDefaultEditorAction(true))sendKeyChar('\n')}.apply{contentDescription="Enter"},1.55f)
        root.item(bottom,-2,gap)
    }
    private fun emojiPanel(){
        val tabs=row()
        emojiPages.forEachIndexed{i,items->
            tabs.addKey(key(items.first(),if(i==emoji)secondary else base,textColor,19,12){emoji=i;render()},1f,rowDp-6)
        }
        root.item(tabs,-2,gap)
        val grid=col()
        val n=if(compact)12 else 8
        for(line in emojiPages[emoji].chunked(n)){
            val r=row()
            for(s in line)r.addKey(key(s,base,textColor,23){insert(s)},1f,if(compact)34 else 46)
            repeat(n-line.size){r.addKey(Space(this),1f,1)}
            grid.item(r)
        }
        root.item(ScrollView(this).apply{addView(grid)},if(compact)rowDp+gap+6 else 3*rowDp+2*gap-1,gap)
        val bar=row()
        bar.addKey(key("ABC",secondary,textColor,16,20){symbols=false;emoji=-1;render()},1.5f)
        bar.addKey(key("space",face,textColor,15,20){insert(" ")},4f)
        bar.addKey(backKey(),1.5f);root.item(bar,-2,gap)
    }
    private fun notice(msg:String,needsWriter:Boolean=false){
        message=msg;missing=needsWriter;updateBar()
    }
    private fun snapshot(ic:InputConnection):ExtractedText{
        val req=ExtractedTextRequest().apply{hintMaxChars=8192;hintMaxLines=500}
        val e=ic.getExtractedText(req,0)
        check(e!=null && e.text!=null && e.startOffset==0 && e.partialStartOffset<0){"This editor cannot preview text safely."}
        return e
    }
    private fun readDraft(ic:InputConnection):Draft{
        val e=snapshot(ic)
        val d=draftOf(e.text.toString(),e.selectionStart,e.selectionEnd)
        if(!d.selected){
            val before=ic.getTextBeforeCursor(LIMIT+1,0)?.toString()
            val after=ic.getTextAfterCursor(LIMIT+1,0)?.toString()
            check(before!=null && after!=null && before+after==d.message){"Select the text and retry."}
        }
        return d
    }
    private fun edit(mode:String){
        if(!safe||loading||pending!=null)return
        if(running)return notice("Previous rewrite is finishing. Try again shortly.")
        if(!Engine.ready(this))return notice("Download a writer first.",true)
        val ic=currentInputConnection?:return notice("Tap the message box again.")
        val d=try{readDraft(ic)}catch(e:Exception){return notice(e.message?:"Select text and retry.")}
        val id=++session
        loading=true;running=true;started=SystemClock.elapsedRealtime();notice("")
        Engine.run({Engine.rewrite(applicationContext,d.source,mode)}){out,err->
            running=false
            if(id!=session||!safe)return@run
            loading=false
            if(out.isNullOrBlank()){notice(err?:"Try again.");return@run}
            if(out==d.source){notice("No changes needed.");return@run}
            if(ic!==currentInputConnection){notice("Field changed. Try again.");return@run}
            val change=InlineEdit(d,out)
            try{
                check(d.matches(readDraft(ic)))
                ic.beginBatchEdit()
                try{
                    check(ic.finishComposingText())
                    check(ic.setSelection(d.start,d.end))
                    check(ic.getSelectedText(0)?.toString()==d.source)
                    check(ic.setComposingText(out,1))
                    pending=change
                }finally{ic.endBatchEdit()}
                val caution=warning(d.source,out)
                notice(if(caution.startsWith("Check names"))"Keep this rewrite?" else caution)
            }catch(e:Exception){notice("Draft changed or editor unavailable. Retry.")}
        }
    }
    private fun resolve(accept:Boolean){
        val change=pending?:return
        val ic=currentInputConnection?:return
        if(!safe)return
        try{
            val text=snapshot(ic).text.toString()
            if(change.resolve(text,accept)==null){
                pending=null;notice("Draft changed. New edits kept.");return
            }
            ic.beginBatchEdit()
            try{
                check(ic.finishComposingText())
                if(!accept){
                    check(ic.setSelection(change.original.start,change.end))
                    check(ic.getSelectedText(0)?.toString()==change.suggestion)
                    check(ic.commitText(change.original.source,1))
                }
                pending=null
            }finally{ic.endBatchEdit()}
            notice("")
        }catch(e:Exception){notice("Could not verify this edit. Try again.")}
    }
}
