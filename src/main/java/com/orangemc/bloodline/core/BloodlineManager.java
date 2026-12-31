
package com.orangemc.bloodline.core;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class BloodlineManager {

    private final JavaPlugin plugin;
    private final File dataFile;
    private final YamlConfiguration data;

    private static final List<String> BLOODLINES =
            List.of("DRAGON", "SHADOW", "THUNDER");

    public BloodlineManager(JavaPlugin plugin) {
        this.plugin = plugin;

        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }

        dataFile = new File(plugin.getDataFolder(), "bloodline-data.yml");
        data = YamlConfiguration.loadConfiguration(dataFile);
    }

    public boolean unlock(Player player, String bloodline) {
        String id = normalize(bloodline);

        if (!BLOODLINES.contains(id)) {
            return false;
        }

        String path = playerPath(player);

        // A player can only have one permanent bloodline.
        if (data.contains(path + ".bloodline")) {
            return false;
        }

        data.set(path + ".bloodline", id);
        data.set(path + ".mastery", 1);
        data.set(path + ".mastery-xp", 0);

        save();

        player.sendMessage("§6Congratulations!");
        player.sendMessage("§eYou unlocked the §6" + id + " §eBloodline!");

        return true;
    }

    public String getBloodline(Player player) {
        return data.getString(playerPath(player) + ".bloodline");
    }

    public boolean hasBloodline(Player player) {
        return getBloodline(player) != null;
    }

    public int getMastery(Player player) {
        return data.getInt(playerPath(player) + ".mastery", 0);
    }

    public int getMasteryXP(Player player) {
        return data.getInt(playerPath(player) + ".mastery-xp", 0);
    }

    public boolean addMasteryXP(Player player, int amount) {
        if (amount <= 0 || !hasBloodline(player)) {
            return false;
        }

        String path = playerPath(player);
        int level = getMastery(player);
        int xp = getMasteryXP(player) + amount;

        while (xp >= 100 && level < 5) {
            xp -= 100;
            level++;

            player.sendMessage(
                    "§6Your Bloodline Mastery increased to level "
                            + level + "!"
            );
        }

        if (level >= 5) {
            xp = 0;
        }

        data.set(path + ".mastery", level);
        data.set(path + ".mastery-xp", xp);

        save();
        return true;
    }

    public boolean resetPlayer(Player player) {
        String path = playerPath(player);

        if (!data.contains(path)) {
            return false;
        }

        data.set(path, null);
        save();
        return true;
    }

    private String playerPath(Player player) {
        UUID uuid = player.getUniqueId();
        return "players." + uuid;
    }

    private String normalize(String bloodline) {
        return bloodline.toUpperCase(Locale.ROOT);
    }

    private void save() {
        try {
            data.save(dataFile);
        } catch (IOException exception) {
            plugin.getLogger().severe(
                    "Could not save bloodline data: "
                            + exception.getMessage()
            );
        }
    }
}
