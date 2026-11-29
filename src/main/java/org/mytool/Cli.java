package org.mytool;

import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.Properties;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Runs one command-line invocation and returns its exit code.
 */
final class Cli {

    private final PrintStream out;
    private final PrintStream err;
    private final Consumer<Exception> logSink;
    private final Supplier<Progress> progress;
    private final Supplier<String> helpText;

    Cli(PrintStream out, PrintStream err, Consumer<Exception> logSink,
        Supplier<Progress> progress, Supplier<String> helpText) {
        this.out = out;
        this.err = err;
        this.logSink = logSink;
        this.progress = progress;
        this.helpText = helpText;
    }

    static Cli production() {
        return new Cli(System.out, System.err, Cli::writeFailureLog, Progress::console, Cli::loadHelpText);
    }

    int run(String[] args) {
        try {
            if (args.length == 0) {
                printHelp();
                return 0;
            }

            Option option = Option.resolve(args[0]).orElse(null);
            if (option == null || args.length - 1 < option.argCount()) {
                printHelp();
                return 2;
            }

            if (option == Option.HELP_MSG) {
                printHelp();
                return 0;
            }

            return runTool(option, Arrays.copyOfRange(args, 1, args.length));
        } catch (Exception e) {
            try {
                logSink.accept(e);
            } catch (RuntimeException ignored) {
                // Preserve the original failure even when the log cannot be written.
            }
            err.println(e.getLocalizedMessage());
            return 1;
        }
    }

    private int runTool(Option option, String[] arguments) throws Exception {
        CommandProcessor processor = new CommandProcessor(option, progress.get());
        try {
            processor.process(arguments);
            return 0;
        } catch (UsageException e) {
            err.println(e.getMessage());
            return 2;
        }
    }

    private void printHelp() {
        out.println(helpText.get());
    }

    private static String loadHelpText() {
        Properties properties = new Properties();
        try (InputStream input = Cli.class.getResourceAsStream("/message.properties")) {
            if (input == null) {
                throw new IOException("message.properties not found");
            }
            properties.load(input);
            return properties.getProperty("HELP_MESSAGE");
        } catch (IOException e) {
            throw new UncheckedIOException("Can't Read message properties file from resource stream: "
                    + e.getMessage(), e);
        }
    }

    private static void writeFailureLog(Exception failure) {
        try (PrintWriter writer = new PrintWriter(new FileWriter("error_log.log"))) {
            failure.printStackTrace(writer);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
