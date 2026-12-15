package com.uxplima.jumppads.domain;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

public record PadType(String id, String block, String under, Launch launch, String permission, List<String> effects) {

    public static final Pattern VALID_ID = Pattern.compile("[a-z0-9_-]+");

    public static final double MAX_SPEED = 4.0d;

    public PadType {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(block, "block");
        Objects.requireNonNull(under, "under");
        Objects.requireNonNull(launch, "launch");
        Objects.requireNonNull(permission, "permission");
        if (!VALID_ID.matcher(id).matches()) {
            throw new IllegalArgumentException("a pad name is lower case letters, digits, - and _, got: " + id);
        }
        if (block.isBlank()) {
            throw new IllegalArgumentException("pads." + id + ".block is empty");
        }
        block = materialName(block);
        under = materialName(under);
        permission = permission.strip();
        effects = List.copyOf(effects);
    }

    public boolean matches(String pad, String beneath) {
        return block.equals(materialName(pad)) && (under.isEmpty() || under.equals(materialName(beneath)));
    }

    public static String materialName(String name) {
        String plain = name.strip();
        if (plain.startsWith("minecraft:")) {
            plain = plain.substring("minecraft:".length());
        }
        return plain.toUpperCase(Locale.ROOT);
    }

    public record Launch(double forward, double upward) {

        public Launch {
            if (!Double.isFinite(forward) || forward < 0.0d || forward > MAX_SPEED) {
                throw new IllegalArgumentException("forward must be between 0 and " + MAX_SPEED + ", got: " + forward);
            }
            if (!Double.isFinite(upward) || upward < 0.0d || upward > MAX_SPEED) {
                throw new IllegalArgumentException("upward must be between 0 and " + MAX_SPEED + ", got: " + upward);
            }
            if (forward == 0.0d && upward == 0.0d) {
                throw new IllegalArgumentException("a pad with no forward and no upward speed throws nobody");
            }
        }

        public Velocity toward(double yawDegrees) {
            double radians = Math.toRadians(yawDegrees);
            return new Velocity(-Math.sin(radians) * forward, upward, Math.cos(radians) * forward);
        }
    }

    public record Velocity(double x, double y, double z) {}
}
