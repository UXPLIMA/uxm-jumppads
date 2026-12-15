package com.uxplima.jumppads.adapter.outbound;

import java.util.List;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import com.uxplima.uxmlib.health.HealthCheck;
import com.uxplima.uxmlib.health.HealthResult;

public final class PluginHealth {

    private PluginHealth() {}

    public static HealthCheck pads(IntSupplier read, Supplier<List<String>> problems) {
        return check("pads", () -> {
            int count = read.getAsInt();
            List<String> wrong = problems.get();
            if (count == 0) {
                return HealthResult.fail("no pad type could be read: the server throws nobody");
            }
            return wrong.isEmpty()
                    ? HealthResult.ok(count + " pad types")
                    : HealthResult.warn(count + " pad types, " + String.join("; ", wrong));
        });
    }

    public static HealthCheck placed(Supplier<List<String>> orphans, IntSupplier count) {
        return check("placed pads", () -> {
            List<String> missing = orphans.get();
            return missing.isEmpty()
                    ? HealthResult.ok(count.getAsInt() + " set on blocks")
                    : HealthResult.warn(
                            "these name a pad type config.conf does not have: " + String.join(", ", missing));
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
