package org.mytool;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Facts returned by a successful Tool. */
sealed interface ToolResult permits ToolResult.HashComparison, ToolResult.GeneratedPassword,
        ToolResult.PasswordHistory, WebpConverter.Result, JpgToPdf.Result, PdfMerger.Result, ImageStacker.Result {

    record HashComparison(HashedFile file1, HashedFile file2, boolean equal) implements ToolResult {
    }

    record HashedFile(String pathText, String digest) {
    }

    record GeneratedPassword(String password) implements ToolResult {
    }

    record PasswordHistory(List<String> passwords) implements ToolResult {
        public PasswordHistory {
            // Legacy database rows can contain SQL NULL.
            passwords = Collections.unmodifiableList(new ArrayList<>(passwords));
        }
    }
}
