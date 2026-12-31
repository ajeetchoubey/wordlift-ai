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
    private val compact get()=resources.configuration.orientation==Configuration.ORIENTATION_LANDSCAPE
    private val face=0x52ffffff
    private val secondary=0x17ffffff
    private val textColor=Color.WHITE
    private val base=Color.TRANSPARENT
    private val accent=0xffa8c8ff.toInt()
    private val contrast=0xff132e58.toInt()
    private val rowDp get()=rowSize(resources.configuration.screenHeightDp,compact,Engine.pref(this).getInt("scale",100))
    private val gap get()=if(compact)3 else 9
    private val stripDp get()=if(compact)38 else 44
    private var tools=false
    private var language:Suggest?=null
    private var dictating=false
    @Volatile private var listening=false
    private var waiting=false
    private val refreshWords=Runnable{
        if(::root.isInitialized && root.isAttachedToWindow && safe && !tools && !loading &&
            !dictating && pending==null && message.isBlank() && ::strip.isInitialized && strip.isAttachedToWindow)updateBar()
    }
    private fun schedule(){
        if(!::root.isInitialized)return
        root.removeCallbacks(refreshWords)
        if(safe && !tools)root.postDelayed(refreshWords,48)
    }
    override fun onUpdateSelection(oldSelStart:Int,oldSelEnd:Int,newSelStart:Int,newSelEnd:Int,candidatesStart:Int,candidatesEnd:Int){
        super.onUpdateSelection(oldSelStart,oldSelEnd,newSelStart,newSelEnd,candidatesStart,candidatesEnd)
        schedule()
    }
    override fun onCreate(){
        super.onCreate()
        Thread({
            val dictionary=applicationContext.assets.open("words.txt").bufferedReader().use{Suggest(it.readLines())}
            Engine.ui.post{language=dictionary;schedule()}
        },"WordLift vocabulary").start()
    }
    private fun glyph(kind:String,bg:Int=base,tint:Int=textColor,radius:Int=7,action:()->Unit):Button{
        return Glyph(this,kind,tint).apply{
            background=StateListDrawable().apply{
                addState(intArrayOf(android.R.attr.state_pressed),shape(0x88ffffff.toInt(),radius))
                addState(intArrayOf(),shape(bg,radius))
            }
            setOnClickListener{performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);action()}
        }
    }
    // Use one bounded editor query per suggestion update on recent Android.
    private fun contextBefore(ic:InputConnection):String?{
        if(!safe || symbols || emoji>=0)return null
        if(Build.VERSION.SDK_INT>=31){
            val nearby=ic.getSurroundingText(64,1,0)
            if(nearby!=null){
                val pos=nearby.selectionStart
                if(pos!=nearby.selectionEnd || pos !in 0..nearby.text.length ||
                    nearby.text.getOrNull(pos)?.let{Suggest.letter(it)}==true)return null
                return nearby.text.subSequence(0,pos).takeLast(64).toString()
            }
        }
        if(!ic.getSelectedText(0).isNullOrEmpty() ||
            ic.getTextAfterCursor(1,0)?.firstOrNull()?.let{Suggest.letter(it)}==true)return null
        return ic.getTextBeforeCursor(64,0)?.toString()
    }
    private fun suggestBar(){
        strip.item(glyph("Writing tools",base,0xbbffffff.toInt()){tools=true;updateBar()},stripDp,0,42)
        val ic=currentInputConnection
        val before=ic?.let{contextBefore(it)}
        val options=if(before!=null && before.lastOrNull()?.isDigit()!=true)language?.choices(before).orEmpty() else emptyList()
        if(options.isEmpty() || before.isNullOrBlank() || before.last() in ".!?"){
            strip.item(Space(this),1,0,0,1f)
            val paste=row().apply{background=shape(secondary,22)}
            paste.item(glyph("Paste"){pastePlain()},34,0,38)
            paste.item(key("Paste",base,textColor,14){pastePlain()},34,0,56)
            strip.item(paste,34,0,94)
            strip.item(Space(this),1,0,0,1f)
        }else{
            for((i,word) in options.withIndex()){
                if(i>0)strip.item(View(this).apply{setBackgroundColor(0x33ffffff)},23,0,1)
                val button=key(word,base,0xe0ffffff.toInt(),18){
                    if(ic!=null && ic===currentInputConnection && safe && beforeKey()){
                        val current=ic.getTextBeforeCursor(64,0)?.toString()
                        val after=ic.getTextAfterCursor(1,0)?.toString()?:return@key
                        if(current!=before || !ic.getSelectedText(0).isNullOrEmpty() ||
                            after.firstOrNull()?.let{Suggest.letter(it)}==true){schedule();return@key}
                        val fragment=Suggest.prefix(before)
                        val replacement=word+if(after.isEmpty())" " else ""
                        ic.beginBatchEdit()
                        try{
                            ic.finishComposingText()
                            if(fragment.isEmpty())ic.commitText(replacement,1)
                            else{
                                val e=snapshot(ic)
                                val end=e.selectionEnd
                                val start=end-fragment.length
                                if(start>=0 && end==e.selectionStart && end<=e.text.length &&
                                    e.text.subSequence(start,end).toString()==fragment &&
                                    ic.setSelection(start,end) && ic.getSelectedText(0)?.toString()==fragment)
                                    ic.commitText(replacement,1)
                            }
                        }catch(_:Exception){notice("Editor cannot complete this word.")}
                        finally{ic.endBatchEdit()}
                        if(shift&&!caps){shift=false;render()}else schedule()
                    }
                }
                button.setAutoSizeTextTypeUniformWithConfiguration(10,18,1,android.util.TypedValue.COMPLEX_UNIT_DIP)
                button.ellipsize=android.text.TextUtils.TruncateAt.END
                strip.item(button,stripDp,0,0,1f)
            }
        }
        strip.item(glyph("Microphone",0x50ffffff,0xe0ffffff.toInt(),24){dictate()},34,0,34,0f,4)
        strip.item(Space(this),1,0,4)
    }
    private fun pastePlain(){
        if(!safe)return
        val clip=getSystemService(android.content.ClipboardManager::class.java).primaryClip
        val text=if(clip!=null && clip.itemCount>0)clip.getItemAt(0).text else null
        if(!text.isNullOrBlank())insert(text.toString())else notice("No text to paste.")
    }
    private fun dictate(){
        if(!safe||running||waiting)return
        if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED)
            return notice("In WordLift, tap Dictate and allow microphone access.")
        val ic=currentInputConnection?:return
        val id=++session
        val language=Engine.pref(this).getString("lang","hi")?:"hi"
        listening=true;waiting=true;dictating=true;updateBar()
        Engine.run({
            val min=android.media.AudioRecord.getMinBufferSize(16000,16,2)
            check(min>0 && listening){"Microphone unavailable."}
            val recorder=android.media.AudioRecord(android.media.MediaRecorder.AudioSource.MIC,16000,16,2,maxOf(min*2,8192))
            val pcm=ShortArray(30*16000)
            var n=0
            try{
                recorder.startRecording()
                check(recorder.recordingState==android.media.AudioRecord.RECORDSTATE_RECORDING){"Microphone busy."}
                while(listening && n<pcm.size){
                    val count=recorder.read(pcm,n,minOf(1600,pcm.size-n))
                    check(count>0){"No microphone input."}
                    n+=count
                }
            }finally{recorder.release();listening=false}
            Engine.ui.post{if(session==id)updateBar()}
            check(n>3200){"Recording too short."}
            Engine.voice(applicationContext,language,pcm.copyOf(n))
        }){out,err->
            waiting=false
            if(id==session && safe){
                dictating=false
                if(out!=null && ic===currentInputConnection){ic.commitText(out,1);notice("")}
                else notice(err?:"Input changed.")
            }
        }
    }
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
    private val landscape by lazy {
        assets.open("valley.png").use{android.graphics.BitmapFactory.decodeStream(it)}
    }
    override fun onCreateInputView():View{
        val frame=col()
        frame.setBackgroundColor(Color.BLACK)
        root=col()
        root.setPadding(0,0,0,dp(if(compact)5 else 19))
        root.background=object:android.graphics.drawable.LayerDrawable(arrayOf<android.graphics.drawable.Drawable>(
            android.graphics.drawable.BitmapDrawable(resources,landscape).apply{gravity=Gravity.FILL},
            android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x98000000.toInt(),0x81000000.toInt(),0x6a000000)))){
            // An intrinsic bitmap size must never stretch the IME window.
            override fun getMinimumHeight()=0
            override fun getMinimumWidth()=0
        }
        frame.item(root)
        fun inset(px:Int){
            val bottom=if(Build.VERSION.SDK_INT>=35 && !compact)maxOf(px,dp(48)) else px
            frame.setPadding(0,0,0,bottom)
        }
        inset(0)
        frame.setOnApplyWindowInsetsListener{_,i->
            navBottom=if(Build.VERSION.SDK_INT>=30)i.getInsets(WindowInsets.Type.navigationBars()).bottom else i.systemWindowInsetBottom
            inset(navBottom)
            i
        }
        render()
        return frame
    }
    override fun onStartInput(info:EditorInfo?,restarting:Boolean){
        super.onStartInput(info,restarting)
        session++;listening=false;dictating=false;tools=false;loading=false;pending=null;shift=false;caps=false;message="";missing=false;emoji=-1;extra=false
        val type=info?.inputType?:0
        symbols=(type and 15)==InputType.TYPE_CLASS_NUMBER
        safe=(type and 15)==InputType.TYPE_CLASS_TEXT && (type and 0xff0) in listOf(0,0x30,0x40,0x50,0xa0) &&
            (info!!.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)==0 &&
            !Regex("otp|password|passcode|card|pin|cvv|payment|verification",RegexOption.IGNORE_CASE).containsMatchIn("${info.hintText} ${info.fieldName}")
        if(::root.isInitialized && isInputViewShown)render()
    }
    override fun onStartInputView(info:EditorInfo?,restarting:Boolean){
        super.onStartInputView(info,restarting)
        if(::root.isInitialized){render();root.requestApplyInsets()}
    }
    private fun leave(){
        if(pending!=null)resolve(false)
        session++;listening=false;dictating=false;tools=false;loading=false;pending=null;message="";missing=false
        if(::root.isInitialized)root.removeAllViews()
    }
    override fun onFinishInputView(finishingInput:Boolean){leave();super.onFinishInputView(finishingInput)}
    override fun onFinishInput(){leave();safe=false;super.onFinishInput()}
    override fun onDestroy(){session++;listening=false;safe=false;pending=null;super.onDestroy()}
    private fun key(s:String,bg:Int=face,fg:Int=textColor,font:Int=21,round:Int=7,action:()->Unit):Button{
        val v=btn(s,bg,fg,action)
        v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,font.toFloat())
        v.typeface=android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.NORMAL)
        v.letterSpacing=0f;v.includeFontPadding=false;v.gravity=Gravity.CENTER
        v.setPadding(0,0,0,0);v.isSingleLine=true
        v.background=StateListDrawable().apply{
            addState(intArrayOf(android.R.attr.state_pressed),shape(0x88ffffff.toInt(),round))
            addState(intArrayOf(),shape(bg,round))
        }
        v.setOnClickListener{it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);action()}
        return v
    }
    private fun LinearLayout.addKey(v:View,weight:Float=1f,h:Int=rowDp){
        item(v,h,0,0,weight,if(childCount==0)0 else if(compact)4 else 6)
    }
    private fun beforeKey():Boolean{
        if(dictating){listening=false;dictating=false;session++;notice("")}
        if(tools){tools=false;updateBar()}
        if(pending!=null){notice("Tap ✓ to keep or × to restore first.");return false}
        if(loading){session++;loading=false;notice("Rewrite cancelled because you typed.")}
        else if(message.isNotBlank())notice("")
        return true
    }
    private fun insert(s:String){
        if(!beforeKey())return
        currentInputConnection?.commitText(s,1);schedule()
        if(shift && !caps){shift=false;render()}
    }
    private fun backspace(){
        if(!beforeKey())return
        currentInputConnection?.let{
            if(it.getSelectedText(0).isNullOrEmpty())it.deleteSurroundingTextInCodePoints(1,0) else it.commitText("",1)
        }
    }
    private fun backKey():Button{
        val b=glyph("Backspace",0x0effffff,0xbaffffff.toInt()){if(!suppress)backspace()}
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
        val side=dp(if(compact)6 else 12)
        strip.setPadding(side,0,side,0)
        strip.setBackgroundColor(0x63000000)
        fun caption(s:String)=label(s,14,accent,true).apply{
            maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END
            accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        fun cross(desc:String,f:()->Unit){
            strip.item(key("×",secondary,textColor,26,24,f).apply{contentDescription=desc},stripDp-2,0,52,0f,6)
        }
        when{
            dictating->{
                strip.item(caption(if(listening)"Listening…  ·  30s max" else "Transcribing…"),-2,0,0,1f,8)
                if(listening)strip.item(key("Stop",accent,contrast,15,20){listening=false;updateBar()},36,0,76)
                cross("Cancel dictation"){session++;listening=false;dictating=false;notice("")}
            }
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
            tools->{
                strip.item(key("‹",secondary,textColor,26,20){tools=false;updateBar()}.apply{contentDescription="Word suggestions"},36,0,36)
                for((title,mode) in listOf("Quick" to QUICK,"Fix" to "Fix grammar","Professional" to "Professional","English" to "English")){
                    val button=key(title,base,textColor,15,15){tools=false;edit(mode)}
                    button.setAutoSizeTextTypeUniformWithConfiguration(10,15,1,android.util.TypedValue.COMPLEX_UNIT_DIP)
                    strip.item(button,stripDp,0,0,when(title){"Professional"->1.8f;"Fix"->0.62f; "English"->1.15f;else->1f})
                }
            }
            else->suggestBar()
        }
    }
    private fun keyRow(indent:Int=0)=row().apply{
        val side=dp(if(compact)9 else 16)
        val half=(resources.displayMetrics.widthPixels-side*2+dp(6))/20
        val padding=side+indent*half
        setPadding(padding,0,padding,0)
    }
    private fun render(){
        root.removeAllViews()
        strip=row();root.item(strip,stripDp)
        if(safe)updateBar() else{
            strip.setBackgroundColor(0x63000000)
            strip.item(label("WordLift",14,Color.WHITE).apply{gravity=Gravity.CENTER})
        }
        if(emoji>=0){emojiPanel();return}
        val lines=when{
            symbols && extra->listOf("~`|•√π÷×¶∆","£¢€¥₹^°={}","\\©®™[]<>","_…±≠∞§✓")
            symbols->listOf("1234567890","@#₹%&-+()$","*\"':;!?/","_.,=<>~")
            else->listOf("1234567890","qwertyuiop","asdfghjkl","zxcvbnm")
        }.let{if(compact && !symbols)it.drop(1) else it}
        for((index,line) in lines.withIndex()){
            val last=index==lines.lastIndex
            val r=keyRow(if(line.length in 8..9 && !last)10-line.length else 0)
            if(last){
                val fn=if(symbols)key(if(extra)"1/2" else "2/2",secondary,textColor,15,16){extra=!extra;render()}
                    else glyph(if(caps)"Caps lock" else "Shift",if(shift)accent else 0x0effffff,if(shift)contrast else 0xbaffffff.toInt()){
                        val now=SystemClock.elapsedRealtime()
                        caps=!caps&&shift&&now-lastShift<400;shift=caps||!shift;lastShift=now;render()
                    }.apply{contentDescription="Shift. Double tap for caps lock"}
                r.addKey(fn,1.57f)
            }
            for(ch in line){
                val str=if(shift)ch.uppercase() else ch.toString()
                r.addKey(key(str,face,textColor,if(symbols || compact)22 else 28){insert(str)},1f,if(index==0&&!compact)rowDp-3 else rowDp)
            }
            if(last)r.addKey(backKey(),1.57f)
            root.item(r,-2,gap)
        }
        val bottom=keyRow()
        val h=rowDp+if(compact)0 else 3
        bottom.addKey(key(if(symbols)"ABC" else "?123",0x0effffff,0xbaffffff.toInt(),18,24){
            symbols=!symbols;extra=false;shift=false;caps=false;render()
        }.apply{typeface=android.graphics.Typeface.DEFAULT_BOLD},1.57f,h)
        bottom.addKey(key(",",0x0effffff,0xbaffffff.toInt(),26){insert(",")},1f,h)
        bottom.addKey(glyph("Emoji",face){emoji=0;render()},1f,h)
        val space=key("HG · EN",face,textColor,14,7){insert(" ")}.apply{
            contentDescription="Space. Hold to switch keyboards"
            setOnLongClickListener{getSystemService(InputMethodManager::class.java).showInputMethodPicker();true}
        }
        bottom.addKey(space,4.46f,h)
        bottom.addKey(key(".",0x0effffff,0xbaffffff.toInt(),26){insert(".")},1f,h)
        bottom.addKey(glyph("Enter",0xff6196f6.toInt(),Color.WHITE,30){
            if(beforeKey()&&!sendDefaultEditorAction(true))sendKeyChar('\n')
        },1.57f,h)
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
        bar.addKey(backKey(),1.57f);root.item(bar,-2,gap)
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
        if(running||waiting)return notice("Previous rewrite is finishing. Try again shortly.")
        if(!Engine.ready(this,mode))return notice(if(mode==QUICK)"Download Mend for Quick grammar." else "Download a Qwen writer first.",true)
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
