package com.uxplima.jumppads.bootstrap;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.bukkit.plugin.java.JavaPlugin;

import com.uxplima.jumppads.adapter.inbound.command.AdminCommand;
import com.uxplima.jumppads.adapter.inbound.command.JumpPadCommand;
import com.uxplima.jumppads.adapter.inbound.command.LanguageSuggestions;
import com.uxplima.jumppads.adapter.inbound.command.PadTypeSuggestions;
import com.uxplima.jumppads.adapter.inbound.listener.LanguageListener;
import com.uxplima.jumppads.adapter.inbound.listener.PadListener;
import com.uxplima.jumppads.adapter.outbound.FilePlacedPads;
import com.uxplima.jumppads.adapter.outbound.PadEffects;
import com.uxplima.jumppads.adapter.outbound.PluginHealth;
import com.uxplima.jumppads.adapter.outbound.PluginSettings;
import com.uxplima.jumppads.application.StepOnPad;
import com.uxplima.jumppads.application.message.Keys;
import com.uxplima.jumppads.application.port.PlacedPads;
import com.uxplima.jumppads.domain.Cooldowns;
import com.uxplima.jumppads.domain.FallGrace;
import com.uxplima.jumppads.domain.PlacedPad;
import com.uxplima.uxmlib.command.annotation.AnnotatedCommands;
import com.uxplima.uxmlib.command.annotation.CommandMessages;
import com.uxplima.uxmlib.command.annotation.ConfiguredCommands;
import com.uxplima.uxmlib.command.annotation.ParamResolvers;
import com.uxplima.uxmlib.command.annotation.annotations.FromConfig;
import com.uxplima.uxmlib.scheduler.PaperScheduler;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.scheduler.TaskHandle;
import com.uxplima.uxmlib.text.language.FilePlayerLanguages;
import com.uxplima.uxmlib.text.language.LanguageChoices;
import com.uxplima.uxmlib.text.language.LanguageFileUpdates;
import com.uxplima.uxmlib.text.language.LanguageResolver;
import com.uxplima.uxmlib.text.language.LanguageServices;
import com.uxplima.uxmlib.text.language.Languages;
import com.uxplima.uxmlib.text.message.MessageCatalog;
import com.uxplima.uxmlib.text.message.Messages;
import com.uxplima.uxmlib.text.style.Styler;
import com.uxplima.uxmlib.text.style.Theme;
import com.uxplima.uxmlib.text.style.ThemeFiles;
import org.jspecify.annotations.Nullable;
import org.spongepowered.configurate.ConfigurateException;

final class PluginModule {

    private static final String MESSAGES = "messages";

    private static final String THEME_FOLDER = "uxmTheme";

    private static final Duration SAVE_PERIOD = Duration.ofMinutes(5);

    private static final Duration PURGE_PERIOD = Duration.ofMinutes(1);

    private final JavaPlugin plugin;
    private final PluginSettings settings;

    private @Nullable Styler styler;

    private @Nullable Messages messages;

    private volatile Languages languages;

    private @Nullable FilePlayerLanguages store;

    private @Nullable TaskHandle saveTask;

    private @Nullable TaskHandle purgeTask;

    private @Nullable PlacedPads placed;

    PluginModule(JavaPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        Path dataFolder = plugin.getDataFolder().toPath();
        extractDefaults(dataFolder);
        this.settings = new PluginSettings(dataFolder.resolve("config.conf"));
        this.languages = readLanguages();
    }

