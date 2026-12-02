package org.mytool;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Runs the packaged Cli, the jar a user is handed, as a process of its own.
 * {@link CliTest} covers what the Cli does. This covers what only the jar can
 * show: that it starts, carries what it needs, exits with the documented
 * codes and keeps stdout apart from stderr.
 *
 * <p>The jar has to be built first, so {@code mvn test} leaves these tests
 * out. {@code mvn verify} runs them once it has packaged the jar.
 */
class PackagedCliIT {

    private static final int TIMEOUT_SECONDS = 60;
    private static final String LINE_BREAK = System.lineSeparator();
    private static final String HASH_OF_FIRST = "A7937B64B8CAA58F03721BB6BACF5C78CB235FEBE0E70B1B84CD99541461A08E";

    private record Outcome(int exitCode, String stdout, String stderr) {
    }

    private static Path jar;

    /** Where the Cli runs, so that whatever it leaves behind lands here and not in the project. */
    @TempDir
    private Path workingDirectory;

    /** Where the output of the Cli is kept, apart from the files the Cli itself writes. */
    @TempDir
    private Path captured;

    @BeforeAll
    static void findTheJar() {
        // The build names the jar; the default is where it puts it, for a run from an IDE.
        jar = Path.of(System.getProperty("packagedCli", "target/MyLittleTools-jar-with-dependencies.jar"))
                .toAbsolutePath();
        assertTrue(Files.isRegularFile(jar), jar + " is missing. Package it and run these tests with: mvn verify");
    }

    @Test
    void aBareInvocationPrintsThePlainTextHelpAndExitsZero() throws Exception {
        assertEquals(new Outcome(0, CliTest.HELP_TEXT + LINE_BREAK, ""), run());
        assertEquals(List.of(), filesLeftBehind());
    }

    @Test
    void theHelpOptionPrintsThePlainTextHelpAndExitsZero() throws Exception {
        assertEquals(new Outcome(0, CliTest.HELP_TEXT + LINE_BREAK, ""), run("-h"));
        assertEquals(List.of(), filesLeftBehind());
    }

    @Test
    void theMarkdownHelpIsTheUsageBlockOfTheReadmeAndExitsZero() throws Exception {
        Outcome outcome = run("--help-markdown");

        // Maven runs the tests from the project directory.
        assertEquals(ReadmeUsage.read(Path.of("README.md")), outcome.stdout().replace("\r\n", "\n"),
                "The packaged Cli does not print the usage block of README.md");
        assertEquals("", outcome.stderr());
        assertEquals(0, outcome.exitCode());
        assertEquals(List.of(), filesLeftBehind());
    }

    @Test
    void anUnknownOptionExitsTwoWithItsNameOnStderrAndTheHelpOnStdout() throws Exception {
        assertEquals(new Outcome(2, CliTest.HELP_TEXT + LINE_BREAK, "Unknown option: -unknown" + LINE_BREAK),
                run("-unknown"));
        assertEquals(List.of(), filesLeftBehind());
    }

    @Test
    void theWrongNumberOfArgumentsExitsTwoWithTheCountsOnStderrAndTheHelpOnStdout() throws Exception {
        assertEquals(new Outcome(2, CliTest.HELP_TEXT + LINE_BREAK,
                        "-hash expects 2 argument(s) but got 1" + LINE_BREAK),
                run("-hash", "only-one.txt"));
        assertEquals(List.of(), filesLeftBehind());
    }

    @Test
    void anInvalidArgumentValueExitsTwoWithOnlyItsReasonOnStderr() throws Exception {
        assertEquals(new Outcome(2, "", "Invalid length: must be an integer from 8 to 1024 (inclusive)" + LINE_BREAK),
                run("-randpass", "7"));
        assertEquals(List.of(), filesLeftBehind(), "neither a database nor a failure log");
    }

