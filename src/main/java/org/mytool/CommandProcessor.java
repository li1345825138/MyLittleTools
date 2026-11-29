package org.mytool;

import java.nio.file.Path;
import java.util.List;

/**
 * Runs the Tool that the given option selects.
 *
 * @author li1345825138
 * @date 2023/7/18
 */
record CommandProcessor(Option option, Progress progress) {

    /**
     * Process the command send in
     *
     * @param arguments the arguments this option expects, excluding the option name itself
     */
    void process(String[] arguments) throws Exception {
        switch (option) {
            case WEBP_TO_JPG -> convertWebp(arguments);
            case JPGS_TO_PDF -> convertJpgsToPdf(arguments);
            case MERGE_PDFS -> mergePdfs(arguments);
            case MERGE_MULTI_JPGS -> mergeImages(arguments);
            // Guards against a new Option constant silently doing nothing:
            // a statement switch over an enum is not checked for exhaustiveness.
            default -> throw new IllegalStateException(option + " has no handler");
        }
    }

    private void convertWebp(String[] arguments) throws Exception {
        List<Path> webps = imagesIn(arguments[0], ".webp");
        WebpConverter.Result result = new WebpConverter().convert(webps, progress);
        System.out.printf("Converted %d WEBP file(s) to JPG%n", result.outputs().size());
    }

    private void convertJpgsToPdf(String[] arguments) throws Exception {
        List<Path> images = imagesIn(arguments[0], ".jpg");
        JpgToPdf.Result result = new JpgToPdf().convert(images, outputPath(arguments[1]), progress);
        System.out.printf("Wrote %d page(s) to %s%n", result.pageCount(), result.output());
    }

    private void mergePdfs(String[] arguments) throws Exception {
        List<Path> pdfs = imagesIn(arguments[0], ".pdf");
        PdfMerger.Result result = new PdfMerger().merge(pdfs, outputPath(arguments[1]), progress);
        System.out.printf("Merged %d PDF(s) into %s%n", result.sourceCount(), result.output());
    }

    private void mergeImages(String[] arguments) throws Exception {
        List<Path> images = imagesIn(arguments[0], ".jpg");
        ImageStacker.Result result = new ImageStacker().stack(images, outputPath(arguments[1]), progress);
        System.out.printf("Merged %d image(s) into %s (%dx%d)%n",
                result.imageCount(), result.output(), result.width(), result.height());
    }

    /**
     * @throws UsageException when the directory holds no files of that kind
     */
    private static List<Path> imagesIn(String directory, String extension) throws Exception {
        List<Path> files = FileFinder.find(Path.of(directory), extension);
        if (files.isEmpty()) {
            throw new UsageException("No " + extension + " files in " + directory);
        }
        return files;
    }

    /**
     * @throws UsageException when the caller left the output name blank
     */
    private static Path outputPath(String name) {
        if (name == null || name.isBlank()) {
            throw new UsageException("An output file name is required");
        }
        return Path.of(name);
    }
}
