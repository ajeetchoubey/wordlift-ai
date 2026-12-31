package `in`.wordlift.offline

import ai.onnxruntime.*
import java.io.*
import java.nio.LongBuffer

// Unigram Viterbi for printable English text. Reject unsupported pieces instead
// of silently substituting unknown tokens or normalizing emoji and markup.
class EnglishPieces(input:InputStream){
    private val ids=HashMap<String,Int>()
    private val pieces=Array(32000){""}
    private val scores=FloatArray(32000)
    init{
        DataInputStream(input.buffered()).use{stream->
            for(i in pieces.indices){
                val bytes=ByteArray(stream.readUnsignedShort())
                stream.readFully(bytes)
                pieces[i]=String(bytes,Charsets.UTF_8)
                scores[i]=stream.readFloat()
                if(i>=3)ids[pieces[i]]=i
            }
        }
    }
    fun encode(text:String):LongArray{
        require(text.isNotBlank() && text.length<=512 && text.all{it in ' '..'~'})
        val tokens=ArrayList<Long>()
        for(word in ("gec: "+text.trim()).split(' ')){
            if(word.isEmpty()) continue
            val s="▁$word"
            val score=FloatArray(s.length+1){Float.NEGATIVE_INFINITY}
            val path=IntArray(s.length+1)
            score[0]=0f
            for(i in s.indices) for(j in i+1..minOf(i+32,s.length)){
                val id=ids[s.substring(i,j)]?:continue
                val value=score[i]+scores[id]
                if(value>score[j]){score[j]=value;path[j]=id}
            }
            var end=s.length
            val reversed=ArrayList<Long>()
            while(end>0){
                val id=path[end]
                require(id>=3)
                reversed.add(id.toLong())
                end-=pieces[id].length
            }
            tokens.addAll(reversed.asReversed())
            require(tokens.size<=120)
        }
        tokens.add(1L)
        return tokens.toLongArray()
    }
    fun decode(ids:List<Int>)=ids.joinToString(""){pieces[it]}.replace('▁',' ').trim()
}

// Run on the single inference worker. Release native sessions before Qwen runs.
object Mend {
    private val env by lazy {OrtEnvironment.getEnvironment()}
    private fun tensor(data:LongArray)=OnnxTensor.createTensor(env,LongBuffer.wrap(data),longArrayOf(1,data.size.toLong()))
    private fun OrtSession.Result.tensor(name:String)=get(name).get() as OnnxTensor
    private val sessions=mutableMapOf<File,OrtSession>()
    fun release(){
        sessions.values.forEach{it.close()}
        sessions.clear()
    }
    private fun open(file:File)=sessions.getOrPut(file){
        OrtSession.SessionOptions().use{opt->
            opt.setIntraOpNumThreads(3)
            opt.setInterOpNumThreads(1)
            opt.addConfigEntry("session.intra_op.allow_spinning","0")
            env.createSession(file.absolutePath,opt)
        }
    }
    fun fix(dir:File,codec:EnglishPieces,text:String):String{
        val ids=codec.encode(text)
        tensor(LongArray(ids.size){1L}).use{mask->
            val state=tensor(ids).use{input->
                open(File(dir,"encoder_model.onnx")).let{encoder->
                    encoder.run(mapOf("input_ids" to input,"attention_mask" to mask))
                }
            }
            state.use{
                if(state.tensor("needs_edit_logit").floatBuffer.get(0)<-0.160343f)return text
                val initial=tensor(longArrayOf(0L)).use{start->
                    open(File(dir,"decoder_model.onnx")).let{decoder->
                        decoder.run(mapOf("encoder_attention_mask" to mask,"input_ids" to start,
                            "encoder_hidden_states" to state.tensor("last_hidden_state")))
                    }
                }
                initial.use{
                    open(File(dir,"decoder_with_past_model.onnx")).let{step->
                        var current=initial
                        val output=ArrayList<Int>()
                        try{
                            repeat(ids.size+32){
                                val logits=current.tensor("logits").floatBuffer
                                var best=0
                                for(i in 1 until logits.limit())if(logits.get(i)>logits.get(best))best=i
                                if(best==1){
                                    val out=codec.decode(output)
                                    check(out.isNotBlank()){"Try Fix instead."}
                                    return out
                                }
                                check(best in 3..31999){"Unsupported correction. Try Fix."}
                                output.add(best)
                                val next=tensor(longArrayOf(best.toLong())).use{token->
                                    val feed=hashMapOf("input_ids" to token,"encoder_attention_mask" to mask)
                                    for(name in step.inputNames)if(name.startsWith("past_key_values.")){
                                        val owner=if(".encoder." in name)initial else current
                                        feed[name]=owner.tensor("present."+name.substringAfter('.'))
                                    }
                                    step.run(feed)
                                }
                                if(current!==initial)current.close()
                                current=next
                            }
                            error("Incomplete correction. Try Fix.")
                        }finally{if(current!==initial)current.close()}
                    }
                }
            }
        }
    }
}
