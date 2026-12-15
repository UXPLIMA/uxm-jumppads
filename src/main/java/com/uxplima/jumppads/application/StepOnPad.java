package com.uxplima.jumppads.application;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import java.util.function.Supplier;

import com.uxplima.jumppads.application.port.PlacedPads;
import com.uxplima.jumppads.domain.BlockSpot;
import com.uxplima.jumppads.domain.Column;
import com.uxplima.jumppads.domain.Cooldowns;
import com.uxplima.jumppads.domain.FallGrace;
import com.uxplima.jumppads.domain.PadRules;
import com.uxplima.jumppads.domain.PadType;
import com.uxplima.jumppads.domain.PlacedPad;

public final class StepOnPad {

    private final Supplier<PadRules> rules;
    private final PlacedPads placed;
    private final Cooldowns cooldowns;
    private final FallGrace fallGrace;

    private final Map<UUID, BlockSpot> thrownFrom = new ConcurrentHashMap<>();

    public StepOnPad(Supplier<PadRules> rules, PlacedPads placed, Cooldowns cooldowns, FallGrace fallGrace) {
        this.rules = Objects.requireNonNull(rules, "rules");
        this.placed = Objects.requireNonNull(placed, "placed");
        this.cooldowns = Objects.requireNonNull(cooldowns, "cooldowns");
        this.fallGrace = Objects.requireNonNull(fallGrace, "fallGrace");
    }

    public record Throw(PadType type, PadType.Velocity velocity) {

        public Throw {
            Objects.requireNonNull(type, "type");
            Objects.requireNonNull(velocity, "velocity");
        }
    }

    private record Found(BlockSpot pad, Throw thrown) {}

    public Optional<Throw> step(
            UUID player, Column column, float facing, boolean onGround, Predicate<String> holds, long nowMillis) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(column, "column");
        Objects.requireNonNull(holds, "holds");
        PadRules current = rules.get();

        settle(player, column.spot(), onGround);
        Optional<Found> found = placedUnder(column, current).or(() -> matched(column, current, facing));
        if (found.isEmpty()) {
            return Optional.empty();
        }
        if (found.get().pad().equals(thrownFrom.get(player))) {
            return Optional.empty();
        }
        PadType type = found.get().thrown().type();
        if (!type.permission().isEmpty() && !holds.test(type.permission())) {
            return Optional.empty();
        }
        if (!cooldowns.take(player, nowMillis, current.cooldown())) {
            return Optional.empty();
        }
        fallGrace.grant(player, nowMillis, current.fallGrace());
        thrownFrom.put(player, found.get().pad());
        return Optional.of(found.get().thrown());
    }

    public void settle(UUID player, BlockSpot feet, boolean onGround) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(feet, "feet");
        if (!onGround) {
            return;
        }
        BlockSpot pad = thrownFrom.get(player);
        if (pad != null && !pad.equals(feet) && !pad.equals(feet.below())) {
            thrownFrom.remove(player);
        }
    }

    public void forget(UUID player) {
        thrownFrom.remove(Objects.requireNonNull(player, "player"));
    }

    private Optional<Found> placedUnder(Column column, PadRules current) {
        Optional<PlacedPad> pad =
                placed.at(column.spot()).or(() -> placed.at(column.spot().below()));
        return pad.flatMap(set -> current.type(set.type())
                .map(type -> new Found(set.spot(), new Throw(type, type.launch().toward(set.yaw())))));
    }

    private static Optional<Found> matched(Column column, PadRules current, float facing) {
        for (PadType type : current.types()) {
            Throw thrown = new Throw(type, type.launch().toward(facing));
            if (type.matches(column.feet(), column.floor())) {
                return Optional.of(new Found(column.spot(), thrown));
            }
            if (type.matches(column.floor(), column.beneath())) {
                return Optional.of(new Found(column.spot().below(), thrown));
            }
        }
        return Optional.empty();
    }
}