    void wire() {
        Scheduler scheduler = new PaperScheduler(plugin);
        reportLanguageProblems();

        FilePlayerLanguages chosen =
                FilePlayerLanguages.loadedFrom(plugin.getDataFolder().toPath().resolve("languages.conf"));
        this.store = chosen;

        LanguageResolver resolver =
                new LanguageResolver(() -> settings.current().language(), chosen, LanguageServices::registered);

        Messages messages = new Messages(styledCatalog(), resolver);
        this.messages = messages;
        settings.afterReload(this::reload);

        LanguageChoices choices = new LanguageChoices(
                this::foundLocales, resolver, settings.current().language());

        plugin.getServer().getPluginManager().registerEvents(new LanguageListener(resolver), plugin);
        this.saveTask = scheduler.asyncTimer(SAVE_PERIOD, SAVE_PERIOD, handle -> saveChoices());

        reportPadProblems();
        settings.afterReload(this::reportPadProblems);
        PlacedPads pads = new FilePlacedPads(
                plugin.getDataFolder().toPath().resolve("pads.conf"),
                scheduler,
                line -> plugin.getSLF4JLogger().warn(line));
        this.placed = pads;
        Cooldowns cooldowns = new Cooldowns();
        FallGrace fallGrace = new FallGrace();
        StepOnPad stepOnPad = new StepOnPad(() -> settings.current().pads(), pads, cooldowns, fallGrace);
        plugin.getServer()
                .getPluginManager()
                .registerEvents(
                        new PadListener(
                                stepOnPad,
                                new PadEffects(plugin.getServer(), scheduler, messages, styler()),
                                cooldowns,
                                fallGrace),
                        plugin);
        this.purgeTask = scheduler.asyncTimer(
                PURGE_PERIOD, PURGE_PERIOD, handle -> fallGrace.purgeExpired(System.currentTimeMillis()));

        registerCommands(scheduler, messages, choices, pads);
    }

    private java.util.List<com.uxplima.uxmlib.health.HealthCheck> healthChecks() {
        PlacedPads pads = placed;
        return java.util.List.of(
                PluginHealth.pads(
                        () -> settings.current().pads().types().size(),
                        () -> settings.current().problems()),
                PluginHealth.placed(
                        () -> pads == null ? List.of() : orphans(pads),
                        () -> pads == null ? 0 : pads.all().size()));
    }

    private List<String> orphans(PlacedPads pads) {
        return pads.all().stream()
                .filter(pad -> settings.current().pads().type(pad.type()).isEmpty())
                .map(PlacedPad::spot)
                .map(spot -> spot.written())
                .toList();
    }

    private void reportPadProblems() {
        for (String problem : settings.current().problems()) {
            plugin.getSLF4JLogger().warn(problem);
        }
    }

    void shutdown() {
        if (purgeTask != null) {
            purgeTask.cancel();
            purgeTask = null;
        }
        if (saveTask != null) {
            saveTask.cancel();
            saveTask = null;
        }
        saveChoices();
        store = null;
    }

    private void saveChoices() {
        FilePlayerLanguages open = store;
        if (open == null || !open.dirty()) {
            return;
        }
        try {
            open.save();
        } catch (RuntimeException unwritable) {
            plugin.getSLF4JLogger().warn("Cannot write the language store.", unwritable);
        }
    }

    private void registerCommands(Scheduler scheduler, Messages messages, LanguageChoices choices, PlacedPads pads) {
        ConfiguredCommands commands =
                ConfiguredCommands.load(plugin.getDataFolder().toPath().resolve("commands.conf"));
        ParamResolvers resolvers = ParamResolvers.withDefaults()
                .messages(CommandMessages.fromCatalogue(messages))
                .replacer(FromConfig.class, commands.replacer())
                .suggestions(LanguageSuggestions.KEY, new LanguageSuggestions(choices))
                .suggestions(
                        PadTypeSuggestions.KEY,
                        new PadTypeSuggestions(() -> settings.current().pads()));

        if (commands.isEnabled(JumpPadCommand.KEY, "jumppad")) {
            AnnotatedCommands.register(plugin, new JumpPadCommand(messages, choices, settings), resolvers, scheduler);
        }
        if (commands.isEnabled(AdminCommand.KEY, "uxmjumppads")) {
            AnnotatedCommands.register(
                    plugin,
                    new AdminCommand(
                            settings,
                            messages,
                            plugin.getPluginMeta().getVersion(),
                            scheduler,
                            this::healthChecks,
                            pads),
                    resolvers,
                    scheduler);
        }
    }

