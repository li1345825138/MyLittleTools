package org.mytool;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders Cli usage from the Tool declarations, so help cannot drift from what
 * the Cli accepts. Every format lists the same entries, the Tools followed by
 * the Help Requests, and differs only in how it lays them out.
 */
final class Help {

    private static final String COMMAND_LINE = "java -jar MyLittleTools option [argument1] [argument2] ...";
    private static final String ENTRIES_TITLE = "Options and Arguments:";

    /**
     * What help says about one name a user can type first.
     *
     * @param syntax       the name followed by its arguments, in order
     * @param requirements what an argument has to be, for the arguments whose
     *                     name does not say enough
     */
    private record Entry(String syntax, String summary, List<Requirement> requirements) {
    }

    private record Requirement(String parameter, String text) {
    }

    private Help() {
    }

    /**
     * @return the help in the given format, without a trailing line break
     */
    static String render(HelpFormat format, List<ToolDeclaration> tools) {
        List<String> lines = switch (format) {
            case PLAIN_TEXT -> plainText(entries(tools));
            case MARKDOWN -> markdown(entries(tools));
        };
        return String.join(System.lineSeparator(), lines);
    }

    private static List<String> plainText(List<Entry> entries) {
        List<String> lines = new ArrayList<>();
        lines.add("Usage: " + COMMAND_LINE);
        lines.add(ENTRIES_TITLE);
        for (Entry entry : entries) {
            lines.add("  " + entry.syntax());
            lines.add("      " + entry.summary());
            for (Requirement requirement : entry.requirements()) {
                lines.add("      " + requirement.parameter() + ": " + requirement.text());
            }
        }
        return lines;
    }

    /**
     * A body with no heading of its own, so it fits under whatever heading the
     * document it lands in gives it.
     */
    private static List<String> markdown(List<Entry> entries) {
        List<String> lines = new ArrayList<>();
        lines.add("```");
        lines.add(COMMAND_LINE);
        lines.add("```");
        lines.add("");
        lines.add(ENTRIES_TITLE);
        lines.add("");
        for (Entry entry : entries) {
            lines.add("- `" + entry.syntax() + "`: " + entry.summary());
            for (Requirement requirement : entry.requirements()) {
                lines.add("  - `" + requirement.parameter() + "`: " + requirement.text());
            }
        }
        return lines;
    }

    private static List<Entry> entries(List<ToolDeclaration> tools) {
        List<Entry> entries = new ArrayList<>();
        for (ToolDeclaration tool : tools) {
            StringBuilder syntax = new StringBuilder(tool.optionName());
            List<Requirement> requirements = new ArrayList<>();
            for (Parameter<?> parameter : tool.parameters()) {
                syntax.append(" <").append(parameter.name()).append('>');
                parameter.requirement().ifPresent(text ->
                        requirements.add(new Requirement(parameter.name(), text)));
            }
            entries.add(new Entry(syntax.toString(), tool.summary(), requirements));
        }
        for (HelpRequest request : HelpRequest.values()) {
            entries.add(new Entry(request.cliName(), request.summary(), List.of()));
        }
        return entries;
    }
}
