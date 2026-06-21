package caesarcipher

import org.slf4j.LoggerFactory

sealed class FileInput {
    data class FromPath(val path: String) : FileInput()
    data class FromBytes(val bytes: ByteArray) : FileInput()
}

data class CipherResult(val text: String, val warning: String? = null)

class CipherService {

    private val logger = LoggerFactory.getLogger(CipherService::class.java)

    fun process(input: FileInput, key: Int, language: Language, outputPath: String?, encrypt: Boolean): CipherResult {
        val operation = if (encrypt) "encrypt" else "decrypt"

        val content = when (input) {
            is FileInput.FromPath -> FileHandler.readFromPath(input.path)
            is FileInput.FromBytes -> FileHandler.readFromBytes(input.bytes)
        }

        val cipher = CaesarCipher(language)
        val ciphered = if (encrypt) cipher.encrypt(content, key) else cipher.decrypt(content, key)

        logger.info("[$operation] language=$language key=$key — success")

        var warning: String? = null
        if (outputPath != null) {
            try {
                FileHandler.writeToPath(outputPath, ciphered)
                logger.info("[$operation] written to $outputPath")
            } catch (e: FileIOException) {
                if (e.code == FileIOException.Code.WRITE_FAILED) {
                    warning = e.message ?: "Could not write to $outputPath"
                    logger.error("[$operation] failed to write to $outputPath: ${e.message}")
                } else {
                    throw e
                }
            }
        }

        return CipherResult(text = ciphered, warning = warning)
    }
}
