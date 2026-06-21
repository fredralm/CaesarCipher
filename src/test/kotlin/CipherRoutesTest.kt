import api.cipherRoutes
import api.models.CipherResponse
import caesarcipher.CipherService
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation as ClientContentNegotiation
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation as ServerContentNegotiation
import io.ktor.server.routing.*
import io.ktor.server.testing.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import java.io.File

class CipherRoutesTest {

    private fun testApp(block: suspend ApplicationTestBuilder.() -> Unit) = testApplication {
        install(ServerContentNegotiation) { json() }
        routing { cipherRoutes(CipherService()) }
        block()
    }

    private fun ApplicationTestBuilder.jsonClient() = createClient {
        install(ClientContentNegotiation) { json() }
    }

    private fun fileBytes(text: String) = text.toByteArray(Charsets.UTF_8)

    private fun FormBuilder.appendFile(content: ByteArray) {
        append("file", content, Headers.build {
            append(HttpHeaders.ContentDisposition, "form-data; name=\"file\"; filename=\"test.txt\"")
            append(HttpHeaders.ContentType, "text/plain")
        })
    }

    @Test
    fun `encrypt via file upload returns 200 and correct result`() = testApp {
        val response = jsonClient().post("/cipher/encrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("key", "3")
                append("language", "en")
                appendFile(fileBytes("hello"))
            }))
        }
        assertEquals(HttpStatusCode.OK, response.status)
        val body = response.body<CipherResponse>()
        assertEquals("khoor", body.result)
        assertNull(body.warning)
    }

    @Test
    fun `encrypt via filePath returns 200 and correct result`() = testApp {
        val file = File.createTempFile("cipher_route", ".txt").also {
            it.writeText("hello", Charsets.UTF_8)
            it.deleteOnExit()
        }
        val response = jsonClient().post("/cipher/encrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("filePath", file.absolutePath)
                append("key", "3")
                append("language", "en")
            }))
        }
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("khoor", response.body<CipherResponse>().result)
    }

    @Test
    fun `decrypt roundtrip returns original text`() = testApp {
        val client = jsonClient()
        val encrypted = client.post("/cipher/encrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("key", "7")
                append("language", "en")
                appendFile(fileBytes("hello world"))
            }))
        }.body<CipherResponse>().result

        val decrypted = client.post("/cipher/decrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("key", "7")
                append("language", "en")
                appendFile(fileBytes(encrypted))
            }))
        }.body<CipherResponse>().result

        assertEquals("hello world", decrypted)
    }

    @Test
    fun `missing key returns 400`() = testApp {
        val response = jsonClient().post("/cipher/encrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("language", "en")
                appendFile(fileBytes("hello"))
            }))
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun `both file and filePath returns 400`() = testApp {
        val file = File.createTempFile("cipher_route", ".txt").also {
            it.writeText("hello", Charsets.UTF_8)
            it.deleteOnExit()
        }
        val response = jsonClient().post("/cipher/encrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("filePath", file.absolutePath)
                append("key", "3")
                append("language", "en")
                appendFile(fileBytes("hello"))
            }))
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun `invalid language returns 400`() = testApp {
        val response = jsonClient().post("/cipher/encrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("key", "3")
                append("language", "fr")
                appendFile(fileBytes("hello"))
            }))
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun `nonexistent filePath returns 404`() = testApp {
        val response = jsonClient().post("/cipher/encrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("filePath", "/tmp/this-does-not-exist-cipher-route.txt")
                append("key", "3")
                append("language", "en")
            }))
        }
        assertEquals(HttpStatusCode.NotFound, response.status)
    }

    @Test
    fun `invalid character in file returns 422`() = testApp {
        val response = jsonClient().post("/cipher/encrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("key", "3")
                append("language", "en")
                appendFile(fileBytes("hello1"))
            }))
        }
        assertEquals(HttpStatusCode.UnprocessableEntity, response.status)
    }

    @Test
    fun `outputPath provided — file written with correct content`() = testApp {
        val output = File.createTempFile("cipher_route_out", ".txt").also { it.deleteOnExit() }
        val response = jsonClient().post("/cipher/encrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("key", "3")
                append("language", "en")
                append("outputPath", output.absolutePath)
                appendFile(fileBytes("hello"))
            }))
        }
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("khoor", output.readText(Charsets.UTF_8))
    }

    @Test
    fun `unwritable outputPath returns 200 with warning`() = testApp {
        val response = jsonClient().post("/cipher/encrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("key", "3")
                append("language", "en")
                append("outputPath", "/no/such/dir/out.txt")
                appendFile(fileBytes("hello"))
            }))
        }
        assertEquals(HttpStatusCode.OK, response.status)
        val body = response.body<CipherResponse>()
        assertEquals("khoor", body.result)
        assertNotNull(body.warning)
    }

    @Test
    fun `norwegian alphabet encrypt decrypt roundtrip`() = testApp {
        val client = jsonClient()
        val original = "hei æøå"
        val encrypted = client.post("/cipher/encrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("key", "5")
                append("language", "no")
                appendFile(fileBytes(original))
            }))
        }.body<CipherResponse>().result

        val decrypted = client.post("/cipher/decrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("key", "5")
                append("language", "no")
                appendFile(fileBytes(encrypted))
            }))
        }.body<CipherResponse>().result

        assertEquals(original, decrypted)
    }
}
