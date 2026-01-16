package com.mobrealms.core.listeners;

import com.mobrealms.core.MobRealmsCore;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.ServerListPingEvent;

public class ServerMOTDListener implements Listener {

    private final MobRealmsCore plugin;
    private int animationFrame = 0;

    public ServerMOTDListener(MobRealmsCore plugin) {
        this.plugin = plugin;
        startAnimationTask();
    }

    @EventHandler
    public void onServerListPing(ServerListPingEvent event) {
        String motd = plugin.getConfigManager().getMotdText();

        if (motd == null || motd.isEmpty()) {
            motd = getDefaultMotd();
        }

        motd = colorize(motd);
        motd = replacePlaceholders(motd, event);

        event.setMotd(motd);

        int maxPlayers = plugin.getConfigManager().getMotdMaxPlayers();
        if (maxPlayers > 0) {
            event.setMaxPlayers(maxPlayers);
        }
    }

    private String getDefaultMotd() {
        String[] frames = {
            "&7━━━━━━━━ &b&lMOBREALMS &7━━━━━━━━\n    &f✦ &7PvE RPG &8│ &7Custom Classes &8│ &7Epic Bosses &f✦",
            "&7━━━━━━━━ &b&lMOBREALMS &7━━━━━━━━\n    &f✦ &6Level Up &8│ &6Kill Mobs &8│ &6Earn Rewards &f✦",
            "&7━━━━━━━━ &b&lMOBREALMS &7━━━━━━━━\n    &f✦ &eExplore Realms &8│ &eQuests &8│ &eShop System &f✦"
        };

        return frames[animationFrame % frames.length];
    }

    private String replacePlaceholders(String motd, ServerListPingEvent event) {
        int onlinePlayers = Bukkit.getOnlinePlayers().size();
        int maxPlayers = event.getMaxPlayers();

        motd = motd.replace("%online%", String.valueOf(onlinePlayers));
        motd = motd.replace("%max%", String.valueOf(maxPlayers));

        return motd;
    }

    private String colorize(String message) {
        return org.bukkit.ChatColor.translateAlternateColorCodes('&', message);
    }

    private void startAnimationTask() {
        Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            animationFrame++;
            if (animationFrame >= 3) {
                animationFrame = 0;
            }
        }, 0L, 60L);
    }
}
