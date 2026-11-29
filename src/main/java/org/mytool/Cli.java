package org.mytool;

import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Runs one command-line invocation and returns its exit code.
 */
final class Cli {

    private static final int SUCCESS = 0;
    private static final int INTERNAL_FAILURE = 1;
    private static final int USAGE_ERROR = 2;
    private static final String HELP_RESOURCE_ERROR_PREFIX = "Can't Read message properties file from resource stream: ";

    private final PrintStream out;
    private final PrintStream err;
    private final Consumer<Exception> logSink;
    private final Supplier<Progress> progressFactory;
    private final Path database;
    private final Supplier<String> helpText;

    Cli(PrintStream out, PrintStream err, Consumer<Exception> logSink,
        Supplier<Progress> progressFactory, Path database, Supplier<String> helpText) {
        this.out = out;
        this.err = err;
        this.logSink = logSink;
        this.progressFactory = progressFactory;
        this.database = database;
        this.helpText = helpText;
    }

    static Cli production() {
        return new Cli(System.out, System.err, Cli::writeFailureLog, Progress::console,
                Path.of("./database.sql"), Cli::loadHelpText);
    }

    int run(String[] args) {
        try {
            Progress runProgress = progressFactory.get();
            if (args.length == 0) {
                printHelp();
                return SUCCESS;
            }

            Option option = Option.resolve(args[0]).orElse(null);
            if (option == null || args.length - 1 < option.argCount()) {
                printHelp();
                return USAGE_ERROR;
            }

            return dispatch(option, Arrays.copyOfRange(args, 1, args.length), runProgress);
        } catch (Exception e) {
            return reportInternalFailure(e);
        }
    }

    private int dispatch(Option option, String[] arguments, Progress runProgress) throws Exception {
        try {
            switch (option) {
                case HELP_MSG -> printHelp();
                case HASH_COMPARE -> compareHash(arguments);
                case RAND_PASS -> generatePassword(arguments);
                case VIEW_SQL -> viewSqlite(arguments);
                case WEBP_TO_JPG -> convertWebp(arguments, runProgress);
                case JPGS_TO_PDF -> convertJpgsToPdf(arguments, runProgress);
                case MERGE_PDFS -> mergePdfs(arguments, runProgress);
                case MERGE_MULTI_JPGS -> mergeImages(arguments, runProgress);
                default -> throw new IllegalStateException(option + " has no handler");
            }
            return SUCCESS;
        } catch (UsageException e) {
            if (option == Option.HELP_MSG) {
                throw e;
            }
            err.println(e.getMessage());
            return USAGE_ERROR;
        }
    }

    private void compareHash(String[] arguments) throws IOException {
        HashComparer.Comparison comparison =
                new HashComparer().compare(Path.of(arguments[0]), Path.of(arguments[1]));
        out.printf("FILE 1: %s  Hash: %s%n", arguments[0], comparison.file1Hash());
        out.printf("FILE 2: %s  Hash: %s%n", arguments[1], comparison.file2Hash());
        out.printf("Hash Result: %s%n", comparison.equal() ? "Hash Correct" : "File has been modify");
    }

    private void generatePassword(String[] arguments) throws Exception {
        int length = parseLength(arguments[0]);
        try (PasswordStore store = PasswordStore.create(database)) {
            String password = new RandomPasswordGenerator(store).generate(length);
            out.printf("Random Password: %s\n", password);
        }
    }

    private void viewSqlite(String[] arguments) throws Exception {
        try (PasswordStore store = PasswordStore.open(Path.of(arguments[0]))) {
            List<String> passwords = store.all();
            passwords.forEach(out::println);
            out.printf("Total Records: %d%n", passwords.size());
        }
    }

    private void convertWebp(String[] arguments, Progress runProgress) throws IOException {
        List<Path> webps = filesIn(arguments[0], ".webp");
        WebpConverter.Result result = new WebpConverter().convert(webps, runProgress);
        out.printf("Converted %d WEBP file(s) to JPG%n", result.outputs().size());
    }

    private void convertJpgsToPdf(String[] arguments, Progress runProgress) throws IOException {
        List<Path> images = filesIn(arguments[0], ".jpg");
        JpgToPdf.Result result = new JpgToPdf().convert(images, outputPath(arguments[1]), runProgress);
        out.printf("Wrote %d page(s) to %s%n", result.pageCount(), result.output());
    }

    private void mergePdfs(String[] arguments, Progress runProgress) throws IOException {
        List<Path> pdfs = filesIn(arguments[0], ".pdf");
        PdfMerger.Result result = new PdfMerger().merge(pdfs, outputPath(arguments[1]), runProgress);
        out.printf("Merged %d PDF(s) into %s%n", result.sourceCount(), result.output());
    }

    private void mergeImages(String[] arguments, Progress runProgress) throws IOException {
        List<Path> images = filesIn(arguments[0], ".jpg");
        ImageStacker.Result result = new ImageStacker().stack(images, outputPath(arguments[1]), runProgress);
        out.printf("Merged %d image(s) into %s (%dx%d)%n",
                result.imageCount(), result.output(), result.width(), result.height());
    }

    /**
     * @throws UsageException when the directory holds no files of that kind
     */
    private static List<Path> filesIn(String directory, String extension) throws IOException {
        List<Path> files = FileFinder.find(Path.of(directory), extension);
        if (files.isEmpty()) {
            throw new UsageException("No " + extension + " files in " + directory);
        }
        return files;
    }

    /**
     * @throws UsageException when the caller left the output name blank
     */
    private static Path outputPath(String name) {
        if (name == null || name.isBlank()) {
            throw new UsageException("An output file name is required");
        }
        return Path.of(name);
    }

    /**
     * @throws UsageException when the argument is not a number
     */
    private static int parseLength(String argument) {
        try {
            return Integer.parseInt(argument);
        } catch (NumberFormatException e) {
            throw new UsageException("Not a number: " + argument);
        }
    }

    private void printHelp() throws IOException {
        String message = helpText.get();
        if (message == null) {
            throw new IllegalStateException("Missing HELP_MESSAGE");
        }
        out.println(message);
        if (out.checkError()) {
            throw new IOException("Could not write help to stdout");
        }
    }

    private int reportInternalFailure(Exception failure) {
        try {
            logSink.accept(failure);
        } catch (Throwable ignored) {
            // Preserve the original failure even when the log cannot be written.
        }
        err.println(failure.getLocalizedMessage());
        return INTERNAL_FAILURE;
    }

    private static String loadHelpText() {
        Properties properties = new Properties();
        try (InputStream input = Cli.class.getResourceAsStream("/message.properties")) {
            if (input == null) {
                throw new IOException("message.properties not found");
            }
            properties.load(input);
            return properties.getProperty("HELP_MESSAGE");
        } catch (IOException e) {
            throw new UncheckedIOException(HELP_RESOURCE_ERROR_PREFIX + e.getMessage(), e);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(HELP_RESOURCE_ERROR_PREFIX + e.getMessage(), e);
        }
    }

    private static void writeFailureLog(Exception failure) {
        try (PrintWriter writer = new PrintWriter(new FileWriter("error_log.log"))) {
            failure.printStackTrace(writer);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
