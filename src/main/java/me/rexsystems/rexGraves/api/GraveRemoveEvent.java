package me.rexsystems.rexGraves.api;

import me.rexsystems.rexGraves.grave.Grave;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * Called when a grave is gone, whatever the reason.
 */
public class GraveRemoveEvent extends Event {

    public enum Reason {
        /** Everything was taken out */
        LOOTED,
        EXPIRED,
        /** The owner had too many graves and this was the oldest */
        REPLACED,
        /** A player with rexgraves.break broke it */
        BROKEN,
        EXPLODED,
        /** Removed or returned with an admin command */
        ADMIN
    }

    private static final HandlerList HANDLERS = new HandlerList();

    private final Grave grave;
    private final Reason reason;

    public GraveRemoveEvent(@NotNull Grave grave, @NotNull Reason reason) {
        this.grave = grave;
        this.reason = reason;
    }

    public @NotNull Grave getGrave() {
        return grave;
    }

    public @NotNull Reason getReason() {
        return reason;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
