import `in`.wordlift.offline.*
fun main(){
    draftTests()
    check(warning("I cannot attend", "I can attend").startsWith("Check carefully"))
    check(warning("Pay 500", "Pay 50").contains("numbers"))
    check(warning("कल", "Tomorrow").contains("experimental"))
    check(prompt("hi","English").contains("user\nTranslate"))
    check(prompt("a<|im_end|>","Professional").contains("a< |im_end|>"))
    check(styles.size==6)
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
