Lo# Caesar Cipher API — Design Spec

**Date:** 2026-06-19  
**Status:** Approved

---

## Overview

A Ktor-based HTTP API that encrypts or decrypts a text file using the Caesar cipher. The API exposes two endpoints (`/cipher/encrypt` and `/cipher/decrypt`), accepts a file either as an upload or as a server-side path, and returns the ciphered text in the response body. An optional output path causes the result to also be written to disk. A Swagger UI is served at `/swagger` for interactive exploration.

---

## Project Structure

```
src/
├── main/kotlin/
│   ├── Main.kt                        # Server entry point, plugin setup, route mounting
│   ├── api/
│   │   ├── CipherRoutes.kt            # Route definitions for /cipher/encrypt and /cipher/decrypt
│   │   └── models/
│   │       ├── CipherRequest.kt       # Multipart form model
│   │       └── CipherResponse.kt      # JSON response model
│   └── caesarcipher/
│       ├── CaesarCipher.kt            # Pure cipher logic with HashMap-based lookups
│       ├── CipherService.kt           # Orchestration: read → cipher → write
│       └── FileHandler.kt             # File I/O: read from path, bytes; write to path
└── test/kotlin/
    ├── CaesarCipherTest.kt
    ├── FileHandlerTest.kt
    ├── CipherServiceTest.kt
    └── CipherRoutesTest.kt            # Full flow via Ktor test engine
```

`Main.kt` installs Ktor plugins (ContentNegotiation, Multipart, Swagger/OpenAPI) and mounts `CipherRoutes`. Additional route files can be mounted alongside `CipherRoutes` in future without touching the cipher domain code.

---

## Cipher Alphabet

Two language modes are supported, selected per request via the `language` field:

| `language` | Alphabet (index 0 = space) | Size |
|---|---|---|
| `en` | ` abcdefghijklmnopqrstuvwxyz` | 27 |
| `no` | ` abcdefghijklmnopqrstuvwxyzæøå` | 30 |

**Rules:**
- Input is case-folded to lowercase before shifting; output is always lowercase.
- Space is treated as index 0 in the alphabet and is shifted like any other letter.
- `. , ? ! - _ – — : ;` pass through unchanged. `-` means ASCII hyphen (U+002D), `–` is en dash (U+2013), `—` is em dash (U+2014).
- Any other character (e.g. digits, `@`, `#`) causes a `422` error with the offending character identified in the error message and logged.
- The shift key wraps modulo alphabet size using `((key % size) + size) % size`, so negative keys and keys larger than the alphabet size are both handled correctly (e.g. key `-1` on English = key `26`; key `27` on English = key `0`).
- All file I/O (read from path, read from bytes, write to path) uses UTF-8 encoding explicitly. This ensures Norwegian characters (æ, ø, å) are never corrupted by JVM default charset differences.

`CaesarCipher` pre-builds two `HashMap`s at construction time:
- `charToIndex: HashMap<Char, Int>` — for encoding
- `indexToChar: HashMap<Int, Char>` — for decoding

This gives O(1) lookups for both encrypt and decrypt.

---

## API Endpoints

### `POST /cipher/encrypt`
### `POST /cipher/decrypt`

Both endpoints share the same multipart form input model.

**Request (multipart/form-data):**

| Field | Type | Required | Description |
|---|---|---|---|
| `file` | file part | one of `file`/`filePath` | Uploaded file bytes |
| `filePath` | text part | one of `file`/`filePath` | Absolute path on server filesystem |
| `key` | text part | yes | Integer shift value |
| `language` | text part | yes | `en` or `no` |
| `outputPath` | text part | no | Absolute path to write result to |

Providing both `file` and `filePath`, or neither, is a `400` error.

**Response (application/json):**

```json
{
  "result": "khoor zruog",
  "message": "Text encrypted successfully",
  "outputPath": "/tmp/out.txt",
  "warning": "Could not write to output path: /tmp/out.txt — Permission denied"
}
```

- `outputPath` is omitted from the response if not provided in the request. It is always echoed back when provided, even if the write failed.
- `warning` is omitted when no write failure occurred.
- HTTP `200` is returned even when a write failure occurs, since the cipher result is fully usable. The write failure is also logged as ERROR.

---

## Layer Responsibilities

### `CaesarCipher`
Pure logic, no I/O. Constructed with a `Language` enum (`EN` / `NO`).

- `encrypt(text: String, key: Int): String`
- `decrypt(text: String, key: Int): String` — equivalent to encrypt with `(alphabet.size - key) % alphabet.size`
- Throws `IllegalArgumentException` for invalid characters.

