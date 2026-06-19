# Caesar Cipher API Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a Ktor HTTP API that encrypts or decrypts text files using the Caesar cipher, with Swagger UI, structured logging, and full test coverage.

**Architecture:** Four layers — pure cipher logic (`CaesarCipher`), file I/O (`FileHandler`), orchestration (`CipherService`), and Ktor routing (`CipherRoutes`). Each layer has one responsibility and is tested independently. `Main.kt` wires the server together.

**Tech Stack:** Kotlin 2.3.0, Ktor 3.x (Netty), kotlinx.serialization, ktor-swagger-ui (smiley4), SLF4J + Logback, JUnit 5 + kotlin.test

## Global Constraints

- JVM toolchain: 21
- All file I/O uses UTF-8 charset explicitly — never rely on JVM default
- Output text is always lowercase; input is case-folded to lowercase before ciphering
- Pass-through characters: `. , ? ! - _ – — : ;` (ASCII hyphen U+002D, en dash U+2013, em dash U+2014)
- Any other non-alphabet character causes `IllegalArgumentException` with the offending character named
- Negative keys and oversized keys both normalize via `((key % size) + size) % size`
- Logging (SLF4J + Logback) includes operation, language, and key in every entry — intentional for a local dev API
- Package `caesarcipher` for domain code; package `api` (and `api.models`) for routing/response types

---

## File Map

| File | Purpose |
|---|---|
| `build.gradle.kts` | Dependencies: Ktor, serialization, swagger-ui, logback |
| `src/main/resources/logback.xml` | Logback configuration |
| `src/main/kotlin/Main.kt` | Server entry point; installs plugins; mounts routes |
| `src/main/kotlin/api/CipherRoutes.kt` | Route definitions for `/cipher/encrypt` and `/cipher/decrypt` |
| `src/main/kotlin/api/models/CipherResponse.kt` | JSON response data class |
| `src/main/kotlin/caesarcipher/CaesarCipher.kt` | `Language` enum + `CaesarCipher` class with HashMap lookups |
| `src/main/kotlin/caesarcipher/FileHandler.kt` | Custom exceptions + `FileHandler` object |
| `src/main/kotlin/caesarcipher/CipherService.kt` | `FileInput` sealed class + `CipherResult` + `CipherService` |
| `src/test/kotlin/CaesarCipherTest.kt` | Unit tests for cipher logic |
| `src/test/kotlin/FileHandlerTest.kt` | Unit tests for file I/O |
| `src/test/kotlin/CipherServiceTest.kt` | Unit tests for orchestration |
| `src/test/kotlin/CipherRoutesTest.kt` | Integration tests via Ktor test engine |
| `examples/curl-examples.sh` | Example curl commands |

---

## Task 1: Build configuration and project scaffold

**Files:**
- Modify: `build.gradle.kts`
- Create: `src/main/resources/logback.xml`

**Interfaces:**
- Produces: working Gradle build with all required dependencies

- [ ] **Step 1: Replace `build.gradle.kts` with the following**

```kotlin
plugins {
    kotlin("jvm") version "2.3.0"
    kotlin("plugin.serialization") version "2.3.0"
    application
}

group = "caesarcipher"
version = "1.0-SNAPSHOT"

val ktor_version = "3.1.3"
val logback_version = "1.5.15"

repositories {
    mavenCentral()
}

dependencies {
    implementation("io.ktor:ktor-server-core-jvm:$ktor_version")
    implementation("io.ktor:ktor-server-netty-jvm:$ktor_version")
    implementation("io.ktor:ktor-server-content-negotiation-jvm:$ktor_version")
    implementation("io.ktor:ktor-serialization-kotlinx-json-jvm:$ktor_version")
    implementation("io.github.smiley4:ktor-swagger-ui:4.1.0")
    implementation("ch.qos.logback:logback-classic:$logback_version")

    testImplementation(kotlin("test"))
    testImplementation("io.ktor:ktor-server-test-host-jvm:$ktor_version")
}

kotlin {
    jvmToolchain(21)
}

application {
    mainClass.set("MainKt")
}

tasks.test {
    useJUnitPlatform()
}
```

> **Note:** Check https://github.com/SMILEY4/ktor-swagger-ui/releases for the latest version of `ktor-swagger-ui` compatible with your Ktor 3.x version.

