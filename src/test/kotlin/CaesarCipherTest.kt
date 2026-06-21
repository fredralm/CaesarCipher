import caesarcipher.CaesarCipher
import caesarcipher.Language
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class CaesarCipherTest {

    @Test
    fun `encrypt basic english text`() {
        val cipher = CaesarCipher(Language.EN)
        assertEquals("khoor", cipher.encrypt("hello", 3))
    }

    @Test
    fun `decrypt basic english text`() {
        val cipher = CaesarCipher(Language.EN)
        assertEquals("hello", cipher.decrypt("khoor", 3))
    }

    @Test
    fun `encrypt decrypt roundtrip english`() {
        val cipher = CaesarCipher(Language.EN)
        val original = "hello world"
        assertEquals(original, cipher.decrypt(cipher.encrypt(original, 7), 7))
    }

    @Test
    fun `encrypt decrypt roundtrip norwegian`() {
        val cipher = CaesarCipher(Language.NO)
        val original = "hei på deg æøå"
        assertEquals(original, cipher.decrypt(cipher.encrypt(original, 5), 5))
    }

    @Test
    fun `zero key returns unchanged text`() {
        val cipher = CaesarCipher(Language.EN)
        assertEquals("hello", cipher.encrypt("hello", 0))
    }

    @Test
    fun `key equal to alphabet size wraps to zero`() {
        val cipher = CaesarCipher(Language.EN)
        assertEquals("hello", cipher.encrypt("hello", 27))
    }

    @Test
    fun `negative key wraps correctly`() {
        val cipher = CaesarCipher(Language.EN)
        // key -1 on EN (size 27) => shift 26
        val encrypted = cipher.encrypt("hello", 26)
        assertEquals(encrypted, cipher.encrypt("hello", -1))
    }

    @Test
    fun `space is treated as index 0 and shifts`() {
        val cipher = CaesarCipher(Language.EN)
        // space is index 0; shift by 1 => 'a' (index 1)
        assertEquals("a", cipher.encrypt(" ", 1))
        // 'a' shifted by 1 => 'b'
        assertEquals("b", cipher.encrypt("a", 1))
    }

    @Test
    fun `pass-through characters are unchanged`() {
        val cipher = CaesarCipher(Language.EN)
        val passThrough = ".,?!-_–—:;\n\r"
        assertEquals(passThrough, cipher.encrypt(passThrough, 5))
    }

    @Test
    fun `invalid character throws IllegalArgumentException`() {
        val cipher = CaesarCipher(Language.EN)
        val ex = assertFailsWith<IllegalArgumentException> {
            cipher.encrypt("hello1", 3)
        }
        assertTrue(ex.message!!.contains("1"))
    }

    @Test
    fun `uppercase input is folded to lowercase`() {
        val cipher = CaesarCipher(Language.EN)
        assertEquals(cipher.encrypt("hello", 3), cipher.encrypt("HELLO", 3))
    }

    @Test
    fun `norwegian special characters are in alphabet`() {
        val cipher = CaesarCipher(Language.NO)
        // æ is at index 27, shift 1 => ø (index 28)
        assertEquals("ø", cipher.encrypt("æ", 1))
    }

    @Test
    fun `key larger than alphabet size wraps correctly`() {
        val cipher = CaesarCipher(Language.NO)
        // size 30: key 31 == key 1
        assertEquals(cipher.encrypt("hei", 1), cipher.encrypt("hei", 31))
    }

    @Test
    fun `letter wraps from end of alphabet to beginning`() {
        val cipher = CaesarCipher(Language.EN)
        // EN alphabet is " abcdefghijklmnopqrstuvwxyz" (27 chars, indices 0-26)
        // 'z' is at index 26, shift 1 wraps to space at index 0
        assertEquals(" ", cipher.encrypt("z", 1))
        // 'z' shift 2 wraps to 'a' at index 1
        assertEquals("a", cipher.encrypt("z", 2))
        // 'y' is at index 25, shift 2 wraps to space at index 0
        assertEquals(" ", cipher.encrypt("y", 2))
    }
}