    private Set<Locale> foundLocales() {
        return languages.locales();
    }

    private Languages readLanguages() {
        return Languages.load(
                plugin.getDataFolder().toPath().resolve(MESSAGES),
                settings.current().defaultLocale(),
                getClass().getClassLoader(),
                MESSAGES);
    }

    private void reportLanguageProblems() {
        for (String problem : languages.problems()) {
            plugin.getSLF4JLogger().warn(problem);
        }
    }

    private Styler styler() {
        if (styler == null) {
            styler = new Styler(loadTheme());
        }
        return styler;
    }

    private Theme loadTheme() {
        Path dataFolder = plugin.getDataFolder().toPath();
        try {
            return ThemeFiles.load(ThemeFiles.shared(dataFolder, THEME_FOLDER), ThemeFiles.own(dataFolder));
        } catch (ConfigurateException | IllegalArgumentException unreadableTheme) {
            plugin.getSLF4JLogger().warn("Cannot read theme.conf. The shipped palette is used.", unreadableTheme);
            return Theme.defaults();
        }
    }

    private MessageCatalog styledCatalog() {
        Map<Locale, Map<String, String>> entries = languages.entries();
        return styler().style(
                        languages.catalog(),
                        List.of(Keys.values()),
                        entries,
                        settings.current().defaultLocale());
    }

    private void reload() {
        if (messages == null) {
            return;
        }
        this.languages = readLanguages();
        reportLanguageProblems();
        styler().reload(loadTheme());
        messages.reload(styledCatalog());
    }

    private void mergeShippedConfig(Path dataFolder) {
        Path file = dataFolder.resolve("config.conf");
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            if (PluginSettings.bringUpToDate(file, getClass().getClassLoader())) {
                plugin.getSLF4JLogger()
                        .info("config.conf has the keys this release adds. Nothing you wrote changed, and the"
                                + " file as it was is in backups/.");
            }
        } catch (RuntimeException unreadable) {
            plugin.getSLF4JLogger().warn("config.conf could not be brought up to date: {}", unreadable.getMessage());
        }
    }

    private void extractDefaults(Path dataFolder) {
        saveIfAbsent(dataFolder, "config.conf");
        mergeShippedConfig(dataFolder);
        saveIfAbsent(dataFolder, "commands.conf");
        saveSharedTheme(dataFolder);
        reportCorrectedLines(
                LanguageFileUpdates.bringUpToDate(getClass().getClassLoader(), MESSAGES, dataFolder.resolve(MESSAGES)));
    }

    private void saveSharedTheme(Path dataFolder) {
        Path shared = ThemeFiles.shared(dataFolder, THEME_FOLDER);
        if (Files.isRegularFile(shared)) {
            return;
        }
        try (InputStream shipped = plugin.getResource("theme.conf")) {
            if (shipped == null) {
                return;
            }
            Path folder = shared.getParent();
            if (folder != null) {
                Files.createDirectories(folder);
            }
            Files.copy(shipped, shared);
        } catch (IOException unwritable) {
            plugin.getSLF4JLogger()
                    .warn("Cannot write the theme to {}. The shipped palette is used.", shared, unwritable);
        }
    }

    private void saveIfAbsent(Path dataFolder, String resource) {
        if (Files.isRegularFile(dataFolder.resolve(resource))) {
            return;
        }
        plugin.saveResource(resource, false);
    }

    private void reportCorrectedLines(LanguageFileUpdates.Report report) {
        if (!report.updated().isEmpty()) {
            plugin.getSLF4JLogger()
                    .info(
                            "Corrected {} language lines nobody had changed: {}",
                            report.updated().size(),
                            report.updated());
        }
    }
}
