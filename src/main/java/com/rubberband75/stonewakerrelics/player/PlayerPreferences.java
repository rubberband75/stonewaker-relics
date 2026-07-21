package com.rubberband75.stonewakerrelics.player;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Reads and writes each player's own settings, stored in that player's
 * PersistentDataContainer so they survive a restart with no separate
 * storage file and no load/save lifecycle to manage.
 */
public final class PlayerPreferences {

    private final NamespacedKey verticalKey;

    public PlayerPreferences(JavaPlugin plugin) {
        this.verticalKey = new NamespacedKey(plugin, "vertical_preference");
    }

    public VerticalPreference verticalPreference(Player player) {
        PersistentDataContainer pdc = player.getPersistentDataContainer();
        String stored = pdc.get(verticalKey, PersistentDataType.STRING);
        if (stored == null) {
            return VerticalPreference.AUTO;
        }
        try {
            return VerticalPreference.valueOf(stored);
        } catch (IllegalArgumentException ex) {
            return VerticalPreference.AUTO;
        }
    }

    public void setVerticalPreference(Player player, VerticalPreference preference) {
        player.getPersistentDataContainer().set(verticalKey, PersistentDataType.STRING, preference.name());
    }
}
