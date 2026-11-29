package org.mytool;

import java.util.Arrays;
import java.util.Optional;

/**
 * A request for Cli usage information, in one of the formats help comes in.
 * It selects no Tool and takes no arguments.
 */
enum HelpRequest {

    PLAIN_TEXT("-h", "Print this help message."),
    MARKDOWN("--help-markdown", "Print this help message as Markdown.");

    private final String cliName;
    private final String summary;

    HelpRequest(String cliName, String summary) {
        this.cliName = cliName;
        this.summary = summary;
    }

    /**
     * @return the name a user types on the command line
     */
    String cliName() {
        return cliName;
    }

    String summary() {
        return summary;
    }

    /**
     * Matching is case-sensitive, like Option names.
     *
     * @param name the first command-line argument
     * @return the Help Request that owns that name, or empty when none does
     */
    static Optional<HelpRequest> named(String name) {
        return Arrays.stream(values())
                .filter(request -> request.cliName.equals(name))
                .findFirst();
    }
}
