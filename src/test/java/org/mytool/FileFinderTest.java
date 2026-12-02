package org.mytool;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FileFinderTest {

    @TempDir
    Path dir;

    @Test
    void matchesTheExtensionAndSortsByNameIgnoringCase() throws IOException {
        Path second = Files.writeString(dir.resolve("B.JPG"), "x");
        Path first = Files.writeString(dir.resolve("a.jpg"), "x");
        Files.writeString(dir.resolve("c.jpeg"), "x");

        assertEquals(List.of(first, second), FileFinder.find(jpgsIn(dir.toString())));
    }

    @Test
    void rejectsAnEmptyDirectoryAndNamesItAsTyped() {
        String typed = dir + "//";

        UsageException failure = assertThrows(UsageException.class, () -> FileFinder.find(jpgsIn(typed)));

        assertEquals("No .jpg files in " + typed, failure.getMessage());
    }

    @Test
    void rejectsADirectoryWithOnlyNonmatchingFiles() throws IOException {
        Files.writeString(dir.resolve("notes.txt"), "x");
        String typed = dir.toString();

        UsageException failure = assertThrows(UsageException.class, () -> FileFinder.find(jpgsIn(typed)));

        assertEquals("No .jpg files in " + typed, failure.getMessage());
    }

    @Test
    void ignoresAMatchingSubdirectoryAndItsContents() throws IOException {
        Path nested = Files.createDirectory(dir.resolve("nested.jpg"));
        Files.writeString(nested.resolve("inside.jpg"), "x");
        String typed = dir.toString();

        UsageException failure = assertThrows(UsageException.class, () -> FileFinder.find(jpgsIn(typed)));

        assertEquals("No .jpg files in " + typed, failure.getMessage());
    }

    @Test
    void rejectsAMissingPathAndNamesItAsTyped() {
        String typed = dir + "//missing/";

        UsageException failure = assertThrows(UsageException.class, () -> FileFinder.find(jpgsIn(typed)));

        assertEquals(typed + " is not a directory", failure.getMessage());
    }

    @Test
    void rejectsARegularFileAndNamesItAsTyped() throws IOException {
        Files.writeString(dir.resolve("a-file"), "x");
        String typed = dir + "//a-file/";

        UsageException failure = assertThrows(UsageException.class, () -> FileFinder.find(jpgsIn(typed)));

        assertEquals(typed + " is not a directory", failure.getMessage());
    }

    private static InputDirectory jpgsIn(String text) {
        return new InputDirectory(new PathArgument(text, Path.of(text)), ".jpg");
    }
}
