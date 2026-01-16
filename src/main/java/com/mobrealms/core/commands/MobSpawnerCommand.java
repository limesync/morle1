package com.mobrealms.core.commands;

import com.mobrealms.core.MobRealmsCore;
import com.mobrealms.core.gui.MobSpawnerGUI;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class MobSpawnerCommand implements CommandExecutor {

    private final MobRealmsCore plugin;
    private final MobSpawnerGUI mobSpawnerGUI;

    public MobSpawnerCommand(MobRealmsCore plugin) {
        this.plugin = plugin;
        this.mobSpawnerGUI = new MobSpawnerGUI(plugin);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(plugin.getMessageManager().getMessage("error.player_only"));
            return true;
        }

        Player player = (Player) sender;

        if (!player.hasPermission("mobrealms.mobspawner")) {
            player.sendMessage(plugin.getMessageManager().getMessage("command.no_permission"));
            return true;
        }

        mobSpawnerGUI.openMainMenu(player);
        return true;
    }
}
