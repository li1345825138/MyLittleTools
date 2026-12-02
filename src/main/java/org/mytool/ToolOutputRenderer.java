package org.mytool;

import java.io.PrintStream;
import java.nio.file.Path;

final class ToolOutputRenderer implements Progress {

    private final PrintStream out;

    ToolOutputRenderer(PrintStream out) {
        this.out = out;
    }

    @Override
    public void reading(Path file) {
        out.println("[+] Reading: " + file);
    }

    @Override
    public void registeringPdfSource(Path file) {
        // Keep the existing Reading line for PDF merge sources.
        reading(file);
    }

    @Override
    public void writing(Path file) {
        out.println("[+] Writing: " + file);
    }

    void render(ToolResult result) {
        switch (result) {
            case ToolResult.HashComparison hash -> {
                out.printf("FILE 1: %s  Hash: %s%n", hash.file1().pathText(), hash.file1().digest());
                out.printf("FILE 2: %s  Hash: %s%n", hash.file2().pathText(), hash.file2().digest());
                out.printf("Hash Result: %s%n", hash.equal() ? "Hash Correct" : "File has been modify");
            }
            case ToolResult.GeneratedPassword generated -> out.printf("Random Password: %s\n", generated.password());
            case ToolResult.PasswordHistory history -> {
                history.passwords().forEach(out::println);
                out.printf("Total Records: %d%n", history.passwords().size());
            }
            case WebpConverter.Result converted -> out.printf("Converted %d WEBP file(s) to JPG%n",
                    converted.outputs().size());
            case JpgToPdf.Result converted -> out.printf("Wrote %d page(s) to %s%n",
                    converted.pageCount(), converted.output());
            case PdfMerger.Result merged -> out.printf("Merged %d PDF(s) into %s%n",
                    merged.sourceCount(), merged.output());
            case ImageStacker.Result stacked -> out.printf("Merged %d image(s) into %s (%dx%d)%n",
                    stacked.imageCount(), stacked.output(), stacked.width(), stacked.height());
        }
    }
}
