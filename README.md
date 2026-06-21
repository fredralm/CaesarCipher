# Caesar Cipher API

A REST API for encrypting and decrypting text using the Caesar cipher. Built with Kotlin and Ktor.

## Running

```bash
./gradlew run
```

The server starts on `http://localhost:8080`. Interactive API docs are available at `http://localhost:8080/swagger`.

## Endpoints

Both endpoints accept `multipart/form-data`.

| Field | Required | Description |
|---|---|---|
| `file` | one of | File to cipher (upload) |
| `filePath` | one of | Path to a file on the server |
| `key` | yes | Integer shift key (negative keys wrap correctly) |
| `language` | yes | `en` (English) or `no` (Norwegian, includes æøå) |
| `outputPath` | no | Server path to write the result to |

Provide exactly one of `file` or `filePath`.

### POST /cipher/encrypt

### POST /cipher/decrypt

### Response

```json
{
  "result": "khoor zruog",
  "message": "Text encrypted successfully",
  "outputPath": "/tmp/out.txt",
  "warning": null
}
```

If `outputPath` is provided but the write fails, the response is still `200 OK` with a `warning` field explaining the failure.

## Alphabets

| Language | Characters |
|---|---|
| `en` | space + a–z (27 characters) |
| `no` | space + a–z + æøå (30 characters) |

Punctuation (`. , ? ! - _ – — : ;`) and newlines pass through unchanged. Any other character not in the alphabet returns `422 Unprocessable Entity`.

## Examples

```bash
# Encrypt by file upload
printf "hello world" > /tmp/input.txt
curl -s -X POST http://localhost:8080/cipher/encrypt \
  -F "file=@/tmp/input.txt" \
  -F "key=3" \
  -F "language=en" | jq .

# Decrypt by server path, write result to file
curl -s -X POST http://localhost:8080/cipher/decrypt \
  -F "filePath=/tmp/input.txt" \
  -F "key=3" \
  -F "language=en" \
  -F "outputPath=/tmp/output.txt" | jq .
```

More examples in [`examples/curl-examples.sh`](examples/curl-examples.sh).

## Requirements

- JDK 21+