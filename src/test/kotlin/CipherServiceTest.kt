import caesarcipher.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import java.io.File

class CipherServiceTest {

    private val service = CipherService()

    @Test
    fun `encrypt via file path returns correct result`() {
        val file = File.createTempFile("cipher", ".txt").also {
            it.writeText("hello", Charsets.UTF_8)
            it.deleteOnExit()
        }
        val result = service.process(FileInput.FromPath(file.absolutePath), 3, Language.EN, null, encrypt = true)
        assertEquals("khoor", result.text)
        assertNull(result.warning)
    }

    @Test
    fun `decrypt via file path returns correct result`() {
        val file = File.createTempFile("cipher", ".txt").also {
            it.writeText("khoor", Charsets.UTF_8)
            it.deleteOnExit()
        }
        val result = service.process(FileInput.FromPath(file.absolutePath), 3, Language.EN, null, encrypt = false)
        assertEquals("hello", result.text)
        assertNull(result.warning)
    }

    @Test
    fun `encrypt via uploaded bytes returns correct result`() {
        val bytes = "hello".toByteArray(Charsets.UTF_8)
        val result = service.process(FileInput.FromBytes(bytes), 3, Language.EN, null, encrypt = true)
        assertEquals("khoor", result.text)
    }

    @Test
    fun `writes to outputPath when provided`() {
        val input = File.createTempFile("cipher_in", ".txt").also {
            it.writeText("hello", Charsets.UTF_8)
            it.deleteOnExit()
        }
        val output = File.createTempFile("cipher_out", ".txt").also { it.deleteOnExit() }
        service.process(FileInput.FromPath(input.absolutePath), 3, Language.EN, output.absolutePath, encrypt = true)
        assertEquals("khoor", output.readText(Charsets.UTF_8))
    }

    @Test
    fun `returns warning when write to outputPath fails`() {
        val bytes = "hello".toByteArray(Charsets.UTF_8)
        val result = service.process(FileInput.FromBytes(bytes), 3, Language.EN, "/no/such/dir/out.txt", encrypt = true)
        assertEquals("khoor", result.text)
        assertNotNull(result.warning)
    }

    @Test
    fun `invalid character propagates as IllegalArgumentException`() {
        val bytes = "hello1".toByteArray(Charsets.UTF_8)
        assertFailsWith<IllegalArgumentException> {
            service.process(FileInput.FromBytes(bytes), 3, Language.EN, null, encrypt = true)
        }
    }

    @Test
    fun `missing file propagates as FileIOException with NOT_FOUND`() {
        val ex = assertFailsWith<FileIOException> {
            service.process(FileInput.FromPath("/no/such/file.txt"), 3, Language.EN, null, encrypt = true)
        }
        assertEquals(FileIOException.Code.NOT_FOUND, ex.code)
    }

    @Test
    fun `norwegian encrypt decrypt roundtrip`() {
        val bytes = "hei æøå".toByteArray(Charsets.UTF_8)
        val encrypted = service.process(FileInput.FromBytes(bytes), 5, Language.NO, null, encrypt = true)
        val decrypted = service.process(
            FileInput.FromBytes(encrypted.text.toByteArray(Charsets.UTF_8)),
            5,
            Language.NO,
            null,
            encrypt = false
        )
        assertEquals("hei æøå", decrypted.text)
    }
}
