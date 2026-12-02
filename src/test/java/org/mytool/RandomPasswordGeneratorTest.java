package org.mytool;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
    void generateRejectsALengthOutsideTheRangeAndStoresNothing(int length) throws Exception {
        try (PasswordStore store = store()) {
            RandomPasswordGenerator generator = new RandomPasswordGenerator(store::storeIfAbsent);

            assertThrows(IllegalArgumentException.class, () -> generator.generate(length));
            assertTrue(store.all().isEmpty(), "a rejected length must not store a password");
        }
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
