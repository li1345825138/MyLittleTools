package org.mytool;

import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * One Tool's entry in the Cli: the name and the ordered required parameters of
 * the Option that selects it, the summary shown in help, and the execution
 * its Tool Request is handed to.
 *
 * <p>The factories tie the parameters' types to the Tool Request and the
 * Tool Request's type to the execution, so an execution never sees raw
 * arguments or picks them by position.
 */
final class ToolDeclaration {

    /**
     * Where a Tool starts running.
     *
     * @param <R> the Tool Request this Tool runs on
     */
    @FunctionalInterface
    interface Execution<R> {
        ToolResult execute(R request, Progress progress) throws Exception;
    }

    /**
     * A Tool Request already built from the user's arguments and joined to
     * its Tool's execution.
     */
    @FunctionalInterface
    interface BoundRequest {
        ToolResult execute(Progress progress) throws Exception;
    }

    private final String optionName;
    private final String summary;
    private final List<Parameter<?>> parameters;
    private final Function<List<String>, BoundRequest> binding;

    private ToolDeclaration(String optionName, String summary, List<Parameter<?>> parameters,
                            Function<List<String>, BoundRequest> binding) {
        this.optionName = optionName;
        this.summary = summary;
        this.parameters = parameters;
        this.binding = binding;
    }

    /**
     * Declares a Tool that takes one argument.
     */
    static <A, R> ToolDeclaration of(String optionName, String summary, Parameter<A> parameter,
                                     Function<A, R> request, Execution<R> execution) {
        return new ToolDeclaration(optionName, summary, List.of(parameter), arguments -> {
            R toolRequest = request.apply(parameter.parse(arguments.get(0)));
            return progress -> execution.execute(toolRequest, progress);
        });
    }

    /**
     * Declares a Tool that takes two arguments.
     */
    static <A, B, R> ToolDeclaration of(String optionName, String summary, Parameter<A> first, Parameter<B> second,
                                        BiFunction<A, B, R> request, Execution<R> execution) {
        return new ToolDeclaration(optionName, summary, List.of(first, second), arguments -> {
            R toolRequest = request.apply(first.parse(arguments.get(0)), second.parse(arguments.get(1)));
            return progress -> execution.execute(toolRequest, progress);
        });
    }

    /**
     * @return the name of the Option, which a user types to select this Tool
     */
    String optionName() {
        return optionName;
    }

    String summary() {
        return summary;
    }

    /**
     * @return the required parameters, in the order their arguments are given
     */
    List<Parameter<?>> parameters() {
        return parameters;
    }

    /**
     * Builds this Tool's Tool Request. Every argument is parsed before
     * anything runs.
     *
     * @param arguments what the user typed after the Option's name, in order
     * @throws ArgumentCountException when that is not exactly one argument per
     *                                parameter; no argument has been parsed
     * @throws UsageException         when an argument is not a value its
     *                                parameter accepts
     */
    BoundRequest bind(List<String> arguments) {
        if (arguments.size() != parameters.size()) {
            throw new ArgumentCountException(optionName, parameters.size(), arguments.size());
        }
        return binding.apply(arguments);
    }
}
