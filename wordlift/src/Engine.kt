package `in`.wordlift.offline
import android.content.Context
import android.os.*
import java.io.*
import java.net.*
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.zip.GZIPInputStream
import org.json.JSONArray

object Native {
    init { System.loadLibrary("wordlift") }
    external fun write(path:String,prompt:ByteArray):ByteArray
    external fun hear(dir:String,lang:String,data:ShortArray):ByteArray
}
data class Pack(val size:String,val rev:String,val bytes:Long,val hash:String) {
    val filename="Qwen3-${size}B-Q4_K_M.gguf"
    val url="https://huggingface.co/unsloth/Qwen3-${size}B-GGUF/resolve/$rev/$filename"
    fun file(c:Context)=File(c.filesDir,filename)
}
val packs=listOf(
 Pack("0.6","50968a4468ef4233ed78cd7c3de230dd1d61a56b",396705472L,"ac2d97712095a558e31573f62f466a3f9d93990898b0ec79d7c974c1780d524a"),
 Pack("1.7","d7f544eead698dbd1f15126ef60b45a1e1933222",1107409472L,"b139949c5bd74937ad8ed8c8cf3d9ffb1e99c866c823204dc42c0d91fa181897"))
val styles=linkedMapOf(
 "Fix grammar" to "Correct grammar, punctuation and spelling. Keep the original language and tone.",
 "Professional" to "Rewrite as a concise, polite professional message in English.",
 "English" to "Translate from Hindi or Hinglish to natural English.",
 "Friendly" to "Rewrite in warm, casual English.",
 "Shorten" to "Shorten the text without losing essential information.",
 "Hindi" to "Translate into natural Hindi using Devanagari script.")
