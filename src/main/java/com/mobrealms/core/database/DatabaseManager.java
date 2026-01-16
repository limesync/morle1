package com.mobrealms.core.database;

import com.mobrealms.core.MobRealmsCore;
import com.mobrealms.core.models.PlayerData;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public class DatabaseManager {

    private final MobRealmsCore plugin;
    private final File playerDataFolder;
    private final File locationsFile;

    public DatabaseManager(MobRealmsCore plugin) {
        this.plugin = plugin;
        this.playerDataFolder = new File(plugin.getDataFolder(), "playerdata");
        this.locationsFile = new File(plugin.getDataFolder(), "locations.yml");
    }

    public boolean connect() {
        try {
            if (!playerDataFolder.exists()) {
                playerDataFolder.mkdirs();
            }

            if (!locationsFile.exists()) {
                locationsFile.createNewFile();
            }

            plugin.getLogger().info("Successfully initialized file-based storage!");
            return true;
        } catch (Exception e) {
            plugin.getLogger().severe("Failed to initialize storage: " + e.getMessage());
            e.printStackTrace();
            return false;
        }
    }

    public void disconnect() {
        plugin.getLogger().info("Storage closed.");
    }

    public CompletableFuture<PlayerData> loadPlayerData(UUID uuid) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                File playerFile = new File(playerDataFolder, uuid.toString() + ".yml");

                if (!playerFile.exists()) {
                    return new PlayerData(uuid);
                }

                YamlConfiguration config = YamlConfiguration.loadConfiguration(playerFile);

                int level = config.getInt("level", 1);
                long xp = config.getLong("xp", 0);
                long coins = config.getLong("coins", 0);
                String playerClass = config.getString("class", null);
                String currentRealm = config.getString("current_realm", null);
                long lastKitClaim = config.getLong("last_kit_claim", 0);

                return new PlayerData(uuid, level, xp, coins, playerClass, currentRealm, lastKitClaim);
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to load player data for " + uuid + ": " + e.getMessage());
                return new PlayerData(uuid);
            }
        });
    }

    public CompletableFuture<Void> savePlayerData(PlayerData data) {
        return CompletableFuture.runAsync(() -> {
            try {
                File playerFile = new File(playerDataFolder, data.getUUID().toString() + ".yml");

                YamlConfiguration config = new YamlConfiguration();
                config.set("uuid", data.getUUID().toString());
                config.set("level", data.getLevel());
                config.set("xp", data.getXP());
                config.set("coins", data.getCoins());
                config.set("class", data.getPlayerClass());
                config.set("current_realm", data.getCurrentRealm());
                config.set("last_kit_claim", data.getLastKitClaim());

                config.save(playerFile);
                data.setDirty(false);
            } catch (IOException e) {
                plugin.getLogger().warning("Failed to save player data for " + data.getUUID() + ": " + e.getMessage());
            }
        });
    }

    public CompletableFuture<Void> saveLocation(String type, String realmName, Location location) {
        return CompletableFuture.runAsync(() -> {
            try {
                YamlConfiguration config = YamlConfiguration.loadConfiguration(locationsFile);

                String path = type;
                if (realmName != null) {
                    path = type + "." + realmName;
                }

                config.set(path + ".world", location.getWorld().getName());
                config.set(path + ".x", location.getX());
                config.set(path + ".y", location.getY());
                config.set(path + ".z", location.getZ());
                config.set(path + ".yaw", location.getYaw());
                config.set(path + ".pitch", location.getPitch());

                config.save(locationsFile);
            } catch (IOException e) {
                plugin.getLogger().warning("Failed to save location: " + e.getMessage());
            }
        });
    }

    public CompletableFuture<Location> loadLocation(String type, String realmName) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                YamlConfiguration config = YamlConfiguration.loadConfiguration(locationsFile);

                String path = type;
                if (realmName != null) {
                    path = type + "." + realmName;
                }

                if (!config.contains(path)) {
                    return null;
                }

                String worldName = config.getString(path + ".world");
                double x = config.getDouble(path + ".x");
                double y = config.getDouble(path + ".y");
                double z = config.getDouble(path + ".z");
                float yaw = (float) config.getDouble(path + ".yaw");
                float pitch = (float) config.getDouble(path + ".pitch");

                return new Location(plugin.getServer().getWorld(worldName), x, y, z, yaw, pitch);
            } catch (Exception e) {
                plugin.getLogger().warning("Failed to load location: " + e.getMessage());
                return null;
            }
        });
    }
}