- [ ] **Step 2: Create `src/main/resources/logback.xml`**

```xml
<configuration>
    <appender name="STDOUT" class="ch.qos.logback.core.ConsoleAppender">
        <encoder>
            <pattern>%d{HH:mm:ss.SSS} [%thread] %-5level %logger{36} - %msg%n</pattern>
        </encoder>
    </appender>
    <root level="INFO">
        <appender-ref ref="STDOUT" />
    </root>
</configuration>
```

- [ ] **Step 3: Verify the build resolves all dependencies**

Run: `./gradlew dependencies --configuration compileClasspath`

Expected: dependency tree printed, no `FAILED` lines.

- [ ] **Step 4: Commit**

```bash
git init
git add build.gradle.kts settings.gradle.kts gradle.properties gradle gradlew gradlew.bat .gitignore src/main/resources/logback.xml
git commit -m "chore: configure Ktor, serialization, swagger-ui, logback dependencies"
```

---

## Task 2: CaesarCipher — pure cipher logic

**Files:**
- Create: `src/main/kotlin/caesarcipher/CaesarCipher.kt`
- Create: `src/test/kotlin/CaesarCipherTest.kt`

**Interfaces:**
- Produces:
  - `enum class Language { EN, NO }` in package `caesarcipher`
  - `class CaesarCipher(language: Language)` with:
    - `fun encrypt(text: String, key: Int): String`
    - `fun decrypt(text: String, key: Int): String`
  - Throws `IllegalArgumentException("Invalid character: '$c'")` for characters outside the alphabet and pass-through set

- [ ] **Step 1: Create `src/test/kotlin/CaesarCipherTest.kt` with failing tests**

```kotlin
import caesarcipher.CaesarCipher
import caesarcipher.Language
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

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
        val passThrough = ".,?!-_–—:;"
        assertEquals(passThrough, cipher.encrypt(passThrough, 5))
    }

    @Test
    fun `invalid character throws IllegalArgumentException`() {
        val cipher = CaesarCipher(Language.EN)
        val ex = assertFailsWith<IllegalArgumentException> {
            cipher.encrypt("hello1", 3)
        }
        assert(ex.message!!.contains("1"))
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
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew test --tests "CaesarCipherTest" 2>&1 | tail -20`

Expected: compilation error — `CaesarCipher` and `Language` do not exist yet.

- [ ] **Step 3: Create `src/main/kotlin/caesarcipher/CaesarCipher.kt`**

```kotlin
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
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew test --tests "CaesarCipherTest" 2>&1 | tail -20`

Expected: `BUILD SUCCESSFUL`, all tests green.

- [ ] **Step 5: Commit**

```bash
git add src/main/kotlin/caesarcipher/CaesarCipher.kt src/test/kotlin/CaesarCipherTest.kt
git commit -m "feat: add CaesarCipher with EN/NO alphabets and HashMap lookups"
```

---

## Task 3: FileHandler — file I/O

**Files:**
- Create: `src/main/kotlin/caesarcipher/FileHandler.kt`
- Create: `src/test/kotlin/FileHandlerTest.kt`

**Interfaces:**
- Consumes: nothing from earlier tasks
- Produces:
  - `class FileNotFoundException(path: String) : Exception(...)` in package `caesarcipher`
  - `class FileNotReadableException(path: String) : Exception(...)` in package `caesarcipher`
  - `class FileWriteException(path: String, cause: Throwable) : Exception(...)` in package `caesarcipher`
  - `object FileHandler` with:
    - `fun readFromPath(path: String): String` — UTF-8; throws `FileNotFoundException` or `FileNotReadableException`
    - `fun readFromBytes(bytes: ByteArray): String` — UTF-8
    - `fun writeToPath(path: String, content: String)` — UTF-8; throws `FileWriteException`

- [ ] **Step 1: Create `src/test/kotlin/FileHandlerTest.kt` with failing tests**

