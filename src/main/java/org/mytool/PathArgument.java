package org.mytool;

import java.nio.file.Path;

/**
 * A filesystem path given as an argument.
 *
 * <p>The text and the path are kept apart because they need not print alike:
 * parsing drops a doubled or a trailing separator, and on Windows turns
 * {@code /} into {@code \}. A Tool reaches the filesystem through the path;
 * when the Cli quotes the argument back to the user, it quotes the text.
 *
 * @param text the argument exactly as the user typed it
 * @param path the path that text names
 */
record PathArgument(String text, Path path) {
}
