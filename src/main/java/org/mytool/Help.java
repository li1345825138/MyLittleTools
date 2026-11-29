package org.mytool;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders Cli usage from the Tool declarations, so help cannot drift from what
 * the Cli accepts.
 */
final class Help {

    private Help() {
    }

    /**
     * @return the plain-text help, without a trailing line break
     */
    static String plainText(List<ToolDeclaration> tools) {
        List<String> lines = new ArrayList<>();
        lines.add("Usage: java -jar MyLittleTools option [argument1] [argument2] ...");
        lines.add("Options and Arguments:");
        for (ToolDeclaration tool : tools) {
            StringBuilder syntax = new StringBuilder(tool.option());
            for (Parameter<?> parameter : tool.parameters()) {
                syntax.append(" <").append(parameter.name()).append('>');
            }
            addEntry(lines, syntax.toString(), tool.summary());
            for (Parameter<?> parameter : tool.parameters()) {
                parameter.requirement().ifPresent(requirement ->
                        lines.add("      " + parameter.name() + ": " + requirement));
            }
        }
        for (HelpRequest request : HelpRequest.values()) {
            addEntry(lines, request.cliName(), request.summary());
        }
        return String.join(System.lineSeparator(), lines);
    }

    private static void addEntry(List<String> lines, String syntax, String summary) {
        lines.add("  " + syntax);
        lines.add("      " + summary);
    }
}
