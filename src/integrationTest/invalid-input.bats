#!/usr/bin/env bats

load 'test_helper'

# rejects missing arguments
@test "rejects missing arguments" {
    run java -jar "$jar" --encrypt
    [ "$status" -ne 0 ]
    [[ "$output" == *"Usage:"* ]]
}

# rejects unknown mode
@test "rejects unknown mode" {
    run java -jar "$jar" --unknown "$message" "$key"
    [ "$status" -ne 0 ]
    [[ "$output" == *"Usage:"* ]]
    cmp "$message_fixture" "$message"
}

# rejects conflicting modes
@test "rejects conflicting modes" {
    run java -jar "$jar" --encrypt "$message" "$key" --decrypt
    [ "$status" -ne 0 ]
    [[ "$output" == *"Usage:"* ]]
    cmp "$message_fixture" "$message"
}

# rejects a missing key file without changing the message
@test "rejects a missing key file without changing the message" {
    run java -jar "$jar" --encrypt "$message" "$BATS_TEST_TMPDIR/missing.txt"
    [ "$status" -ne 0 ]
    [[ "$output" == *"NoSuchFileException"* ]]
    cmp "$message_fixture" "$message"
}

# rejects a short key without changing the message
@test "rejects a short key without changing the message" {
    printf 'a' > "$key"
    run java -jar "$jar" --encrypt "$message" "$key"
    [ "$status" -ne 0 ]
    [[ "$output" == *"Key length must be at least as long"* ]]
    cmp "$BATS_TEST_DIRNAME/message.txt" "$message"
}

# rejects invalid ciphertext without changing the file
@test "rejects invalid ciphertext without changing the file" {
    printf 'invalid!' > "$message"
    printf 'long key' > "$key"
    cp "$message" "$BATS_TEST_TMPDIR/expected.txt"
    run java -jar "$jar" --decrypt "$message" "$key"
    [ "$status" -ne 0 ]
    [[ "$output" == *"IllegalArgumentException"* ]]
    cmp "$BATS_TEST_TMPDIR/expected.txt" "$message"
}
