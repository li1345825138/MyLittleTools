package org.mytool;

import java.io.PrintStream;

final class ToolOutputRenderer {

    private final PrintStream out;

    ToolOutputRenderer(PrintStream out) {
        this.out = out;
    }

    void render(ToolResult result) {
        switch (result) {
            case ToolResult.HashComparison hash -> {
                out.printf("FILE 1: %s  Hash: %s%n", hash.file1Text(), hash.file1Hash());
                out.printf("FILE 2: %s  Hash: %s%n", hash.file2Text(), hash.file2Hash());
                out.printf("Hash Result: %s%n", hash.equal() ? "Hash Correct" : "File has been modify");
            }
            case ToolResult.GeneratedPassword generated -> out.printf("Random Password: %s\n", generated.password());
            case ToolResult.PasswordHistory history -> {
                history.passwords().forEach(out::println);
                out.printf("Total Records: %d%n", history.passwords().size());
            }
            case ToolResult.MediaOutputAlreadyWritten ignored -> {
            }
        }
    }
}
