# OneTimePad

## Build

```sh
mvn package
```

This creates the executable JAR `target/OneTimePad-1.0.jar`, including
its runtime dependencies. Java 26 is required.

Run unit tests and integration tests against the packaged JAR with:

```sh
mvn verify
```

This also generates an HTML report at `target/site/surefire-report.html`
covering both JUnit unit and packaged-JAR integration tests. The XML reports
are in `target/surefire-reports` and `target/failsafe-reports`; they use the
tests' descriptive display names.

For standalone [Bats-core](https://bats-core.readthedocs.io/) integration
checks against the packaged JAR, install Bats-core 1.7 or later (for example,
`brew install bats-core` on macOS), then run:

```bash
mvn package
bats src/integrationTest
```

The Bats tests run separately from `mvn verify`. They copy the sample files in
`src/integrationTest` to temporary directories, which Bats cleans up afterward.

## Performance tests

Install [Taurus](https://gettaurus.org/docs/Installation/) (`bzt`) and make it
available on your PATH, then run the opt-in performance tests with:

```sh
mvn -Pperformance verify
```

By default, one thread runs 10 encryption and 10 decryption samples. Adjust the
load with `-Dperformance.threads=2 -Dperformance.iterations=20`. Each sample
uses isolated temporary files and verifies the result. It measures the full CLI
invocation, including both the test helper and CLI JVM startup, file setup and
result validation, rather than just the XOR operation. Sample keys are
deterministic and for testing only. No performance thresholds are enforced;
failed or missing samples fail the Maven build. Each run replaces the previous
Taurus artifacts in `target/taurus`, including individual samples (`kpi.jtl`),
summary CSV and a JUnit XML report. Taurus uses Apache JMeter as its execution
engine and will install it if necessary.

## Continuous integration

The GitHub Actions workflow packages the application, runs the JUnit and Bats
tests, then runs the Taurus performance tests. Test reports and Taurus
artifacts are uploaded even if a test step fails.

## Usage

Run the program with a mode, input file, and key file:

```text
java -jar target/OneTimePad-1.0.jar <--encrypt|--decrypt> <input-file> <key-file>
```

Exactly one of `--encrypt` or `--decrypt` is required as the first argument.
If a positional argument starts with `-`, use `--` between the mode and the
file paths.

To create a new 256-character UTF-8 key file:

```text
java -jar target/OneTimePad-1.0.jar --generate-key-file <filename>
```

The generator refuses to overwrite an existing file.

## Command-line examples

Run the build command above from the project directory first. The examples
below copy the sample files into the current directory, overwriting any
`message.txt` and `key.txt` already there. The sample key is for demonstration
only; the program overwrites the message file.

### Bash (macOS or Linux)

Copy the UTF-8 sample files:

```bash
cp src/integrationTest/message.txt message.txt
cp src/integrationTest/key.txt key.txt

java -jar target/OneTimePad-1.0.jar --encrypt message.txt key.txt
cat message.txt
printf '\n'

java -jar target/OneTimePad-1.0.jar --decrypt message.txt key.txt
cat message.txt
printf '\n'
```

### Windows Command Prompt

Copy the UTF-8 sample files from Command Prompt:

```bat
copy /Y src\integrationTest\message.txt message.txt
copy /Y src\integrationTest\key.txt key.txt

java -jar target\OneTimePad-1.0.jar --encrypt message.txt key.txt
type message.txt

java -jar target\OneTimePad-1.0.jar --decrypt message.txt key.txt
type message.txt
```

Each example displays the ciphertext, then the restored message `Hello`.

## Input and output

Both commands overwrite the input file: encryption replaces UTF-8 text with
Base64 ciphertext encoded as UTF-8, and decryption replaces that ciphertext
with the original text encoded as UTF-8. The input file and key file must be
different files. A leading UTF-8 byte order mark is treated as part of the text,
not removed; do not add one to a ciphertext file.

## Key file

The key file must contain valid UTF-8 text. All its characters, including
whitespace and newlines, are used as the key. The key's UTF-8 encoding must
contain at least as many bytes as the message's UTF-8 encoding.

`pjr.KeyFileGenerator.generateAndSave(path, length)` creates a new UTF-8 key
file containing the requested number of random ASCII letters and digits. It
uses Java's `SecureRandom` and refuses to overwrite an existing file. These
random text keys are convenient but are not uniformly random bytes, so they do
not provide the perfect secrecy of a true one-time pad.

Ciphertext produced by the previous version using UTF-32 internally is
incompatible with this version, even if the files are converted to UTF-8.

## Security

Keep the key file secret and never reuse it for another message. Restricting
keys to text encoded as UTF-8 does not provide the uniformly random bytes
required for a true one-time pad.

## How a one-time pad works

A one-time pad combines each byte of a message with a secret key byte using
XOR. Applying XOR again with the same key recovers the original message. A
proper one-time pad provides perfect secrecy only when the key is uniformly
random, at least as long as the message, kept secret, and never reused.
Encryption alone does not authenticate the message or detect tampering. This
program's text-based keys do not meet the uniform-randomness requirement.
