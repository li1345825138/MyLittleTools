package org.mytool;

import java.nio.file.Path;

/**
 * Reports the start of a step while a Tool is running.
 *
 * @author li1345825138
 * @date 2026/10/10
 */
interface Progress {

    void reading(Path file);

    /** Reports the start of registering a PDF merge source, which is read later. */
    void registeringPdfSource(Path file);

    void writing(Path file);
}
