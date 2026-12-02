package org.mytool;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

class RandomPasswordGeneratorTest {

    @TempDir
    Path dir;

    private PasswordStore store() throws Exception {
        return PasswordStore.create(dir.resolve("database.sql"));
    }

    @Test
    void generateHonoursTheRequestedLength() throws Exception {
        try (PasswordStore store = store()) {
            assertEquals(16, new RandomPasswordGenerator(store::storeIfAbsent).generate(16).length());
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {8, 1024})
    void generateStoresAPasswordOfEitherBoundaryLength(int length) throws Exception {
        try (PasswordStore store = store()) {
            String password = new RandomPasswordGenerator(store::storeIfAbsent).generate(length);

            assertEquals(length, password.length());
            assertEquals(List.of(password), store.all());
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {7, 1, 0, -5, 1025, 5000})
    void generateRejectsALengthOutsideTheRangeBeforeRecording(int length) {
        RandomPasswordGenerator generator = new RandomPasswordGenerator(
                candidate -> fail("an invalid length must not reach the recorder"));

        assertThrows(IllegalArgumentException.class, () -> generator.generate(length));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 3, 100})
    void generateReturnsTheAcceptedCandidateAndStops(int acceptedAttempt) throws Exception {
        List<String> candidates = new ArrayList<>();
        RandomPasswordGenerator generator = new RandomPasswordGenerator(candidate -> {
            candidates.add(candidate);
            return candidates.size() == acceptedAttempt;
        });

        String password = generator.generate(16);

        assertEquals(acceptedAttempt, candidates.size());
        assertEquals(candidates.getLast(), password);
    }

    @Test
    void generateFailsAfterExactlyOneHundredRejections() {
        List<String> candidates = new ArrayList<>();
        RandomPasswordGenerator generator = new RandomPasswordGenerator(candidate -> {
            candidates.add(candidate);
            return false;
        });

        IllegalStateException failure = assertThrows(IllegalStateException.class, () -> generator.generate(16));

        assertEquals(100, candidates.size());
        assertEquals("Could not generate an unused password in 100 attempts", failure.getMessage());
    }

    @Test
    void generatePropagatesTheRecordFailureAfterARejectionAndStops() {
        Exception recordFailure = new Exception("could not record the password");
        List<String> candidates = new ArrayList<>();
        RandomPasswordGenerator generator = new RandomPasswordGenerator(candidate -> {
            candidates.add(candidate);
            if (candidates.size() == 2) {
                throw recordFailure;
            }
            return false;
        });

        Exception failure = assertThrows(Exception.class, () -> generator.generate(16));

        assertSame(recordFailure, failure);
        assertEquals(2, candidates.size());
    }

    @Test
    void everyGeneratedPasswordIsStored() throws Exception {
        try (PasswordStore store = store()) {
            RandomPasswordGenerator generator = new RandomPasswordGenerator(store::storeIfAbsent);

            for (int i = 0; i < 20; i++) {
                String password = generator.generate(8);
                assertEquals(8, password.length());
                assertTrue(store.all().contains(password));
            }

            assertEquals(20, store.all().size(), "twenty generations, twenty distinct passwords");
        }
    }

    @Test
    void consecutivePasswordsDiffer() throws Exception {
        try (PasswordStore store = store()) {
            RandomPasswordGenerator generator = new RandomPasswordGenerator(store::storeIfAbsent);

            assertNotEquals(generator.generate(12), generator.generate(12));
        }
    }
}
