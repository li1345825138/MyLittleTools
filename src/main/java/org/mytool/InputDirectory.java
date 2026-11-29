package org.mytool;

import java.nio.file.Path;

/**
 * A directory a Tool reads from, together with the one kind of file it reads
 * there.
 *
 * @param path      the directory, exactly as the user named it
 * @param extension the kind of file to pick out of it, such as {@code .jpg}
 */
record InputDirectory(Path path, String extension) {
}
