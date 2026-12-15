package com.uxplima.jumppads.adapter.inbound.command;

import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

import io.papermc.paper.command.brigadier.CommandSourceStack;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.uxplima.jumppads.domain.PadRules;
import com.uxplima.uxmlib.command.annotation.SuggestionSource;

public final class PadTypeSuggestions implements SuggestionSource {

    public static final String KEY = "pad-types";

    private final Supplier<PadRules> rules;

    public PadTypeSuggestions(Supplier<PadRules> rules) {
        this.rules = Objects.requireNonNull(rules, "rules");
    }

    @Override
    public CompletableFuture<Suggestions> suggest(
            CommandContext<CommandSourceStack> context, SuggestionsBuilder builder) {
        String typed = builder.getRemaining().toLowerCase(Locale.ROOT);
        for (String id : rules.get().ids()) {
            if (id.startsWith(typed)) {
                builder.suggest(id);
            }
        }
        return builder.buildFuture();
    }
}