fun prompt(text:String,mode:String):String {
    val source=text.replace("<|","< |")
    if(mode!="Fix grammar"){
        val action=when(mode){
            "Professional"->"Rewrite the following message in professional English."
            "English"->"Translate the following Hindi or Hinglish message to English."
            else->styles.getValue(mode)
        }
        return "<|im_start|>user\n$action Output only the rewrite.\n\n$source<|im_end|>\n<|im_start|>assistant\n<think>\n\n</think>\n\n"
    }
    return "<|im_start|>system\nYou are a writing editor. ${styles.getValue(mode)} Preserve names, numbers, dates and intent. Return only the edited text. Never answer the message or add facts.<|im_end|>\n<|im_start|>user\n$source<|im_end|>\n<|im_start|>assistant\n<think>\n\n</think>\n\n"
}
fun warning(a:String,b:String):String {
    val r=Regex("""https?://\S+|[\w.+-]+@[\w.-]+|\p{N}+""")
    fun parts(s:String)=r.findAll(s).map{it.value}.toList().sorted()
    val neg=Regex("""(?i)\b(nahi|nahin|nhi|नहीं|नही|मत|not|cannot|cant|dont|doesnt|didnt|isnt|wasnt|wont|couldnt|shouldnt|never|no|unable|\w+n['’]t)\b""")
    if(neg.containsMatchIn(a)!=neg.containsMatchIn(b))return "Check carefully. The meaning may have reversed."
    if(parts(a)==parts(b) && Regex("""[ऀ-ॿ]|(?i)\b(kal|aaj|hai|mera|mujhe|mai|mein|kya|nahi|nhi)\b""").containsMatchIn(a))return "Hindi and Hinglish are experimental. Verify the meaning."
    return if(parts(a)!=parts(b)) "Check numbers and links. They changed." else if(a.trim()==b.trim()) "No changes suggested." else "Check names, dates and meaning before using."
}
object Engine {
    val queue=Executors.newSingleThreadExecutor()
    val ui=Handler(Looper.getMainLooper())
    fun pref(c:Context)=c.getSharedPreferences("writer",0)
    fun selected(c:Context)=packs[pref(c).getInt("model",0)]
    fun ready(c:Context)=selected(c).let{it.file(c).length()==it.bytes}
    fun run(task:()->String, callback:(String?,String?)->Unit){
        queue.execute {
            try {val result=task(); ui.post {callback(result,null)}}
            catch(e:Throwable){val why=if(e is IllegalStateException)e.message else "Operation failed. Check free memory and try again."
                ui.post {callback(null,why?:"Please try again.")} }
        }
    }
    fun rewrite(c:Context,text:String,mode:String):String{
        check(text.isNotBlank()){"Add some text first."}
        check(text.length<=1600){"Select up to 1,600 characters."}
        check(ready(c)){"Download a writer in WordLift first."}
        val out=String(Native.write(selected(c).file(c).absolutePath,prompt(text,mode).toByteArray()),Charsets.UTF_8).substringAfterLast("</think>").trim()
        check(out.isNotBlank()){"No suggestion. Try another style."}
        return out
    }
    fun voice(c:Context,lang:String,pcm:ShortArray):String{
        for(n in listOf("vad",lang)){
            val f=File(c.filesDir,n)
            if(!f.exists()){
                val tmp=File(c.filesDir,n+".tmp")
                GZIPInputStream(c.assets.open(n+".gz")).use{a->tmp.outputStream().use{a.copyTo(it)}}
                check(tmp.renameTo(f)){"Free up space for voice recognition."}
            }
        }
        val result=JSONArray(String(Native.hear(c.filesDir.absolutePath,lang,pcm),Charsets.UTF_8))
        val words=StringBuilder()
        for(i in 0 until result.length()){
            val chunk=result.getJSONArray(i)
            for(j in 0 until chunk.length()){
                val word=chunk.getJSONObject(j)
                if(words.isNotEmpty() && !word.optBoolean("join"))words.append(" ")
                words.append(word.getString("text"))
            }
        }
        return words.toString().trim().also{check(it.isNotEmpty()){"No speech detected. Check the language and try again."}}
    }
}
object Download {
    @Volatile var percent=-1
    @Volatile var active=-1
    @Volatile var pause=false
    @Volatile var status=""
    private val io=Executors.newSingleThreadExecutor()
    fun partial(c:Context,p:Pack)=File(c.filesDir,p.filename+".part")
    fun start(c:Context,i:Int){
        if(active!=-1 || i !in packs.indices)return
        active=i; pause=false;status="Connecting…"
        io.execute {
            val p=packs[i];val tmp=partial(c,p)
            try {
                if(tmp.length()>p.bytes)tmp.delete()
                check(c.filesDir.usableSpace>p.bytes-tmp.length()+100000000){"Free up storage and retry."}
                while(tmp.length()<p.bytes && !pause){
                    val pos=tmp.length()
                    val conn=URL(p.url).openConnection() as HttpURLConnection
                    try{
                        conn.connectTimeout=25000;conn.readTimeout=45000
                        conn.setRequestProperty("Accept-Encoding","identity")
                        conn.setRequestProperty("Range","bytes=$pos-${minOf(p.bytes-1,pos+33554431)}")
                        val rc=conn.responseCode
                        check(rc==200 || (rc==206 && conn.getHeaderField("Content-Range")?.startsWith("bytes $pos-")==true)){"Download interrupted ($rc). Tap to resume."}
                        conn.inputStream.use{ins->FileOutputStream(tmp,rc==206).buffered().use{out->
                            val b=ByteArray(65536); var done=if(rc==206)pos else 0L
                            while(!pause){
                                val n=ins.read(b); if(n<0)break
                                done+=n;check(done<=p.bytes){"Unexpected file size."};out.write(b,0,n)
                                percent=(done*100/p.bytes).toInt()
                                status="Downloading  ·  ${done*100/p.bytes}%"
                            }
                        }}
                        check(pause || tmp.length()>pos){"No data received. Resume to retry."}
                    }finally{conn.disconnect()}
                }
                if(pause)status="Paused" else {
                    percent=-1;status="Verifying model…"
                    val md=MessageDigest.getInstance("SHA-256")
                    tmp.inputStream().use{val buf=ByteArray(131072);while(true){val n=it.read(buf);if(n<0)break;md.update(buf,0,n)}}
                    if(md.digest().joinToString(""){"%02x".format(it)}!=p.hash){tmp.delete();error("Verification failed. Download again.")}
                    check(tmp.renameTo(p.file(c))){"Unable to save model."}
                    Engine.pref(c).edit().putInt("model",i).apply()
                    status="Writer ready offline"
                }
            }catch(e:Exception){status=if(e is IllegalStateException)e.message?:"Retry download" else "Connection lost. Tap to resume."}
            finally{active=-1}
        }
    }
}
