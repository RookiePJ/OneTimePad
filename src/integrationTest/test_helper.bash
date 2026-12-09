setup() {
    integration_test_dir="$BATS_TEST_DIRNAME"
    jar="$integration_test_dir/../../target/OneTimePad-1.0.jar"
    if [[ ! -f "$jar" ]]; then
        echo "JAR not found: $jar; run mvn package first" >&2
        return 1
    fi
    message="$BATS_TEST_TMPDIR/message.txt"
    key="$BATS_TEST_TMPDIR/key.txt"
    message_fixture="$integration_test_dir/message.txt"
    key_fixture="$integration_test_dir/key.txt"
    cp "$message_fixture" "$message"
    cp "$key_fixture" "$key"
}
