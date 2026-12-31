
package com.orangemc.bloodline.quests;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

public final class QuestManager implements Listener {

    private final JavaPlugin plugin;
    private final YamlConfiguration quests;
    private final YamlConfiguration progress;
    private final File progressFile;

    public QuestManager(JavaPlugin plugin) {
        this.plugin = plugin;

        File questFile = new File(plugin.getDataFolder(), "quests.yml");

        if (!questFile.exists()) {
            plugin.saveResource("quests.yml", false);
        }

        this.quests = YamlConfiguration.loadConfiguration(questFile);

        this.progressFile = new File(
                plugin.getDataFolder(), "quest-progress.yml"
        );

        this.progress = YamlConfiguration.loadConfiguration(progressFile);
    }

    public boolean startQuest(Player player, String questId) {
        if (!quests.isConfigurationSection("quests." + questId)) {
            return false;
        }

        String path = "players." + player.getUniqueId();

        if (progress.contains(path + ".active-quest")) {
            player.sendMessage("§cYou already have an active quest.");
            return false;
        }

        progress.set(path + ".active-quest", questId);
        progress.set(path + ".stage", 0);
        progress.set(path + ".amount", 0);

        save();

        player.sendMessage("§aQuest started: §e" + questId);
        return true;
    }

    @EventHandler
    public void onMobKill(EntityDeathEvent event) {
        Player player = event.getEntity().getKiller();

        if (player == null) {
            return;
        }

        String questId = getActiveQuest(player);

        if (questId == null) {
            return;
        }

        ConfigurationSection stage = getCurrentStage(player, questId);

        if (stage == null || !"KILL".equalsIgnoreCase(
                stage.getString("type", ""))) {
            return;
        }

        String requiredEntity = stage.getString("entity", "");

        if (!event.getEntityType().name().equalsIgnoreCase(requiredEntity)) {
            return;
        }

        addProgress(player, stage.getInt("amount", 1));
    }

    @EventHandler
    public void onItemPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }

        String questId = getActiveQuest(player);

        if (questId == null) {
            return;
        }

        ConfigurationSection stage = getCurrentStage(player, questId);

        if (stage == null || !"COLLECT".equalsIgnoreCase(
                stage.getString("type", ""))) {
            return;
        }

        String requiredMaterial = stage.getString("material", "");

        if (!event.getItem().getItemStack().getType().name()
                .equalsIgnoreCase(requiredMaterial)) {
            return;
        }

        int target = stage.getInt("amount", 1);
        int collected = event.getItem().getItemStack().getAmount();

        addProgress(player, Math.min(collected, target));
    }

    private String getActiveQuest(Player player) {
        return progress.getString(
                "players." + player.getUniqueId() + ".active-quest"
        );
    }

    private ConfigurationSection getCurrentStage(
            Player player, String questId) {

        String playerPath = "players." + player.getUniqueId();
        int stageIndex = progress.getInt(playerPath + ".stage", 0);

        return quests.getConfigurationSection(
                "quests." + questId + ".stages." + stageIndex
        );
    }

    private void addProgress(Player player, int amount) {
        String path = "players." + player.getUniqueId();
        String questId = getActiveQuest(player);

        if (questId == null) {
            return;
        }

        ConfigurationSection stage = getCurrentStage(player, questId);

        if (stage == null) {
            return;
        }

        int current = progress.getInt(path + ".amount", 0);
        int target = stage.getInt("amount", 1);

        current = Math.min(current + amount, target);
        progress.set(path + ".amount", current);

        player.sendMessage(
                "§eQuest Progress: §a" + current + "§7/§a" + target
        );

        if (current >= target) {
            int nextStage = progress.getInt(path + ".stage", 0) + 1;

            progress.set(path + ".stage", nextStage);
            progress.set(path + ".amount", 0);

            player.sendMessage("§aQuest stage completed!");

            ConfigurationSection next = quests.getConfigurationSection(
                    "quests." + questId + ".stages." + nextStage
            );

            if (next == null) {
                player.sendMessage(
                        "§6All ordinary stages completed! "
                        + "The final challenge still needs to be completed."
                );
            }
        }

        save();
    }

    private void save() {
        try {
            progress.save(progressFile);
        } catch (IOException exception) {
            plugin.getLogger().severe(
                    "Could not save quest progress: "
                    + exception.getMessage()
            );
        }
    }
}
