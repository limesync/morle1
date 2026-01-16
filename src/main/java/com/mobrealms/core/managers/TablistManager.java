package com.mobrealms.core.managers;

import com.mobrealms.core.MobRealmsCore;
import com.mobrealms.core.models.PlayerData;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.model.user.User;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.List;

public class TablistManager {

    private final MobRealmsCore plugin;
    private FileConfiguration tablistConfig;
    private LuckPerms luckPerms;
    private int currentHeaderFrame = 0;
    private int currentFooterFrame = 0;

    public TablistManager(MobRealmsCore plugin) {
        this.plugin = plugin;
        loadConfig();
        try {
            this.luckPerms = Bukkit.getServicesManager().getRegistration(LuckPerms.class).getProvider();
        } catch (Exception e) {
            plugin.getLogger().info("LuckPerms not found - rank placeholders will not work");
        }
        startUpdateTask();
    }

    private void loadConfig() {
        File configFile = new File(plugin.getDataFolder(), "tablist.yml");
        if (!configFile.exists()) {
            plugin.saveResource("tablist.yml", false);
        }
        tablistConfig = YamlConfiguration.loadConfiguration(configFile);
    }

    public void updateTablist(Player player) {
        if (!tablistConfig.getBoolean("enabled", true)) {
            return;
        }

        PlayerData data = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
        if (data == null) {
            return;
        }

        String header = getHeader(player, data);
        String footer = getFooter(player, data);

        player.setPlayerListHeaderFooter(header, footer);

        if (tablistConfig.getBoolean("player_name.enabled", true)) {
            String displayName = getPlayerDisplayName(player, data);
            player.setPlayerListName(displayName);
        }
    }

    private String getHeader(Player player, PlayerData data) {
        boolean animated = tablistConfig.getBoolean("header.animated", false);

        if (animated) {
            List<String> frameKeys = tablistConfig.getConfigurationSection("header.frames").getKeys(false).stream().toList();
            if (!frameKeys.isEmpty()) {
                String frameKey = frameKeys.get(currentHeaderFrame % frameKeys.size());
                List<String> lines = tablistConfig.getStringList("header.frames." + frameKey);
                return replacePlaceholders(String.join("\n", lines), player, data);
            }
        }

        List<String> lines = tablistConfig.getStringList("header.static");
        return replacePlaceholders(String.join("\n", lines), player, data);
    }

    private String getFooter(Player player, PlayerData data) {
        boolean animated = tablistConfig.getBoolean("footer.animated", false);

        if (animated) {
            List<String> frameKeys = tablistConfig.getConfigurationSection("footer.frames").getKeys(false).stream().toList();
            if (!frameKeys.isEmpty()) {
                String frameKey = frameKeys.get(currentFooterFrame % frameKeys.size());
                List<String> lines = tablistConfig.getStringList("footer.frames." + frameKey);
                return replacePlaceholders(String.join("\n", lines), player, data);
            }
        }

        List<String> lines = tablistConfig.getStringList("footer.static");
        return replacePlaceholders(String.join("\n", lines), player, data);
    }

    private String getPlayerDisplayName(Player player, PlayerData data) {
        StringBuilder displayName = new StringBuilder();

        if (tablistConfig.getBoolean("player_name.prefix.enabled", true)) {
            if (tablistConfig.getBoolean("player_name.prefix.show_rank", true)) {
                String rank = getLuckPermsPrefix(player);
                String rankFormat = tablistConfig.getString("player_name.prefix.rank_format", "{rank} ");
                displayName.append(colorize(rankFormat.replace("{rank}", rank)));
            }

            boolean useLuckPerms = tablistConfig.getBoolean("player_name.prefix.use_luckperms", true);
            if (!useLuckPerms) {
                String format = tablistConfig.getString("player_name.prefix.format", "&7[{level}&7] ");
                format = format.replace("{level}", String.valueOf(data.getLevel()));
                displayName.append(colorize(format));
            }
        }

        String nameColor = tablistConfig.getString("player_name.name_color", "&f");
        displayName.append(colorize(nameColor)).append(player.getName());

        if (tablistConfig.getBoolean("player_name.suffix.enabled", true)) {
            String suffixFormat = tablistConfig.getString("player_name.suffix.format", " &8[&7{class_short}&8]");

            if (tablistConfig.getBoolean("player_name.suffix.show_class_symbol", false)) {
                String classSymbol = getClassSymbol(data);
                suffixFormat = suffixFormat.replace("{class_symbol}", classSymbol);
            }

            if (data.hasClass()) {
                String classShort = tablistConfig.getString("player_name.class_short_names." + data.getPlayerClass().toLowerCase(),
                    data.getPlayerClass().substring(0, 1).toUpperCase());
                suffixFormat = suffixFormat.replace("{class_short}", classShort);
            } else {
                suffixFormat = suffixFormat.replace("{class_short}", "?");
            }

            displayName.append(colorize(suffixFormat));
        }

        if (tablistConfig.getBoolean("indicators.afk.enabled", false) && plugin.getAFKManager() != null
            && plugin.getAFKManager().isAfk(player)) {
            String afkFormat = tablistConfig.getString("indicators.afk.format", " &7[AFK]");
            displayName.append(colorize(afkFormat));
        }

        if (tablistConfig.getBoolean("indicators.combat.enabled", false)
            && plugin.getCombatLogManager().isInCombat(player)) {
            String combatFormat = tablistConfig.getString("indicators.combat.format", " &c[⚔]");
            displayName.append(colorize(combatFormat));
        }

        if (tablistConfig.getBoolean("indicators.staff.enabled", false)
            && player.hasPermission(tablistConfig.getString("indicators.staff.permission", "mobrealms.staff"))) {
            String staffFormat = tablistConfig.getString("indicators.staff.format", " &c[★]");
            displayName.append(colorize(staffFormat));
        }

        if (tablistConfig.getBoolean("indicators.vip.enabled", false)
            && player.hasPermission(tablistConfig.getString("indicators.vip.permission", "mobrealms.vip"))) {
            String vipFormat = tablistConfig.getString("indicators.vip.format", " &6[VIP]");
            displayName.append(colorize(vipFormat));
        }

        return displayName.toString();
    }

