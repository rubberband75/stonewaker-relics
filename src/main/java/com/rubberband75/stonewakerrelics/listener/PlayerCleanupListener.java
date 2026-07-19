package com.rubberband75.stonewakerrelics.listener;

import com.rubberband75.stonewakerrelics.reaction.ReactionManager;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerItemBreakEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public final class PlayerCleanupListener implements Listener {

    private final ReactionManager manager;

    public PlayerCleanupListener(ReactionManager manager) {
        this.manager = manager;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        manager.cancelFor(event.getPlayer().getUniqueId(), "player quit");
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        manager.cancelFor(event.getEntity().getUniqueId(), "player died");
    }

    @EventHandler
    public void onWorldChange(PlayerChangedWorldEvent event) {
        manager.cancelFor(event.getPlayer().getUniqueId(), "changed world");
    }

    @EventHandler
    public void onItemBreak(PlayerItemBreakEvent event) {
        manager.onToolBreak(event.getPlayer(), event.getBrokenItem());
    }
}
