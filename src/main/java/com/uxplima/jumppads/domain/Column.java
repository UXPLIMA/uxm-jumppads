package com.uxplima.jumppads.domain;

import java.util.Objects;

public record Column(BlockSpot spot, String feet, String floor, String beneath) {

    public Column {
        Objects.requireNonNull(spot, "spot");
        Objects.requireNonNull(feet, "feet");
        Objects.requireNonNull(floor, "floor");
        Objects.requireNonNull(beneath, "beneath");
    }
}
