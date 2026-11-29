package org.mytool;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReadmeUsageTest {

    private static final String HANDWRITTEN_BEFORE = """
            # A Project

            Handwritten introduction.

            ## Usage

            <!-- usage:start (generated; do not edit by hand, run: mvn -q test-compile exec:java@update-readme) -->
            """;

    private static final String STALE_BLOCK = """
            - `-gone <argument>`: A Tool that no longer exists.
            """;

    private static final String HANDWRITTEN_AFTER = """
            <!-- usage:end -->

            ## Notes

            - A handwritten note, with trailing spaces to keep:  \s
            """;

    @TempDir
    private Path tempDir;

    /**
     * The check every build makes. It reads the README and never rewrites it.
     */
    @Test
    void theUsageBlockOfTheReadmeIsWhatTheMarkdownHelpPrints() throws IOException {
        // Maven runs the tests from the project directory.
        assertEquals(markdownHelp(), ReadmeUsage.read(Path.of("README.md")),
                "The usage block of README.md is out of date. Regenerate it with: " + ReadmeUsage.UPDATE_COMMAND);
    }

    @Test
    void aStaleUsageBlockIsReadAsItStandsAndLeftUntouched() throws IOException {
        Path readme = readmeHolding(HANDWRITTEN_BEFORE + STALE_BLOCK + HANDWRITTEN_AFTER);

        // So the check above fails on it, and reading it is all the check does.
        assertEquals(STALE_BLOCK, ReadmeUsage.read(readme));
        assertNotEquals(markdownHelp(), ReadmeUsage.read(readme));
        assertEquals(HANDWRITTEN_BEFORE + STALE_BLOCK + HANDWRITTEN_AFTER, Files.readString(readme));
    }

    @Test
    void updatingReplacesOnlyTheTextBetweenTheMarkers() throws IOException {
        Path readme = readmeHolding(HANDWRITTEN_BEFORE + STALE_BLOCK + HANDWRITTEN_AFTER);

        assertTrue(ReadmeUsage.update(readme), "the README changed");
        assertEquals(HANDWRITTEN_BEFORE + markdownHelp() + HANDWRITTEN_AFTER, Files.readString(readme));
    }

    @Test
    void updatingAnUpToDateReadmeChangesNothing() throws IOException {
        Path readme = readmeHolding(HANDWRITTEN_BEFORE + markdownHelp() + HANDWRITTEN_AFTER);

        assertFalse(ReadmeUsage.update(readme), "the README changed");
        assertEquals(HANDWRITTEN_BEFORE + markdownHelp() + HANDWRITTEN_AFTER, Files.readString(readme));
    }

    @Test
    void updatingKeepsTheLineBreaksTheReadmeAlreadyUses() throws IOException {
        Path readme = readmeHolding(windowsLineBreaks(HANDWRITTEN_BEFORE + STALE_BLOCK + HANDWRITTEN_AFTER));

        assertTrue(ReadmeUsage.update(readme), "the README changed");
        assertEquals(windowsLineBreaks(HANDWRITTEN_BEFORE + markdownHelp() + HANDWRITTEN_AFTER),
                Files.readString(readme));
        assertEquals(markdownHelp(), ReadmeUsage.read(readme));
        assertFalse(ReadmeUsage.update(readme), "the README changed again");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "# A Project\n\nNo markers at all.\n",
            "# A Project\n\n<!-- usage:end -->\nOnly an end marker.\n",
            "# A Project\n\n<!-- usage:start (generated; do not edit by hand,"
                    + " run: mvn -q test-compile exec:java@update-readme) -->\nNo end marker.\n",
            "# A Project\n\n<!-- usage:end -->\n<!-- usage:start (generated; do not edit by hand,"
                    + " run: mvn -q test-compile exec:java@update-readme) -->\nThe markers swapped.\n"})
    void aReadmeWithoutAUsageBlockIsRefusedAndLeftUntouched(String text) throws IOException {
        Path readme = readmeHolding(text);

        IllegalStateException refusal = assertThrows(IllegalStateException.class, () -> ReadmeUsage.update(readme));
        assertTrue(refusal.getMessage().startsWith(readme + " has no usage block"), refusal.getMessage());
        assertEquals(text, Files.readString(readme));
        assertThrows(IllegalStateException.class, () -> ReadmeUsage.read(readme));
    }

    private static String windowsLineBreaks(String text) {
        return text.replace("\n", "\r\n");
    }

    /**
     * @return what a lone {@code --help-markdown} writes to stdout, with
     *         every line break as {@code \n}
     */
    private static String markdownHelp() {
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        Cli cli = new Cli(new PrintStream(stdout, false, StandardCharsets.UTF_8),
                new PrintStream(stderr, false, StandardCharsets.UTF_8),
                failure -> {
                }, RecordingProgress::new, Path.of("unused.sql"));

        assertEquals(0, cli.run(new String[]{"--help-markdown"}), stderr.toString(StandardCharsets.UTF_8));
        return stdout.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    private Path readmeHolding(String text) throws IOException {
        return Files.writeString(tempDir.resolve("README.md"), text);
    }
}
