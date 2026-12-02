package org.mytool;

@FunctionalInterface
interface PasswordRecorder {

    /**
     * Atomically records a password if it is absent from the Password History.
     *
     * @return true if newly recorded, false only if it was already present
     * @throws Exception if the record attempt fails
     */
    boolean storeIfAbsent(String password) throws Exception;
}
