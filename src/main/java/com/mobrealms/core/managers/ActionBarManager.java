package com.mobrealms.core.managers;

import com.mobrealms.core.MobRealmsCore;
import com.mobrealms.core.models.PlayerData;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;

public class ActionBarManager {

    private final MobRealmsCore plugin;
    private FileConfiguration actionbarConfig;
    private BukkitTask updateTask;
    private int currentLevelUpFrame = 0;

    public ActionBarManager(MobRealmsCore plugin) {
        this.plugin = plugin;
        loadConfig();
    }

    private void loadConfig() {
        File configFile = new File(plugin.getDataFolder(), "actionbar.yml");
        if (!configFile.exists()) {
            plugin.saveResource("actionbar.yml", false);
        }
        actionbarConfig = YamlConfiguration.loadConfiguration(configFile);
    }

    public void start() {
        if (!actionbarConfig.getBoolean("enabled", true)) {
            return;
        }

        int interval = actionbarConfig.getInt("update_interval", 20);

        updateTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                updateActionBar(player);
            }
        }, 0L, interval);
    }

    public void stop() {
        if (updateTask != null) {
            updateTask.cancel();
        }
    }

    private void updateActionBar(Player player) {
        PlayerData data = plugin.getPlayerDataManager().getPlayerData(player);
        if (data == null) return;

        if (!data.hasClass() && actionbarConfig.getBoolean("default.require_class", false)) {
            return;
        }

        String actionBar = getActionBarText(player, data);
        player.spigot().sendMessage(ChatMessageType.ACTION_BAR, TextComponent.fromLegacyText(colorize(actionBar)));
    }

    private String getActionBarText(Player player, PlayerData data) {
        int maxLevel = plugin.getConfigManager().getMaxLevel();

        if (actionbarConfig.getBoolean("combat.enabled", true) && plugin.getCombatLogManager().isInCombat(player)) {
            return getCombatActionBar(player, data);
        }

        if (actionbarConfig.getBoolean("killstreak.enabled", true)) {
            int killstreak = data.getCurrentKillstreak();
            int minimum = actionbarConfig.getInt("killstreak.minimum", 3);

            if (killstreak >= minimum) {
                if (actionbarConfig.getConfigurationSection("killstreak.milestones") != null) {
                    for (String key : actionbarConfig.getConfigurationSection("killstreak.milestones").getKeys(false)) {
                        int milestone = Integer.parseInt(key);
                        if (killstreak >= milestone) {
                            String format = actionbarConfig.getString("killstreak.milestones." + key + ".format");
                            if (format != null) {
                                return format.replace("{killstreak}", String.valueOf(killstreak));
                            }
                        }
                    }
                }

                String format = actionbarConfig.getString("killstreak.format", "&6🔥 Killstreak: &f{killstreak}");
                return format.replace("{killstreak}", String.valueOf(killstreak));
            }
        }

        if (data.getLevel() >= maxLevel) {
            String format = actionbarConfig.getString("default.format_max_level", "&f⚡ Level {level} &7(MAX) &8│ &6⛁ {coins} Coins");
            return replacePlaceholders(format, player, data);
        } else {
            long xpRequired = plugin.getLevelManager().getXPRequired(data.getLevel() + 1);
            double xpPercent = (double) data.getXP() / xpRequired;

            String format = actionbarConfig.getString("default.format", "&f⚡ Level {level} &8│ {xp_bar} &8│ &6⛁ {coins}");

            if (format.contains("{xp_bar}")) {
                String xpBar = createXPProgressBar(xpPercent);
                format = format.replace("{xp_bar}", xpBar);
            }

            return replacePlaceholders(format, player, data);
        }
    }

    private String getCombatActionBar(Player player, PlayerData data) {
        int remaining = plugin.getCombatLogManager().getRemainingCombatTime(player);
        String format = actionbarConfig.getString("combat.format", "&c⚔ Combat &8│ &f{combat_timer}s &8│ &7Health: {health_bar}");

        format = format.replace("{combat_timer}", String.valueOf(remaining));

        if (format.contains("{health_bar}") && actionbarConfig.getBoolean("combat.health_bar.enabled", true)) {
            double healthPercent = player.getHealth() / player.getMaxHealth();
            String healthBar = createHealthBar(healthPercent);
            format = format.replace("{health_bar}", healthBar);
        }

        return replacePlaceholders(format, player, data);
    }

    private String createXPProgressBar(double percent) {
        int length = actionbarConfig.getInt("progress_bar.length", 20);
        String filledChar = actionbarConfig.getString("progress_bar.filled_character", "█");
        String emptyChar = actionbarConfig.getString("progress_bar.empty_character", "░");
        String style = actionbarConfig.getString("progress_bar.style", "GRADIENT");

        String filledColor;
        String emptyColor = actionbarConfig.getString("progress_bar.empty_color", "&7");

        if ("GRADIENT".equals(style)) {
            if (percent >= 0.75) {
                filledColor = actionbarConfig.getString("progress_bar.gradient.start_color", "&a");
            } else if (percent >= 0.5) {
                filledColor = actionbarConfig.getString("progress_bar.gradient.mid_color", "&e");
            } else {
                filledColor = actionbarConfig.getString("progress_bar.gradient.end_color", "&c");
            }
        } else {
            filledColor = actionbarConfig.getString("progress_bar.filled_color", "&a");
        }

        String bar = createProgressBar(percent, length, filledChar.charAt(0), emptyChar.charAt(0), filledColor, emptyColor);

        if (actionbarConfig.getBoolean("progress_bar.show_percentage", true)) {
            String percentFormat = actionbarConfig.getString("progress_bar.percentage_format", " &7({xp_progress}%)");
            percentFormat = percentFormat.replace("{xp_progress}", String.format("%.0f", percent * 100));
            bar += percentFormat;
        }

        return bar;
    }

    private String createHealthBar(double percent) {
        int length = actionbarConfig.getInt("combat.health_bar.length", 10);
        String filledChar = actionbarConfig.getString("combat.health_bar.filled_character", "❤");
        String emptyChar = actionbarConfig.getString("combat.health_bar.empty_character", "♡");

        String filledColor;
        if (percent >= 0.75) {
            filledColor = actionbarConfig.getString("combat.health_bar.color_gradient.high", "&a");
        } else if (percent >= 0.5) {
            filledColor = actionbarConfig.getString("combat.health_bar.color_gradient.medium", "&e");
        } else if (percent >= 0.25) {
            filledColor = actionbarConfig.getString("combat.health_bar.color_gradient.low", "&6");
        } else {
            filledColor = actionbarConfig.getString("combat.health_bar.color_gradient.critical", "&c");
        }

        String emptyColor = "&7";

        return createProgressBar(percent, length, filledChar.charAt(0), emptyChar.charAt(0), filledColor, emptyColor);
    }

    private String createProgressBar(double percent, int bars, char fullChar, char emptyChar, String fullColor, String emptyColor) {
        int filled = (int) Math.round(bars * Math.min(1.0, Math.max(0.0, percent)));
        StringBuilder bar = new StringBuilder(fullColor);

        for (int i = 0; i < bars; i++) {
            if (i == filled) {
                bar.append(emptyColor);
            }
            bar.append(i < filled ? fullChar : emptyChar);
        }

        return bar.toString();
    }

    private String replacePlaceholders(String text, Player player, PlayerData data) {
        text = text.replace("{player}", player.getName());
        text = text.replace("{level}", String.valueOf(data.getLevel()));
        text = text.replace("{xp}", formatNumber(data.getXP()));

        long xpRequired = plugin.getLevelManager().getXPRequired(data.getLevel() + 1);
        text = text.replace("{xp_required}", formatNumber(xpRequired));

        double xpPercent = (double) data.getXP() / xpRequired * 100;
        text = text.replace("{xp_progress}", String.format("%.0f", xpPercent));

        text = text.replace("{coins}", formatNumber(data.getCoins()));
        text = text.replace("{total_coins}", formatNumber(data.getCoins()));
        text = text.replace("{kills}", formatNumber(data.getKills()));
        text = text.replace("{deaths}", String.valueOf(data.getDeaths()));

        double kdr = data.getDeaths() > 0 ? (double) data.getKills() / data.getDeaths() : data.getKills();
        text = text.replace("{kdr}", String.format("%.2f", kdr));

        String className = data.hasClass() ? capitalizeFirst(data.getPlayerClass()) : "None";
        text = text.replace("{class}", className);

        String realm = data.getCurrentRealm() != null ? capitalizeFirst(data.getCurrentRealm()) : "Lobby";
        text = text.replace("{realm}", realm);

        text = text.replace("{health}", String.format("%.1f", player.getHealth()));
        text = text.replace("{max_health}", String.format("%.1f", player.getMaxHealth()));
        text = text.replace("{health_percentage}", String.format("%.0f", (player.getHealth() / player.getMaxHealth()) * 100));

        return text;
    }

    private String formatNumber(long number) {
        if (number >= 1_000_000) {
            return String.format("%.1fM", number / 1_000_000.0);
        } else if (number >= 1_000) {
            return String.format("%.1fk", number / 1_000.0);
        }
        return String.valueOf(number);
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
