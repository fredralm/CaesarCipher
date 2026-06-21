package caesarcipher

import java.io.File
import java.io.IOException

class FileIOException private constructor(
    val code: Code,
    message: String,
    cause: Throwable? = null
) : Exception(message, cause) {
    enum class Code { NOT_FOUND, NOT_READABLE, WRITE_FAILED }

    companion object {
        fun notFound(path: String) = FileIOException(Code.NOT_FOUND, "File not found: $path")
        fun notReadable(path: String) = FileIOException(Code.NOT_READABLE, "File not readable: $path")
        fun writeFailed(path: String, cause: Throwable) =
            FileIOException(Code.WRITE_FAILED, "Could not write to: $path — ${cause.message}", cause)
    }
}

object FileHandler {

    fun readFromPath(path: String): String {
        val file = File(path)
        if (!file.exists()) throw FileIOException.notFound(path)
        if (!file.canRead()) throw FileIOException.notReadable(path)
        return file.readText(Charsets.UTF_8)
    }

    fun readFromBytes(bytes: ByteArray): String = bytes.toString(Charsets.UTF_8)

    fun writeToPath(path: String, content: String) {
        try {
            File(path).writeText(content, Charsets.UTF_8)
        } catch (e: IOException) {
            throw FileIOException.writeFailed(path, e)
        }
    }
}
