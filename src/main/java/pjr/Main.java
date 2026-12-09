package pjr;

import org.apache.commons.cli.CommandLine;
import org.apache.commons.cli.DefaultParser;
import org.apache.commons.cli.Option;
import org.apache.commons.cli.OptionGroup;
import org.apache.commons.cli.Options;
import org.apache.commons.cli.ParseException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import java.util.List;

public class Main {

    private static final String USAGE = "Usage: java pjr.Main <--encrypt|--decrypt> <input-file> <key-file>";
    private static final String KEY_GENERATION_USAGE = "Usage: java pjr.Main --generate-key-file <filename>";
    private static final int GENERATED_KEY_LENGTH = 256;

    /**
     * Executes key generation or encrypts or decrypts a UTF-8 input file in place.
     *
     * @param args mode and file paths for the requested operation
     * @throws IOException if a file cannot be read or written
     * @throws IllegalArgumentException if the arguments or input are invalid
     */
    public static void main(String[] args) throws IOException {

        if (args.length > 0 && args[0].equals("--generate-key-file")) {
            generateKeyFile(args);
            return;
        }

        if (args.length == 0 || (!args[0].equals("--encrypt") && !args[0].equals("--decrypt"))) {
            throw new IllegalArgumentException(USAGE);
        }

        OptionGroup modes = new OptionGroup()
                .addOption(Option.builder().longOpt("encrypt").build())
                .addOption(Option.builder().longOpt("decrypt").build());
        modes.setRequired(true);
        Options options = new Options().addOptionGroup(modes);

        CommandLine commandLine;
        try {
            commandLine = DefaultParser.builder().setAllowPartialMatching(false).build().parse(options, args);
        } catch (ParseException e) {
            throw new IllegalArgumentException(USAGE + ": " + e.getMessage(), e);
        }
        List<String> arguments = commandLine.getArgList();
        if (arguments.size() != 2 || commandLine.getOptions().length != 1) {
            throw new IllegalArgumentException(USAGE);
        }

        Path file = Path.of(arguments.get(0));
        Path keyFile = Path.of(arguments.get(1));
        if (Files.isSameFile(file, keyFile)) {
            throw new IllegalArgumentException("Input file and key file must be different files.");
        }
        String input = Files.readString(file, StandardCharsets.UTF_8);
        String key = Files.readString(keyFile, StandardCharsets.UTF_8);
        byte[] sharedKey = key.getBytes(StandardCharsets.UTF_8);

        String output;
        try (OneTimePad pad = new OneTimePad(sharedKey)) {
            if (commandLine.hasOption("encrypt")) {
                byte[] cipherText = pad.encrypt(input);
                output = Base64.getEncoder().encodeToString(cipherText);
            } else {
                byte[] cipherText = Base64.getDecoder().decode(input.strip());
                output = pad.decrypt(cipherText);
            }
        }
        Files.writeString(file, output, StandardCharsets.UTF_8);
    }

    /**
     * Parses the key-generation command and creates a 256-character key file.
     *
     * @param args key-generation option and destination filename
     * @throws IOException if the destination cannot be created or written
     * @throws IllegalArgumentException if the arguments are invalid
     */
    private static void generateKeyFile(String[] args) throws IOException {
        Option generateKeyFile = Option.builder()
                .longOpt("generate-key-file")
                .hasArg()
                .argName("filename")
                .build();
        OptionGroup keyFileActions = new OptionGroup()
                .addOption(generateKeyFile);
        keyFileActions.setRequired(true);
        Options keyFileOptions = new Options().addOptionGroup(keyFileActions);

        CommandLine commandLine;
        try {
            commandLine = DefaultParser.builder().setAllowPartialMatching(false)
                    .build().parse(keyFileOptions, args);
        } catch (ParseException e) {
            throw new IllegalArgumentException(KEY_GENERATION_USAGE + ": " + e.getMessage(), e);
        }
        List<String> arguments = commandLine.getArgList();
        String[] filenames = commandLine.getOptionValues("generate-key-file");
        if (!arguments.isEmpty() || filenames == null || filenames.length != 1
                || commandLine.getOptions().length != 1) {
            throw new IllegalArgumentException(KEY_GENERATION_USAGE);
        }

        KeyFileGenerator.generateAndSave(Path.of(filenames[0]), GENERATED_KEY_LENGTH);
    }
}