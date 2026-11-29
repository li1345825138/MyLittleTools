package org.mytool;

/**
 * A directory a Tool reads from, together with the one kind of file it reads
 * there.
 *
 * @param directory the directory the user named
 * @param extension the kind of file to pick out of it, such as {@code .jpg}
 */
record InputDirectory(PathArgument directory, String extension) {
}