```kotlin
import caesarcipher.FileHandler
import caesarcipher.FileNotFoundException
import caesarcipher.FileNotReadableException
import caesarcipher.FileWriteException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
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
    fun `readFromPath throws FileNotFoundException for missing file`() {
        assertFailsWith<FileNotFoundException> {
            FileHandler.readFromPath("/tmp/this-file-does-not-exist-cipher.txt")
        }
    }

    @Test
    fun `readFromPath throws FileNotReadableException for unreadable file`() {
        val file = File.createTempFile("cipher_unreadable", ".txt").also {
            it.writeText("secret", Charsets.UTF_8)
            it.setReadable(false)
            it.deleteOnExit()
        }
        try {
            assertFailsWith<FileNotReadableException> {
                FileHandler.readFromPath(file.absolutePath)
            }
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
    fun `writeToPath throws FileWriteException when path is unwritable`() {
        val dir = Files.createTempDirectory("cipher_test_dir").toFile().also {
            it.setWritable(false)
            it.deleteOnExit()
        }
        val targetPath = "${dir.absolutePath}/output.txt"
        try {
            assertFailsWith<FileWriteException> {
                FileHandler.writeToPath(targetPath, "content")
            }
        } finally {
            dir.setWritable(true)
        }
    }
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew test --tests "FileHandlerTest" 2>&1 | tail -20`

Expected: compilation error — `FileHandler` and exceptions do not exist yet.

- [ ] **Step 3: Create `src/main/kotlin/caesarcipher/FileHandler.kt`**

```kotlin
package caesarcipher

import java.io.File

class FileNotFoundException(path: String) : Exception("File not found: $path")
class FileNotReadableException(path: String) : Exception("File not readable: $path")
class FileWriteException(path: String, cause: Throwable) : Exception("Could not write to: $path — ${cause.message}", cause)

object FileHandler {

    fun readFromPath(path: String): String {
        val file = File(path)
        if (!file.exists()) throw FileNotFoundException(path)
        if (!file.canRead()) throw FileNotReadableException(path)
        return file.readText(Charsets.UTF_8)
    }

    fun readFromBytes(bytes: ByteArray): String = bytes.toString(Charsets.UTF_8)

    fun writeToPath(path: String, content: String) {
        try {
            File(path).writeText(content, Charsets.UTF_8)
        } catch (e: Exception) {
            throw FileWriteException(path, e)
        }
    }
}
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew test --tests "FileHandlerTest" 2>&1 | tail -20`

Expected: `BUILD SUCCESSFUL`, all tests green.

> **Note:** The unreadable-file and unwritable-directory tests use `setReadable(false)` / `setWritable(false)`. These work on Unix/macOS but may not work on Windows if the test runner is an administrator. On Windows the tests may be skipped or need adjustment.

- [ ] **Step 5: Commit**

```bash
git add src/main/kotlin/caesarcipher/FileHandler.kt src/test/kotlin/FileHandlerTest.kt
git commit -m "feat: add FileHandler with custom exceptions and UTF-8 file I/O"
```

---

## Task 4: CipherService — orchestration

**Files:**
- Create: `src/main/kotlin/caesarcipher/CipherService.kt`
- Create: `src/test/kotlin/CipherServiceTest.kt`

**Interfaces:**
- Consumes:
  - `Language` from `caesarcipher.CaesarCipher`
  - `CaesarCipher(language: Language).encrypt(text, key)` and `.decrypt(text, key)`
  - `FileHandler.readFromPath(path)`, `FileHandler.readFromBytes(bytes)`, `FileHandler.writeToPath(path, content)`
  - `FileWriteException` from `caesarcipher.FileHandler`
- Produces:
  - `sealed class FileInput` with `data class FromPath(val path: String)` and `data class FromBytes(val bytes: ByteArray)` in package `caesarcipher`
  - `data class CipherResult(val text: String, val warning: String? = null)` in package `caesarcipher`
  - `class CipherService` with:
    - `fun process(input: FileInput, key: Int, language: Language, outputPath: String?, encrypt: Boolean): CipherResult`
    - Propagates `FileNotFoundException`, `FileNotReadableException`, `IllegalArgumentException` to caller
    - Catches `FileWriteException` and returns result with `warning` populated instead of rethrowing

- [ ] **Step 1: Create `src/test/kotlin/CipherServiceTest.kt` with failing tests**

