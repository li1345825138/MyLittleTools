package org.mytool;

import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Runs one command-line invocation and returns its exit code.
 */
final class Cli {

    private static final int SUCCESS = 0;
    private static final int INTERNAL_FAILURE = 1;
    private static final int USAGE_ERROR = 2;

    private final PrintStream out;
    private final PrintStream err;
    private final Consumer<Exception> logSink;
    private final Supplier<Progress> progressFactory;
    private final Path database;
    private final List<ToolDeclaration> tools;

    Cli(PrintStream out, PrintStream err, Consumer<Exception> logSink,
        Supplier<Progress> progressFactory, Path database) {
        this.out = out;
        this.err = err;
        this.logSink = logSink;
        this.progressFactory = progressFactory;
        this.database = database;
        this.tools = declareTools();
    }

    static Cli production() {
        return new Cli(System.out, System.err, Cli::writeFailureLog, Progress::console,
                Path.of("./database.sql"));
    }

    int run(String[] args) {
        try {
            Progress runProgress = progressFactory.get();
            if (args.length == 0) {
                printHelp();
                return SUCCESS;
            }

            String name = args[0];
            List<String> arguments = Arrays.asList(args).subList(1, args.length);
            if (HelpRequest.named(name).isPresent()) {
                if (!arguments.isEmpty()) {
                    return rejectWithHelp(wrongArgumentCount(name, 0, arguments.size()));
                }
                printHelp();
                return SUCCESS;
            }

            // Option names match exactly, so they stay case-sensitive.
            Optional<ToolDeclaration> selected = tools.stream()
                    .filter(tool -> tool.option().equals(name))
                    .findFirst();
            if (selected.isEmpty()) {
                return rejectWithHelp("Unknown option: " + name);
            }
            ToolDeclaration tool = selected.get();
            int expected = tool.parameters().size();
            if (arguments.size() != expected) {
                return rejectWithHelp(wrongArgumentCount(name, expected, arguments.size()));
            }
            return execute(tool, arguments, runProgress);
        } catch (Exception e) {
            return reportInternalFailure(e);
        }
    }

    /**
     * One declaration per Tool, in the order help lists them.
     */
    private List<ToolDeclaration> declareTools() {
        return List.of(
                ToolDeclaration.of("-hash", "Compare two files by hash.",
                        Parameter.path("file1"), Parameter.path("file2"),
                        HashRequest::new, (request, progress) -> compareHash(request)),
                // Transitional: the Tools below still take their arguments as unchecked
                // text. Each is due a typed Tool Request, declared the way -hash is.
                ToolDeclaration.of("-w", "Convert WEBP images into JPG format.",
                        Parameter.unchecked("imageFolderPath"),
                        Cli::uncheckedArguments, this::convertWebp),
                ToolDeclaration.of("-p", "Combine multiple JPG images into a single PDF file.",
                        Parameter.unchecked("imageDirectory"), Parameter.unchecked("finalSaveName.pdf"),
                        Cli::uncheckedArguments, this::convertJpgsToPdf),
                ToolDeclaration.of("-m", "Merge a list of PDF files into a single PDF.",
                        Parameter.unchecked("pdfDirectory"), Parameter.unchecked("finalSaveName.pdf"),
                        Cli::uncheckedArguments, this::mergePdfs),
                ToolDeclaration.of("-mi", "merge multiple images into single jpg format image (jpg format only)",
                        Parameter.unchecked("jpgDirectory"), Parameter.unchecked("finalSaveName.jpg"),
                        Cli::uncheckedArguments, this::mergeImages),
                ToolDeclaration.of("-randpass", "Generate a password with a specific length.",
                        Parameter.unchecked("length"),
                        Cli::uncheckedArguments, (arguments, progress) -> generatePassword(arguments)),
                ToolDeclaration.of("-viewsql", "View all stored passwords in the database.",
                        Parameter.unchecked("databasePath"),
                        Cli::uncheckedArguments, (arguments, progress) -> viewSqlite(arguments)));
    }

    /**
     * Transitional Tool Request: the arguments as typed, for the Tools that
     * still read them by position. Goes away with {@link Parameter#unchecked}.
     */
    private static String[] uncheckedArguments(String... arguments) {
        return arguments;
    }

    private int execute(ToolDeclaration tool, List<String> arguments, Progress runProgress) throws Exception {
        try {
            tool.bind(arguments).execute(runProgress);
            return SUCCESS;
        } catch (UsageException e) {
            err.println(e.getMessage());
            return USAGE_ERROR;
        }
    }

    private void compareHash(HashRequest request) throws IOException {
        HashComparer.Comparison comparison = new HashComparer().compare(request.file1(), request.file2());
        out.printf("FILE 1: %s  Hash: %s%n", request.file1(), comparison.file1Hash());
        out.printf("FILE 2: %s  Hash: %s%n", request.file2(), comparison.file2Hash());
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

    /**
     * Answers an invocation the Cli cannot route: the diagnostic goes to
     * stderr and the full help to stdout.
     */
    private int rejectWithHelp(String diagnostic) throws IOException {
        err.println(diagnostic);
        printHelp();
        return USAGE_ERROR;
    }

    private static String wrongArgumentCount(String name, int expected, int actual) {
        return "%s expects %d argument(s) but got %d".formatted(name, expected, actual);
    }

    private void printHelp() throws IOException {
        out.println(Help.plainText(tools));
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

    private static void writeFailureLog(Exception failure) {
        try (PrintWriter writer = new PrintWriter(new FileWriter("error_log.log"))) {
            failure.printStackTrace(writer);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
