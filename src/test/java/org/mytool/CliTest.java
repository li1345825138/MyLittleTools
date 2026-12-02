package org.mytool;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class CliTest {

    /** The plain-text help, which the packaged Cli is held to as well. */
    static final String HELP_TEXT = String.join(System.lineSeparator(),
            "Usage: java -jar MyLittleTools option [argument1] [argument2] ...",
            "Options and Arguments:",
            "  -hash <file1> <file2>",
            "      Compare two files by hash.",
            "  -w <imageFolderPath>",
            "      Convert WEBP images into JPG format.",
            "      imageFolderPath: directory of .webp files",
            "  -p <imageDirectory> <finalSaveName.pdf>",
            "      Combine multiple JPG images into a single PDF file.",
            "      imageDirectory: directory of .jpg files",
            "      finalSaveName.pdf: output file ending in .pdf",
            "  -m <pdfDirectory> <finalSaveName.pdf>",
            "      Merge a list of PDF files into a single PDF.",
            "      pdfDirectory: directory of .pdf files",
            "      finalSaveName.pdf: output file ending in .pdf",
            "  -mi <jpgDirectory> <finalSaveName.jpg>",
            "      merge multiple images into single jpg format image (jpg format only)",
            "      jpgDirectory: directory of .jpg files",
            "      finalSaveName.jpg: output file ending in .jpg or .jpeg",
            "  -randpass <length>",
            "      Generate a password with a specific length.",
            "      length: integer from 8 to 1024 (inclusive)",
            "  -viewsql <databasePath>",
            "      View all stored passwords in the database.",
            "  -h",
            "      Print this help message.",
            "  --help-markdown",
            "      Print this help message as Markdown.");

    private static final String HELP_MARKDOWN = String.join(System.lineSeparator(),
            "```",
            "java -jar MyLittleTools option [argument1] [argument2] ...",
            "```",
            "",
            "Options and Arguments:",
            "",
            "- `-hash <file1> <file2>`: Compare two files by hash.",
            "- `-w <imageFolderPath>`: Convert WEBP images into JPG format.",
            "  - `imageFolderPath`: directory of .webp files",
            "- `-p <imageDirectory> <finalSaveName.pdf>`: Combine multiple JPG images into a single PDF file.",
            "  - `imageDirectory`: directory of .jpg files",
            "  - `finalSaveName.pdf`: output file ending in .pdf",
            "- `-m <pdfDirectory> <finalSaveName.pdf>`: Merge a list of PDF files into a single PDF.",
            "  - `pdfDirectory`: directory of .pdf files",
            "  - `finalSaveName.pdf`: output file ending in .pdf",
            "- `-mi <jpgDirectory> <finalSaveName.jpg>`: merge multiple images into single jpg format image"
                    + " (jpg format only)",
            "  - `jpgDirectory`: directory of .jpg files",
            "  - `finalSaveName.jpg`: output file ending in .jpg or .jpeg",
            "- `-randpass <length>`: Generate a password with a specific length.",
            "  - `length`: integer from 8 to 1024 (inclusive)",
            "- `-viewsql <databasePath>`: View all stored passwords in the database.",
            "- `-h`: Print this help message.",
            "- `--help-markdown`: Print this help message as Markdown.");

    private final ByteArrayOutputStream stdout = new ByteArrayOutputStream();
    private final ByteArrayOutputStream stderr = new ByteArrayOutputStream();
    private final List<Exception> logged = new ArrayList<>();

    @TempDir
    private Path tempDir;

    @Test
    void bareInvocationPrintsHelpAndSucceeds() {
        assertEquals(0, cli().run(new String[0]));
        assertHelpPrinted(HELP_TEXT);
    }

    @Test
    void explicitHelpPrintsHelpAndSucceeds() {
        assertEquals(0, cli().run(new String[]{"-h"}));
        assertHelpPrinted(HELP_TEXT);
    }

    @Test
    void markdownHelpPrintsOnlyTheMarkdownBodyAndSucceeds() throws IOException {
        assertEquals(0, cli().run(new String[]{"--help-markdown"}));
        assertHelpPrinted(HELP_MARKDOWN);
        assertEquals(List.of(), fileNames(), "printing help must not write a file");
    }

    @ParameterizedTest
    @ValueSource(strings = {"-h", "--help-markdown"})
    void aHelpRequestWithExtraArgumentsIsAUsageErrorAnsweredWithPlainTextHelp(String name) {
        assertEquals(2, cli().run(new String[]{name, "ignored"}));
        assertUsageErrorWithHelp(name + " expects 0 argument(s) but got 1");
    }

    @ParameterizedTest
    @ValueSource(strings = {"-unknown", "-HASH", "-Mi", "hash", "-H", "-extractImages",
            "--HELP-MARKDOWN", "-help-markdown", "--help"})
    void anUnknownOptionIsNamedOnStderrAndAnsweredWithHelp(String name) {
        assertEquals(2, cli().run(new String[]{name, "first.txt", "second.txt"}));
        assertUsageErrorWithHelp("Unknown option: " + name);
    }

    @ParameterizedTest
    @CsvSource({"-hash, 2", "-w, 1", "-p, 2", "-m, 2", "-mi, 2", "-randpass, 1", "-viewsql, 1"})
    void aToolGivenOneArgumentTooManyIsNotRun(String option, int expected) throws Exception {
        List<String> arguments = new ArrayList<>(runnableArguments(option));
        arguments.add("extra");

        assertRejectedForItsArgumentCount(option, arguments, expected);
    }

    @ParameterizedTest
    @CsvSource({"-hash, 2", "-w, 1", "-p, 2", "-m, 2", "-mi, 2", "-randpass, 1", "-viewsql, 1"})
    void aToolGivenOneArgumentTooFewIsNotRun(String option, int expected) throws Exception {
        List<String> arguments = new ArrayList<>(runnableArguments(option));
        arguments.removeLast();

        assertRejectedForItsArgumentCount(option, arguments, expected);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void hashPrintsBothDigestsAndTheVerdictAndReturnsSuccess(boolean equal) throws IOException {
        Path first = Files.writeString(tempDir.resolve("first.txt"), "first");
        Path second = Files.writeString(tempDir.resolve("second.txt"), equal ? "first" : "second");
        String firstHash = "A7937B64B8CAA58F03721BB6BACF5C78CB235FEBE0E70B1B84CD99541461A08E";
        String secondHash = equal ? firstHash : "16367AACB67A4A017C8DA8AB95682CCB390863780F7114DDA0A0E0C55644C7C4";
        String verdict = equal ? "Hash Correct" : "File has been modify";

        assertEquals(0, cli().run(new String[]{"-hash", first.toString(), second.toString()}));
        assertEquals("FILE 1: %s  Hash: %s%nFILE 2: %s  Hash: %s%nHash Result: %s%n"
                        .formatted(first, firstHash, second, secondHash, verdict),
                stdout.toString(StandardCharsets.UTF_8));
        assertEquals("", stderr.toString(StandardCharsets.UTF_8));
        assertTrue(logged.isEmpty());
    }

    @Test
    void hashAcceptsPathsWithSpacesAndAnySuffix() throws IOException {
        Path first = Files.writeString(tempDir.resolve("no suffix"), "first");
        Path second = Files.writeString(tempDir.resolve(" leading space.unknown"), "first");

        assertEquals(0, cli().run(new String[]{"-hash", first.toString(), second.toString()}));
        assertHashesMatch(first.toString(), second.toString());
    }

    @Test
    @DisabledOnOs(value = OS.WINDOWS, disabledReason = "Windows has no file names that end in a space")
    void hashUsesAPathExactlyAsTypedWithoutTrimmingIt() throws IOException {
        String padded = tempDir.resolve("padded ").toString();
        Files.writeString(Path.of(padded), "first");

        assertEquals(0, cli().run(new String[]{"-hash", padded, padded}));
        assertHashesMatch(padded, padded);
    }

    @Test
    void hashReportsEachFileInTheTextTheUserTypedForIt() throws IOException {
        Files.writeString(tempDir.resolve("first.txt"), "first");
        Files.writeString(tempDir.resolve("second.txt"), "first");
        // Neither is the text its parsed path prints as: parsing drops a doubled or a trailing separator.
        String doubled = tempDir + "//first.txt";
        String trailing = tempDir + "/second.txt/";

        assertEquals(0, cli().run(new String[]{"-hash", doubled, trailing}));
        assertHashesMatch(doubled, trailing);
    }

    @ParameterizedTest
    @CsvSource({"1, file1", "2, file2"})
    void anEmptyHashPathIsAUsageErrorNamingItsParameter(int position, String parameter) throws IOException {
        String existing = Files.writeString(tempDir.resolve("existing.txt"), "content").toString();
        String[] args = {"-hash", existing, existing};
        args[position] = "";

        assertEquals(2, cli().run(args));
        assertInvalidArgument("Invalid " + parameter + ": path must not be empty");
    }

    @ParameterizedTest
    @CsvSource({"1, file1", "2, file2"})
    void aHashPathWithIllegalSyntaxIsAUsageErrorNamingItsParameter(int position, String parameter)
            throws IOException {
        String existing = Files.writeString(tempDir.resolve("existing.txt"), "content").toString();
        String[] args = {"-hash", existing, existing};
        // No platform accepts a NUL character in a path.
        args[position] = "illegal\0path";

        assertEquals(2, cli().run(args));
        assertEquals("", stdout.toString(StandardCharsets.UTF_8));
        String diagnostic = stderr.toString(StandardCharsets.UTF_8);
        // The reason is the platform's own, so only its presence is checked.
        assertTrue(diagnostic.matches("Invalid " + parameter + ": \\S.*\\R"), diagnostic);
        assertTrue(logged.isEmpty());
    }

    @Test
    void viewSqlPrintsEveryRecordInStorageOrderIncludingLegacyNulls() throws Exception {
        Path database = tempDir.resolve("records.sql");
        try (PasswordStore store = PasswordStore.create(database)) {
            store.storeIfAbsent("z-password");
            store.storeIfAbsent(null);
            store.storeIfAbsent("a-password");
        }

        assertEquals(0, cli().run(new String[]{"-viewsql", database.toString()}));
        assertEquals("z-password%nnull%na-password%nTotal Records: 3%n".formatted(),
                stdout.toString(StandardCharsets.UTF_8));
        assertEquals("", stderr.toString(StandardCharsets.UTF_8));
        assertTrue(logged.isEmpty());
    }

    @Test
    void viewSqlAcceptsADatabasePathWithSpacesAndAnySuffix() throws Exception {
        Path database = tempDir.resolve(" spaced name.unknown");
        try (PasswordStore store = PasswordStore.create(database)) {
            store.storeIfAbsent("only-password");
        }

        assertEquals(0, cli().run(new String[]{"-viewsql", database.toString()}));
        assertEquals("only-password%nTotal Records: 1%n".formatted(), stdout.toString(StandardCharsets.UTF_8));
        assertEquals("", stderr.toString(StandardCharsets.UTF_8));
        assertTrue(logged.isEmpty());
    }

    @Test
    @DisabledOnOs(value = OS.WINDOWS, disabledReason = "Windows has no file names that end in a space")
    void viewSqlLooksForTheDatabasePathExactlyAsTypedWithoutTrimmingIt() throws Exception {
        // Trimmed, the path would name this database and its record would be listed.
        try (PasswordStore neighbour = PasswordStore.create(tempDir.resolve("padded"))) {
            neighbour.storeIfAbsent("from-the-trimmed-name");
        }
        String padded = tempDir.resolve("padded ").toString();

        assertEquals(2, cli().run(new String[]{"-viewsql", padded}));
        assertEquals("", stdout.toString(StandardCharsets.UTF_8));
        assertEquals(padded + " does not exist" + System.lineSeparator(), stderr.toString(StandardCharsets.UTF_8));
        assertTrue(logged.isEmpty());
    }

    @Test
    void viewSqlOfAMissingDatabaseIsAUsageErrorAndCreatesNothing() throws IOException {
        Path missing = tempDir.resolve("missing.sql");

        assertEquals(2, cli().run(new String[]{"-viewsql", missing.toString()}));
        assertEquals("", stdout.toString(StandardCharsets.UTF_8));
        assertEquals(missing + " does not exist" + System.lineSeparator(), stderr.toString(StandardCharsets.UTF_8));
        assertTrue(logged.isEmpty());
        assertEquals(List.of(), fileNames(), "viewing must not create a database");
    }

    @Test
    void viewSqlOfADatabaseHoldingNoPasswordTableIsAUsageError() throws IOException {
        // SQLite reads an empty file as a database with no tables.
        Path empty = Files.createFile(tempDir.resolve("empty.sql"));

        assertEquals(2, cli().run(new String[]{"-viewsql", empty.toString()}));
        assertEquals("", stdout.toString(StandardCharsets.UTF_8));
        assertEquals(empty + " holds no password table" + System.lineSeparator(),
                stderr.toString(StandardCharsets.UTF_8));
        assertTrue(logged.isEmpty());
    }

    @Test
    void anEmptyDatabasePathIsAUsageErrorNamingItsParameter() {
        assertEquals(2, cli().run(new String[]{"-viewsql", ""}));
        assertInvalidArgument("Invalid databasePath: path must not be empty");
    }

    @Test
    void aDatabasePathWithIllegalSyntaxIsAUsageErrorNamingItsParameter() {
        // No platform accepts a NUL character in a path.
        assertEquals(2, cli().run(new String[]{"-viewsql", "illegal\0path"}));
        assertEquals("", stdout.toString(StandardCharsets.UTF_8));
        String diagnostic = stderr.toString(StandardCharsets.UTF_8);
        // The reason is the platform's own, so only its presence is checked.
        assertTrue(diagnostic.matches("Invalid databasePath: \\S.*\\R"), diagnostic);
        assertTrue(logged.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(ints = {8, 12, 1024})
    void randpassPrintsTheGeneratedPasswordAndStoresItInTheConfiguredDatabase(int length) {
        Cli cli = cli();

        assertEquals(0, cli.run(new String[]{"-randpass", Integer.toString(length)}));
        String output = stdout.toString(StandardCharsets.UTF_8);
        List<String> lines = output.lines().toList();
        assertEquals(1, lines.size());
        String prefix = "Random Password: ";
        String line = lines.getFirst();
        assertTrue(line.startsWith(prefix), line);
        String password = line.substring(prefix.length());
        assertEquals(length, password.length());
        assertEquals(line + "\n", output);

        stdout.reset();
        assertEquals(0, cli.run(new String[]{"-viewsql", passwordDatabase().toString()}));
        assertEquals("%s%nTotal Records: 1%n".formatted(password), stdout.toString(StandardCharsets.UTF_8));
        assertEquals("", stderr.toString(StandardCharsets.UTF_8));
        assertTrue(logged.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "", "12.5", " 12", "99999999999999999999", "7", "0", "-5", "1025"})
    void aPasswordLengthThatIsNotAnIntegerInRangeIsAUsageErrorAndCreatesNoDatabase(String length)
            throws IOException {
        assertEquals(2, cli().run(new String[]{"-randpass", length}));
        assertInvalidArgument("Invalid length: must be an integer from 8 to 1024 (inclusive)");
        assertEquals(List.of(), fileNames(), "the database must not have been created");
    }

    @Test
    void anInvalidPasswordLengthIsRejectedWithoutOpeningTheDatabase() throws IOException {
        // Opening this as a database would fail, and that failure is not a usage error.
        Files.writeString(passwordDatabase(), "not a database");

        assertEquals(2, cli().run(new String[]{"-randpass", "1025"}));
        assertInvalidArgument("Invalid length: must be an integer from 8 to 1024 (inclusive)");
        assertEquals("not a database", Files.readString(passwordDatabase()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-randpass", "-viewsql"})
    void aPasswordDatabaseFailureIsLoggedWithoutPrintingAResult(String option) throws IOException {
        Files.writeString(passwordDatabase(), "not a database");
        String argument = option.equals("-randpass") ? "12" : passwordDatabase().toString();

        assertEquals(1, cli().run(new String[]{option, argument}));
        assertEquals("", stdout.toString(StandardCharsets.UTF_8));
        assertEquals(1, logged.size());
        SQLException failure = assertInstanceOf(SQLException.class, logged.getFirst());
        assertTrue(failure.getMessage().contains("file is not a database"));
        assertEquals(failure.getLocalizedMessage() + System.lineSeparator(), stderr.toString(StandardCharsets.UTF_8));
    }

    @Test
    void webpConversionWritesEachJpgBesideItsSource() throws IOException {
        Path first = writeWebp("01.webp");
        Path second = writeWebp("02.webp");
        Path firstOutput = tempDir.resolve("01.jpg");
        Path secondOutput = tempDir.resolve("02.jpg");

        assertEquals(0, cli().run(new String[]{"-w", tempDir.toString()}));
        assertMediaSucceeded(("[+] Reading: %s%n[+] Writing: %s%n"
                + "[+] Reading: %s%n[+] Writing: %s%n"
                + "Converted 2 WEBP file(s) to JPG%n").formatted(first, firstOutput, second, secondOutput));
        for (Path output : List.of(firstOutput, secondOutput)) {
            BufferedImage image = ImageIO.read(output.toFile());
            assertEquals(1, image.getWidth());
            assertEquals(1, image.getHeight());
        }
    }

    @Test
    void jpgsToPdfWritesOnePagePerImage() throws IOException {
        Path first = writeJpg("01.jpg", 10, 10);
        Path second = writeJpg("02.jpg", 10, 10);
        Path output = tempDir.resolve("out.pdf");

        assertEquals(0, cli().run(new String[]{"-p", tempDir.toString(), output.toString()}));
        assertMediaSucceeded(("[+] Reading: %s%n[+] Reading: %s%n[+] Writing: %s%n"
                + "Wrote 2 page(s) to %s%n").formatted(first, second, output, output));
        try (PDDocument document = Loader.loadPDF(output.toFile())) {
            assertEquals(2, document.getNumberOfPages());
        }
    }

    @Test
    void writingProgressReachesStdoutBeforeThePdfExists() throws IOException {
        writeJpg("only.jpg", 10, 10);
        Path output = tempDir.resolve("out.pdf");
        String writingLine = "[+] Writing: %s%n".formatted(output);
        List<Boolean> outputExistedWhenAnnounced = new ArrayList<>();
        OutputStream observedStdout = new OutputStream() {
            @Override
            public void write(int value) {
                stdout.write(value);
                if (value == '\n' && stdout.toString(StandardCharsets.UTF_8).endsWith(writingLine)) {
                    // Observe the filesystem as soon as the announcement reaches stdout.
                    outputExistedWhenAnnounced.add(Files.exists(output));
                }
            }
        };

        assertEquals(0, cli(observedStdout, logged::add).run(new String[]{"-p", tempDir.toString(), output.toString()}));
        assertEquals(List.of(false), outputExistedWhenAnnounced);
        assertTrue(Files.isRegularFile(output));
    }

    @Test
    void mergePdfsWritesTheCombinedDocument() throws IOException {
        Path first = writePdf("01.pdf");
        Path second = writePdf("02.pdf");
        Path output = tempDir.resolve("out.pdf");

        assertEquals(0, cli().run(new String[]{"-m", tempDir.toString(), output.toString()}));
        assertMediaSucceeded(("[+] Reading: %s%n[+] Reading: %s%n[+] Writing: %s%n"
                + "Merged 2 PDF(s) into %s%n").formatted(first, second, output, output));
        try (PDDocument document = Loader.loadPDF(output.toFile())) {
            assertEquals(2, document.getNumberOfPages());
        }
    }

    @Test
    void mergeImagesWritesTheStackedImage() throws IOException {
        Path first = writeJpg("01.jpg", 10, 10);
        Path second = writeJpg("02.jpg", 10, 10);
        Path output = tempDir.resolve("out.jpg");

        assertEquals(0, cli().run(new String[]{"-mi", tempDir.toString(), output.toString()}));
        assertMediaSucceeded(("[+] Reading: %s%n[+] Reading: %s%n[+] Writing: %s%n"
                + "Merged 2 image(s) into %s (10x20)%n").formatted(first, second, output, output));
        BufferedImage image = ImageIO.read(output.toFile());
        assertEquals(10, image.getWidth());
        assertEquals(20, image.getHeight(), "two 10px images stacked with no gap");
    }

    @Test
    void reusingCliKeepsProgressSeparateForEachRun() throws IOException {
        Path input = writeJpg("only.jpg", 10, 10);
        Cli cli = cli();
        Path first = tempDir.resolve("first.pdf");
        Path second = tempDir.resolve("second.pdf");

        assertEquals(0, cli.run(new String[]{"-p", tempDir.toString(), first.toString()}));
        assertMediaSucceeded("[+] Reading: %s%n[+] Writing: %s%nWrote 1 page(s) to %s%n"
                .formatted(input, first, first));
        stdout.reset();

        assertEquals(0, cli.run(new String[]{"-p", tempDir.toString(), second.toString()}));
        assertMediaSucceeded("[+] Reading: %s%n[+] Writing: %s%nWrote 1 page(s) to %s%n"
                .formatted(input, second, second));
    }

    @ParameterizedTest
    @CsvSource({"-w, .webp,", "-p, .jpg, out.pdf", "-m, .pdf, out.pdf", "-mi, .jpg, out.jpg"})
    void anEmptyDirectoryIsAUsageErrorForEveryMediaTool(String option, String extension, String outputName)
            throws IOException {
        // -w names its own outputs, so it takes the directory alone.
        String[] args = outputName == null
                ? new String[]{option, tempDir.toString()}
                : new String[]{option, tempDir.toString(), tempDir.resolve(outputName).toString()};

        assertEquals(2, cli().run(args));
        assertMediaUsageError("No " + extension + " files in " + tempDir);
        assertEquals(List.of(), fileNames(), "no output must be created");
    }

    @ParameterizedTest
    @CsvSource({"-w, .webp,", "-p, .jpg, out.pdf", "-m, .pdf, out.pdf", "-mi, .jpg, out.jpg"})
    void aDirectoryWithNoMatchesIsNamedAsTypedAndExistingOutputIsKept(
            String option, String extension, String outputName)
            throws IOException {
        Path directory = Files.createDirectory(tempDir.resolve("input"));
        Path output = outputName == null ? directory.resolve("out.jpg") : tempDir.resolve(outputName);
        Files.writeString(output, "keep me");
        // Not the text its parsed path prints as: parsing drops a doubled and a trailing separator.
        String typed = tempDir + "//input/";
        // -w names its own outputs, so it takes the directory alone.
        String[] args = outputName == null
                ? new String[]{option, typed}
                : new String[]{option, typed, output.toString()};

        assertEquals(2, cli().run(args));
        assertMediaUsageError("No " + extension + " files in " + typed);
        assertEquals("keep me", Files.readString(output), "the existing file must not be overwritten");
    }

    @Test
    void aMissingInputDirectoryIsAUsageErrorAndCreatesNothing() throws IOException {
        String typed = tempDir + "//missing/";
        Path output = tempDir.resolve("out.jpg");

        assertEquals(2, cli().run(new String[]{"-mi", typed, output.toString()}));
        assertMediaUsageError(typed + " is not a directory");
        assertEquals(List.of(), fileNames(), "no output must be created");
    }

    @ParameterizedTest
    @CsvSource({"-w,", "-p, out.pdf", "-m, out.pdf", "-mi, out.jpg"})
    void aFileGivenAsTheInputDirectoryIsAUsageErrorForEveryMediaTool(String option, String outputName)
            throws IOException {
        Files.writeString(tempDir.resolve("a-file"), "not a directory");
        String typed = tempDir + "//a-file/";
        // -w names its own outputs, so it takes the directory alone.
        String[] args = outputName == null
                ? new String[]{option, typed}
                : new String[]{option, typed, tempDir.resolve(outputName).toString()};

        assertEquals(2, cli().run(args));
        assertMediaUsageError(typed + " is not a directory");
        assertEquals(List.of("a-file"), fileNames());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "-w  |         | a.webp",
            "-p  | out.pdf | b.jpg, c.JPG",
            "-m  | out.pdf | e.pdf",
            "-mi | out.jpg | b.jpg, c.JPG"})
    void eachMediaToolReadsOnlyTheFilesOfItsDeclaredKind(String option, String outputName, String expectedReads)
            throws IOException {
        writeWebp("a.webp");
        writeJpg("b.jpg", 10, 10);
        writeJpg("c.JPG", 10, 10);
        writeJpg("d.jpeg", 10, 10);
        writePdf("e.pdf");
        Files.writeString(tempDir.resolve("f.txt"), "text");
        // -w names its own outputs, so it takes the directory alone.
        String[] args = outputName == null
                ? new String[]{option, tempDir.toString()}
                : new String[]{option, tempDir.toString(), tempDir.resolve(outputName).toString()};

        assertEquals(0, cli().run(args));
        assertEquals("", stderr.toString(StandardCharsets.UTF_8));
        assertEquals(Stream.of(expectedReads.split(", "))
                        .map(name -> "[+] Reading: " + tempDir.resolve(name)).toList(),
                stdout.toString(StandardCharsets.UTF_8).lines().filter(line -> line.startsWith("[+] Reading: ")).toList());
    }

    @Test
    void aDirectoryThatCannotBeListedIsAnInternalFailure() throws IOException {
        Path directory = Files.createDirectory(tempDir.resolve("input"));
        Path output = tempDir.resolve("out.pdf");
        assumeTrue(Files.getFileStore(directory).supportsFileAttributeView(PosixFileAttributeView.class),
                "The temporary file store does not support POSIX permissions");
        Set<PosixFilePermission> originalPermissions = Files.getPosixFilePermissions(directory);

        Files.setPosixFilePermissions(directory, Set.of(PosixFilePermission.OWNER_EXECUTE));
        try {
            assertTrue(Files.isDirectory(directory));
            AccessDeniedException scanFailure = null;
            try (Stream<Path> ignored = Files.list(directory)) {
                // A privileged process may still be able to list the directory.
            } catch (AccessDeniedException denied) {
                scanFailure = denied;
            }
            assumeTrue(scanFailure != null, "The process can list the directory without read permission");

            assertEquals(1, cli().run(new String[]{"-p", directory.toString(), output.toString()}));
            assertEquals("", stdout.toString(StandardCharsets.UTF_8));
            assertEquals(scanFailure.getLocalizedMessage() + System.lineSeparator(),
                    stderr.toString(StandardCharsets.UTF_8));
            assertEquals(1, logged.size());
            AccessDeniedException loggedFailure = assertInstanceOf(AccessDeniedException.class, logged.getFirst());
            assertEquals(directory.toString(), loggedFailure.getFile());
            assertTrue(Files.notExists(output));
        } finally {
            Files.setPosixFilePermissions(directory, originalPermissions);
        }
    }

    @Test
    void anUnreadableMediaFilePreservesProgressButPrintsNoSummary() throws IOException {
        Path first = writeJpg("01.jpg", 10, 10);
        Path broken = Files.writeString(tempDir.resolve("02.jpg"), "not an image");
        Path output = tempDir.resolve("out.pdf");

        assertEquals(1, cli().run(new String[]{"-p", tempDir.toString(), output.toString()}));
        assertEquals("[+] Reading: %s%n[+] Reading: %s%n".formatted(first, broken),
                stdout.toString(StandardCharsets.UTF_8));
        assertEquals("Not a readable image: " + broken + System.lineSeparator(),
                stderr.toString(StandardCharsets.UTF_8));
        assertEquals(1, logged.size());
        assertInstanceOf(IOException.class, logged.getFirst());
        assertTrue(Files.notExists(output));
    }

    @Test
    void anUnreadablePdfFailsAfterAnnouncingBothSourcesAndTheOutput() throws IOException {
        Path first = writePdf("01.pdf");
        Path broken = Files.writeString(tempDir.resolve("02.pdf"), "not a PDF");
        Path output = tempDir.resolve("out.pdf");

        assertEquals(1, cli().run(new String[]{"-m", tempDir.toString(), output.toString()}));
        assertEquals("[+] Reading: %s%n[+] Reading: %s%n[+] Writing: %s%n".formatted(first, broken, output),
                stdout.toString(StandardCharsets.UTF_8));
        assertEquals(1, logged.size());
        IOException failure = assertInstanceOf(IOException.class, logged.getFirst());
        assertEquals(failure.getLocalizedMessage() + System.lineSeparator(), stderr.toString(StandardCharsets.UTF_8));
        assertTrue(Files.notExists(output));
    }

    @ParameterizedTest
    @CsvSource({"-p, finalSaveName.pdf", "-m, finalSaveName.pdf", "-mi, finalSaveName.jpg"})
    void aBlankOutputNameIsAUsageErrorNamingItsParameter(String option, String parameter) throws Exception {
        String directory = runnableArguments(option).getFirst();

        assertEquals(2, cli().run(new String[]{option, directory, " \t "}));
        assertMediaUsageError("Invalid " + parameter + ": path must not be blank");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "-p  | report.data     | finalSaveName.pdf | .pdf",
            "-p  | report          | finalSaveName.pdf | .pdf",
            "-p  | report.jpg      | finalSaveName.pdf | .pdf",
            "-p  | report.pdf.bak  | finalSaveName.pdf | .pdf",
            "-m  | merged.txt      | finalSaveName.pdf | .pdf",
            "-m  | pdf             | finalSaveName.pdf | .pdf",
            "-mi | stacked.png     | finalSaveName.jpg | .jpg or .jpeg",
            "-mi | stacked.pdf     | finalSaveName.jpg | .jpg or .jpeg",
            "-mi | stacked.jpg.tmp | finalSaveName.jpg | .jpg or .jpeg",
            "-mi | jpeg            | finalSaveName.jpg | .jpg or .jpeg"})
    void anOutputNameOfTheWrongFormatIsRejectedBeforeAnythingIsWritten(
            String option, String outputName, String parameter, String accepted) throws Exception {
        String directory = runnableArguments(option).getFirst();
        Path output = Files.writeString(Files.createDirectory(tempDir.resolve("outputs")).resolve(outputName),
                "keep me");

        assertEquals(2, cli().run(new String[]{option, directory, output.toString()}));
        assertMediaUsageError("Invalid " + parameter + ": path must end in " + accepted);
        assertEquals("keep me", Files.readString(output), "the existing file must not be overwritten");
    }

    @Test
    void mediaPathsWithSpacesAreUsedExactlyAsTyped() throws IOException {
        Path directory = Files.createDirectory(tempDir.resolve(" my images"));
        Path input = directory.resolve("01.jpg");
        assertTrue(ImageIO.write(new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB), "jpg", input.toFile()));
        Path output = tempDir.resolve(" my report.pdf");

        assertEquals(0, cli().run(new String[]{"-p", directory.toString(), output.toString()}));
        assertMediaSucceeded("[+] Reading: %s%n[+] Writing: %s%nWrote 1 page(s) to %s%n"
                .formatted(input, output, output));
        assertTrue(Files.isRegularFile(output));
    }

    @Test
    @DisabledOnOs(value = OS.WINDOWS, disabledReason = "Windows refuses a path that ends in a space as illegal syntax")
    void anOutputNameIsNotTrimmedBeforeItsSuffixIsChecked() throws IOException {
        writeJpg("01.jpg", 10, 10);

        assertEquals(2, cli().run(new String[]{"-p", tempDir.toString(), tempDir.resolve("report.pdf ").toString()}));
        assertMediaUsageError("Invalid finalSaveName.pdf: path must end in .pdf");
        assertEquals(List.of("01.jpg"), fileNames());
    }

    @Test
    @DisabledOnOs(value = OS.WINDOWS, disabledReason = "Windows refuses a path of only spaces as illegal syntax")
    void aWhitespaceOnlyInputPathIsLeftForTheToolToCheck() {
        assertEquals(2, cli().run(new String[]{"-mi", "  ", tempDir.resolve("out.jpg").toString()}));
        assertMediaUsageError("   is not a directory");
    }

    @Test
    void anOutputPathWithoutAFileNameIsRejectedForItsFormat() throws IOException {
        writeJpg("01.jpg", 10, 10);
        // A root is the one path with no file name at all.
        String root = tempDir.getRoot().toString();

        assertEquals(2, cli().run(new String[]{"-p", tempDir.toString(), root}));
        assertMediaUsageError("Invalid finalSaveName.pdf: path must end in .pdf");
    }

    @ParameterizedTest
    @CsvSource({"-p, report.data, finalSaveName.pdf, .pdf", "-m, merged.txt, finalSaveName.pdf, .pdf",
            "-mi, stacked.png, finalSaveName.jpg, .jpg or .jpeg"})
    void anInvalidOutputNameIsReportedAheadOfAMissingInputDirectory(
            String option, String outputName, String parameter, String accepted) {
        Path missing = tempDir.resolve("missing");

        assertEquals(2, cli().run(new String[]{option, missing.toString(), tempDir.resolve(outputName).toString()}));
        assertMediaUsageError("Invalid " + parameter + ": path must end in " + accepted);
    }

    @ParameterizedTest
    @CsvSource({"-w, 1, imageFolderPath", "-p, 1, imageDirectory", "-p, 2, finalSaveName.pdf",
            "-m, 1, pdfDirectory", "-m, 2, finalSaveName.pdf", "-mi, 1, jpgDirectory", "-mi, 2, finalSaveName.jpg"})
    void anEmptyMediaPathIsAUsageErrorNamingItsParameter(String option, int position, String parameter)
            throws Exception {
        String[] args = Stream.concat(Stream.of(option), runnableArguments(option).stream()).toArray(String[]::new);
        args[position] = "";
        List<String> filesBefore = fileNames();

        assertEquals(2, cli().run(args));
        assertMediaUsageError("Invalid " + parameter + ": path must not be empty");
        assertEquals(filesBefore, fileNames(), "the Tool must not have run");
    }

    @ParameterizedTest
    @CsvSource({"-w, 1, imageFolderPath", "-p, 1, imageDirectory", "-p, 2, finalSaveName.pdf",
            "-m, 1, pdfDirectory", "-m, 2, finalSaveName.pdf", "-mi, 1, jpgDirectory", "-mi, 2, finalSaveName.jpg"})
    void aMediaPathWithIllegalSyntaxIsAUsageErrorNamingItsParameter(String option, int position, String parameter)
            throws Exception {
        String[] args = Stream.concat(Stream.of(option), runnableArguments(option).stream()).toArray(String[]::new);
        // No platform accepts a NUL character in a path. The name still ends in every accepted suffix's
        // letters, so only the syntax can be what is wrong with it.
        args[position] = "illegal\0path.pdf.jpg";
        List<String> filesBefore = fileNames();

        assertEquals(2, cli().run(args));
        assertEquals("", stdout.toString(StandardCharsets.UTF_8));
        String diagnostic = stderr.toString(StandardCharsets.UTF_8);
        // The reason is the platform's own, so only its presence is checked.
        assertTrue(diagnostic.matches("Invalid " + parameter + ": \\S.*\\R"), diagnostic);
        assertTrue(logged.isEmpty());
        assertEquals(filesBefore, fileNames(), "the Tool must not have run");
    }

    @ParameterizedTest
    @CsvSource({"-p, report.PDF", "-p, report.Pdf", "-m, merged.PDF", "-m, merged.pDF"})
    void aPdfOutputSuffixIsAcceptedInAnyLetterCase(String option, String outputName) throws Exception {
        String directory = runnableArguments(option).getFirst();
        Path output = tempDir.resolve(outputName);

        assertEquals(0, cli().run(new String[]{option, directory, output.toString()}));
        assertEquals("", stderr.toString(StandardCharsets.UTF_8));
        try (PDDocument document = Loader.loadPDF(output.toFile())) {
            assertEquals(1, document.getNumberOfPages());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"stacked.JPG", "stacked.Jpg", "stacked.jpeg", "stacked.JPEG", "stacked.JpEg"})
    void aStackedImageOutputAcceptsBothJpegSuffixesInAnyLetterCase(String outputName) throws IOException {
        Path input = writeJpg("01.jpg", 10, 10);
        Path output = tempDir.resolve(outputName);

        assertEquals(0, cli().run(new String[]{"-mi", tempDir.toString(), output.toString()}));
        assertMediaSucceeded("[+] Reading: %s%n[+] Writing: %s%nMerged 1 image(s) into %s (10x10)%n"
                .formatted(input, output, output));
        assertEquals("JPEG", formatOf(output));
    }

    @Test
    void aHashReadFailurePrintsAndLogsTheErrorWithoutAResult() throws IOException {
        Path first = Files.writeString(tempDir.resolve("first.txt"), "first");
        Path missing = tempDir.resolve("missing.txt");

        assertEquals(1, cli().run(new String[]{"-hash", first.toString(), missing.toString()}));
        assertEquals("", stdout.toString(StandardCharsets.UTF_8));
        assertEquals(missing + System.lineSeparator(), stderr.toString(StandardCharsets.UTF_8));
        assertEquals(1, logged.size());
        NoSuchFileException failure = assertInstanceOf(NoSuchFileException.class, logged.getFirst());
        assertEquals(missing.toString(), failure.getFile());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"-h", "--help-markdown"})
    void aFailedHelpWriteIsAnInternalFailure(String name) {
        String[] args = name == null ? new String[0] : new String[]{name};

        assertEquals(1, cliWithUnwritableStdout(logged::add).run(args));
        assertHelpWriteFailed("");
    }

    @ParameterizedTest
    @ValueSource(strings = {"-hash", "-w", "-p", "-m", "-mi", "-randpass", "-viewsql"})
    void aFailedToolOutputWriteDoesNotChangeTheToolExitCode(String option) throws Exception {
        String[] args = Stream.concat(Stream.of(option), runnableArguments(option).stream()).toArray(String[]::new);

        assertEquals(0, cliWithUnwritableStdout(logged::add).run(args));
        assertEquals("", stderr.toString(StandardCharsets.UTF_8));
        assertTrue(logged.isEmpty());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "-unknown    | Unknown option: -unknown",
            "-hash       | -hash expects 2 argument(s) but got 0",
            "-w dir more | -w expects 1 argument(s) but got 2",
            "-h extra    | -h expects 0 argument(s) but got 1",
            "--help-markdown extra | --help-markdown expects 0 argument(s) but got 1"})
    void aFailedHelpWriteOverridesTheUsageExitCode(String commandLine, String diagnostic) {
        assertEquals(1, cliWithUnwritableStdout(logged::add).run(commandLine.split(" ")));
        assertHelpWriteFailed(diagnostic + System.lineSeparator());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "-unknown        | Unknown option: -unknown",
            "-h              |",
            "--help-markdown |"})
    void logSinkFailurePreservesAFailedHelpWrite(String name, String diagnostic) {
        Cli cli = cliWithUnwritableStdout(failure -> {
            logged.add(failure);
            throw new IllegalStateException("Log could not be written");
        });

        assertEquals(1, cli.run(new String[]{name}));
        assertHelpWriteFailed(diagnostic == null ? "" : diagnostic + System.lineSeparator());
    }

    @ParameterizedTest(name = "sink throws AssertionError: {0}")
    @ValueSource(booleans = {false, true})
    void logSinkFailurePreservesTheOriginalError(boolean assertionError) {
        Path missing = tempDir.resolve("missing.txt");
        Cli cli = cli(failure -> {
            logged.add(failure);
            if (assertionError) {
                throw new AssertionError("Log could not be written");
            }
            throw new IllegalStateException("Log could not be written");
        });

        assertEquals(1, cli.run(new String[]{"-hash", missing.toString(), missing.toString()}));
        assertEquals(missing + System.lineSeparator(), stderr.toString(StandardCharsets.UTF_8));
        assertEquals(1, logged.size());
        NoSuchFileException failure = assertInstanceOf(NoSuchFileException.class, logged.getFirst());
        assertEquals(missing.toString(), failure.getFile());
    }

    /**
     * @param earlierStderr what the Cli had already written to stderr before
     *                      it tried to print help
     */
    private void assertHelpWriteFailed(String earlierStderr) {
        assertEquals(earlierStderr + "Could not write help to stdout" + System.lineSeparator(),
                stderr.toString(StandardCharsets.UTF_8));
        assertEquals(1, logged.size());
        assertEquals("Could not write help to stdout", logged.getFirst().getMessage());
    }

    private void assertHelpPrinted(String help) {
        assertEquals(help + System.lineSeparator(), stdout.toString(StandardCharsets.UTF_8));
        assertEquals("", stderr.toString(StandardCharsets.UTF_8));
        assertTrue(logged.isEmpty());
    }

    private void assertRejectedForItsArgumentCount(String option, List<String> arguments, int expected)
            throws IOException {
        List<String> filesBefore = fileNames();
        String[] args = Stream.concat(Stream.of(option), arguments.stream()).toArray(String[]::new);

        assertEquals(2, cli().run(args));
        assertUsageErrorWithHelp("%s expects %d argument(s) but got %d".formatted(option, expected, arguments.size()));
        assertEquals(filesBefore, fileNames(), "the Tool must not have run");
    }

    /**
     * Puts the inputs a Tool needs in place and returns the arguments that
     * would let it run to success.
     */
    private List<String> runnableArguments(String option) throws Exception {
        switch (option) {
            case "-hash" -> {
                Path first = Files.writeString(tempDir.resolve("first.txt"), "first");
                Path second = Files.writeString(tempDir.resolve("second.txt"), "second");
                return List.of(first.toString(), second.toString());
            }
            case "-w" -> {
                writeWebp("pixel.webp");
                return List.of(tempDir.toString());
            }
            case "-p" -> {
                writeJpg("01.jpg", 10, 10);
                return List.of(tempDir.toString(), tempDir.resolve("out.pdf").toString());
            }
            case "-m" -> {
                writePdf("01.pdf");
                return List.of(tempDir.toString(), tempDir.resolve("out.pdf").toString());
            }
            case "-mi" -> {
                writeJpg("01.jpg", 10, 10);
                return List.of(tempDir.toString(), tempDir.resolve("out.jpg").toString());
            }
            case "-randpass" -> {
                return List.of("12");
            }
            case "-viewsql" -> {
                Path database = tempDir.resolve("records.sql");
                try (PasswordStore store = PasswordStore.create(database)) {
                    store.storeIfAbsent("first-password");
                }
                return List.of(database.toString());
            }
            default -> throw new IllegalArgumentException(option);
        }
    }

    private List<String> fileNames() throws IOException {
        try (Stream<Path> files = Files.list(tempDir)) {
            return files.map(file -> file.getFileName().toString()).sorted().toList();
        }
    }

    private void assertUsageErrorWithHelp(String diagnostic) {
        assertEquals(HELP_TEXT + System.lineSeparator(), stdout.toString(StandardCharsets.UTF_8));
        assertEquals(diagnostic + System.lineSeparator(), stderr.toString(StandardCharsets.UTF_8));
        assertTrue(logged.isEmpty());
    }

    /**
     * Expects the report for two files that both hold the text {@code first}.
     */
    private void assertHashesMatch(String file1, String file2) {
        String hash = "A7937B64B8CAA58F03721BB6BACF5C78CB235FEBE0E70B1B84CD99541461A08E";
        assertEquals("FILE 1: %s  Hash: %s%nFILE 2: %s  Hash: %s%nHash Result: Hash Correct%n"
                        .formatted(file1, hash, file2, hash),
                stdout.toString(StandardCharsets.UTF_8));
        assertEquals("", stderr.toString(StandardCharsets.UTF_8));
        assertTrue(logged.isEmpty());
    }

    private void assertInvalidArgument(String diagnostic) {
        assertEquals("", stdout.toString(StandardCharsets.UTF_8));
        assertEquals(diagnostic + System.lineSeparator(), stderr.toString(StandardCharsets.UTF_8));
        assertTrue(logged.isEmpty());
    }

    private void assertMediaSucceeded(String expectedOutput) {
        assertEquals(expectedOutput, stdout.toString(StandardCharsets.UTF_8));
        assertEquals("", stderr.toString(StandardCharsets.UTF_8));
        assertTrue(logged.isEmpty());
    }

    private void assertMediaUsageError(String message) {
        assertEquals("", stdout.toString(StandardCharsets.UTF_8));
        assertEquals(message + System.lineSeparator(), stderr.toString(StandardCharsets.UTF_8));
        assertTrue(logged.isEmpty());
    }

    private Path writeJpg(String name, int width, int height) throws IOException {
        Path file = tempDir.resolve(name);
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        assertTrue(ImageIO.write(image, "jpg", file.toFile()));
        return file;
    }

    /**
     * @return the image format the file's content is in, whatever its name says
     */
    private static String formatOf(Path image) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(image.toFile())) {
            ImageReader reader = ImageIO.getImageReaders(input).next();
            return reader.getFormatName();
        }
    }

    private Path writeWebp(String name) throws IOException {
        // A 1×1 lossy WEBP image.
        byte[] webp = Base64.getDecoder().decode("UklGRiIAAABXRUJQVlA4IBYAAAAwAQCdASoBAAEADsD+JaQAA3AAAAAA");
        return Files.write(tempDir.resolve(name), webp);
    }

    private Path writePdf(String name) throws IOException {
        Path file = tempDir.resolve(name);
        try (PDDocument document = new PDDocument()) {
            document.addPage(new PDPage());
            document.save(file.toFile());
        }
        return file;
    }

    private Cli cli() {
        return cli(logged::add);
    }

    private Cli cli(Consumer<Exception> logSink) {
        return cli(stdout, logSink);
    }

    private Cli cli(OutputStream output, Consumer<Exception> logSink) {
        return new Cli(new PrintStream(output, false, StandardCharsets.UTF_8),
                new PrintStream(stderr, false, StandardCharsets.UTF_8),
                logSink, passwordDatabase());
    }

    private Cli cliWithUnwritableStdout(Consumer<Exception> logSink) {
        OutputStream unwritable = new OutputStream() {
            @Override
            public void write(int value) throws IOException {
                throw new IOException("stdout is unavailable");
            }
        };
        return cli(unwritable, logSink);
    }

    private Path passwordDatabase() {
        return tempDir.resolve("passwords.sql");
    }
}
