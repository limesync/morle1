package com.mobrealms.core.managers;

import com.mobrealms.core.MobRealmsCore;
import com.mobrealms.core.models.PlayerData;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;

import java.io.File;

public class NametagManager {

    private final MobRealmsCore plugin;
    private FileConfiguration nametagConfig;
    private LuckPerms luckPerms;
    private BukkitRunnable updateTask;

    public NametagManager(MobRealmsCore plugin) {
        this.plugin = plugin;
        loadConfig();

        if (Bukkit.getPluginManager().getPlugin("LuckPerms") != null) {
            try {
                this.luckPerms = LuckPermsProvider.get();
                plugin.getLogger().info("LuckPerms hooked successfully for nametags!");
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to hook into LuckPerms: " + e.getMessage());
            }
        }
    }

    private void loadConfig() {
        File configFile = new File(plugin.getDataFolder(), "nametags.yml");
        if (!configFile.exists()) {
            plugin.saveResource("nametags.yml", false);
        }
        nametagConfig = YamlConfiguration.loadConfiguration(configFile);
    }

    public void start() {
        if (!nametagConfig.getBoolean("enabled", true)) {
            return;
        }

        int updateInterval = nametagConfig.getInt("update_interval", 40);

        updateTask = new BukkitRunnable() {
            @Override
            public void run() {
                for (Player player : Bukkit.getOnlinePlayers()) {
                    updateNametag(player);
                }
            }
        };
        updateTask.runTaskTimer(plugin, 0L, updateInterval);
    }

    public void stop() {
        if (updateTask != null) {
            updateTask.cancel();
        }
    }

    public void updateNametag(Player player) {
        Scoreboard scoreboard = player.getScoreboard();
        if (scoreboard == Bukkit.getScoreboardManager().getMainScoreboard()) {
            scoreboard = Bukkit.getScoreboardManager().getNewScoreboard();
            player.setScoreboard(scoreboard);
        }

        for (Player target : Bukkit.getOnlinePlayers()) {
            String teamName = "player_" + target.getName().substring(0, Math.min(12, target.getName().length()));
            Team team = scoreboard.getTeam(teamName);

            if (team == null) {
                team = scoreboard.registerNewTeam(teamName);
            }

            if (!team.hasEntry(target.getName())) {
                team.addEntry(target.getName());
            }

            String prefix = getPrefix(target);
            String suffix = getSuffix(target);

            if (prefix.length() > 16) prefix = prefix.substring(0, 16);
            if (suffix.length() > 16) suffix = suffix.substring(0, 16);

            team.setPrefix(colorize(prefix));
            team.setSuffix(colorize(suffix));

            String nameColor = getNameColor(target);
            team.setColor(org.bukkit.ChatColor.getByChar(nameColor.replace("&", "").charAt(0)));
        }
    }

    private String getPrefix(Player player) {
        if (!nametagConfig.getBoolean("format.prefix.enabled", true)) {
            return "";
        }

        PlayerData data = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
        String template = nametagConfig.getString("format.prefix.template", "{rank} &7[{level}&7] ");

        String rank = "";
        if (nametagConfig.getBoolean("format.prefix.show_rank", true)) {
            rank = getLuckPermsPrefix(player);
            if (nametagConfig.getBoolean("format.prefix.strip_rank_colors", false)) {
                rank = stripColors(rank);
            }
        }

        String level = String.valueOf(data.getLevel());
        String classSymbol = getClassSymbol(data);

        double healthPercent = player.getHealth() / player.getMaxHealth();
        template = template.replace("{rank}", rank);
        template = template.replace("{level}", level);
        template = template.replace("{class_symbol}", classSymbol);
        template = template.replace("{health_percentage}", String.format("%.0f", healthPercent * 100));

        if (nametagConfig.getBoolean("indicators.combat.enabled", true)
            && plugin.getCombatLogManager().isInCombat(player)) {
            String position = nametagConfig.getString("indicators.combat.position", "PREFIX");
            if ("PREFIX".equals(position)) {
                String format = nametagConfig.getString("indicators.combat.format", "&c[⚔] ");
                template = format + template;
            }
        }

        if (nametagConfig.getBoolean("indicators.staff.enabled", true)
            && player.hasPermission(nametagConfig.getString("indicators.staff.permission", "mobrealms.staff"))) {
            String position = nametagConfig.getString("indicators.staff.position", "PREFIX");
            if ("PREFIX".equals(position)) {
                String format = nametagConfig.getString("indicators.staff.format", "&c[★] ");
                template = format + template;
            }
        }

        if (nametagConfig.getBoolean("indicators.vip.enabled", true)
            && player.hasPermission(nametagConfig.getString("indicators.vip.permission", "mobrealms.vip"))) {
            String position = nametagConfig.getString("indicators.vip.position", "PREFIX");
            if ("PREFIX".equals(position)) {
                String format = nametagConfig.getString("indicators.vip.format", "&6[VIP] ");
                template = format + template;
            }
        }

        return template;
    }