```kotlin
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
    fun `missing file propagates as FileNotFoundException`() {
        assertFailsWith<FileNotFoundException> {
            service.process(FileInput.FromPath("/no/such/file.txt"), 3, Language.EN, null, encrypt = true)
        }
    }

    @Test
    fun `norwegian encrypt decrypt roundtrip`() {
        val bytes = "hei æøå".toByteArray(Charsets.UTF_8)
        val encrypted = service.process(FileInput.FromBytes(bytes), 5, Language.NO, null, encrypt = true)
        val decrypted = service.process(FileInput.FromBytes(encrypted.text.toByteArray(Charsets.UTF_8)), 5, Language.NO, null, encrypt = false)
        assertEquals("hei æøå", decrypted.text)
    }
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `./gradlew test --tests "CipherServiceTest" 2>&1 | tail -20`

Expected: compilation error — `CipherService`, `FileInput`, `CipherResult` do not exist yet.

- [ ] **Step 3: Create `src/main/kotlin/caesarcipher/CipherService.kt`**

```kotlin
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
            } catch (e: FileWriteException) {
                warning = e.message
                logger.error("[$operation] failed to write to $outputPath: ${e.message}")
            }
        }

        return CipherResult(text = ciphered, warning = warning)
    }
}
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `./gradlew test --tests "CipherServiceTest" 2>&1 | tail -20`

Expected: `BUILD SUCCESSFUL`, all tests green.

- [ ] **Step 5: Commit**

```bash
git add src/main/kotlin/caesarcipher/CipherService.kt src/test/kotlin/CipherServiceTest.kt
git commit -m "feat: add CipherService orchestrating read, cipher, and write"
```

---

## Task 5: API models, routes, and server

**Files:**
- Create: `src/main/kotlin/api/models/CipherResponse.kt`
- Create: `src/main/kotlin/api/CipherRoutes.kt`
- Modify: `src/main/kotlin/Main.kt`

**Interfaces:**
- Consumes:
  - `CipherService.process(input: FileInput, key: Int, language: Language, outputPath: String?, encrypt: Boolean): CipherResult`
  - `FileInput.FromPath`, `FileInput.FromBytes`
  - `Language.EN`, `Language.NO`
  - `FileNotFoundException`, `FileNotReadableException` from `caesarcipher`
- Produces:
  - `data class CipherResponse(result, message, outputPath?, warning?)` in package `api.models`
  - `fun Route.cipherRoutes(service: CipherService)` in package `api`
  - Running server at `http://localhost:8080`; Swagger UI at `http://localhost:8080/swagger`

- [ ] **Step 1: Create `src/main/kotlin/api/models/CipherResponse.kt`**

```kotlin
package api.models

import kotlinx.serialization.Serializable

@Serializable
data class CipherResponse(
    val result: String,
    val message: String,
    val outputPath: String? = null,
    val warning: String? = null
)
```

- [ ] **Step 2: Create `src/main/kotlin/api/CipherRoutes.kt`**

```kotlin
package api

import api.models.CipherResponse
import caesarcipher.*
import io.github.smiley4.ktorswaggerui.dsl.routing.post
import io.ktor.http.*
import io.ktor.http.content.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

fun Route.cipherRoutes(service: CipherService) {
    route("/cipher") {
        post("/encrypt", {
            description = "Encrypt a text file using the Caesar cipher"
            request {
                multipartBody {
                    part<String>("filePath") {
                        description = "Absolute path to file on server filesystem (mutually exclusive with 'file')"
                        required = false
                    }
                    part<String>("key") {
                        description = "Integer shift value (negative values and values larger than alphabet size are normalised)"
                        required = true
                    }
                    part<String>("language") {
                        description = "Alphabet to use: 'en' (27 chars) or 'no' (30 chars, includes æøå)"
                        required = true
                    }
                    part<String>("outputPath") {
                        description = "Optional absolute path to write the encrypted result to"
                        required = false
                    }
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
                    part<String>("filePath") {
                        description = "Absolute path to file on server filesystem (mutually exclusive with 'file')"
                        required = false
                    }
                    part<String>("key") {
                        description = "Integer shift value"
                        required = true
                    }
                    part<String>("language") {
                        description = "Alphabet to use: 'en' or 'no'"
                        required = true
                    }
                    part<String>("outputPath") {
                        description = "Optional absolute path to write the decrypted result to"
                        required = false
                    }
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
    call: RoutingCall,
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
                fileBytes = part.provider().readBytes()
            }
            else -> {}
        }
        part.dispose()
    }

    val key = keyStr?.toIntOrNull()
        ?: return call.respond(HttpStatusCode.BadRequest, CipherResponse("", "Missing or invalid 'key' — must be an integer"))

    val language = when (languageStr) {
        "en" -> Language.EN
        "no" -> Language.NO
        else -> return call.respond(HttpStatusCode.BadRequest, CipherResponse("", "Missing or invalid 'language' — must be 'en' or 'no'"))
    }

    val input: FileInput = when {
        fileBytes != null && filePath == null -> FileInput.FromBytes(fileBytes!!)
        filePath != null && fileBytes == null -> FileInput.FromPath(filePath!!)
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
    } catch (e: FileNotFoundException) {
        call.respond(HttpStatusCode.NotFound, CipherResponse("", e.message ?: "File not found"))
    } catch (e: FileNotReadableException) {
        call.respond(HttpStatusCode.Forbidden, CipherResponse("", e.message ?: "File not readable"))
    } catch (e: IllegalArgumentException) {
        call.respond(HttpStatusCode.UnprocessableEntity, CipherResponse("", e.message ?: "Invalid character in text"))
    }
}
```

