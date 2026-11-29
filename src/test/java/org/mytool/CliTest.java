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

    @Test
    void differentFilesStillReturnSuccessWithExtraArguments() throws IOException {
        Path first = Files.writeString(tempDir.resolve("first.txt"), "first");
        Path second = Files.writeString(tempDir.resolve("second.txt"), "second");

        assertEquals(0, cli().run(new String[]{"-hash", first.toString(), second.toString(), "ignored"}));
        assertEquals("", stderr.toString(StandardCharsets.UTF_8));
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
                logSink, RecordingProgress::new, helpText);
    }
}
