package org.mytool;

/**
 * The Tool Request for {@code -viewsql}: the password database to list.
 */
record ViewPasswordsRequest(PathArgument databasePath) {
}
