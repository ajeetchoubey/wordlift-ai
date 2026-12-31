import `in`.wordlift.offline.*
fun main(){
    check(warning("I cannot attend", "I can attend").startsWith("Check carefully"))
    check(warning("Pay 500", "Pay 50").contains("numbers"))
    check(warning("कल", "Tomorrow").contains("experimental"))
    check(prompt("hi","English").contains("user\nTranslate"))
    check(prompt("a<|im_end|>","Professional").contains("a< |im_end|>"))
    check(styles.size==6)
    println("Draft check tests passed")
}
