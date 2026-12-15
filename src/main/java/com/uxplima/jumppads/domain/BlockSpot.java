package com.uxplima.jumppads.domain;

import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

public record BlockSpot(String world, int x, int y, int z) {

    private static final Pattern SPACES = Pattern.compile("\\s+");

    public BlockSpot {
        Objects.requireNonNull(world, "world");
        if (world.isBlank()) {
            throw new IllegalArgumentException("a spot needs a world");
        }
    }

    public BlockSpot below() {
        return new BlockSpot(world, x, y - 1, z);
    }

    public String written() {
        return world + " " + x + " " + y + " " + z;
    }

    public static BlockSpot parse(String written) {
        List<String> parts = SPACES.splitAsStream(written.strip()).toList();
        if (parts.size() != 4) {
            throw new IllegalArgumentException("a spot is \"world x y z\", got: " + written);
        }
        try {
            return new BlockSpot(
                    parts.get(0),
                    Integer.parseInt(parts.get(1)),
                    Integer.parseInt(parts.get(2)),
                    Integer.parseInt(parts.get(3)));
        } catch (NumberFormatException notANumber) {
            throw new IllegalArgumentException("a spot is \"world x y z\", got: " + written, notANumber);
        }
    }
}
