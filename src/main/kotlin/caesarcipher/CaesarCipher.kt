package caesarcipher

enum class Language { EN, NO }

class CaesarCipher(language: Language) {

    private val passThrough = setOf('.', ',', '?', '!', '-', '_', '–', '—', ':', ';', '\n', '\r')
    private val charToIndex: HashMap<Char, Int>
    private val indexToChar: HashMap<Int, Char>
    private val alphabetSize: Int

    init {
        val alphabet: List<Char> = when (language) {
            Language.EN -> " abcdefghijklmnopqrstuvwxyz".toList()
            Language.NO -> " abcdefghijklmnopqrstuvwxyzæøå".toList()
        }
        alphabetSize = alphabet.size
        charToIndex = HashMap<Char, Int>().also { map ->
            alphabet.forEachIndexed { index, c -> map[c] = index }
        }
        indexToChar = HashMap<Int, Char>().also { map ->
            alphabet.forEachIndexed { index, c -> map[index] = c }
        }
    }

    fun encrypt(text: String, key: Int): String {
        val size = alphabetSize
        val shift = ((key % size) + size) % size
        return text.lowercase().map { c ->
            when {
                c in passThrough -> c
                c in charToIndex -> indexToChar[((charToIndex[c]!! + shift) % size)]!!
                else -> throw IllegalArgumentException("Invalid character: '$c'")
            }
        }.joinToString("")
    }

    fun decrypt(text: String, key: Int): String = encrypt(text, -key)
}
