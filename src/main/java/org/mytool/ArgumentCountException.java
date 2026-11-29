package org.mytool;

/**
 * Signals that a name on the command line was followed by the wrong number of
 * arguments: an Option takes one for each parameter of its Tool, and a Help
 * Request takes none. Unlike the other usage errors, the Cli answers this one
 * with the full help.
 */
final class ArgumentCountException extends UsageException {

    /**
     * @param name     the Option or Help Request name the user typed
     * @param expected how many arguments that name takes
     * @param actual   how many arguments the user gave it
     */
    ArgumentCountException(String name, int expected, int actual) {
        super("%s expects %d argument(s) but got %d".formatted(name, expected, actual));
    }
}
