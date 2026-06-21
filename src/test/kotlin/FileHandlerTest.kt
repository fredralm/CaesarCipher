import caesarcipher.FileHandler
import caesarcipher.FileIOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import java.io.File
import java.nio.file.Files

class FileHandlerTest {

    @Test
    fun `readFromPath returns file content as utf8 string`() {
        val file = File.createTempFile("cipher", ".txt").also {
            it.writeText("hello æøå", Charsets.UTF_8)
            it.deleteOnExit()
        }
        assertEquals("hello æøå", FileHandler.readFromPath(file.absolutePath))
    }

    @Test
    fun `readFromPath throws FileIOException with NOT_FOUND for missing file`() {
        val ex = assertFailsWith<FileIOException> {
            FileHandler.readFromPath("/tmp/this-file-does-not-exist-cipher.txt")
        }
        assertEquals(FileIOException.Code.NOT_FOUND, ex.code)
    }

    @Test
    fun `readFromPath throws FileIOException with NOT_READABLE for unreadable file`() {
        val file = File.createTempFile("cipher_unreadable", ".txt").also {
            it.writeText("secret", Charsets.UTF_8)
            it.setReadable(false)
            it.deleteOnExit()
        }
        try {
            val ex = assertFailsWith<FileIOException> {
                FileHandler.readFromPath(file.absolutePath)
            }
            assertEquals(FileIOException.Code.NOT_READABLE, ex.code)
        } finally {
            file.setReadable(true)
        }
    }

    @Test
    fun `readFromBytes decodes utf8 bytes correctly`() {
        val text = "hello æøå"
        val bytes = text.toByteArray(Charsets.UTF_8)
        assertEquals(text, FileHandler.readFromBytes(bytes))
    }

    @Test
    fun `writeToPath creates file with correct utf8 content`() {
        val file = File.createTempFile("cipher_out", ".txt").also { it.deleteOnExit() }
        FileHandler.writeToPath(file.absolutePath, "result æøå")
        assertEquals("result æøå", file.readText(Charsets.UTF_8))
    }

    @Test
    fun `writeToPath throws FileIOException with WRITE_FAILED when path is unwritable`() {
        val dir = Files.createTempDirectory("cipher_test_dir").toFile().also {
            it.setWritable(false)
            it.deleteOnExit()
        }
        val targetPath = "${dir.absolutePath}/output.txt"
        try {
            val ex = assertFailsWith<FileIOException> {
                FileHandler.writeToPath(targetPath, "content")
            }
            assertEquals(FileIOException.Code.WRITE_FAILED, ex.code)
        } finally {
            dir.setWritable(true)
        }
    }
}
