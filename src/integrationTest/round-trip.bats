#!/usr/bin/env bats

load 'test_helper'

# encrypts fixture to expected ciphertext and decrypts it
@test "encrypts fixture to expected ciphertext and decrypts it" {
    run java -jar "$jar" --encrypt "$message" "$key"
    [ "$status" -eq 0 ]
    [ -z "$output" ]
    printf 'HwoeAAsAAB8KHgAL' > "$BATS_TEST_TMPDIR/expected.txt"
    cmp "$BATS_TEST_TMPDIR/expected.txt" "$message"
    cmp "$key_fixture" "$key"

    run java -jar "$jar" --decrypt "$message" "$key"
    [ "$status" -eq 0 ]
    [ -z "$output" ]
    cmp "$message_fixture" "$message"
    cmp "$key_fixture" "$key"
}

# round trips UTF-8 and trailing newlines
@test "round trips UTF-8 and trailing newlines" {
    printf 'café 🚀\nsecond line\n' > "$message"
    printf 'a sufficiently long sample key for this message' > "$key"
    cp "$message" "$BATS_TEST_TMPDIR/expected.txt"

    run java -jar "$jar" --encrypt "$message" "$key"
    [ "$status" -eq 0 ]
    run java -jar "$jar" --decrypt "$message" "$key"
    [ "$status" -eq 0 ]
    cmp "$BATS_TEST_TMPDIR/expected.txt" "$message"
}
