package `in`.wordlift.offline
import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.*
import android.view.inputmethod.*
import android.widget.*
import android.graphics.Color

class Keys:InputMethodService(){
    private lateinit var root:LinearLayout
    private var shift=false
    private var symbols=false
    private var session=0
    private var safe=false
    private var working=false
    override fun onCreateInputView():View{
        root=col(4).apply{setBackgroundColor(mist)}
        render()
        return root
    }
    override fun onStartInput(info:EditorInfo?,restarting:Boolean){
        super.onStartInput(info,restarting)
        session++;working=false;shift=false
        val type=info?.inputType?:0
        symbols=(type and 15)==InputType.TYPE_CLASS_NUMBER
        safe=(type and 15)==InputType.TYPE_CLASS_TEXT && (type and 0xff0) in listOf(0,0x30,0x40,0x50,0xa0) &&
            (info!!.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)==0 &&
            !Regex("otp|password|passcode|card|pin|cvv|payment|verification",RegexOption.IGNORE_CASE).containsMatchIn("${info.hintText} ${info.fieldName}")
        if(::root.isInitialized)render()
    }
    override fun onFinishInput(){session++;working=false;safe=false;if(::root.isInitialized)root.removeAllViews();super.onFinishInput()}
    private fun render(){
        root.removeAllViews()
        if(safe){
            val tools=row()
            for((title,m) in listOf("Fix" to "Fix grammar","Professional" to "Professional","English" to "English")){
                tools.cell(btn(title,pine,Color.WHITE){edit(m)}.apply{textSize=13f},40)
            }
            root.item(tools,-2,2)
        }
        val rows=if(symbols)listOf("1234567890","@#₹%&*-+","!?.,:/()")else listOf("qwertyuiop","asdfghjkl","zxcvbnm")
        val height=if(resources.configuration.orientation==2)32 else 45
        for((i,letters) in rows.withIndex()){
            val r=row()
            if(i==2 && !symbols)r.cell(btn("⇧",if(shift)lime else paper){shift=!shift;render()},height,3)
            for(ch in letters){
                val v=if(shift)ch.uppercase() else ch.toString()
                r.cell(btn(v,Color.WHITE,ink){currentInputConnection?.commitText(v,1);if(shift){shift=false;render()}}.apply{setPadding(0,0,0,0);textSize=17f},height,3)
            }
            if(i==2)r.cell(btn("⌫",paper){
                currentInputConnection?.let{if(it.getSelectedText(0).isNullOrEmpty())it.deleteSurroundingTextInCodePoints(1,0) else it.commitText("",1)}
            }.apply{setPadding(0,0,0,0)},height,3)
            root.item(r,-2,4)
        }
        val last=row()
        last.item(btn(if(symbols)"ABC" else "123",paper){symbols=!symbols;render()},height,0,48)
        last.item(btn("Switch",paper){getSystemService(InputMethodManager::class.java).showInputMethodPicker()},height,0,66,0f,4)
        last.item(btn("space",Color.WHITE){currentInputConnection?.commitText(" ",1)},height,0,0,1f,4)
        last.item(btn(".",Color.WHITE){currentInputConnection?.commitText(".",1)},height,0,36,0f,4)
        last.item(btn("↵",pine,Color.WHITE){if(!sendDefaultEditorAction(true))sendKeyChar('\n')},height,0,49,0f,4)
        root.item(last,-2,4)
    }
    private fun edit(mode:String){
        if(!safe||working)return
        val connection=currentInputConnection?:return
        val text=connection.getSelectedText(0)?.toString()
        if(text.isNullOrBlank())return toast("Select text to rewrite first")
        if(!Engine.ready(this))return toast("Download a writer in WordLift first")
        val id=session;working=true
        root.removeAllViews()
        root.item(label("Writing on device…",18),76)
        root.item(btn("Cancel"){session++;working=false;render()},46)
        Engine.run({Engine.rewrite(applicationContext,text,mode)}){out,err->
            if(id!=session||!safe)return@run
            working=false
            if(out==null){toast(err?:"Try again");render();return@run}
            root.removeAllViews()
            root.item(label(warning(text,out),13),36)
            root.item(ScrollView(this).apply{addView(label(out,17))},120)
            val bar=row()
            bar.cell(btn("Cancel"){render()})
            bar.cell(btn("Replace",pine,Color.WHITE){
                val now=currentInputConnection
                if(id==session && safe && now!=null && now.getSelectedText(0)?.toString()==text)now.commitText(out,1)
                else toast("Selection changed. Select the text again.")
                render()
            })
            root.item(bar,-2,6)
        }
    }
}
