package org.mytool;

import java.nio.file.Path;

/**
 * The Tool Request for {@code -viewsql}: the password database to list.
 */
record ViewPasswordsRequest(Path databasePath) {
}