    private String getClassSymbol(PlayerData data) {
        if (!data.hasClass()) {
            return "";
        }

        String className = data.getPlayerClass().toLowerCase();
        switch (className) {
            case "warrior": return "⚔";
            case "mage": return "✦";
            case "archer": return "➶";
            case "rogue": return "⚡";
            default: return "?";
        }
    }

    private String replacePlaceholders(String text, Player player, PlayerData data) {
        text = text.replace("{player}", player.getName());
        text = text.replace("{level}", String.valueOf(data.getLevel()));
        text = text.replace("{xp}", formatNumber(data.getXP()));

        long xpRequired = plugin.getLevelManager().getXPRequired(data.getLevel() + 1);
        text = text.replace("{xp_required}", formatNumber(xpRequired));

        double xpPercent = (double) data.getXP() / xpRequired * 100;
        text = text.replace("{xp_progress}", String.format("%.1f", xpPercent));

        if (text.contains("{xp_progress_bar}")) {
            double percent = (double) data.getXP() / xpRequired;
            String progressBar = createProgressBar(percent, 20);
            text = text.replace("{xp_progress_bar}", progressBar);
        }

        text = text.replace("{coins}", formatNumber(data.getCoins()));
        text = text.replace("{kills}", formatNumber(data.getKills()));
        text = text.replace("{deaths}", String.valueOf(data.getDeaths()));

        double kdr = data.getDeaths() > 0 ? (double) data.getKills() / data.getDeaths() : data.getKills();
        text = text.replace("{kdr}", String.format("%.2f", kdr));

        String className = data.hasClass() ? capitalizeFirst(data.getPlayerClass()) : "None";
        text = text.replace("{class}", className);

        String classSymbol = getClassSymbol(data);
        text = text.replace("{class_symbol}", classSymbol);

        String realm = data.getCurrentRealm() != null ? capitalizeFirst(data.getCurrentRealm()) : "Lobby";
        text = text.replace("{realm}", realm);

        text = text.replace("{online}", String.valueOf(Bukkit.getOnlinePlayers().size()));
        text = text.replace("{max_players}", String.valueOf(Bukkit.getMaxPlayers()));

        if (luckPerms != null) {
            try {
                User user = luckPerms.getUserManager().getUser(player.getUniqueId());
                if (user != null) {
                    String prefix = user.getCachedData().getMetaData().getPrefix();
                    text = text.replace("{rank}", prefix != null ? prefix : "");
                }
            } catch (Exception e) {
                text = text.replace("{rank}", "");
            }
        } else {
            text = text.replace("{rank}", "");
        }

        return colorize(text);
    }

    private String createProgressBar(double percent, int bars) {
        int filled = (int) Math.round(bars * Math.min(1.0, Math.max(0.0, percent)));
        StringBuilder bar = new StringBuilder("&a");

        for (int i = 0; i < bars; i++) {
            if (i == filled) {
                bar.append("&7");
            }
            bar.append(i < filled ? '█' : '░');
        }

        return colorize(bar.toString());
    }

    private String formatNumber(long number) {
        if (number >= 1000000) {
            return String.format("%.1fM", number / 1000000.0);
        } else if (number >= 1000) {
            return String.format("%.1fK", number / 1000.0);
        }
        return String.valueOf(number);
    }

    private String getLuckPermsPrefix(Player player) {
        if (luckPerms == null) {
            return "";
        }

        try {
            User user = luckPerms.getUserManager().getUser(player.getUniqueId());
            if (user != null) {
                String prefix = user.getCachedData().getMetaData().getPrefix();
                return prefix != null ? prefix : "";
            }
        } catch (Exception e) {
            return "";
        }

        return "";
    }

    private void startUpdateTask() {
        int updateInterval = tablistConfig.getInt("update_interval", 100);
        int headerAnimationSpeed = tablistConfig.getInt("header.animation_speed", 60);
        int footerAnimationSpeed = tablistConfig.getInt("footer.animation_speed", 80);

        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : plugin.getServer().getOnlinePlayers()) {
                updateTablist(player);
            }
        }, 20L, updateInterval);

        if (tablistConfig.getBoolean("header.animated", false)) {
            plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
                currentHeaderFrame++;
            }, headerAnimationSpeed, headerAnimationSpeed);
        }

        if (tablistConfig.getBoolean("footer.animated", false)) {
            plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
                currentFooterFrame++;
            }, footerAnimationSpeed, footerAnimationSpeed);
        }
    }

    private String colorize(String message) {
        return org.bukkit.ChatColor.translateAlternateColorCodes('&', message);
    }

    private String capitalizeFirst(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        return text.substring(0, 1).toUpperCase() + text.substring(1);
    }
}
