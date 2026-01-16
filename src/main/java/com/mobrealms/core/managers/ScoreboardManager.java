package com.mobrealms.core.managers;

import com.mobrealms.core.MobRealmsCore;
import com.mobrealms.core.models.PlayerData;
import net.luckperms.api.LuckPerms;
import net.luckperms.api.model.user.User;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.*;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ScoreboardManager {

    private final MobRealmsCore plugin;
    private final Map<UUID, Scoreboard> scoreboards;
    private FileConfiguration scoreboardConfig;
    private LuckPerms luckPerms;
    private int currentTitleFrame = 0;

    public ScoreboardManager(MobRealmsCore plugin) {
        this.plugin = plugin;
        this.scoreboards = new HashMap<>();
        loadConfig();
        try {
            this.luckPerms = Bukkit.getServicesManager().getRegistration(LuckPerms.class).getProvider();
        } catch (Exception e) {
            plugin.getLogger().info("LuckPerms not found - rank placeholders will not work");
        }
        startUpdateTask();
    }

    private void loadConfig() {
        File configFile = new File(plugin.getDataFolder(), "scoreboard.yml");
        if (!configFile.exists()) {
            plugin.saveResource("scoreboard.yml", false);
        }
        scoreboardConfig = YamlConfiguration.loadConfiguration(configFile);
    }

    public void createScoreboard(Player player) {
        if (!scoreboardConfig.getBoolean("enabled", true)) {
            return;
        }

        Scoreboard scoreboard = Bukkit.getScoreboardManager().getNewScoreboard();
        String title = getTitle();
        Objective objective = scoreboard.registerNewObjective("mobrealms", "dummy", colorize(title));
        objective.setDisplaySlot(DisplaySlot.SIDEBAR);

        PlayerData data = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());

        if (data != null) {
            updateScoreboardLines(objective, player, data);
        }

        player.setScoreboard(scoreboard);
        scoreboards.put(player.getUniqueId(), scoreboard);
    }

    private String getTitle() {
        boolean animated = scoreboardConfig.getBoolean("title.animated", false);

        if (animated) {
            List<String> frames = scoreboardConfig.getStringList("title.frames");
            if (!frames.isEmpty()) {
                return frames.get(currentTitleFrame % frames.size());
            }
        }

        return scoreboardConfig.getString("title.static", "&b&lMOBREALMS");
    }

    private void updateScoreboardLines(Objective objective, Player player, PlayerData data) {
        clearScoreboard(objective);

        int line = 15;
        boolean useTopBorder = scoreboardConfig.getBoolean("borders.use_top", true);
        boolean useBottomBorder = scoreboardConfig.getBoolean("borders.use_bottom", true);

        if (useTopBorder) {
            String topBorder = scoreboardConfig.getString("borders.top", "&7&m━━━━━━━━━━━━━━━━");
            objective.getScore(colorize(topBorder)).setScore(line--);
        }

        for (int i = 1; i <= 15; i++) {
            String path = "lines." + i;
            if (!scoreboardConfig.getBoolean(path + ".enabled", false)) {
                continue;
            }

            String text = scoreboardConfig.getString(path + ".text", "");
            text = replacePlaceholders(text, player, data);

            if (scoreboardConfig.getBoolean(path + ".show_progress_bar", false) && text.contains("{xp_progress}")) {
                long xpRequired = plugin.getLevelManager().getXPRequired(data.getLevel() + 1);
                double percent = (double) data.getXP() / xpRequired;

                int barLength = scoreboardConfig.getInt(path + ".progress_bar.length", 10);
                String filledChar = scoreboardConfig.getString(path + ".progress_bar.filled_char", "█");
                String emptyChar = scoreboardConfig.getString(path + ".progress_bar.empty_char", "░");
                String filledColor = scoreboardConfig.getString(path + ".progress_bar.filled_color", "&a");
                String emptyColor = scoreboardConfig.getString(path + ".progress_bar.empty_color", "&7");

                String progressBar = createProgressBar(percent, barLength, filledChar.charAt(0), emptyChar.charAt(0), filledColor, emptyColor);
                text = text.replace("{xp_progress}", progressBar);
            }

            objective.getScore(colorize(text)).setScore(line--);
        }

        if (scoreboardConfig.getBoolean("combat.enabled", true) && plugin.getCombatLogManager().isInCombat(player)) {
            int remaining = plugin.getCombatLogManager().getRemainingCombatTime(player);
            String combatText = scoreboardConfig.getString("combat.text", "&c⚔ Combat: &f{combat_timer}s");
            combatText = combatText.replace("{combat_timer}", String.valueOf(remaining));
            objective.getScore(colorize(combatText)).setScore(line--);
        }

        if (useBottomBorder) {
            String bottomBorder = scoreboardConfig.getString("borders.bottom", "&7&m━━━━━━━━━━━━━━━━");
            objective.getScore(colorize(bottomBorder)).setScore(line--);
        }
    }

    private String replacePlaceholders(String text, Player player, PlayerData data) {
        text = text.replace("{player}", player.getName());
        text = text.replace("{level}", String.valueOf(data.getLevel()));
        text = text.replace("{xp}", formatNumber(data.getXP()));

        long xpRequired = plugin.getLevelManager().getXPRequired(data.getLevel() + 1);
        text = text.replace("{xp_required}", formatNumber(xpRequired));

        double xpPercent = (double) data.getXP() / xpRequired * 100;
        text = text.replace("{xp_percentage}", String.format("%.1f", xpPercent));

        text = text.replace("{coins}", formatNumber(data.getCoins()));
        text = text.replace("{kills}", formatNumber(data.getKills()));
        text = text.replace("{deaths}", String.valueOf(data.getDeaths()));

        double kdr = data.getDeaths() > 0 ? (double) data.getKills() / data.getDeaths() : data.getKills();
        text = text.replace("{kdr}", String.format("%.2f", kdr));

        String className = data.hasClass() ? capitalizeFirst(data.getPlayerClass()) : "None";
        text = text.replace("{class}", className);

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

        return text;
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

    private String formatNumber(long number) {
        boolean useShortFormat = scoreboardConfig.getBoolean("number_format.use_short_format", true);
        if (!useShortFormat) {
            return String.valueOf(number);
        }

        int decimalPlaces = scoreboardConfig.getInt("number_format.decimal_places", 1);
        String format = "%." + decimalPlaces + "f";

        if (number >= 1000000) {
            return String.format(format + "M", number / 1000000.0);
        } else if (number >= 1000) {
            return String.format(format + "K", number / 1000.0);
        }
        return String.valueOf(number);
    }

    private void clearScoreboard(Objective objective) {
        for (String entry : objective.getScoreboard().getEntries()) {
            objective.getScoreboard().resetScores(entry);
        }
    }

    public void updateScoreboard(Player player) {
        Scoreboard scoreboard = scoreboards.get(player.getUniqueId());
        if (scoreboard == null) {
            createScoreboard(player);
            return;
        }

        PlayerData data = plugin.getPlayerDataManager().getPlayerData(player.getUniqueId());
        if (data == null) {
            return;
        }

        Objective objective = scoreboard.getObjective("mobrealms");
        if (objective != null) {
            String title = getTitle();
            objective.setDisplayName(colorize(title));
            updateScoreboardLines(objective, player, data);
        }
    }

    public void removeScoreboard(Player player) {
        scoreboards.remove(player.getUniqueId());
    }

    private void startUpdateTask() {
        int updateInterval = scoreboardConfig.getInt("update_interval", 20);
        int animationSpeed = scoreboardConfig.getInt("title.animation_speed", 40);

        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : plugin.getServer().getOnlinePlayers()) {
                updateScoreboard(player);
            }
        }, 20L, updateInterval);

        if (scoreboardConfig.getBoolean("title.animated", false)) {
            plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
                currentTitleFrame++;
            }, animationSpeed, animationSpeed);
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
