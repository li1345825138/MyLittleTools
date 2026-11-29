package org.mytool;

import java.nio.file.Path;

/**
 * The Tool Request for {@code -hash}: the two files to compare.
 */
record HashRequest(Path file1, Path file2) {
}
