package com.mobrealms.core.managers;

import com.mobrealms.core.MobRealmsCore;
import com.mobrealms.core.models.PlayerData;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.model.user.User;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public class ChatManager {

    private final MobRealmsCore plugin;
    private LuckPerms luckPerms;

    public ChatManager(MobRealmsCore plugin) {
        this.plugin = plugin;
        try {
            this.luckPerms = Bukkit.getServicesManager().getRegistration(LuckPerms.class).getProvider();
        } catch (Exception e) {
            plugin.getLogger().warning("LuckPerms not found! Chat formatting will be limited.");
        }
    }

    public String formatChatMessage(Player player, String message) {
        PlayerData data = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());

        if (data == null) {
            return colorize("&7" + player.getName() + " &8» &f" + message);
        }

        String levelIndicator = colorize("&8[&e" + data.getLevel() + "&8] ");
        String prefix = getLuckPermsPrefix(player);
        String playerName = colorize("&f" + player.getName());
        String suffix = getClassSuffix(data);

        return levelIndicator + prefix + playerName + suffix + colorize(" &8» &f" + message);
    }

    private String getLuckPermsPrefix(Player player) {
        if (luckPerms == null) {
            return "";
        }

        try {
            User user = luckPerms.getUserManager().getUser(player.getUniqueId());
            if (user != null) {
                String prefix = user.getCachedData().getMetaData().getPrefix();
                return prefix != null ? colorize(prefix) + " " : "";
            }
        } catch (Exception e) {
            return "";
        }

        return "";
    }

    private String getClassSuffix(PlayerData data) {
        if (!data.hasClass()) {
            return "";
        }

        String className = data.getPlayerClass().toLowerCase();
        switch (className) {
            case "warrior":
                return colorize(" &8[&c&lWarrior&8]");
            case "mage":
                return colorize(" &8[&9&lMage&8]");
            case "archer":
                return colorize(" &8[&a&lArcher&8]");
            case "rogue":
                return colorize(" &8[&e&lRogue&8]");
            default:
                return "";
        }
    }

    private String colorize(String message) {
        return org.bukkit.ChatColor.translateAlternateColorCodes('&', message);
    }
}