    @Test
    void aFileThatCannotBeReadExitsOneAndIsLoggedInTheWorkingDirectory() throws Exception {
        assertEquals(new Outcome(1, "", "missing.txt" + LINE_BREAK), run("-hash", "missing.txt", "missing.txt"));
        assertEquals(List.of("error_log.log"), filesLeftBehind());
        String log = Files.readString(workingDirectory.resolve("error_log.log"));
        assertTrue(log.startsWith("java.nio.file.NoSuchFileException: missing.txt"), log);
    }

    @Test
    void hashComparesFilesOfTheWorkingDirectoryAndReportsThemAsTyped() throws Exception {
        Files.writeString(workingDirectory.resolve("first.txt"), "first");
        Files.writeString(workingDirectory.resolve("second.txt"), "first");

        String report = "FILE 1: .//first.txt  Hash: %s%nFILE 2: second.txt  Hash: %s%nHash Result: Hash Correct%n"
                .formatted(HASH_OF_FIRST, HASH_OF_FIRST);
        assertEquals(new Outcome(0, report, ""), run("-hash", ".//first.txt", "second.txt"));
        assertEquals(List.of("first.txt", "second.txt"), filesLeftBehind());
    }

    @Test
    void jpgsToPdfPrintsProgressAndASummaryOnStdout() throws Exception {
        Files.createDirectory(workingDirectory.resolve("images"));
        Path input = Path.of("images", "input.jpg");
        BufferedImage image = new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB);
        assertTrue(ImageIO.write(image, "jpg", workingDirectory.resolve(input).toFile()));

        String report = "[+] Reading: %s%n[+] Writing: report.pdf%nWrote 1 page(s) to report.pdf%n".formatted(input);
        assertEquals(new Outcome(0, report, ""), run("-p", "images", "report.pdf"));
        assertTrue(Files.isRegularFile(workingDirectory.resolve("report.pdf")));
        assertEquals(List.of("images", "report.pdf"), filesLeftBehind());
    }

    @Test
    void aGeneratedPasswordIsStoredInTheDatabaseOfTheWorkingDirectory() throws Exception {
        Outcome outcome = run("-randpass", "8");

        // Stderr is left alone: the JVM may warn there about the native library SQLite loads.
        assertTrue(outcome.stdout().matches("Random Password: \\S{8}\\R"), outcome.toString());
        assertEquals(0, outcome.exitCode(), outcome.toString());
        assertEquals(List.of("database.sql"), filesLeftBehind());
    }

    /**
     * Starts the jar the way a user does, {@code java -jar}, on the JVM running
     * these tests, and waits for it to exit.
     */
    private Outcome run(String... arguments) throws IOException, InterruptedException {
        List<String> command = new ArrayList<>(List.of(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-jar", jar.toString()));
        command.addAll(List.of(arguments));
        Path stdout = captured.resolve("stdout");
        Path stderr = captured.resolve("stderr");
        ProcessBuilder builder = new ProcessBuilder(command)
                .directory(workingDirectory.toFile())
                .redirectOutput(stdout.toFile())
                .redirectError(stderr.toFile());
        // Each of these makes the JVM announce on stderr that it picked the variable up.
        builder.environment().keySet().removeAll(List.of("JAVA_TOOL_OPTIONS", "JDK_JAVA_OPTIONS", "_JAVA_OPTIONS"));

        Process process = builder.start();
        if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            fail("Still running after " + TIMEOUT_SECONDS + " seconds: " + command);
        }
        // A JVM whose output is not a terminal writes it in the platform's encoding.
        Charset encoding = Charset.forName(System.getProperty("native.encoding"));
        return new Outcome(process.exitValue(), Files.readString(stdout, encoding), Files.readString(stderr, encoding));
    }

    private List<String> filesLeftBehind() throws IOException {
        try (Stream<Path> files = Files.list(workingDirectory)) {
            return files.map(file -> file.getFileName().toString()).sorted().toList();
        }
    }
}
