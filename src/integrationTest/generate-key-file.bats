#!/usr/bin/env bats

load 'test_helper'

# generates a 256-byte UTF-8 key usable for encryption and decryption
@test "generates a 256-byte UTF-8 key usable for encryption and decryption" {
    generated_key="$BATS_TEST_TMPDIR/generated key.txt"
    original="$BATS_TEST_TMPDIR/original.txt"
    cp "$message" "$original"

    run java -jar "$jar" --generate-key-file "$generated_key"
    [ "$status" -eq 0 ]
    [ -z "$output" ]
    [ -f "$generated_key" ]
    [ "$(wc -c < "$generated_key")" -eq 256 ]
    [ "$(LC_ALL=C tr -d 'A-Za-z0-9' < "$generated_key" | wc -c)" -eq 0 ]
    cp "$generated_key" "$BATS_TEST_TMPDIR/original-key.txt"

    run java -jar "$jar" --encrypt "$message" "$generated_key"
    [ "$status" -eq 0 ]
    [ -z "$output" ]
    run java -jar "$jar" --decrypt "$message" "$generated_key"
    [ "$status" -eq 0 ]
    [ -z "$output" ]
    cmp "$original" "$message"
    cmp "$BATS_TEST_TMPDIR/original-key.txt" "$generated_key"
}

# generates different keys on successive calls
@test "generates different keys on successive calls" {
    first="$BATS_TEST_TMPDIR/first-key.txt"
    second="$BATS_TEST_TMPDIR/second-key.txt"

    run java -jar "$jar" --generate-key-file "$first"
    [ "$status" -eq 0 ]
    run java -jar "$jar" --generate-key-file "$second"
    [ "$status" -eq 0 ]
    [ "$(wc -c < "$first")" -eq 256 ]
    [ "$(wc -c < "$second")" -eq 256 ]
    ! cmp -s "$first" "$second"
}

# does not overwrite an existing key file
@test "does not overwrite an existing key file" {
    cp "$key" "$BATS_TEST_TMPDIR/original-key.txt"

    run java -jar "$jar" --generate-key-file "$key"
    [ "$status" -ne 0 ]
    [[ "$output" == *"FileAlreadyExistsException"* ]]
    cmp "$BATS_TEST_TMPDIR/original-key.txt" "$key"
}

# reports an inaccessible destination
@test "reports an inaccessible destination" {
    generated_key="$BATS_TEST_TMPDIR/missing/key.txt"

    run java -jar "$jar" --generate-key-file "$generated_key"
    [ "$status" -ne 0 ]
    [[ "$output" == *"NoSuchFileException"* ]]
    [ ! -e "$generated_key" ]
}

# rejects invalid key generation arguments without creating a file
@test "rejects invalid key generation arguments without creating a file" {
    generated_key="$BATS_TEST_TMPDIR/generated.txt"

    run java -jar "$jar" --generate-key-file
    [ "$status" -ne 0 ]
    [[ "$output" == *"Usage:"* ]]

    run java -jar "$jar" --generate-key-file "$generated_key" extra
    [ "$status" -ne 0 ]
    [[ "$output" == *"Usage:"* ]]
    [ ! -e "$generated_key" ]

    run java -jar "$jar" --generate-key-file "$generated_key" --encrypt
    [ "$status" -ne 0 ]
    [[ "$output" == *"Usage:"* ]]
    [ ! -e "$generated_key" ]

    run java -jar "$jar" --generate-key-file "$generated_key" --generate-key-file "$BATS_TEST_TMPDIR/other.txt"
    [ "$status" -ne 0 ]
    [[ "$output" == *"Usage:"* ]]
    [ ! -e "$generated_key" ]
    [ ! -e "$BATS_TEST_TMPDIR/other.txt" ]
}
