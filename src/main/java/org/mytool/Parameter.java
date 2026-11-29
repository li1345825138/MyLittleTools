package org.mytool;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;

/**
 * One required argument of an Option: the name it goes by in help and
 * diagnostics, and the rule that turns the user's text into the typed value a
 * Tool Request holds.
 *
 * @param <T> the type of the parsed value
 */
final class Parameter<T> {

    private final String name;
    private final Function<String, T> rule;
    private final String requirement;

    /**
     * @param rule returns the typed value, or rejects the text by throwing an
     *             {@link IllegalArgumentException} whose message is the reason
     */
    private Parameter(String name, Function<String, T> rule) {
        this(name, rule, null);
    }

    /**
     * @param requirement what help says the argument has to be, or {@code null}
     *                    when its name says enough
     */
    private Parameter(String name, Function<String, T> rule, String requirement) {
        this.name = name;
        this.rule = rule;
        this.requirement = requirement;
    }

    /**
     * A filesystem path, taken exactly as typed. Only the text is checked;
     * whether anything exists there is for the Tool to find out.
     */
    static Parameter<Path> path(String name) {
        return new Parameter<>(name, text -> {
            if (text.isEmpty()) {
                throw new IllegalArgumentException("path must not be empty");
            }
            // Illegal syntax surfaces as InvalidPathException, itself an IllegalArgumentException.
            return Path.of(text);
        });
    }

    /**
     * A directory a Tool reads the files of one kind from. The path is checked
     * the way {@link #path} checks it. The kind is declared here once: help
     * shows it, and it travels to the Tool with the parsed directory, so the
     * Tool picks out the files help said it would.
     *
     * @param extension the kind of file the Tool reads, such as {@code .jpg}
     */
    static Parameter<InputDirectory> directoryOf(String name, String extension) {
        Function<String, Path> anyPath = path(name).rule;
        return new Parameter<>(name, text -> new InputDirectory(anyPath.apply(text), extension),
                "directory of " + extension + " files");
    }

    /**
     * A file a Tool writes in one format. On top of what {@link #path} checks,
     * the text must not be blank and the file name must end in one of the
     * format's suffixes, in any letter case.
     *
     * @param suffixes the lower-case endings the format goes by, such as
     *                 {@code .jpg} and {@code .jpeg}
     */
    static Parameter<Path> outputFile(String name, String... suffixes) {
        Function<String, Path> anyPath = path(name).rule;
        String accepted = String.join(" or ", suffixes);
        return new Parameter<>(name, text -> {
            // Checked ahead of the syntax, which on Windows refuses whitespace for a reason of its own.
            if (!text.isEmpty() && text.isBlank()) {
                throw new IllegalArgumentException("path must not be blank");
            }
            Path file = anyPath.apply(text);
            // A root has no file name, so it cannot end in anything.
            String fileName = file.getFileName() == null
                    ? ""
                    : file.getFileName().toString().toLowerCase(Locale.ROOT);
            if (Arrays.stream(suffixes).noneMatch(fileName::endsWith)) {
                throw new IllegalArgumentException("path must end in " + accepted);
            }
            return file;
        }, "output file ending in " + accepted);
    }

    /**
     * Transitional: hands the text on as typed, for a Tool that still checks
     * its own arguments while it runs. Goes away once every Tool declares typed
     * parameters.
     */
    static Parameter<String> unchecked(String name) {
        return new Parameter<>(name, text -> text);
    }

    /**
     * A whole number between two bounds, both of them allowed. Text that is
     * not a whole number, or names one too large to hold, is rejected for the
     * same reason as a number outside the bounds.
     */
    static Parameter<Integer> integer(String name, int min, int max) {
        String reason = "must be an integer from " + min + " to " + max + " (inclusive)";
        return new Parameter<>(name, text -> {
            int value;
            try {
                value = Integer.parseInt(text);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(reason);
            }
            if (value < min || value > max) {
                throw new IllegalArgumentException(reason);
            }
            return value;
        });
    }

    String name() {
        return name;
    }

    /**
     * @return what help says the argument has to be, or empty when the name
     *         says enough
     */
    Optional<String> requirement() {
        return Optional.ofNullable(requirement);
    }

    /**
     * @throws UsageException naming this parameter and why the text was rejected
     */
    T parse(String text) {
        try {
            return rule.apply(text);
        } catch (IllegalArgumentException e) {
            throw new UsageException("Invalid " + name + ": " + e.getMessage());
        }
    }
}
