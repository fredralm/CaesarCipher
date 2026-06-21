#!/usr/bin/env bash
# Caesar Cipher API — example curl commands
# Start the server first: ./gradlew run
# Requires: curl, jq

BASE="http://localhost:8080"

echo "=== Encrypt by file upload (English, key=3) ==="
printf "hello world" > /tmp/cipher_input.txt
curl -s -X POST "$BASE/cipher/encrypt" \
  -F "file=@/tmp/cipher_input.txt" \
  -F "key=3" \
  -F "language=en" | jq .

echo ""
echo "=== Encrypt by file path (English, key=3) ==="
curl -s -X POST "$BASE/cipher/encrypt" \
  -F "filePath=/tmp/cipher_input.txt" \
  -F "key=3" \
  -F "language=en" | jq .

echo ""
echo "=== Decrypt by file upload (English, key=3) ==="
printf "khoorczruog" > /tmp/cipher_encrypted.txt
curl -s -X POST "$BASE/cipher/decrypt" \
  -F "file=@/tmp/cipher_encrypted.txt" \
  -F "key=3" \
  -F "language=en" | jq .

echo ""
echo "=== Norwegian alphabet (key=5) ==="
printf "hei æøå" > /tmp/cipher_no.txt
curl -s -X POST "$BASE/cipher/encrypt" \
  -F "file=@/tmp/cipher_no.txt" \
  -F "key=5" \
  -F "language=no" | jq .

echo ""
echo "=== Encrypt and write result to output file ==="
curl -s -X POST "$BASE/cipher/encrypt" \
  -F "filePath=/tmp/cipher_input.txt" \
  -F "key=3" \
  -F "language=en" \
  -F "outputPath=/tmp/cipher_output.txt" | jq .
echo "(result written to /tmp/cipher_output.txt)"

echo ""
echo "=== Negative key (key=-1 wraps to key=26 for English) ==="
curl -s -X POST "$BASE/cipher/encrypt" \
  -F "file=@/tmp/cipher_input.txt" \
  -F "key=-1" \
  -F "language=en" | jq .

echo ""
echo "=== Error: missing key (expect 400) ==="
curl -s -X POST "$BASE/cipher/encrypt" \
  -F "file=@/tmp/cipher_input.txt" \
  -F "language=en" | jq .

echo ""
echo "=== Error: invalid language (expect 400) ==="
curl -s -X POST "$BASE/cipher/encrypt" \
  -F "file=@/tmp/cipher_input.txt" \
  -F "key=3" \
  -F "language=fr" | jq .

echo ""
echo "=== Error: both file and filePath provided (expect 400) ==="
curl -s -X POST "$BASE/cipher/encrypt" \
  -F "file=@/tmp/cipher_input.txt" \
  -F "filePath=/tmp/cipher_input.txt" \
  -F "key=3" \
  -F "language=en" | jq .

echo ""
echo "=== Error: file not found (expect 404) ==="
curl -s -X POST "$BASE/cipher/encrypt" \
  -F "filePath=/tmp/no-such-file.txt" \
  -F "key=3" \
  -F "language=en" | jq .

echo ""
echo "=== Error: invalid character in file (expect 422) ==="
printf "hello123" > /tmp/cipher_invalid.txt
curl -s -X POST "$BASE/cipher/encrypt" \
  -F "file=@/tmp/cipher_invalid.txt" \
  -F "key=3" \
  -F "language=en" | jq .

echo ""
echo "=== Warning: unwritable output path (expect 200 with warning) ==="
curl -s -X POST "$BASE/cipher/encrypt" \
  -F "file=@/tmp/cipher_input.txt" \
  -F "key=3" \
  -F "language=en" \
  -F "outputPath=/no/such/dir/out.txt" | jq .
