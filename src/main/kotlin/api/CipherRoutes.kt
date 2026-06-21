package api

import api.models.CipherResponse
import caesarcipher.CipherService
import caesarcipher.FileIOException
import caesarcipher.FileInput
import caesarcipher.Language
import io.github.smiley4.ktorswaggerui.dsl.routing.post
import io.ktor.http.*
import io.ktor.http.content.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.utils.io.readRemaining
import kotlinx.io.readByteArray

fun Route.cipherRoutes(service: CipherService) {
    route("/cipher") {
        post("/encrypt", {
            description = "Encrypt a text file using the Caesar cipher"
            request {
                multipartBody {
                    part<ByteArray>("file") {}
                    part<String>("filePath") {}
                    part<String>("key") {}
                    part<String>("language") {}
                    part<String>("outputPath") {}
                }
            }
            response {
                HttpStatusCode.OK to { body<CipherResponse>() }
                HttpStatusCode.BadRequest to { description = "Missing or invalid field" }
                HttpStatusCode.NotFound to { description = "filePath does not exist" }
                HttpStatusCode.Forbidden to { description = "filePath exists but is not readable" }
                HttpStatusCode.UnprocessableEntity to { description = "Text contains an invalid character" }
            }
        }) {
            handleCipher(call, service, encrypt = true)
        }

        post("/decrypt", {
            description = "Decrypt a text file using the Caesar cipher"
            request {
                multipartBody {
                    part<ByteArray>("file") {}
                    part<String>("filePath") {}
                    part<String>("key") {}
                    part<String>("language") {}
                    part<String>("outputPath") {}
                }
            }
            response {
                HttpStatusCode.OK to { body<CipherResponse>() }
                HttpStatusCode.BadRequest to { description = "Missing or invalid field" }
                HttpStatusCode.NotFound to { description = "filePath does not exist" }
                HttpStatusCode.Forbidden to { description = "filePath exists but is not readable" }
                HttpStatusCode.UnprocessableEntity to { description = "Text contains an invalid character" }
            }
        }) {
            handleCipher(call, service, encrypt = false)
        }
    }
}

private suspend fun handleCipher(
    call: ApplicationCall,
    service: CipherService,
    encrypt: Boolean
) {
    var fileBytes: ByteArray? = null
    var filePath: String? = null
    var keyStr: String? = null
    var languageStr: String? = null
    var outputPath: String? = null

    call.receiveMultipart().forEachPart { part ->
        when (part) {
            is PartData.FormItem -> when (part.name) {
                "filePath" -> filePath = part.value
                "key" -> keyStr = part.value
                "language" -> languageStr = part.value
                "outputPath" -> outputPath = part.value
            }
            is PartData.FileItem -> if (part.name == "file") {
                fileBytes = part.provider().readRemaining().readByteArray()
            }
            else -> {}
        }
        part.dispose()
    }

    val key = keyStr?.toIntOrNull()
        ?: return call.respond(
            HttpStatusCode.BadRequest,
            CipherResponse("", "Missing or invalid 'key' — must be an integer")
        )

    val language = when (languageStr) {
        "en" -> Language.EN
        "no" -> Language.NO
        else -> return call.respond(
            HttpStatusCode.BadRequest,
            CipherResponse("", "Missing or invalid 'language' — must be 'en' or 'no'")
        )
    }

    val input: FileInput = when {
        fileBytes != null && filePath == null -> FileInput.FromBytes(fileBytes)
        filePath != null && fileBytes == null -> FileInput.FromPath(filePath)
        else -> return call.respond(
            HttpStatusCode.BadRequest,
            CipherResponse("", "Provide exactly one of 'file' (upload) or 'filePath' (server path), not both or neither")
        )
    }

    val operation = if (encrypt) "encrypted" else "decrypted"
    try {
        val result = service.process(input, key, language, outputPath, encrypt)
        call.respond(
            HttpStatusCode.OK,
            CipherResponse(
                result = result.text,
                message = "Text $operation successfully",
                outputPath = outputPath,
                warning = result.warning
            )
        )
    } catch (e: FileIOException) {
        when (e.code) {
            FileIOException.Code.NOT_FOUND -> call.respond(
                HttpStatusCode.NotFound,
                CipherResponse("", e.message ?: "File not found")
            )
            FileIOException.Code.NOT_READABLE -> call.respond(
                HttpStatusCode.Forbidden,
                CipherResponse("", e.message ?: "File not readable")
            )
            FileIOException.Code.WRITE_FAILED -> { /* never reaches here — CipherService handles this internally */ }
        }
    } catch (e: IllegalArgumentException) {
        call.respond(
            HttpStatusCode.UnprocessableEntity,
            CipherResponse("", e.message ?: "Invalid character in text")
        )
    }
}