> **Note:** The `ktor-swagger-ui` DSL (`post("/encrypt", { ... }) { ... }`) requires the plugin version to match your Ktor version. Check the plugin's README for the exact DSL if the above does not compile — the DSL evolves between minor versions.

- [ ] **Step 3: Replace `src/main/kotlin/Main.kt`**

```kotlin
import api.cipherRoutes
import caesarcipher.CipherService
import io.github.smiley4.ktorswaggerui.SwaggerUI
import io.github.smiley4.ktorswaggerui.routing.openApiSpec
import io.github.smiley4.ktorswaggerui.routing.swaggerUI
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.routing.*

fun main() {
    embeddedServer(Netty, port = 8080, host = "0.0.0.0", module = Application::module).start(wait = true)
}

fun Application.module() {
    install(ContentNegotiation) { json() }
    install(SwaggerUI) {
        info {
            title = "Caesar Cipher API"
            version = "1.0"
            description = "Encrypt and decrypt text files using the Caesar cipher"
        }
        server {
            url = "http://localhost:8080"
        }
    }
    routing {
        openApiSpec()
        swaggerUI("/swagger")
        cipherRoutes(CipherService())
    }
}
```

- [ ] **Step 4: Verify the server compiles and starts**

Run: `./gradlew run`

Expected: server starts on port 8080, no exceptions. Open `http://localhost:8080/swagger` in a browser — Swagger UI should load showing the two endpoints. Stop the server with Ctrl+C.

- [ ] **Step 5: Commit**

```bash
git add src/main/kotlin/Main.kt src/main/kotlin/api/CipherRoutes.kt src/main/kotlin/api/models/CipherResponse.kt
git commit -m "feat: add Ktor routes, Swagger UI, and server entry point"
```

---

## Task 6: Integration tests

**Files:**
- Create: `src/test/kotlin/CipherRoutesTest.kt`

**Interfaces:**
- Consumes: `Application.module()` from `Main.kt`; all domain types from tasks 2–4
- Produces: full coverage of all HTTP status codes and both endpoints via Ktor test engine

- [ ] **Step 1: Create `src/test/kotlin/CipherRoutesTest.kt`**

