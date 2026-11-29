package org.mytool;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CliTest {

    private static final String HELP_TEXT = "Usage: MyLittleTools option";

    private final ByteArrayOutputStream stdout = new ByteArrayOutputStream();
    private final ByteArrayOutputStream stderr = new ByteArrayOutputStream();
    private final List<Exception> logged = new ArrayList<>();

    @TempDir
    private Path tempDir;

    @Test
    void bareInvocationPrintsHelpAndSucceeds() {
        assertEquals(0, cli().run(new String[0]));
        assertHelpPrinted();
    }

    @Test
    void explicitHelpPrintsHelpAndSucceeds() {
        assertEquals(0, cli().run(new String[]{"-h"}));
        assertHelpPrinted();
    }

    @ParameterizedTest
    @ValueSource(strings = {"-unknown", "-hash"})
    void unknownOptionOrTooFewArgumentsPrintsHelpAndReturnsUsageError(String option) {
        assertEquals(2, cli().run(new String[]{option}));
        assertHelpPrinted();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void hashPrintsBothDigestsAndTheVerdictAndReturnsSuccess(boolean equal) throws IOException {
        Path first = Files.writeString(tempDir.resolve("first.txt"), "first");
        Path second = Files.writeString(tempDir.resolve("second.txt"), equal ? "first" : "second");
        String firstHash = "A7937B64B8CAA58F03721BB6BACF5C78CB235FEBE0E70B1B84CD99541461A08E";
        String secondHash = equal ? firstHash : "16367AACB67A4A017C8DA8AB95682CCB390863780F7114DDA0A0E0C55644C7C4";
        String verdict = equal ? "Hash Correct" : "File has been modify";

        assertEquals(0, cli().run(new String[]{"-hash", first.toString(), second.toString(), "ignored"}));
        assertEquals("FILE 1: %s  Hash: %s%nFILE 2: %s  Hash: %s%nHash Result: %s%n"
                        .formatted(first, firstHash, second, secondHash, verdict),
                stdout.toString(StandardCharsets.UTF_8));
        assertEquals("", stderr.toString(StandardCharsets.UTF_8));
        assertTrue(logged.isEmpty());
    }

    @Test
    void viewSqlPrintsEveryRecordAndTheTotalFromTheGivenDatabase() throws Exception {
        Path database = tempDir.resolve("records.sql");
        try (PasswordStore store = PasswordStore.create(database)) {
            store.storeIfAbsent("first-password");
            store.storeIfAbsent("second-password");
        }

        assertEquals(0, cli().run(new String[]{"-viewsql", database.toString()}));
        assertEquals("first-password%nsecond-password%nTotal Records: 2%n".formatted(),
                stdout.toString(StandardCharsets.UTF_8));
        assertEquals("", stderr.toString(StandardCharsets.UTF_8));
        assertTrue(logged.isEmpty());
    }

    @Test
    void randpassPrintsTheGeneratedPasswordAndStoresItInTheConfiguredDatabase() {
        Cli cli = cli();

        assertEquals(0, cli.run(new String[]{"-randpass", "12"}));
        List<String> lines = stdout.toString(StandardCharsets.UTF_8).lines().toList();
        assertEquals(1, lines.size());
        String prefix = "Random Password: ";
        String line = lines.getFirst();
        assertTrue(line.startsWith(prefix), line);
        String password = line.substring(prefix.length());
        assertEquals(12, password.length());

        stdout.reset();
        assertEquals(0, cli.run(new String[]{"-viewsql", passwordDatabase().toString()}));
        assertEquals("%s%nTotal Records: 1%n".formatted(password), stdout.toString(StandardCharsets.UTF_8));
        assertEquals("", stderr.toString(StandardCharsets.UTF_8));
        assertTrue(logged.isEmpty());
    }

    @Test
    void nonNumericPasswordLengthIsAUsageError() {
        assertEquals(2, cli().run(new String[]{"-randpass", "abc"}));
        assertEquals("", stdout.toString(StandardCharsets.UTF_8));
        assertEquals("Not a number: abc" + System.lineSeparator(), stderr.toString(StandardCharsets.UTF_8));
        assertTrue(logged.isEmpty());
    }

    @Test
    void toolPreconditionFailurePrintsErrorWithoutLogging() {
        assertEquals(2, cli().run(new String[]{"-w", tempDir.toString()}));
        assertEquals("", stdout.toString(StandardCharsets.UTF_8));
        assertEquals("No .webp files in " + tempDir + System.lineSeparator(),
                stderr.toString(StandardCharsets.UTF_8));
        assertTrue(logged.isEmpty());
    }

    @Test
    void toolIoFailurePrintsAndLogsTheError() {
        Path missing = tempDir.resolve("missing.txt");

        assertEquals(1, cli().run(new String[]{"-hash", missing.toString(), missing.toString()}));
        assertEquals("", stdout.toString(StandardCharsets.UTF_8));
        assertEquals(missing + System.lineSeparator(), stderr.toString(StandardCharsets.UTF_8));
        assertEquals(1, logged.size());
        NoSuchFileException failure = assertInstanceOf(NoSuchFileException.class, logged.getFirst());
        assertEquals(missing.toString(), failure.getFile());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"-h", "-unknown", "-hash"})
    void helpSourceFailureOverridesTheExpectedExitCode(String option) {
        IllegalStateException failure = new IllegalStateException("Help could not be loaded");
        Cli cli = cli(logged::add, () -> {
            throw failure;
        });
        String[] args = option == null ? new String[0] : new String[]{option};

        assertEquals(1, cli.run(args));
        assertEquals("", stdout.toString(StandardCharsets.UTF_8));
        assertEquals("Help could not be loaded" + System.lineSeparator(), stderr.toString(StandardCharsets.UTF_8));
        assertEquals(1, logged.size());
        assertSame(failure, logged.getFirst());
    }

    @Test
    void logSinkFailurePreservesTheOriginalError() {
        Path missing = tempDir.resolve("missing.txt");
        Cli cli = cli(failure -> {
            logged.add(failure);
            throw new IllegalStateException("Log could not be written");
        }, () -> HELP_TEXT);

        assertEquals(1, cli.run(new String[]{"-hash", missing.toString(), missing.toString()}));
        assertEquals(missing + System.lineSeparator(), stderr.toString(StandardCharsets.UTF_8));
        assertEquals(1, logged.size());
    }

    private void assertHelpPrinted() {
        assertEquals(HELP_TEXT + System.lineSeparator(), stdout.toString(StandardCharsets.UTF_8));
        assertEquals("", stderr.toString(StandardCharsets.UTF_8));
        assertTrue(logged.isEmpty());
    }

    private Cli cli() {
        return cli(logged::add, () -> HELP_TEXT);
    }

    private Cli cli(Consumer<Exception> logSink, Supplier<String> helpText) {
        return new Cli(new PrintStream(stdout, false, StandardCharsets.UTF_8),
                new PrintStream(stderr, false, StandardCharsets.UTF_8),
                logSink, RecordingProgress::new, passwordDatabase(), helpText);
    }

    private Path passwordDatabase() {
        return tempDir.resolve("passwords.sql");
    }
}
