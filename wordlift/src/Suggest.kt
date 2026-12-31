package `in`.wordlift.offline

// Suggestions are a read-only lexicon plus short phrase continuations. No history.
class Suggest(words:List<String>){
    private val context=mapOf(
        "how are" to "you things we", "how" to "are is much", "hello" to "how sir there",
        "hi" to "how there sir", "thank" to "you god goodness", "you" to "are can have",
        "can" to "you we I", "can you" to "please send help", "could" to "you we I",
        "would" to "you like be", "please" to "send let give", "please let" to "me us him",
        "let me" to "know check see", "give" to "me us it", "good" to "morning evening night",
        "i" to "am will have", "i am" to "going sorry happy", "i will" to "be send call",
        "i have" to "a to some", "i want" to "to a you", "i would" to "like love be",
        "i can't" to "come attend make", "i cant" to "come attend make", "see you" to "tomorrow soon later",
        "come to" to "the office my", "to the" to "office meeting station", "office" to "tomorrow today now",
        "on" to "the my time", "have" to "a to been", "what" to "is are do",
        "what are" to "you we they", "where" to "are is do", "are" to "you we they",
        "aap" to "kaise kya kab", "aap kaise" to "hain ho hai", "kaise" to "ho hain hai",
        "kya" to "kar hai hua", "kya kar" to "rahe rahi raha", "kar rahe" to "ho hain the",
        "mujhe" to "aapko kuch ek", "main" to "kal abhi aaj", "kal" to "milte office subah",
        "kaisi" to "ho hai hain", "theek" to "hai hoon hain", "bahut" to "accha achha badhiya"
    )
    private val common=("I you your you're the to a and it is of in for are be that this them their there please hello help "+
        "tomorrow today tonight meeting office leave thanks thank sir morning message professional personal urgent "+
        "aap kaise ho hain hai haan nahi mujhe kya main mera meri mai aaj kal bhai kar raha rahi rahe tum "+
        "abhi theek achha accha baat karna kab kaha kahan kyun bahut dhanyavaad shukriya namaste chalo "+
        "hoon ghar milte kaam wala jaldi nahi ho gaya badhiya thik milna subah shaam").split(' ')
    private val lex=(common+words).distinctBy{it.lowercase()}.groupBy{it[0].lowercaseChar()}
    private val corrections=mapOf("teh" to "the","cant" to "can't","dont" to "don't","wont" to "won't",
        "im" to "I'm","ive" to "I've","ill" to "I'll","tomorow" to "tomorrow","plz" to "please",
        "thier" to "their","recieve" to "receive","adn" to "and","helo" to "hello","taht" to "that",
        "thnks" to "thanks","yuo" to "you","becuase" to "because","nhi" to "nahi")
    fun choices(before:String):List<String>{
        val raw=prefix(before)
        val pre=raw.lowercase()
        val past=before.dropLast(raw.length).trimEnd().lowercase().split(Regex("\\s+"))
        val phrase=(context[past.takeLast(2).joinToString(" ")]?:context[past.last()])?.split(" ").orEmpty()
        if(pre.isEmpty())return phrase.ifEmpty{listOf("I","The","Hi")}
        if(pre.length>24)return emptyList()
        val list=linkedSetOf<String>()
        corrections[pre]?.let{list.add(it)}
        for(word in phrase+lex[pre.first()].orEmpty()){
            if(word.startsWith(pre,true))list.add(word)
            if(list.size>=3)break
        }
        return list.map{when{
            raw.length>1 && raw==raw.uppercase()->it.uppercase()
            raw.first().isUpperCase()->it.replaceFirstChar{c->c.uppercaseChar()}
            else->it
        }}.distinct()
    }
    companion object{
        fun letter(c:Char)=c in 'a'..'z'||c in 'A'..'Z'||c=='\''
        fun prefix(s:String)=s.takeLastWhile(::letter)
    }
}