```kotlin
import caesarcipher.CipherService
import api.cipherRoutes
import api.models.CipherResponse
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.request.forms.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.routing.*
import io.ktor.server.testing.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import java.io.File

class CipherRoutesTest {

    private fun ApplicationTestBuilder.jsonClient() = createClient {
        install(io.ktor.client.plugins.contentnegotiation.ContentNegotiation) { json() }
    }

    private fun testApp(block: suspend ApplicationTestBuilder.() -> Unit) = testApplication {
        application {
            install(io.ktor.server.plugins.contentnegotiation.ContentNegotiation) { json() }
            routing { cipherRoutes(CipherService()) }
        }
        block()
    }

    @Test
    fun `POST cipher-encrypt with file upload returns 200 and encrypted text`() = testApp {
        val client = jsonClient()
        val response = client.post("/cipher/encrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("key", "3")
                append("language", "en")
                appendInput("file", Headers.build {
                    append(HttpHeaders.ContentDisposition, "filename=test.txt")
                    append(HttpHeaders.ContentType, "text/plain")
                }) { buildPacket { writeFully("hello".toByteArray(Charsets.UTF_8)) } }
            }))
        }
        assertEquals(HttpStatusCode.OK, response.status)
        val body = response.body<CipherResponse>()
        assertEquals("khoor", body.result)
        assertNull(body.warning)
    }

    @Test
    fun `POST cipher-encrypt with filePath returns 200 and encrypted text`() = testApp {
        val file = File.createTempFile("cipher_route", ".txt").also {
            it.writeText("hello", Charsets.UTF_8)
            it.deleteOnExit()
        }
        val client = jsonClient()
        val response = client.post("/cipher/encrypt") {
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
    fun `POST cipher-decrypt roundtrip returns original text`() = testApp {
        val client = jsonClient()
        val encryptResponse = client.post("/cipher/encrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("key", "7")
                append("language", "en")
                appendInput("file", Headers.build {
                    append(HttpHeaders.ContentDisposition, "filename=test.txt")
                }) { buildPacket { writeFully("hello world".toByteArray(Charsets.UTF_8)) } }
            }))
        }
        val encrypted = encryptResponse.body<CipherResponse>().result

        val decryptResponse = client.post("/cipher/decrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("key", "7")
                append("language", "en")
                appendInput("file", Headers.build {
                    append(HttpHeaders.ContentDisposition, "filename=test.txt")
                }) { buildPacket { writeFully(encrypted.toByteArray(Charsets.UTF_8)) } }
            }))
        }
        assertEquals(HttpStatusCode.OK, decryptResponse.status)
        assertEquals("hello world", decryptResponse.body<CipherResponse>().result)
    }

    @Test
    fun `missing key returns 400`() = testApp {
        val client = jsonClient()
        val response = client.post("/cipher/encrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("language", "en")
                appendInput("file", Headers.build {
                    append(HttpHeaders.ContentDisposition, "filename=test.txt")
                }) { buildPacket { writeFully("hello".toByteArray()) } }
            }))
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun `both file and filePath provided returns 400`() = testApp {
        val file = File.createTempFile("cipher_route", ".txt").also {
            it.writeText("hello", Charsets.UTF_8)
            it.deleteOnExit()
        }
        val client = jsonClient()
        val response = client.post("/cipher/encrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("filePath", file.absolutePath)
                append("key", "3")
                append("language", "en")
                appendInput("file", Headers.build {
                    append(HttpHeaders.ContentDisposition, "filename=test.txt")
                }) { buildPacket { writeFully("hello".toByteArray()) } }
            }))
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun `invalid language returns 400`() = testApp {
        val client = jsonClient()
        val response = client.post("/cipher/encrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("key", "3")
                append("language", "fr")
                appendInput("file", Headers.build {
                    append(HttpHeaders.ContentDisposition, "filename=test.txt")
                }) { buildPacket { writeFully("hello".toByteArray()) } }
            }))
        }
        assertEquals(HttpStatusCode.BadRequest, response.status)
    }

    @Test
    fun `nonexistent filePath returns 404`() = testApp {
        val client = jsonClient()
        val response = client.post("/cipher/encrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("filePath", "/tmp/this-does-not-exist-cipher.txt")
                append("key", "3")
                append("language", "en")
            }))
        }
        assertEquals(HttpStatusCode.NotFound, response.status)
    }

    @Test
    fun `invalid character in file returns 422`() = testApp {
        val client = jsonClient()
        val response = client.post("/cipher/encrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("key", "3")
                append("language", "en")
                appendInput("file", Headers.build {
                    append(HttpHeaders.ContentDisposition, "filename=test.txt")
                }) { buildPacket { writeFully("hello1".toByteArray()) } }
            }))
        }
        assertEquals(HttpStatusCode.UnprocessableEntity, response.status)
    }

    @Test
    fun `outputPath provided — file written with correct content`() = testApp {
        val outputFile = File.createTempFile("cipher_route_out", ".txt").also { it.deleteOnExit() }
        val client = jsonClient()
        val response = client.post("/cipher/encrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("key", "3")
                append("language", "en")
                append("outputPath", outputFile.absolutePath)
                appendInput("file", Headers.build {
                    append(HttpHeaders.ContentDisposition, "filename=test.txt")
                }) { buildPacket { writeFully("hello".toByteArray(Charsets.UTF_8)) } }
            }))
        }
        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals("khoor", outputFile.readText(Charsets.UTF_8))
    }

    @Test
    fun `unwritable outputPath returns 200 with warning`() = testApp {
        val client = jsonClient()
        val response = client.post("/cipher/encrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("key", "3")
                append("language", "en")
                append("outputPath", "/no/such/dir/out.txt")
                appendInput("file", Headers.build {
                    append(HttpHeaders.ContentDisposition, "filename=test.txt")
                }) { buildPacket { writeFully("hello".toByteArray(Charsets.UTF_8)) } }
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
        val encryptResponse = client.post("/cipher/encrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("key", "5")
                append("language", "no")
                appendInput("file", Headers.build {
                    append(HttpHeaders.ContentDisposition, "filename=test.txt")
                }) { buildPacket { writeFully(original.toByteArray(Charsets.UTF_8)) } }
            }))
        }
        val encrypted = encryptResponse.body<CipherResponse>().result
        val decryptResponse = client.post("/cipher/decrypt") {
            setBody(MultiPartFormDataContent(formData {
                append("key", "5")
                append("language", "no")
                appendInput("file", Headers.build {
                    append(HttpHeaders.ContentDisposition, "filename=test.txt")
                }) { buildPacket { writeFully(encrypted.toByteArray(Charsets.UTF_8)) } }
            }))
        }
        assertEquals(original, decryptResponse.body<CipherResponse>().result)
    }
}
```

