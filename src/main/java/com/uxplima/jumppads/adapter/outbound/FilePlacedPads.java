package com.uxplima.jumppads.adapter.outbound;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import com.uxplima.jumppads.application.port.PlacedPads;
import com.uxplima.jumppads.domain.BlockSpot;
import com.uxplima.jumppads.domain.PlacedPad;
import com.uxplima.uxmlib.config.HoconConfig;
import com.uxplima.uxmlib.scheduler.Scheduler;
import org.spongepowered.configurate.ConfigurationNode;
import org.spongepowered.configurate.serialize.SerializationException;

public final class FilePlacedPads implements PlacedPads {

    private final Path file;
    private final Scheduler scheduler;
    private final Consumer<String> warn;
    private final Map<BlockSpot, PlacedPad> pads = new ConcurrentHashMap<>();

    private final Object writing = new Object();

    public FilePlacedPads(Path file, Scheduler scheduler, Consumer<String> warn) {
        this.file = Objects.requireNonNull(file, "file");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.warn = Objects.requireNonNull(warn, "warn");
        read();
    }

    @Override
    public Optional<PlacedPad> at(BlockSpot spot) {
        return Optional.ofNullable(pads.get(Objects.requireNonNull(spot, "spot")));
    }

    @Override
    public void put(PlacedPad pad) {
        Objects.requireNonNull(pad, "pad");
        pads.put(pad.spot(), pad);
        saveLater();
    }

    @Override
    public boolean remove(BlockSpot spot) {
        boolean removed = pads.remove(Objects.requireNonNull(spot, "spot")) != null;
        if (removed) {
            saveLater();
        }
        return removed;
    }

    @Override
    public List<PlacedPad> all() {
        return List.copyOf(pads.values());
    }

    private void read() {
        HoconConfig stored = HoconConfig.load(file);
        for (ConfigurationNode entry : stored.root().node("pads").childrenList()) {
            try {
                BlockSpot spot = BlockSpot.parse(
                        Objects.requireNonNullElse(entry.node("spot").getString(), ""));
                String type = Objects.requireNonNullElse(entry.node("type").getString(), "");
                pads.put(spot, new PlacedPad(spot, type, (float)
                        entry.node("yaw").getDouble(0.0d)));
            } catch (IllegalArgumentException unreadable) {
                warn.accept("A pad in " + file.getFileName() + " cannot be read and is left out: "
                        + unreadable.getMessage());
            }
        }
    }

    private void saveLater() {
        List<PlacedPad> snapshot = all();
        scheduler.async(() -> save(snapshot));
    }

    private void save(List<PlacedPad> snapshot) {
        synchronized (writing) {
            try {
                HoconConfig stored = HoconConfig.load(file);
                ConfigurationNode list = stored.root().node("pads");
                list.set(null);
                for (PlacedPad pad : sorted(snapshot)) {
                    ConfigurationNode entry = list.appendListNode();
                    entry.node("spot").set(pad.spot().written());
                    entry.node("type").set(pad.type());
                    entry.node("yaw").set((double) pad.yaw());
                }
                stored.save();
            } catch (SerializationException | RuntimeException unwritable) {
                warn.accept("Cannot write " + file.getFileName() + ": " + unwritable.getMessage());
            }
        }
    }

    private static List<PlacedPad> sorted(List<PlacedPad> pads) {
        List<PlacedPad> ordered = new ArrayList<>(pads);
        ordered.sort(
                (left, right) -> left.spot().written().compareTo(right.spot().written()));
        return ordered;
    }
}
