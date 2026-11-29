package org.mytool;

/**
 * Signals that the user's input cannot be used: an argument whose value is
 * invalid, or a Tool precondition it does not satisfy, such as a path that is
 * not a directory or a directory holding no files of the expected kind. The
 * Cli maps it to exit code 2, the same code used for an unknown option and for
 * the wrong number of arguments.
 *
 * @author li1345825138
 * @date 2026/10/10
 */
class UsageException extends RuntimeException {

    UsageException(String message) {
        super(message);
    }
}