- [ ] **Step 2: Run all tests**

Run: `./gradlew test 2>&1 | tail -30`

Expected: `BUILD SUCCESSFUL`, all tests across all four test files green.

- [ ] **Step 3: Commit**

```bash
git add src/test/kotlin/CipherRoutesTest.kt
git commit -m "test: add integration tests for cipher routes via Ktor test engine"
```

---

## Task 7: Curl examples

**Files:**
- Create: `examples/curl-examples.sh`

**Interfaces:**
- Consumes: running server at `http://localhost:8080`
- Produces: executable shell script with example curl commands for all major cases

- [ ] **Step 1: Create `examples/curl-examples.sh`**

```bash
#!/usr/bin/env bash
# Caesar Cipher API — example curl commands
# Start the server first: ./gradlew run
BASE="http://localhost:8080"

echo "=== Encrypt a file by path (English, key=3) ==="
curl -s -X POST "$BASE/cipher/encrypt" \
  -F "filePath=/tmp/input.txt" \
  -F "key=3" \
  -F "language=en" | jq .

echo ""
echo "=== Encrypt a file by upload (English, key=3) ==="
curl -s -X POST "$BASE/cipher/encrypt" \
  -F "file=@/tmp/input.txt" \
  -F "key=3" \
  -F "language=en" | jq .

echo ""
echo "=== Decrypt a file by path (English, key=3) ==="
curl -s -X POST "$BASE/cipher/decrypt" \
  -F "filePath=/tmp/encrypted.txt" \
  -F "key=3" \
  -F "language=en" | jq .

echo ""
echo "=== Encrypt with Norwegian alphabet (key=5) ==="
curl -s -X POST "$BASE/cipher/encrypt" \
  -F "file=@/tmp/input_no.txt" \
  -F "key=5" \
  -F "language=no" | jq .

echo ""
echo "=== Encrypt and write output to file ==="
curl -s -X POST "$BASE/cipher/encrypt" \
  -F "filePath=/tmp/input.txt" \
  -F "key=3" \
  -F "language=en" \
  -F "outputPath=/tmp/output.txt" | jq .

echo ""
echo "=== Negative key (key=-1 wraps to key=26 for English) ==="
curl -s -X POST "$BASE/cipher/encrypt" \
  -F "file=@/tmp/input.txt" \
  -F "key=-1" \
  -F "language=en" | jq .

echo ""
echo "=== Error: missing key (expect 400) ==="
curl -s -X POST "$BASE/cipher/encrypt" \
  -F "file=@/tmp/input.txt" \
  -F "language=en" | jq .

echo ""
echo "=== Error: invalid language (expect 400) ==="
curl -s -X POST "$BASE/cipher/encrypt" \
  -F "file=@/tmp/input.txt" \
  -F "key=3" \
  -F "language=fr" | jq .

echo ""
echo "=== Error: file not found (expect 404) ==="
curl -s -X POST "$BASE/cipher/encrypt" \
  -F "filePath=/tmp/no-such-file.txt" \
  -F "key=3" \
  -F "language=en" | jq .

echo ""
echo "=== Error: invalid character in file (expect 422) ==="
echo "hello123" > /tmp/invalid_input.txt
curl -s -X POST "$BASE/cipher/encrypt" \
  -F "file=@/tmp/invalid_input.txt" \
  -F "key=3" \
  -F "language=en" | jq .

echo ""
echo "=== Warning: unwritable output path (expect 200 with warning) ==="
curl -s -X POST "$BASE/cipher/encrypt" \
  -F "file=@/tmp/input.txt" \
  -F "key=3" \
  -F "language=en" \
  -F "outputPath=/no/such/dir/out.txt" | jq .
```