    private String getSuffix(Player player) {
        if (!nametagConfig.getBoolean("format.suffix.enabled", true)) {
            return "";
        }

        PlayerData data = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
        String template = nametagConfig.getString("format.suffix.template", " &8[{class_symbol}&8]");

        String classSymbol = "";
        if (nametagConfig.getBoolean("format.suffix.show_class", true)) {
            classSymbol = getClassSymbol(data);
        }

        if (nametagConfig.getBoolean("format.suffix.show_health", false)) {
            String healthFormat = nametagConfig.getString("format.suffix.health_format", " &c{health}&7/&c{max_health}");
            healthFormat = healthFormat.replace("{health}", String.format("%.0f", player.getHealth()));
            healthFormat = healthFormat.replace("{max_health}", String.format("%.0f", player.getMaxHealth()));
            template = template + healthFormat;
        }

        template = template.replace("{class_symbol}", classSymbol);

        if (nametagConfig.getBoolean("indicators.afk.enabled", true)
            && plugin.getAFKManager() != null && plugin.getAFKManager().isAfk(player)) {
            String position = nametagConfig.getString("indicators.afk.position", "SUFFIX");
            if ("SUFFIX".equals(position)) {
                String format = nametagConfig.getString("indicators.afk.format", " &7[AFK]");
                template = template + format;
            }
        }

        if (nametagConfig.getBoolean("indicators.killstreak.enabled", true)) {
            int killstreak = data.getCurrentKillstreak();
            int minimum = nametagConfig.getInt("indicators.killstreak.minimum", 5);

            if (killstreak >= minimum) {
                String position = nametagConfig.getString("indicators.killstreak.position", "SUFFIX");
                if ("SUFFIX".equals(position)) {
                    String format = nametagConfig.getString("indicators.killstreak.format", " &6[🔥{killstreak}]");
                    format = format.replace("{killstreak}", String.valueOf(killstreak));
                    template = template + format;
                }
            }
        }

        return template;
    }

    private String getNameColor(Player player) {
        if (nametagConfig.getBoolean("format.name.health_color.enabled", false)) {
            double healthPercent = player.getHealth() / player.getMaxHealth();

            if (healthPercent > 0.75) {
                return nametagConfig.getString("format.name.health_color.high", "&a");
            } else if (healthPercent > 0.5) {
                return nametagConfig.getString("format.name.health_color.medium", "&e");
            } else if (healthPercent > 0.25) {
                return nametagConfig.getString("format.name.health_color.low", "&6");
            } else {
                return nametagConfig.getString("format.name.health_color.critical", "&c");
            }
        }

        PlayerData data = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
        if (nametagConfig.getBoolean("format.name.class_color.enabled", false) && data.hasClass()) {
            String className = data.getPlayerClass().toLowerCase();
            return nametagConfig.getString("format.name.class_color." + className, "&f");
        }

        return nametagConfig.getString("format.name.color", "&f");
    }

    private String getClassSymbol(PlayerData data) {
        if (!data.hasClass()) {
            return nametagConfig.getString("class_symbols.none", "&7?");
        }

        String className = data.getPlayerClass().toLowerCase();
        return nametagConfig.getString("class_symbols." + className, "?");
    }

    private String getLuckPermsPrefix(Player player) {
        if (luckPerms == null || !nametagConfig.getBoolean("format.prefix.use_luckperms", true)) {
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

    private String stripColors(String text) {
        return text.replaceAll("§[0-9a-fk-or]", "").replaceAll("&[0-9a-fk-or]", "");
    }

    private String colorize(String message) {
        return org.bukkit.ChatColor.translateAlternateColorCodes('&', message);
    }

    public void clearNametag(Player player) {
        Scoreboard scoreboard = player.getScoreboard();
        String teamName = "player_" + player.getName().substring(0, Math.min(12, player.getName().length()));
        Team team = scoreboard.getTeam(teamName);

        if (team != null) {
            team.unregister();
        }
    }
}
