package caesarcipher

enum class Language { EN, NO }

class CaesarCipher(language: Language) {

    private val alphabet: List<Char> = when (language) {
        Language.EN -> " abcdefghijklmnopqrstuvwxyz".toList()
        Language.NO -> " abcdefghijklmnopqrstuvwxyzæøå".toList()
    }

    private val passThrough = setOf('.', ',', '?', '!', '-', '_', '–', '—', ':', ';')

    private val charToIndex: HashMap<Char, Int> = HashMap<Char, Int>(alphabet.size * 2).also { map ->
        alphabet.forEachIndexed { index, c -> map[c] = index }
    }

    private val indexToChar: HashMap<Int, Char> = HashMap<Int, Char>(alphabet.size * 2).also { map ->
        alphabet.forEachIndexed { index, c -> map[index] = c }
    }

    fun encrypt(text: String, key: Int): String {
        val size = alphabet.size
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
