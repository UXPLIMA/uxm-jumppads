package com.uxplima.jumppads.adapter.inbound.command;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Supplier;

import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;

import com.uxplima.jumppads.adapter.outbound.PluginSettings;
import com.uxplima.jumppads.application.message.Keys;
import com.uxplima.jumppads.application.port.PlacedPads;
import com.uxplima.jumppads.domain.BlockSpot;
import com.uxplima.jumppads.domain.PlacedPad;
import com.uxplima.uxmlib.command.Sender;
import com.uxplima.uxmlib.command.annotation.SuggestUsing;
import com.uxplima.uxmlib.command.annotation.annotations.Arg;
import com.uxplima.uxmlib.command.annotation.annotations.FromConfig;
import com.uxplima.uxmlib.command.annotation.annotations.Permission;
import com.uxplima.uxmlib.command.annotation.annotations.PlayerOnly;
import com.uxplima.uxmlib.command.annotation.annotations.Subcommand;
import com.uxplima.uxmlib.health.HealthCheck;
import com.uxplima.uxmlib.health.HealthReport;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.Text;
import com.uxplima.uxmlib.text.message.Messages;

@FromConfig(value = AdminCommand.KEY, fallbackName = "uxmjumppads", description = "Administer the plugin")
public final class AdminCommand {

    public static final String KEY = "uxmjumppads";

    private final PluginSettings settings;
    private final Messages messages;
    private final String version;

    private final Scheduler scheduler;
    private final Supplier<List<HealthCheck>> health;
    private final PlacedPads placed;

    public AdminCommand(
            PluginSettings settings,
            Messages messages,
            String version,
            Scheduler scheduler,
            Supplier<List<HealthCheck>> health,
            PlacedPads placed) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.version = Objects.requireNonNull(version, "version");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.health = Objects.requireNonNull(health, "health");
        this.placed = Objects.requireNonNull(placed, "placed");
    }

    @Subcommand("")
    @Permission("uxmjumppads.admin.version")
    public void root(Sender sender) {
        messages.send(sender.bukkit(), Keys.USAGE);
    }

    @FromConfig(value = "set", fallbackName = "set", description = "Make the block you stand on a pad")
    @Permission("uxmjumppads.admin.edit")
    @PlayerOnly
    public void set(Sender sender, @Arg("type") @SuggestUsing(PadTypeSuggestions.KEY) String type) {
        Player player = sender.player().orElseThrow();
        String id = type.toLowerCase(Locale.ROOT);
        if (settings.current().pads().type(id).isEmpty()) {
            messages.send(
                    player,
                    Keys.PAD_UNKNOWN_TYPE,
                    Text.placeholder("type", type),
                    Text.placeholder(
                            "types", String.join(", ", settings.current().pads().ids())));
            return;
        }
        Location at = Objects.requireNonNull(player.getLocation(), "an online player always has a location");
        BlockSpot spot = spotOf(padBlock(at));
        placed.put(new PlacedPad(spot, id, at.getYaw()));
        messages.send(
                player,
                Keys.PAD_SET,
                Text.placeholder("type", id),
                Text.placeholder("spot", spot.written()),
                Text.placeholder("facing", facing(at.getYaw())));
    }

    @FromConfig(value = "remove", fallbackName = "remove", description = "Take the pad off the block you stand on")
    @Permission("uxmjumppads.admin.edit")
    @PlayerOnly
    public void remove(Sender sender) {
        Player player = sender.player().orElseThrow();
        Block feet = Objects.requireNonNull(player.getLocation(), "an online player always has a location")
                .getBlock();
        BlockSpot atFeet = spotOf(feet);
        if (placed.remove(atFeet) || placed.remove(atFeet.below())) {
            messages.send(player, Keys.PAD_REMOVED);
            return;
        }
        messages.send(player, Keys.PAD_NONE_HERE);
    }

    @FromConfig(value = "list", fallbackName = "list", description = "Every pad set on a block")
    @Permission("uxmjumppads.admin.edit")
    public void list(Sender sender) {
        List<PlacedPad> pads = placed.all().stream()
                .sorted(Comparator.comparing(pad -> pad.spot().written()))
                .toList();
        if (pads.isEmpty()) {
            messages.send(sender.bukkit(), Keys.PAD_LIST_EMPTY);
            return;
        }
        messages.send(sender.bukkit(), Keys.PAD_LIST_HEADER, Text.placeholder("count", String.valueOf(pads.size())));
        for (PlacedPad pad : pads) {
            messages.send(
                    sender.bukkit(),
                    Keys.PAD_LIST_ENTRY,
                    Text.placeholder("type", pad.type()),
                    Text.placeholder("spot", pad.spot().written()),
                    Text.placeholder("facing", facing(pad.yaw())));
        }
    }

    @FromConfig(value = "reload", fallbackName = "reload", description = "Read the configuration and the content again")
    @Permission("uxmjumppads.admin.reload")
    public void reload(Sender sender) {
        long startedAt = System.nanoTime();
        try {
            settings.reload();
        } catch (RuntimeException reloadFailed) {
            messages.send(sender.bukkit(), Keys.RELOAD_FAILED);
            throw reloadFailed;
        }
        long millis = (System.nanoTime() - startedAt) / 1_000_000L;
        messages.send(sender.bukkit(), Keys.RELOADED, Text.placeholder("ms", String.valueOf(millis)));
    }

    @FromConfig(value = "version", fallbackName = "version", description = "Read the version this server runs")
    @Permission("uxmjumppads.admin.version")
    public void version(Sender sender) {
        messages.send(sender.bukkit(), Keys.VERSION, Text.placeholder("version", version));
    }

    @FromConfig(
            value = "doctor",
            fallbackName = "doctor",
            description = "Say how this plugin is, in one line per thing that can be wrong")
    @Permission("uxmjumppads.admin.doctor")
    public void doctor(Sender sender) {
        messages.send(sender.bukkit(), Keys.DOCTOR_HEADER);
        scheduler.async(() -> say(sender, HealthReport.run(health.get())));
    }

    private void say(Sender sender, HealthReport report) {
        for (HealthReport.Entry entry : report.entries()) {
            messages.send(
                    sender.bukkit(),
                    switch (entry.result().status()) {
                        case OK -> Keys.DOCTOR_OK;
                        case WARN -> Keys.DOCTOR_WARN;
                        case FAIL -> Keys.DOCTOR_FAIL;
                    },
                    Text.placeholder("check", entry.name()),
                    Text.placeholder("said", entry.result().message()));
        }
        messages.send(sender.bukkit(), report.hasFailure() ? Keys.DOCTOR_UNWELL : Keys.DOCTOR_WELL);
    }

    private static Block padBlock(Location at) {
        Block feet = at.getBlock();
        return feet.getType().isAir() ? feet.getRelative(0, -1, 0) : feet;
    }

    private static BlockSpot spotOf(Block block) {
        return new BlockSpot(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
    }

    private static String facing(float yaw) {
        return String.valueOf(Math.floorMod(Math.round(yaw), 360));
    }
}
