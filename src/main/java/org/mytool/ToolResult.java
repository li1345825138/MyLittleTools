package org.mytool;

import java.util.List;

/** Facts returned by a successful Tool. */
sealed interface ToolResult permits ToolResult.HashComparison, ToolResult.GeneratedPassword,
        ToolResult.PasswordHistory, WebpConverter.Result, JpgToPdf.Result, PdfMerger.Result, ImageStacker.Result {

    record HashComparison(String file1Text, String file1Hash,
                          String file2Text, String file2Hash, boolean equal) implements ToolResult {
    }

    record GeneratedPassword(String password) implements ToolResult {
    }

    record PasswordHistory(List<String> passwords) implements ToolResult {
    }
}