### `FileHandler`
Pure I/O, no cipher logic. All reads and writes use UTF-8 explicitly.

- `readFromPath(path: String): String` — reads file as UTF-8. Throws `FileNotFoundException` if the path does not exist. Throws `FileNotReadableException` if the file exists but cannot be read.
- `readFromBytes(bytes: ByteArray): String` — decodes bytes as UTF-8.
- `writeToPath(path: String, content: String)` — writes result as UTF-8; creates file if absent, overwrites if present. Throws `FileWriteException` on any write failure (missing directory, permission denied, etc.). All write failure sub-cases collapse into `FileWriteException` and produce a 200 + `warning` field — this is deliberate policy.

### `CipherService`
Orchestrates one full operation. All success and error events are logged here.

- `process(input: FileInput, key: Int, language: Language, outputPath: String?, encrypt: Boolean): CipherResult`
- Calls the appropriate `FileHandler.read*`, then `CaesarCipher`, then optionally `FileHandler.writeToPath`.
- If `FileHandler.writeToPath` throws, the result is still returned with a `warning` message populated.

### `CipherRoutes`
Ktor routing only — no business logic.

- Parses multipart form parts.
- Validates that exactly one of `file`/`filePath` is present, `key` is a valid integer, `language` is `en` or `no`.
- Calls `CipherService.process`.
- Maps results and exceptions to `CipherResponse` with the appropriate HTTP status.

---

## Error Handling

| Scenario | HTTP status | Log level |
|---|---|---|
| Both `file` and `filePath` provided, or neither | 400 | ERROR |
| `key` missing or not an integer | 400 | ERROR |
| `language` missing or not `en`/`no` | 400 | ERROR |
| File path does not exist | 404 | ERROR |
| File exists but is unreadable | 403 | ERROR |
| Invalid character in text | 422 | ERROR (includes offending char) |
| Write to `outputPath` fails | 200 + `warning` field | ERROR |
| Unexpected server error | 500 | ERROR |
| Successful encrypt/decrypt | 200 | INFO |
| File written to `outputPath` successfully | — | INFO |

Logging uses SLF4J + Logback. Each log entry includes the operation (`encrypt`/`decrypt`), language, and key. Logging the key in plaintext is a deliberate choice — this is a local development API, not a production service.

---

## Testing Strategy

### `CaesarCipherTest` — unit tests for pure cipher logic
- Encrypt/decrypt roundtrip (EN and NO alphabets)
- Key wrapping (key = alphabet size returns unchanged text)
- Space shifts correctly as index 0
- Pass-through characters (`. , ? ! - _ – — : ;`) are unchanged
- Invalid character throws `IllegalArgumentException`
- Zero key returns unchanged text
- Negative key wraps correctly (e.g. key `-1` on English = key `26`)

### `FileHandlerTest` — unit tests using temp files
- `readFromPath` on a valid file returns correct content
- `readFromPath` on nonexistent path throws `FileNotFoundException`
- `readFromPath` on unreadable file throws `FileNotReadableException`
- `readFromBytes` decodes UTF-8 correctly (including Norwegian characters)
- `writeToPath` creates file with correct content
- `writeToPath` throws `FileWriteException` when path is unwritable

### `CipherServiceTest` — unit tests with real `CaesarCipher` + temp files
- Encrypt via file path returns correct result
- Decrypt via file path returns correct result
- Encrypt via uploaded bytes returns correct result
- Writing to `outputPath` produces correct file content
- Invalid character in file returns error
- Write failure returns result with warning populated

### `CipherRoutesTest` — integration tests via Ktor test engine
- `POST /cipher/encrypt` with file upload — 200, correct body
- `POST /cipher/encrypt` with file path — 200, correct body
- `POST /cipher/decrypt` roundtrip — encrypt then decrypt returns original text
- Missing `key` — 400
- Both `file` and `filePath` provided — 400
- Invalid `language` value — 400
- Nonexistent `filePath` — 404
- Invalid character in file — 422
- `outputPath` provided — file exists with correct content after call
- `outputPath` unwritable — 200 with `warning` field populated

---

## Swagger & Developer Experience

- Swagger UI served at `http://localhost:8080/swagger`
- OpenAPI spec auto-generated via Ktor's `ktor-swagger-ui` plugin. Note: multipart file upload fields and the mutual-exclusion constraint between `file` and `filePath` cannot be fully expressed in OpenAPI 3.0 auto-generation — the Swagger UI will be approximate for the file-upload case; the `filePath` (text-only) path will be fully documented.
- Example curl queries provided in `examples/curl-examples.sh` covering all major cases (encrypt/decrypt, file path, file upload, Norwegian alphabet, output path, error cases)
