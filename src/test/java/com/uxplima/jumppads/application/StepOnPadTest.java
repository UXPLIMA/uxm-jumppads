package com.uxplima.jumppads.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.uxplima.jumppads.application.port.PlacedPads;
import com.uxplima.jumppads.domain.BlockSpot;
import com.uxplima.jumppads.domain.Column;
import com.uxplima.jumppads.domain.Cooldowns;
import com.uxplima.jumppads.domain.FallGrace;
import com.uxplima.jumppads.domain.PadRules;
import com.uxplima.jumppads.domain.PadType;
import com.uxplima.jumppads.domain.PlacedPad;
import org.junit.jupiter.api.Test;

class StepOnPadTest {

    private static final UUID PLAYER = UUID.randomUUID();
    private static final BlockSpot FEET = new BlockSpot("world", 0, 65, 0);
    private static final BlockSpot ELSEWHERE = new BlockSpot("world", 0, 65, 14);

    private static final PadType CLASSIC = new PadType(
            "classic",
            "LIGHT_WEIGHTED_PRESSURE_PLATE",
            "REDSTONE_BLOCK",
            new PadType.Launch(1.5d, 1.0d),
            "",
            List.of());
    private static final PadType BOUNCE =
            new PadType("bounce", "SLIME_BLOCK", "", new PadType.Launch(0.0d, 1.4d), "", List.of());
    private static final PadType VIP = new PadType(
            "vip", "HEAVY_WEIGHTED_PRESSURE_PLATE", "", new PadType.Launch(2.0d, 1.0d), "pads.vip", List.of());

    private final FakePlacedPads placed = new FakePlacedPads();
    private final FallGrace fallGrace = new FallGrace();
    private final StepOnPad step = new StepOnPad(
            () -> new PadRules(List.of(CLASSIC, BOUNCE, VIP), Duration.ofMillis(750), Duration.ofSeconds(10)),
            placed,
            new Cooldowns(),
            fallGrace);

    private static Column on(String feet, String floor, String beneath) {
        return new Column(FEET, feet, floor, beneath);
    }

    @Test
    void aPlateOnItsBlockThrowsTheWayThePlayerFaces() {
        Optional<StepOnPad.Throw> thrown = step.step(
                PLAYER, on("LIGHT_WEIGHTED_PRESSURE_PLATE", "REDSTONE_BLOCK", "STONE"), 90.0f, true, node -> true, 0L);

        assertThat(thrown).isPresent();
        assertThat(thrown.get().type()).isEqualTo(CLASSIC);
        assertThat(thrown.get().velocity().x()).isCloseTo(-1.5d, within(1e-9));
    }

    @Test
    void aFullBlockPadIsTheFloor() {
        Optional<StepOnPad.Throw> thrown =
                step.step(PLAYER, on("AIR", "SLIME_BLOCK", "STONE"), 0.0f, true, node -> true, 0L);

        assertThat(thrown).map(StepOnPad.Throw::type).contains(BOUNCE);
    }

    @Test
    void aPlateOnAnyOtherBlockThrowsNobody() {
        assertThat(step.step(
                        PLAYER, on("LIGHT_WEIGHTED_PRESSURE_PLATE", "STONE", "STONE"), 0.0f, true, node -> true, 0L))
                .isEmpty();
    }

    @Test
    void aPlayerIsNotThrownAgainUntilTheWaitIsOver() {
        Column pad = on("AIR", "SLIME_BLOCK", "STONE");

        Column ground = new Column(ELSEWHERE, "AIR", "STONE", "STONE");

        assertThat(step.step(PLAYER, pad, 0.0f, true, node -> true, 0L)).isPresent();
        step.step(PLAYER, ground, 0.0f, true, node -> true, 100L);
        assertThat(step.step(PLAYER, pad, 0.0f, true, node -> true, 500L)).isEmpty();
        step.step(PLAYER, ground, 0.0f, true, node -> true, 600L);
        assertThat(step.step(PLAYER, pad, 0.0f, true, node -> true, 750L)).isPresent();
    }

