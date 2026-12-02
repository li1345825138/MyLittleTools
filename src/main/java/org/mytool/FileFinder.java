package org.mytool;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Finds the files of one kind inside a directory.
 *
 * @author li1345825138
 * @date 2026/10/10
 */
final class FileFinder {

    private FileFinder() {
    }

    /**
     * @param source the directory to search and the extension to match case-insensitively
     * @return a nonempty list of matching files, sorted by name ignoring case
     * @throws UsageException when the path is not a directory or has no matching files
     */
    static List<Path> find(InputDirectory source) throws IOException {
        PathArgument directory = source.directory();
        Path dir = directory.path();
        if (!Files.isDirectory(dir)) {
            throw new UsageException(directory.text() + " is not a directory");
        }
        String suffix = source.extension().toLowerCase(Locale.ROOT);
        List<Path> matches;
        try (Stream<Path> entries = Files.list(dir)) {
            matches = entries
                    .filter(Files::isRegularFile)
                    .filter(file -> file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(suffix))
                    .sorted((left, right) -> left.getFileName().toString()
                            .compareToIgnoreCase(right.getFileName().toString()))
                    .toList();
        }
        if (matches.isEmpty()) {
            throw new UsageException("No " + source.extension() + " files in " + directory.text());
        }
        return matches;
    }
}
