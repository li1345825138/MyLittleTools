package org.mytool;

import java.security.SecureRandom;
import java.util.Random;

/**
 * Generates random passwords and records them in the Password History.
 *
 * @author li1345825138
 * @date 11/7/2024
 */
final class RandomPasswordGenerator {

    // password symbols
    private static final String SYMBOLS =
            "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz0123456789!#$@";

    /** The shortest password this Tool generates. The Cli declares the same bound. */
    static final int MIN_LENGTH = 8;

    /** The longest password this Tool generates. The Cli declares the same bound. */
    static final int MAX_LENGTH = 1024;

    /** The maximum number of record attempts, including the first candidate. */
    private static final int MAX_ATTEMPTS = 100;

    private final PasswordRecorder recorder;
    private final Random random = new SecureRandom();

    RandomPasswordGenerator(PasswordRecorder recorder) {
        this.recorder = recorder;
    }

    /**
     * Generate a password and store it.
     *
     * @param length how long the password should be, from {@link #MIN_LENGTH}
     *               to {@link #MAX_LENGTH} inclusive
     * @return the password newly recorded in the Password History
     * @throws IllegalArgumentException if the length is outside that range;
     *                                  nothing is stored
     * @throws IllegalStateException if every candidate was already recorded
     * @throws Exception if the recorder fails, propagated unchanged
     */
    String generate(int length) throws Exception {
        if (length < MIN_LENGTH || length > MAX_LENGTH) {
            throw new IllegalArgumentException("Password length must be from " + MIN_LENGTH + " to "
                    + MAX_LENGTH + " (inclusive), not " + length);
        }
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            String candidate = randomString(length);
            if (recorder.storeIfAbsent(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException(
                "Could not generate an unused password in " + MAX_ATTEMPTS + " attempts");
    }

    private String randomString(int length) {
        StringBuilder candidate = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            candidate.append(SYMBOLS.charAt(random.nextInt(SYMBOLS.length())));
        }
        return candidate.toString();
    }
}
