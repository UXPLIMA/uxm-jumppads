package com.uxplima.jumppads.adapter.outbound;

import java.util.List;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import com.uxplima.jumppads.application.message.Keys;
import com.uxplima.uxmlib.health.HealthCheck;
import com.uxplima.uxmlib.health.HealthResult;

public final class PluginHealth {

    private PluginHealth() {}

    public static HealthCheck pads(IntSupplier read, Supplier<List<String>> problems) {
        return check("pads", () -> {
            int count = read.getAsInt();
            List<String> wrong = problems.get();
            if (count == 0) {
                return HealthResult.fail(Keys.DOCTOR_PADS_NONE);
            }
            return wrong.isEmpty()
                    ? HealthResult.ok(Keys.DOCTOR_PADS_READ, "count", count)
                    : HealthResult.warn(
                            Keys.DOCTOR_PADS_PROBLEMS, "count", count, "problems", String.join("; ", wrong));
        });
    }

    public static HealthCheck placed(Supplier<List<String>> orphans, IntSupplier count) {
        return check("placed pads", () -> {
            List<String> missing = orphans.get();
            return missing.isEmpty()
                    ? HealthResult.ok(Keys.DOCTOR_PLACED_COUNT, "count", count.getAsInt())
                    : HealthResult.warn(Keys.DOCTOR_PLACED_ORPHANS, "pads", String.join(", ", missing));
        });
    }

    private static HealthCheck check(String name, Supplier<HealthResult> answer) {
        return new HealthCheck() {

            @Override
            public String name() {
                return name;
            }

            @Override
            public HealthResult check() {
                return answer.get();
            }
        };
    }
}
