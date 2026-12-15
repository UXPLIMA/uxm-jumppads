package com.uxplima.jumppads.domain;

import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class Cooldowns {

    private final Map<UUID, Long> readyAtMillis = new ConcurrentHashMap<>();

    public boolean take(UUID player, long nowMillis, Duration wait) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(wait, "wait");
        boolean[] taken = {false};
        readyAtMillis.compute(player, (who, readyAt) -> {
            if (readyAt != null && readyAt > nowMillis) {
                return readyAt;
            }
            taken[0] = true;
            return nowMillis + wait.toMillis();
        });
        return taken[0];
    }

    public void clear(UUID player) {
        readyAtMillis.remove(Objects.requireNonNull(player, "player"));
    }
}
