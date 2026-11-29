package org.mytool;

import java.nio.file.Path;

/**
 * The Tool Request shared by {@code -p}, {@code -m} and {@code -mi}: the
 * directory whose files are merged, and the single file they are merged into.
 */
record MergeRequest(InputDirectory source, Path output) {
}
