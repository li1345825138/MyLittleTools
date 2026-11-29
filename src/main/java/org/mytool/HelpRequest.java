package org.mytool;

import java.util.Arrays;
import java.util.Optional;

/**
 * A request for Cli usage information. It selects no Tool, takes no
 * arguments, and asks for the help in one format.
 */
enum HelpRequest {

    PLAIN_TEXT("-h", "Print this help message.", HelpFormat.PLAIN_TEXT),
    MARKDOWN("--help-markdown", "Print this help message as Markdown.", HelpFormat.MARKDOWN);

    private final String cliName;
    private final String summary;
    private final HelpFormat format;

    HelpRequest(String cliName, String summary, HelpFormat format) {
        this.cliName = cliName;
        this.summary = summary;
        this.format = format;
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
     * @return the format this request asks for the help in
     */
    HelpFormat format() {
        return format;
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
