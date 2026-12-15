package com.uxplima.jumppads.adapter.outbound;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

import org.bukkit.Server;
import org.bukkit.entity.Player;

import net.kyori.adventure.text.minimessage.MiniMessage;

import com.uxplima.uxmlib.condition.ItemStore;
import com.uxplima.uxmlib.condition.action.ActionContext;
import com.uxplima.uxmlib.condition.action.ActionCostException;
import com.uxplima.uxmlib.condition.action.ActionList;
import com.uxplima.uxmlib.condition.wallet.BridgedWallet;
import com.uxplima.uxmlib.condition.wallet.Economies;
import com.uxplima.uxmlib.content.Operands;
import com.uxplima.uxmlib.scheduler.Scheduler;
import com.uxplima.uxmlib.text.message.MessageKey;
import com.uxplima.uxmlib.text.message.Messages;
import com.uxplima.uxmlib.text.style.Styler;

public final class PadEffects {

    private final Server server;
    private final Scheduler scheduler;
    private final Messages messages;
    private final Styler styler;
    private final com.uxplima.uxmlib.condition.Wallet wallet;

    public PadEffects(Server server, Scheduler scheduler, Messages messages, Styler styler) {
        this.server = Objects.requireNonNull(server, "server");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.styler = Objects.requireNonNull(styler, "styler");
        this.wallet = BridgedWallet.ofServer(Economies.vault(), System.getLogger("uxmJumpPads"));
    }

    public void fire(Player player, List<String> lines) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(lines, "lines");
        if (lines.isEmpty()) {
            return;
        }
        ActionContext context = contextFor(player);
        for (String line : lines) {
            run(line, context);
        }
    }

    private void run(String line, ActionContext context) {
        try {
            ActionList.parse(List.of(line)).run(context);
        } catch (IllegalArgumentException unreadable) {
            server.getLogger()
                    .warning("This effect line cannot be read, so it did nothing: " + line + " ("
                            + unreadable.getMessage() + ")");
        } catch (ActionCostException unaffordable) {
            server.getLogger().fine("This effect line asked for a cost the player could not pay: " + line);
        }
    }

    private ActionContext contextFor(Player player) {
        return ActionContext.builder(Operands.standard())
                .style(line -> styler.tokens(line, messages.localeOf(player)))
                .words(path -> MiniMessage.miniMessage().serialize(messages.render(player, MessageKey.of(path, path))))
                .perReader(
                        (each, path) ->
                                MiniMessage.miniMessage().serialize(messages.render(each, MessageKey.of(path, path))),
                        (each, line) -> styler.tokens(line, messages.localeOf(each)))
                .player(player)
                .itemStore(ItemStore.inventory())
                .wallet(wallet)
                .broadcast(server)
                .consoleSink(line -> scheduler.global(() -> server.dispatchCommand(server.getConsoleSender(), line)))
                .barShown((shownTo, shownBar) -> {})
                .playerSink(line -> server.dispatchCommand(player, line))
                .later((Duration delay, Runnable what) -> scheduler.entityLater(player, delay, what))
                .build();
    }
}
