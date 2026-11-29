package org.mytool;

/**
 * A layout the Cli renders its usage information in. A Help Request asks for
 * one of them. The help that answers a usage error is laid out in one too,
 * without being a Help Request.
 */
enum HelpFormat {
    PLAIN_TEXT,
    MARKDOWN
}
