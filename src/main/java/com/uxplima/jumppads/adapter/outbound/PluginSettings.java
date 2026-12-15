package com.uxplima.jumppads.adapter.outbound;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import org.bukkit.Material;

import com.uxplima.jumppads.domain.PadRules;
import com.uxplima.jumppads.domain.PadType;
import com.uxplima.uxmlib.config.HoconConfig;
import com.uxplima.uxmlib.text.language.LanguageSettings;
import org.jspecify.annotations.Nullable;

public final class PluginSettings {

    private static final String[] OPERATOR_LISTS = {"pads"};

    public static boolean bringUpToDate(Path file, ClassLoader resources) {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(resources, "resources");
        if (!Files.isRegularFile(file)) {
            return false;
        }
        return HoconConfig.load(file).mergeDefaults("config.conf", resources, OPERATOR_LISTS);
    }

    public record Snapshot(LanguageSettings language, PadRules pads, List<String> problems) {

        public Snapshot {
            Objects.requireNonNull(language, "language");
            Objects.requireNonNull(pads, "pads");
            problems = List.copyOf(problems);
        }

        public Locale defaultLocale() {
            return language.defaultLocale();
        }
    }

    private final Path file;

    private volatile Snapshot current;

    public PluginSettings(Path file) {
        this.file = Objects.requireNonNull(file, "file");
        this.current = read();
    }

    public Snapshot current() {
        return current;
    }

    private final List<Runnable> afterReload = new ArrayList<>();

    public void afterReload(Runnable action) {
        afterReload.add(Objects.requireNonNull(action, "action"));
    }

    public void reload() {
        this.current = read();
        for (Runnable action : afterReload) {
            action.run();
        }
    }

    private Snapshot read() {
        HoconConfig config = HoconConfig.load(file);
        List<String> problems = new ArrayList<>();
        PadRules pads = new PadRules(
                pads(config, problems),
                Duration.ofMillis(Math.max(0L, config.getLong("cooldown-ms", 750L))),
                Duration.ofMillis(Math.max(0L, config.getLong("fall-damage.grace-ms", 10_000L))));
        return new Snapshot(language(config), pads, problems);
    }

    private static List<PadType> pads(HoconConfig config, List<String> problems) {
        List<PadType> pads = new ArrayList<>();
        for (String id : config.keys("pads")) {
            String at = "pads." + id;
            try {
                if (!PadType.VALID_ID.matcher(id).matches()) {
                    throw new IllegalArgumentException("a pad name is lower case letters, digits, - and _");
                }
                String block = config.getString(at + ".block", "");
                String under = config.getString(at + ".under", "");
                requireBlock(block, "block");
                if (!under.isBlank()) {
                    requireBlock(under, "under");
                }
                pads.add(new PadType(
                        id,
                        block,
                        under,
                        new PadType.Launch(
                                config.getDouble(at + ".forward", 1.5d), config.getDouble(at + ".upward", 1.0d)),
                        config.getString(at + ".permission", ""),
                        config.getList(at + ".effects", String.class)));
            } catch (RuntimeException unreadable) {
                problems.add("pads." + id + " is left out: " + unreadable.getMessage());
            }
        }
        return pads;
    }

    private static void requireBlock(String name, String key) {
        Material material = Material.matchMaterial(name.strip());
        if (material == null || !material.isBlock()) {
            throw new IllegalArgumentException(key + " is not a block: " + name);
        }
    }

    private static LanguageSettings language(HoconConfig config) {
        return new LanguageSettings(
                localeOf(config.getString("language.default", "en"), Locale.ENGLISH),
                config.getBoolean("language.follow-client", true),
                forcedLocale(config.getString("language.force", "")));
    }

    private static @Nullable Locale forcedLocale(String tag) {
        return tag.isBlank() ? null : localeOf(tag, Locale.ENGLISH);
    }

    private static Locale localeOf(String tag, Locale fallback) {
        Locale locale = Locale.forLanguageTag(tag.trim().replace('_', '-'));
        return locale.getLanguage().isEmpty() ? fallback : locale;
    }
}
