package com.uxplima.jumppads.domain;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public record PadRules(List<PadType> types, Duration cooldown, Duration fallGrace) {

    public PadRules {
        types = List.copyOf(types);
        Objects.requireNonNull(cooldown, "cooldown");
        Objects.requireNonNull(fallGrace, "fallGrace");
        if (cooldown.isNegative() || fallGrace.isNegative()) {
            throw new IllegalArgumentException("a wait cannot be negative");
        }
        Map<String, PadType> seen = new LinkedHashMap<>();
        for (PadType type : types) {
            if (seen.put(type.id(), type) != null) {
                throw new IllegalArgumentException("two pads are named " + type.id());
            }
        }
    }

    public Optional<PadType> type(String id) {
        return types.stream().filter(type -> type.id().equals(id)).findFirst();
    }

    public List<String> ids() {
        List<String> ids = new ArrayList<>();
        for (PadType type : types) {
            ids.add(type.id());
        }
        return ids;
    }
}