    @Test
    void aPadWithAPermissionLetsOnlyItsHoldersThrough() {
        Column pad = on("HEAVY_WEIGHTED_PRESSURE_PLATE", "STONE", "STONE");

        assertThat(step.step(PLAYER, pad, 0.0f, true, node -> false, 0L)).isEmpty();
        assertThat(step.step(PLAYER, pad, 0.0f, true, "pads.vip"::equals, 0L)).isPresent();
    }

    @Test
    void aPadSetOnABlockThrowsTheWayItWasSetWhateverThePlayerFaces() {
        placed.put(new PlacedPad(FEET.below(), "classic", 90.0f));

        Optional<StepOnPad.Throw> thrown = step.step(PLAYER, on("AIR", "STONE", "STONE"), 0.0f, true, node -> true, 0L);

        assertThat(thrown).isPresent();
        assertThat(thrown.get().velocity().x()).isCloseTo(-1.5d, within(1e-9));
        assertThat(thrown.get().velocity().z()).isCloseTo(0.0d, within(1e-9));
    }

    @Test
    void aPadSetOnABlockWhoseTypeIsGoneThrowsNobody() {
        placed.put(new PlacedPad(FEET.below(), "removed", 0.0f));

        assertThat(step.step(PLAYER, on("AIR", "STONE", "STONE"), 0.0f, true, node -> true, 0L))
                .isEmpty();
    }

    @Test
    void comingDownOnThePadThatThrewYouDoesNotThrowYouAgain() {
        Column pad = on("AIR", "SLIME_BLOCK", "STONE");
        Column air = on("AIR", "AIR", "AIR");
        Column ground = new Column(ELSEWHERE, "AIR", "STONE", "STONE");

        assertThat(step.step(PLAYER, pad, 0.0f, true, node -> true, 0L)).isPresent();
        step.step(PLAYER, air, 0.0f, false, node -> true, 500L);
        assertThat(step.step(PLAYER, pad, 0.0f, true, node -> true, 2_000L))
                .as("the landing on the same pad")
                .isEmpty();

        step.step(PLAYER, ground, 0.0f, true, node -> true, 2_500L);
        assertThat(step.step(PLAYER, pad, 0.0f, true, node -> true, 3_000L))
                .as("after standing on other ground, the pad throws again")
                .isPresent();
    }

    @Test
    void standingOnOtherGroundWithoutReachingANewBlockEndsTheArrival() {
        Column pad = on("AIR", "SLIME_BLOCK", "STONE");

        assertThat(step.step(PLAYER, pad, 0.0f, true, node -> true, 0L)).isPresent();
        step.settle(PLAYER, FEET, true);
        assertThat(step.step(PLAYER, pad, 0.0f, true, node -> true, 1_000L))
                .as("standing on the pad itself is still the same arrival")
                .isEmpty();

        step.settle(PLAYER, ELSEWHERE, true);
        assertThat(step.step(PLAYER, pad, 0.0f, true, node -> true, 2_000L)).isPresent();
    }

    @Test
    void theFirstFallAfterAThrowIsCoveredAndOnlyThatOne() {
        step.step(PLAYER, on("AIR", "SLIME_BLOCK", "STONE"), 0.0f, true, node -> true, 0L);

        assertThat(fallGrace.spend(PLAYER, 3_000L)).isTrue();
        assertThat(fallGrace.spend(PLAYER, 3_100L)).isFalse();
    }

    @Test
    void aFallAfterTheGraceRanOutIsTheDropOfThePlayer() {
        step.step(PLAYER, on("AIR", "SLIME_BLOCK", "STONE"), 0.0f, true, node -> true, 0L);

        assertThat(fallGrace.spend(PLAYER, 10_000L)).isFalse();
    }

    private static final class FakePlacedPads implements PlacedPads {

        private final Map<BlockSpot, PlacedPad> pads = new HashMap<>();

        @Override
        public Optional<PlacedPad> at(BlockSpot spot) {
            return Optional.ofNullable(pads.get(spot));
        }

        @Override
        public void put(PlacedPad pad) {
            pads.put(pad.spot(), pad);
        }

        @Override
        public boolean remove(BlockSpot spot) {
            return pads.remove(spot) != null;
        }

        @Override
        public List<PlacedPad> all() {
            return new ArrayList<>(pads.values());
        }
    }
}
