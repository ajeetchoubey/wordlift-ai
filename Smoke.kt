import `in`.wordlift.offline.*
fun main(){
    draftTests()
    inlineTests()
    check(warning("I cannot attend", "I can attend").startsWith("Check carefully"))
    check(warning("Pay 500", "Pay 50").contains("numbers"))
    check(warning("कल", "Tomorrow").contains("experimental"))
    check(prompt("hi","English").contains("user\nTranslate"))
    check(prompt("a<|im_end|>","Professional").contains("a< |im_end|>"))
    check(styles.size==7)
    suggestions()
    println("Draft check tests passed")
}

fun draftTests(){
    val draft="hey sir i cant come to office tomorrow because i have some urgent personal work please give me leave"
    val full=draftOf(draft,draft.length,draft.length)
    check(!full.selected && full.source==draft)
    check(full.matches(draftOf(draft,3,3)))
    check(!full.matches(draftOf(draft+"!",0,0)))
    check(!full.matches(draftOf(draft,0,3)))
    check(draftOf(draft,7,4).source=="sir")
    check(!draftOf("hey hey",0,3).matches(draftOf("hey hey",4,7)))
    check(draftOf("👍 ठीक है",3,7).source=="ठीक ")
    check(draftOf("A".repeat(1600),0,0).source.length==1600)
    check(runCatching{draftOf("A".repeat(1601),0,0)}.isFailure)
    check(runCatching{draftOf(" ",0,0)}.isFailure)
    check(runCatching{draftOf("abc",-1,4)}.isFailure)
}

fun inlineTests(){
    val s="hey sir i cant come to office tomorrow because i have some urgent personal work please give me leave"
    val full=InlineEdit(draftOf(s,6,6),"I cannot come in tomorrow.")
    check(full.resolve(full.preview,true)==full.suggestion)
    check(full.resolve(full.preview,false)==s)
    check(full.resolve("edited",false)==null && full.resolve("",true)==null)
    check(!warning(s,full.suggestion).contains("reversed"))
    val message="🙏 नमस्ते  sam  !"
    val index=message.indexOf("sam")
    val part=InlineEdit(draftOf(message,index,index+3),"Sam Jones")
    check(part.preview=="🙏 नमस्ते  Sam Jones  !")
    check(part.end==part.preview.indexOf("  !"))
    check(part.resolve(part.preview,false)==message)
    check(part.resolve(part.preview+"...",false)==null)
    check(rowSize(980,false,100)==45)
    for(h in 280..1400) for(scale in listOf(90,100,110))check(rowSize(h,h<500,scale)>0)
}

fun suggestions(){
    val words=java.io.File("wordlift/assets/words.txt").readLines()
    check(words.size==20000)
    val s=Suggest(words)
    check(s.choices("Hello how are you")==listOf("you","your","you're"))
    check(s.choices("how are ").first()=="you")
    check(s.choices("How are Y").first()=="You")
    check(s.choices("tomor").first()=="tomorrow")
    check(s.choices("teh").first()=="the")
    check(s.choices("cant").first()=="can't")
    check(s.choices("aap kaise ").first()=="hain")
    check(s.choices("kya kar ").first()=="rahe")
    check(s.choices("thank ").first()=="you")
    check(s.choices("Thanks for the mes").contains("message"))
    check(Suggest.prefix("😊 I'm")=="I'm")
    check(Suggest.prefix("hey ")=="")
    check(groups.size==3 && groups.last().sumOf{it.bytes}==149548449L)
    check(groups.take(2).flatten()==packs)
    println("Passed offline suggestions, model groups and keyboard geometry checks")
}
