package com.uxplima.jumppads.adapter.inbound.listener;

import java.util.Objects;
import java.util.Optional;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.util.Vector;

import com.uxplima.jumppads.adapter.outbound.PadEffects;
import com.uxplima.jumppads.application.StepOnPad;
import com.uxplima.jumppads.domain.BlockSpot;
import com.uxplima.jumppads.domain.Column;
import com.uxplima.jumppads.domain.Cooldowns;
import com.uxplima.jumppads.domain.FallGrace;

public final class PadListener implements Listener {

    private final StepOnPad stepOnPad;
    private final PadEffects effects;
    private final Cooldowns cooldowns;
    private final FallGrace fallGrace;

    public PadListener(StepOnPad stepOnPad, PadEffects effects, Cooldowns cooldowns, FallGrace fallGrace) {
        this.stepOnPad = Objects.requireNonNull(stepOnPad, "stepOnPad");
        this.effects = Objects.requireNonNull(effects, "effects");
        this.cooldowns = Objects.requireNonNull(cooldowns, "cooldowns");
        this.fallGrace = Objects.requireNonNull(fallGrace, "fallGrace");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (!event.hasChangedBlock()) {
            stepOnPad.settle(player.getUniqueId(), spotOf(event.getTo().getBlock()), isOnGround(player));
            return;
        }
        if (player.isFlying()
                || player.isGliding()
                || player.isInsideVehicle()
                || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        Location to = event.getTo();
        Block feet = to.getBlock();
        Block floor = feet.getRelative(0, -1, 0);
        Column column = new Column(
                spotOf(feet),
                feet.getType().name(),
                floor.getType().name(),
                floor.getRelative(0, -1, 0).getType().name());
        Optional<StepOnPad.Throw> thrown = stepOnPad.step(
                player.getUniqueId(),
                column,
                to.getYaw(),
                isOnGround(player),
                player::hasPermission,
                System.currentTimeMillis());
        if (thrown.isEmpty()) {
            return;
        }
        StepOnPad.Throw throwing = thrown.get();
        player.setVelocity(new Vector(
                throwing.velocity().x(),
                throwing.velocity().y(),
                throwing.velocity().z()));
        effects.fire(player, throwing.type().effects());
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL || !(event.getEntity() instanceof Player player)) {
            return;
        }
        if (fallGrace.spend(player.getUniqueId(), System.currentTimeMillis())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        fallGrace.clear(event.getEntity().getUniqueId());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        stepOnPad.forget(event.getPlayer().getUniqueId());
        cooldowns.clear(event.getPlayer().getUniqueId());
        fallGrace.clear(event.getPlayer().getUniqueId());
    }

    @SuppressWarnings("deprecation")
    private static boolean isOnGround(Player player) {
        return player.isOnGround();
    }

    private static BlockSpot spotOf(Block block) {
        return new BlockSpot(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
    }
}
