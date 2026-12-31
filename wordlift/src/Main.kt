package `in`.wordlift.offline
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.media.*
import android.os.*
import android.view.*
import android.view.inputmethod.InputMethodManager
import android.widget.*
import android.widget.LinearLayout.LayoutParams
import android.text.*
import java.io.File
import kotlin.math.roundToInt

val pine=0xff12483c.toInt()
val ink=0xff19362f.toInt()
val muted=0xff526b62.toInt()
val mist=0xffe4ede7.toInt()
val paper=0xfff5f6f1.toInt()
val lime=0xffd6fc93.toInt()
fun Context.dp(n:Int)=(resources.displayMetrics.density*n).roundToInt()
fun Context.shape(c:Int,r:Int=16)=GradientDrawable().also{it.setColor(c);it.cornerRadius=dp(r).toFloat()}
fun Context.label(s:String,size:Int=15,color:Int=ink,bold:Boolean=false)=TextView(this).apply{
    text=s;textSize=size.toFloat();setTextColor(color)
    if(bold)typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL)
    includeFontPadding=false
}
fun Context.btn(s:String,bg:Int=mist,fg:Int=pine,click:()->Unit)=Button(this).apply{
    isAllCaps=false;text=s;textSize=14f;minWidth=0;minimumWidth=0;minHeight=0;minimumHeight=0
    setTextColor(fg);setPadding(dp(6),0,dp(6),0);background=shape(bg,13);stateListAnimator=null
    setOnClickListener{click()}
}
fun Context.row()=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
fun Context.col(pad:Int=0)=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;val d=dp(pad);setPadding(d,d,d,d)}
fun LinearLayout.item(v:View,h:Int=-2,top:Int=0,w:Int=-1,weight:Float=0f,left:Int=0){
    fun dim(x:Int)=if(x<0)x else context.dp(x)
    addView(v,LayoutParams(dim(w),dim(h),weight).apply{setMargins(context.dp(left),context.dp(top),0,0)})
}
fun LinearLayout.cell(v:View,h:Int=46,gap:Int=7)=item(v,h,0,0,1f,if(childCount==0)0 else gap)
fun Context.toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_SHORT).show()
class Main:Activity(){
    private lateinit var draft:EditText
    private lateinit var output:EditText
    private lateinit var action:Button
    private lateinit var mic:Button
    private lateinit var note:TextView
    private lateinit var model:Button
    private lateinit var scroll:ScrollView
    private lateinit var result:LinearLayout
    private lateinit var summary:TextView
    private var mode=styles.keys.first()
    private val buttons=linkedMapOf<String,Button>()
    private var lang="hi"
    private var busy=false
    @Volatile private var recording=false
    @Volatile private var discard=false
    private var previous=""
    private val process get()=intent.action==Intent.ACTION_PROCESS_TEXT
    private val writable get()=process && !intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY,true)
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        lang=Engine.pref(this).getString("lang","hi")?:"hi"
        val body=col(19)
        scroll=ScrollView(this).apply{isFillViewport=true;addView(body)}
        scroll.setOnApplyWindowInsetsListener{v,i->v.setPadding(i.systemWindowInsetLeft,i.systemWindowInsetTop,i.systemWindowInsetRight,i.systemWindowInsetBottom);i}
        setContentView(scroll)
        val top=row()
        top.item(ImageView(this).apply{setImageResource(resources.getIdentifier("logo","drawable",packageName))},36,0,36)
        top.item(label("WordLift 0.4",20,ink,true),-2,0,0,1f,10)
        model=btn("Writer"){manager()}
        top.item(model,44,0,114)
        body.item(top)
        val head=row()
        head.item(label("Your draft",26,ink,true),-2,0,0,1f)
        var undo=""
        val clear=btn("Clear",paper){
            if(busy)return@btn
            if(draft.text.isNotEmpty()){undo=draft.text.toString();draft.setText("")}
            else if(undo.isNotEmpty()){draft.setText(undo);undo=""}
        }
        head.item(clear,44,0,64);body.item(head,-2,22)
        val card=col(14).apply{background=shape(Color.WHITE,20)}
        draft=editor("Type, paste or dictate a message…")
        val count=label("0 / 1600",12,muted)
        draft.addTextChangedListener(object:TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,a:Int,b:Int,d:Int){}
            override fun onTextChanged(s:CharSequence?,a:Int,b:Int,d:Int){
                count.text="${s?.length} / 1600";clear.text=if(s.isNullOrEmpty()&&undo.isNotEmpty())"Undo" else "Clear"
                if(::result.isInitialized)result.visibility=View.GONE
            }
            override fun afterTextChanged(s:Editable?){}
        })
        card.item(draft,138)
        val voice=row()
        mic=btn("Dictate",pine,Color.WHITE){toggle()}
        voice.item(mic,46,0,100)
        val language=btn(if(lang=="hi")"Hindi ▾" else "English ▾",paper){
            if(!busy)chooseLanguage()
        }
        languageButton=language
        voice.item(language,46,0,92,0f,7)
        count.gravity=Gravity.END;voice.item(count,-2,0,0,1f)
        card.item(voice,-2,10);body.item(card,-2,8)
        note=label("",13,muted);body.item(note,-2,10)
        body.item(label("Writing style",18,ink,true),-2,19)
        for(group in styles.keys.chunked(3)){
            val line=row()
            for(s in group){
                val b=btn(s){if(!busy){mode=s;result.visibility=View.GONE;refresh()}}
                b.textSize=13f
                buttons[s]=b;line.cell(b,48)
            };body.item(line,-2,8)
        }
        action=btn("Rewrite",pine,Color.WHITE){rewrite()}.apply{textSize=17f}
        body.item(action,55,16)
        result=col(15).apply{background=shape(Color.WHITE,20);visibility=View.GONE}
        result.item(label("Suggestion",19,pine,true))
        output=editor("");output.minLines=2;output.maxLines=12
        result.item(output,-2,10)
        summary=label("",13,muted);result.item(summary,-2,10)
        val use=row()
        use.cell(btn("Copy"){copy(output.text.toString())})
        use.cell(btn("Use draft",mist,pine){draft.setText(output.text);scroll.smoothScrollTo(0,0)})
        if(writable)use.cell(btn("Replace",pine,Color.WHITE){returnText(output.text.toString())})
        result.item(use,-2,12);body.item(result,-2,14)
        val extra=row()
        extra.cell(btn(if(writable)"Return draft" else "Copy draft",paper){if(writable)returnText(draft.text.toString()) else copy(draft.text.toString())})
        extra.cell(btn("Settings",paper){settings()})
        body.item(extra,-2,8)
        draft.setText(state?.getString("text")?:when(intent.action){
            Intent.ACTION_PROCESS_TEXT->intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            Intent.ACTION_SEND->intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
            else->""})
        body.isFocusableInTouchMode=true;body.requestFocus()
        if(intent.getBooleanExtra("writer",false))body.post{if(!isFinishing && !isDestroyed)manager()}
        refresh()
    }
    private lateinit var languageButton:Button
    private fun editor(h:String)=EditText(this).apply{
        background=null;hint=h;setHintTextColor(0xff788983.toInt());setTextColor(ink);textSize=18f
        inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        gravity=Gravity.TOP or Gravity.START;setPadding(0,0,0,0);setLineSpacing(0f,1.14f)
        setOnTouchListener{v,e->v.parent.requestDisallowInterceptTouchEvent(e.action!=MotionEvent.ACTION_UP && (v.canScrollVertically(1)||v.canScrollVertically(-1)));false}
    }
    private fun refresh(){
        for((s,b) in buttons){b.background=shape(if(mode==s)pine else mist,13);b.setTextColor(if(mode==s)Color.WHITE else ink);b.isSelected=mode==s}
        val ok=Engine.ready(this,mode)
        model.text=if(mode==QUICK&&ok)"Mend  ▾" else if(ok)"${Engine.selected(this).size}B  ▾" else "Get writer"
        action.text=if(ok)"Rewrite  →" else "Download writer  ↓"
        note.text=if(ok)"Voice and writing run on this device." else "Voice is ready offline. Download a writer to rewrite."
    }
    private fun copy(s:String){
        if(s.isBlank())return toast("Nothing to copy")
        getSystemService(android.content.ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Draft",s));toast("Copied")
    }
    private fun returnText(s:String){
        if(s.isBlank())return toast("Empty text")
        setResult(RESULT_OK,Intent().putExtra(Intent.EXTRA_PROCESS_TEXT,s));finish()
    }
    private fun chooseLanguage(){
        AlertDialog.Builder(this).setTitle("Spoken language").setItems(arrayOf("Hindi","English")){_,i->
            lang=if(i==0)"hi" else "en";languageButton.text=if(i==0)"Hindi ▾" else "English ▾"
            Engine.pref(this).edit().putString("lang",lang).apply()
        }.show()
    }
    private fun lock(flag:Boolean){
        busy=flag;action.isEnabled=!flag;draft.isEnabled=!flag;model.isEnabled=!flag
        if(!flag){mic.text="Dictate";refresh()}
    }
    private fun rewrite(){
        if(busy)return
        if(!Engine.ready(this,mode))return manager()
        val s=draft.text.toString().trim()
        if(s.isEmpty())return toast("Add some text first.")
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(draft.windowToken,0)
        previous=s;lock(true);action.text="Writing on device…";result.visibility=View.GONE
        val started=SystemClock.elapsedRealtime()
        Engine.run({Engine.rewrite(applicationContext,s,mode)}){value,err->
            if(isDestroyed)return@run
            lock(false)
            if(err!=null){note.text=err;toast(err)}else{
                output.setText(value);summary.text=warning(previous,value!!)+"  ·  ${(SystemClock.elapsedRealtime()-started)/100/10.0}s"
                result.visibility=View.VISIBLE;scroll.post{scroll.smoothScrollTo(0,result.top-dp(12))}
            }
        }
    }
    private fun toggle(){
        if(recording){recording=false;mic.text="Wait…";note.text="Transcribing on device…";return}
        if(busy)return
        if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(arrayOf(android.Manifest.permission.RECORD_AUDIO),1);return
        }
        result.visibility=View.GONE;discard=false;recording=true;lock(true);mic.text="■  Stop";note.text="Starting microphone…"
        val language=lang
        Engine.run({
            val min=AudioRecord.getMinBufferSize(16000,16,2);check(min>0){"Microphone unavailable"}
            val r=AudioRecord(MediaRecorder.AudioSource.MIC,16000,16,2,maxOf(min*2,8192))
            val pcm=ShortArray(60*16000);var n=0
            try{
                r.startRecording()
                check(r.recordingState==AudioRecord.RECORDSTATE_RECORDING){"Microphone busy"}
                while(recording && n<pcm.size){
                    val k=r.read(pcm,n,minOf(1600,pcm.size-n));check(k>0){"No microphone input"}
                    if(n/16000!=(n+k)/16000 || n==0){
                        val secs=(n+k)/16000
                        Engine.ui.post{if(recording)note.text="Listening  ·  ${secs}s / 60s  ·  Tap Stop to finish"}
                    };n+=k
                }
            }finally{r.release();recording=false}
            check(!discard && n>3200){"Recording stopped"}
            Engine.ui.post{mic.text="Wait…";note.text="Transcribing on device…"}
            Engine.voice(applicationContext,language,pcm.copyOf(n))
        }){v,e->
            if(isDestroyed)return@run
            recording=false;lock(false)
            if(e!=null)note.text=e else if(!discard){if(draft.length()>0)draft.append(" ");draft.append(v);draft.setSelection(draft.length());if(language=="hi")note.text="Check the Hindi transcript before rewriting."}
        }
    }
    override fun onPause(){if(recording){discard=true;recording=false};super.onPause()}
    override fun onRequestPermissionsResult(code:Int,p:Array<out String>,r:IntArray){
        super.onRequestPermissionsResult(code,p,r)
        if(code!=1)return
        if(r.firstOrNull()==PackageManager.PERMISSION_GRANTED)toggle() else note.text="Allow microphone access in Settings for dictation."
    }
    private val monitor=object:Runnable{
        override fun run(){
            if(!busy){
                if(Download.active>=0){
                    tracking=true;note.text=Download.status;action.text=if(Engine.ready(this@Main,mode))"Rewrite  →" else "View download"
                }else if(tracking){tracking=false;refresh();note.text=Download.status}
            }
            Engine.ui.postDelayed(this,1000)
        }
    }
    private var tracking=false
    override fun onResume(){
        super.onResume()
        if(!busy)refresh()
        Engine.ui.removeCallbacks(monitor);Engine.ui.post(monitor)
    }
    override fun onStop(){Engine.ui.removeCallbacks(monitor);super.onStop()}
    private fun getWriter(i:Int){
        try{
            startForegroundService(Intent(this,WriterService::class.java).putExtra("pack",i))
            tracking=true
            if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED && !Engine.pref(this).getBoolean("asked",false)){
                Engine.pref(this).edit().putBoolean("asked",true).apply()
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),2)
            }
        }catch(e:Exception){Download.status="Open WordLift to retry the download."}
    }
    private fun manager(){
        if(busy)return
        val v=col(20)
        v.item(label("Offline writer",23,ink,true))
        v.item(label("Mend powers Quick grammar for short English text only. Choose Qwen3 Lite or Standard for all other styles and translation. Downloads continue in the background. Tap Resume after an interruption.",14,muted),-2,10)
        val status=label("",14,pine,true)
        val choices=groups.mapIndexed{i,files->
            val p=files.first()
            val b=btn("",mist,pine){
                when{
                    Download.active==i->Download.pause=true
                    Download.active>=0->toast("Pause the current download first")
                    i==2 && files.all{it.installed(this)}->{mode=QUICK;Download.status="Quick grammar ready";refresh()}
                    i!=2 && p.installed(this)->{Engine.pref(this).edit().putInt("model",i).apply();Download.status="Selected ${p.size}B";refresh()}
                    else->getWriter(i)
                }
            };v.item(b,56,12);b
        }
        v.item(status,-2,12)
        v.item(label("Downloads come from Hugging Face. Your drafts and recordings stay on this phone.",13,muted),-2,12)
        val dialog=AlertDialog.Builder(this).setView(ScrollView(this).apply{addView(v)}).setPositiveButton("Done",null).create()
        dialog.setOnDismissListener{refresh()}
        dialog.show()
        v.post(object:Runnable{override fun run(){
            if(!dialog.isShowing || isDestroyed)return
            choices.forEachIndexed{i,b->
                val files=groups[i];val p=files.first();val prefix=if(i==2)"Mend · 150 MB" else if(i==0)"Lite · 397 MB" else "Standard · 1.11 GB"
                val label=when{
                    Download.active==i->"Pause"
                    i==2 && files.all{it.installed(this@Main)}->"Ready"
                    i!=2 && p.installed(this@Main)->if(Engine.selected(this@Main)==p)"Selected" else "Use"
                    files.any{it.installed(this@Main)||Download.partial(this@Main,it).length()>0}->"Resume"
                    else->"Download"
                }
                b.text="$prefix   ·   $label"
            }
            status.text=Download.status;v.postDelayed(this,400)
        }})
    }
    private fun settings(){
        AlertDialog.Builder(this).setTitle("WordLift AI").setItems(arrayOf("Offline writer","Enable optional keyboard","Choose keyboard","Remove writing models","Privacy & licenses","Keyboard height","Check for updates")){_,i->
            when(i){
                0->manager()
                1->startActivity(Intent(android.provider.Settings.ACTION_INPUT_METHOD_SETTINGS))
                2->getSystemService(InputMethodManager::class.java).showInputMethodPicker()
                3->if(busy||Download.active!=-1)toast("Finish or pause first") else AlertDialog.Builder(this).setMessage("Remove all downloaded writers and partial downloads?").setPositiveButton("Remove"){_,_->groups.flatten().forEach{it.file(this).delete();Download.partial(this,it).delete()};Download.status="";refresh()}.setNegativeButton("Cancel",null).show()
                5->AlertDialog.Builder(this).setTitle("Keyboard height").setItems(arrayOf("Compact","Standard","Tall")){_,n->
                    Engine.pref(this).edit().putInt("scale",listOf(90,100,110)[n]).apply()
                    toast("Reopen the keyboard to apply")
                }.show()
                6->runCatching{startActivity(Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://github.com/ajeetchoubey/wordlift-ai/releases")))}.onFailure{toast("Open the WordLift releases page on GitHub")}
                4->AlertDialog.Builder(this).setTitle("On this device").setMessage("No account, message history or cloud rewriting. Recording stops when you leave. Only copy text you want on the system clipboard. Internet access is used for model downloads.\n\nWordLift AI 0.4 • TinyASR (Telegram), Qwen3 (Qwen Team, Unsloth GGUF), Silero VAD, llama.cpp and Kotlin.\n\n"+assets.open("licenses.txt").bufferedReader().use{it.readText()}).setPositiveButton("Close",null).show()
            }
        }.show()
    }
}
