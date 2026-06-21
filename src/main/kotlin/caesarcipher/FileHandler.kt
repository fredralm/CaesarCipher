package caesarcipher

import java.io.File

class FileIOException(
    val code: Code,
    message: String,
    cause: Throwable? = null
) : Exception(message, cause) {
    enum class Code { NOT_FOUND, NOT_READABLE, WRITE_FAILED }
}

object FileHandler {

    fun readFromPath(path: String): String {
        val file = File(path)
        if (!file.exists()) throw FileIOException(FileIOException.Code.NOT_FOUND, "File not found: $path")
        if (!file.canRead()) throw FileIOException(FileIOException.Code.NOT_READABLE, "File not readable: $path")
        return file.readText(Charsets.UTF_8)
    }

    fun readFromBytes(bytes: ByteArray): String = bytes.toString(Charsets.UTF_8)

    fun writeToPath(path: String, content: String) {
        try {
            File(path).writeText(content, Charsets.UTF_8)
        } catch (e: Exception) {
            throw FileIOException(FileIOException.Code.WRITE_FAILED, "Could not write to: $path — ${e.message}", e)
        }
    }
}
