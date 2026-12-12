package com.teenkung.packforge.paging.internal.mc26_3.platform;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

public record ClientCommandDefinition(String root, List<Subcommand> subcommands) {

    public ClientCommandDefinition {
        Objects.requireNonNull(root, "root");
        subcommands = List.copyOf(subcommands);
    }

    public record Subcommand(
            String literal,
            Consumer<Feedback> action,
            List<Option> options
    ) {

        public Subcommand(String literal, Consumer<Feedback> action) {
            this(literal, action, List.of());
        }

        public Subcommand(
                String literal,
                Consumer<Feedback> action,
                String optionLiteral,
                Consumer<Feedback> optionAction
        ) {
            this(
                    literal,
                    action,
                    optionLiteral == null || optionLiteral.isBlank()
                            ? List.of()
                            : List.of(new Option(optionLiteral, optionAction))
            );
        }

        public Subcommand {
            Objects.requireNonNull(literal, "literal");
            Objects.requireNonNull(action, "action");
            options = List.copyOf(options);
        }

        public record Option(String literal, Consumer<Feedback> action) {
            public Option {
                Objects.requireNonNull(literal, "literal");
                Objects.requireNonNull(action, "action");
                if (literal.isBlank()) {
                    throw new IllegalArgumentException("option literal must not be blank");
                }
            }
        }
    }

    @FunctionalInterface
    public interface Feedback {

        void send(String message);
    }
}
