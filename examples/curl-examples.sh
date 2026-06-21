#!/usr/bin/env bash
# Caesar Cipher API — example curl commands
# Start the server first: ./gradlew run
# Requires: curl, jq

# Decrypt Caesar quotes (Norwegian, key=7)
printf "lawlyplujlgpzgæolgælhjolygvmghssgæopunz\nnvgvulgpzgzvgiyhålgæohægolgpzguvægkpzæøyilkgibgzvtlæopungøulawljælk\npgohkgyhæolygilgmpyzægpughgåpsshnlgæohugzljvukghægyvtl\ntlugmyllsbgilsplålgæohæg opjogæolbgklzpyl\npgjhtlgpgzh gpgjvuxølylk" > /tmp/caesar_quotes_no.txt && curl -s -X POST http://localhost:8080/cipher/decrypt \
  -F "file=@/tmp/caesar_quotes_no.txt" \
  -F "key=7" \
  -F "language=no" \
  -F "outputPath=$(pwd)/outputs/decrypted.txt" | jq .

# Encrypt Caesar quotes (English, key=7)
printf "experience is the teacher of all things\nno one is so brave that he is not disturbed by something unexpected\ni had rather be first in a village than second at rome\nmen freely believe that which they desire\ni came i saw i conquered" > /tmp/caesar_quotes.txt && curl -s -X POST http://localhost:8080/cipher/encrypt \
  -F "file=@/tmp/caesar_quotes.txt" \
  -F "key=7" \
  -F "language=no" \
  -F "outputPath=$(pwd)/outputs/encrypted.txt" | jq .

# Encrypt by file upload (English, key=3)
printf "hello world" > /tmp/cipher_input.txt && curl -s -X POST http://localhost:8080/cipher/encrypt \
  -F "file=@/tmp/cipher_input.txt" \
  -F "key=3" \
  -F "language=en" | jq .

# Encrypt by file path (English, key=3)
printf "hello world" > /tmp/cipher_input.txt && curl -s -X POST http://localhost:8080/cipher/encrypt \
  -F "filePath=/tmp/cipher_input.txt" \
  -F "key=3" \
  -F "language=en" | jq .

# Decrypt by file upload (English, key=3)
printf "khoorczruog" > /tmp/cipher_encrypted.txt && curl -s -X POST http://localhost:8080/cipher/decrypt \
  -F "file=@/tmp/cipher_encrypted.txt" \
  -F "key=3" \
  -F "language=en" | jq .

# Norwegian alphabet (key=5)
printf "hei æøå" > /tmp/cipher_no.txt && curl -s -X POST http://localhost:8080/cipher/encrypt \
  -F "file=@/tmp/cipher_no.txt" \
  -F "key=5" \
  -F "language=no" | jq .

# Encrypt and write result to output file
printf "hello world" > /tmp/cipher_input.txt && curl -s -X POST http://localhost:8080/cipher/encrypt \
  -F "filePath=/tmp/cipher_input.txt" \
  -F "key=3" \
  -F "language=en" \
  -F "outputPath=/tmp/cipher_output.txt" | jq .

# Negative key (key=-1 wraps to key=26 for English)
printf "hello world" > /tmp/cipher_input.txt && curl -s -X POST http://localhost:8080/cipher/encrypt \
  -F "file=@/tmp/cipher_input.txt" \
  -F "key=-1" \
  -F "language=en" | jq .

# Error: missing key (expect 400)
printf "hello world" > /tmp/cipher_input.txt && curl -s -X POST http://localhost:8080/cipher/encrypt \
  -F "file=@/tmp/cipher_input.txt" \
  -F "language=en" | jq .

# Error: invalid language (expect 400)
printf "hello world" > /tmp/cipher_input.txt && curl -s -X POST http://localhost:8080/cipher/encrypt \
  -F "file=@/tmp/cipher_input.txt" \
  -F "key=3" \
  -F "language=fr" | jq .

# Error: both file and filePath provided (expect 400)
printf "hello world" > /tmp/cipher_input.txt && curl -s -X POST http://localhost:8080/cipher/encrypt \
  -F "file=@/tmp/cipher_input.txt" \
  -F "filePath=/tmp/cipher_input.txt" \
  -F "key=3" \
  -F "language=en" | jq .

# Error: file not found (expect 404)
curl -s -X POST http://localhost:8080/cipher/encrypt \
  -F "filePath=/tmp/no-such-file.txt" \
  -F "key=3" \
  -F "language=en" | jq .

# Error: invalid character in file (expect 422)
printf "hello123" > /tmp/cipher_invalid.txt && curl -s -X POST http://localhost:8080/cipher/encrypt \
  -F "file=@/tmp/cipher_invalid.txt" \
  -F "key=3" \
  -F "language=en" | jq .

# Warning: unwritable output path (expect 200 with warning)
printf "hello world" > /tmp/cipher_input.txt && curl -s -X POST http://localhost:8080/cipher/encrypt \
  -F "file=@/tmp/cipher_input.txt" \
  -F "key=3" \
  -F "language=en" \
  -F "outputPath=/no/such/dir/out.txt" | jq .
