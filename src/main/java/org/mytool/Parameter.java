package org.mytool;

import java.nio.file.Path;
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

    /**
     * @param rule returns the typed value, or rejects the text by throwing an
     *             {@link IllegalArgumentException} whose message is the reason
     */
    private Parameter(String name, Function<String, T> rule) {
        this.name = name;
        this.rule = rule;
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
