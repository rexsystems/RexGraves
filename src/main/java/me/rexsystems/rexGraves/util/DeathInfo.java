package me.rexsystems.rexGraves.util;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

import java.util.Locale;
import java.util.UUID;

/**
 * What killed a player, as plain text that is safe to put into a MiniMessage string.
 */
public record DeathInfo(String cause, String killerName, UUID killerId) {

    public static DeathInfo of(Player victim) {
        EntityDamageEvent last = victim.getLastDamageCause();
        String cause = last == null ? "" : pretty(last.getCause().name());

        Player killer = victim.getKiller();
        if (killer != null && !killer.equals(victim)) {
            return new DeathInfo(cause, killer.getName(), killer.getUniqueId());
        }
        if (last instanceof EntityDamageByEntityEvent byEntity) {
            Entity damager = byEntity.getDamager();
            if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Entity shooter) {
                damager = shooter;
            }
            if (!damager.equals(victim)) {
                return new DeathInfo(cause, entityName(damager), null);
            }
        }
        return new DeathInfo(cause, "", null);
    }

    private static String entityName(Entity entity) {
        if (entity.customName() != null) {
            String custom = safe(PlainTextComponentSerializer.plainText().serialize(entity.customName()));
            if (!custom.isBlank()) {
                return custom;
            }
        }
        return pretty(entity.getType().name());
    }

    /** ENTITY_ATTACK -> Entity attack */
    static String pretty(String enumName) {
        String text = enumName.toLowerCase(Locale.ROOT).replace('_', ' ');
        return text.isEmpty() ? "" : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    /** Mob names come from players (name tags), so they must not be able to add tags or click events. */
    static String safe(String name) {
        String plain = name.replaceAll("[<>&§\\\\{}%#]", "").trim();
        return plain.length() > 48 ? plain.substring(0, 48) : plain;
    }
}
