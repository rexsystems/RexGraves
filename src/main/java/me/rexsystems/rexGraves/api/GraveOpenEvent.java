package me.rexsystems.rexGraves.api;

import me.rexsystems.rexGraves.grave.Grave;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;
import org.jetbrains.annotations.NotNull;

/**
 * Called when a player who may access a grave opens it, or takes everything from it at once.
 */
public class GraveOpenEvent extends PlayerEvent implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Grave grave;
    private boolean cancelled;

    public GraveOpenEvent(@NotNull Player player, @NotNull Grave grave) {
        super(player);
        this.grave = grave;
    }

    public @NotNull Grave getGrave() {
        return grave;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
