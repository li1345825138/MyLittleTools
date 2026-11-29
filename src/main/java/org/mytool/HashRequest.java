package org.mytool;

/**
 * The Tool Request for {@code -hash}: the two files to compare.
 */
record HashRequest(PathArgument file1, PathArgument file2) {
}
