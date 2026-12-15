package com.uxplima.jumppads.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.List;

import org.junit.jupiter.api.Test;

class PadTypeTest {

    private static PadType plate(String under) {
        return new PadType(
                "classic", "light_weighted_pressure_plate", under, new PadType.Launch(1.5d, 1.0d), "", List.of());
    }

    @Test
    void aPadMatchesItsBlockWhateverTheSpelling() {
        assertThat(plate("").matches("LIGHT_WEIGHTED_PRESSURE_PLATE", "STONE")).isTrue();
        assertThat(plate("").matches("minecraft:light_weighted_pressure_plate", "STONE"))
                .isTrue();
        assertThat(plate("").matches("STONE_PRESSURE_PLATE", "STONE")).isFalse();
    }

    @Test
    void aPadWithABlockUnderItNeedsThatBlock() {
        PadType onRedstone = plate("redstone_block");

        assertThat(onRedstone.matches("LIGHT_WEIGHTED_PRESSURE_PLATE", "REDSTONE_BLOCK"))
                .isTrue();
        assertThat(onRedstone.matches("LIGHT_WEIGHTED_PRESSURE_PLATE", "STONE"))
                .as("the same plate on any other block stays a plate")
                .isFalse();
    }

    @Test
    void aThrowPointsTheWayTheServerReadsYaw() {
        PadType.Launch launch = new PadType.Launch(2.0d, 1.0d);

        PadType.Velocity south = launch.toward(0.0f);
        assertThat(south.x()).isCloseTo(0.0d, within(1e-9));
        assertThat(south.z()).isCloseTo(2.0d, within(1e-9));
        assertThat(south.y()).isEqualTo(1.0d);

        PadType.Velocity west = launch.toward(90.0f);
        assertThat(west.x()).isCloseTo(-2.0d, within(1e-9));
        assertThat(west.z()).isCloseTo(0.0d, within(1e-9));
    }

    @Test
    void aPadWithNoForwardSpeedThrowsStraightUp() {
        PadType.Velocity up = new PadType.Launch(0.0d, 1.4d).toward(123.0f);

        assertThat(up.x()).isCloseTo(0.0d, within(1e-9));
        assertThat(up.z()).isCloseTo(0.0d, within(1e-9));
        assertThat(up.y()).isEqualTo(1.4d);
    }

    @Test
    void aThrowFasterThanTheServerAllowsIsRefused() {
        assertThatThrownBy(() -> new PadType.Launch(5.0d, 1.0d)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PadType.Launch(0.0d, 0.0d)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aPadNameIsWhatACommandCanType() {
        assertThatThrownBy(() -> new PadType("Big Pad", "SLIME_BLOCK", "", new PadType.Launch(0, 1), "", List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
