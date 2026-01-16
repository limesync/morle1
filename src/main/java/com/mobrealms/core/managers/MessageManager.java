package com.mobrealms.core.managers;

import com.mobrealms.core.MobRealmsCore;
import org.bukkit.ChatColor;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

public class MessageManager {

    private final MobRealmsCore plugin;
    private FileConfiguration messages;
    private String prefix;

    public MessageManager(MobRealmsCore plugin) {
        this.plugin = plugin;
        loadMessages();
    }

    private void loadMessages() {
        File messagesFile = new File(plugin.getDataFolder(), "messages.yml");
        if (!messagesFile.exists()) {
            plugin.saveResource("messages.yml", false);
        }
        messages = YamlConfiguration.loadConfiguration(messagesFile);
        prefix = colorize(messages.getString("prefix", "&8[&aMobRealms&8]&r"));
    }

    public String getMessage(String path) {
        String message = messages.getString(path, "&cMessage not found: " + path);
        return colorize(message);
    }

    public String getMessage(String path, Map<String, String> replacements) {
        String message = getMessage(path);
        for (Map.Entry<String, String> entry : replacements.entrySet()) {
            message = message.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        return message;
    }

    public void sendMessage(Player player, String path) {
        player.sendMessage(prefix + " " + getMessage(path));
    }

    public void sendMessage(Player player, String path, Map<String, String> replacements) {
        player.sendMessage(prefix + " " + getMessage(path, replacements));
    }

    public void sendMessageWithoutPrefix(Player player, String path) {
        player.sendMessage(getMessage(path));
    }

    public void sendMessageWithoutPrefix(Player player, String path, Map<String, String> replacements) {
        player.sendMessage(getMessage(path, replacements));
    }

    public String getPrefix() {
        return prefix;
    }

    public java.util.List<String> getLoreList(String path) {
        java.util.List<String> lore = messages.getStringList(path);
        java.util.List<String> colorizedLore = new java.util.ArrayList<>();
        for (String line : lore) {
            colorizedLore.add(colorize(line));
        }
        return colorizedLore;
    }

    private String colorize(String message) {
        return ChatColor.translateAlternateColorCodes('&', message);
    }

    public void reload() {
        loadMessages();
    }
}