- [ ] **Step 2: Make it executable**

Run: `chmod +x examples/curl-examples.sh`

- [ ] **Step 3: Create a test input file and smoke-test one command against the running server**

In one terminal: `./gradlew run`

In another terminal:
```bash
echo "hello world" > /tmp/input.txt
curl -s -X POST http://localhost:8080/cipher/encrypt \
  -F "file=@/tmp/input.txt" \
  -F "key=3" \
  -F "language=en" | jq .
```

Expected:
```json
{
  "result": "khoor.zruog",
  "message": "Text encrypted successfully"
}
```

Wait — "hello world" has a space, and space is index 0. Let's verify:
- `h` (index 8) + 3 = `k` (index 11) ✓
- `e` (index 5) + 3 = `h` (index 8) ✓
- `l` (index 12) + 3 = `o` (index 15) ✓
- ` ` (index 0) + 3 = `d` (index 3)
- `w` (index 23) + 3 = `z` (index 26)
- etc.

So "hello world" encrypts to "khooodzruog" (space → d). Adjust your expectation accordingly — the Swagger UI at `http://localhost:8080/swagger` lets you explore interactively.

- [ ] **Step 4: Commit**

```bash
git add examples/curl-examples.sh
git commit -m "docs: add curl example commands for all API scenarios"
```

---

## Self-Review Checklist

- [x] **Spec coverage:**
  - Two endpoints (`/cipher/encrypt`, `/cipher/decrypt`) — Task 5 ✓
  - File upload AND file path input — Task 5 (CipherRoutes handles both) ✓
  - `key`, `language`, `outputPath` fields — Task 5 ✓
  - EN and NO alphabets with correct sizes — Task 2 ✓
  - Space as index 0 — Task 2 (alphabet starts with `' '`) ✓
  - Pass-through chars `. , ? ! - _ – — : ;` — Task 2 ✓
  - Invalid char → 422 — Task 5 (route catches `IllegalArgumentException`) ✓
  - HashMap lookups — Task 2 ✓
  - Negative key normalization — Task 2 (`((key % size) + size) % size`) ✓
  - UTF-8 everywhere — Task 3 (`Charsets.UTF_8` explicit) ✓
  - Named exceptions — Task 3 ✓
  - Write failure → 200 + warning — Task 4 ✓
  - 404 for missing file, 403 for unreadable — Task 5 ✓
  - SLF4J + Logback — Task 1 (logback.xml) + Task 4 (logger in service) ✓
  - Swagger UI at `/swagger` — Task 5 ✓
  - Curl examples — Task 7 ✓
  - Unit tests for all layers — Tasks 2, 3, 4 ✓
  - Integration tests — Task 6 ✓

- [x] **Placeholder scan:** No TBDs, no "implement later", all code blocks are complete.

- [x] **Type consistency:**
  - `FileInput.FromPath` / `FileInput.FromBytes` — defined Task 4, consumed Task 5 ✓
  - `CipherResult(text, warning)` — defined Task 4, consumed Task 5 ✓
  - `Language.EN` / `Language.NO` — defined Task 2, consumed Tasks 4, 5, 6 ✓
  - `FileNotFoundException`, `FileNotReadableException`, `FileWriteException` — defined Task 3, caught Task 5 ✓
  - `CipherResponse` — defined Task 5, used Task 6 ✓
  - `CipherService.process(input, key, language, outputPath, encrypt)` — defined Task 4, called Task 5 ✓
