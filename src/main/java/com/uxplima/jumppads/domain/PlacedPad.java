package com.uxplima.jumppads.domain;

import java.util.Objects;

public record PlacedPad(BlockSpot spot, String type, float yaw) {

    public PlacedPad {
        Objects.requireNonNull(spot, "spot");
        Objects.requireNonNull(type, "type");
        if (!Float.isFinite(yaw)) {
            throw new IllegalArgumentException("a pad's yaw must be a number, got: " + yaw);
        }
    }
}
