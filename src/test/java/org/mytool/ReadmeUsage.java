package org.mytool;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The usage block of the README: the text between two marker lines, which is
 * generated from the Markdown help instead of written by hand.
 *
 * <p>Tests only read the block, to check it against the Markdown help.
 * Rewriting it is a step a maintainer takes on purpose, by running
 * {@link #UPDATE_COMMAND}. It lives with the tests so that it is not shipped.
 */
public final class ReadmeUsage {

    /** Rewrites the usage block of the project's README. */
    static final String UPDATE_COMMAND = "mvn -q test-compile exec:java@update-readme";

    /** The line above the usage block. */
    static final String START =
            "<!-- usage:start (generated; do not edit by hand, run: " + UPDATE_COMMAND + ") -->";

    /** The line below the usage block. */
    static final String END = "<!-- usage:end -->";

    /**
     * A README split around its usage block. The markers belong to the text
     * before and after, so putting the three back together loses nothing.
     */
    private record Split(String before, String block, String after) {

        static Split of(Path readme) throws IOException {
            String text = Files.readString(readme);
            int startMarker = text.indexOf(START);
            // The block begins on the line after the start marker.
            int blockStart = startMarker < 0 ? -1 : text.indexOf('\n', startMarker) + 1;
            int blockEnd = blockStart <= 0 ? -1 : text.indexOf(END, blockStart);
            if (blockEnd < 0) {
                throw new IllegalStateException(readme + " has no usage block: it needs the line `" + START
                        + "` and, below it, the line `" + END + "`");
            }
            return new Split(text.substring(0, blockStart), text.substring(blockStart, blockEnd),
                    text.substring(blockEnd));
        }
    }

    private ReadmeUsage() {
    }

    /**
     * The update command's entry point.
     *
     * @param args the README to update; without one, the README in the
     *             working directory
     */
    public static void main(String[] args) throws IOException {
        Path readme = Path.of(args.length == 0 ? "README.md" : args[0]);
        System.out.println(update(readme)
                ? "Updated the usage block of " + readme
                : "The usage block of " + readme + " is already up to date");
    }

    /**
     * @return the usage block as the README holds it, with every line break
     *         as {@code \n}
     * @throws IllegalStateException when the README has no usage block
     */
    static String read(Path readme) throws IOException {
        return Split.of(readme).block().replace("\r\n", "\n");
    }

    /**
     * Replaces the usage block with what {@code --help-markdown} prints. The
     * rest of the README, markers included, stays as it is.
     *
     * @return whether the README changed
     * @throws IllegalStateException when the README has no usage block
     */
    static boolean update(Path readme) throws IOException {
        Split split = Split.of(readme);
        // A checkout may hold the README with either kind of line break; the block follows the file.
        String lineBreak = split.before().contains("\r\n") ? "\r\n" : "\n";
        String block = markdownHelp().replace("\n", lineBreak);
        if (block.equals(split.block())) {
            return false;
        }
        Files.writeString(readme, split.before() + block + split.after());
        return true;
    }

    /**
     * @return what a lone {@code --help-markdown} writes to stdout, with
     *         every line break as {@code \n}
     */
    static String markdownHelp() {
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        ByteArrayOutputStream stderr = new ByteArrayOutputStream();
        Cli cli = new Cli(new PrintStream(stdout, false, StandardCharsets.UTF_8),
                new PrintStream(stderr, false, StandardCharsets.UTF_8),
                failure -> {
                }, RecordingProgress::new, Path.of("unused.sql"));
        int exitCode = cli.run(new String[]{"--help-markdown"});
        if (exitCode != 0) {
            throw new IllegalStateException("--help-markdown exited with " + exitCode + ": "
                    + stderr.toString(StandardCharsets.UTF_8));
        }
        return stdout.toString(StandardCharsets.UTF_8).replace("\r\n", "\n");
    }
}
