package `in`.wordlift.offline

const val LIMIT=1600
// Only requested on an explicit rewrite or replacement tap. Keep offsets in UTF-16.
data class Draft(val message:String, val start:Int, val end:Int, val selected:Boolean){
    val source:String get()=message.substring(start,end)
    fun matches(other:Draft):Boolean =
        message==other.message && start==other.start && end==other.end && selected==other.selected
}
fun draftOf(message:String, a:Int,b:Int):Draft{
    check(a in 0..message.length && b in 0..message.length){"Select the text and retry."}
    val selected=a!=b
    val start=if(selected)minOf(a,b) else 0
    val end=if(selected)maxOf(a,b) else message.length
    check(end-start<=LIMIT){"Select a shorter passage (up to 1,600 characters)."}
    val src=message.substring(start,end)
    check(src.isNotBlank()){if(selected)"Select some words to rewrite." else "Type a message, then tap a style."}
    return Draft(message,start,end,selected)
}

// Positions are absolute, even for a selection in the middle of a message.
data class InlineEdit(val original:Draft, val suggestion:String) {
    val preview = original.message.replaceRange(original.start,original.end,suggestion)
    val end = original.start + suggestion.length
    fun resolve(current:String,accept:Boolean):String? {
        if(current!=preview)return null
        return if(accept)preview else original.message
    }
}

// Portrait height follows available space. All key dimensions are in dp.
fun rowSize(screen:Int,compact:Boolean,scale:Int):Int {
    val nominal=if(compact) (screen*0.105f).toInt().coerceIn(31,43)
        else (screen*0.046f).toInt().coerceIn(41,47)
    return (nominal*scale/100).coerceIn(if(compact)28 else 40,if(compact)48 else 70)
}
