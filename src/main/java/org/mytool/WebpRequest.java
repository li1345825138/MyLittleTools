package org.mytool;

/**
 * The Tool Request for {@code -w}: the directory whose WEBP images are
 * converted. Each JPG is written beside its source, so there is no output to
 * name.
 */
record WebpRequest(InputDirectory source) {
}
