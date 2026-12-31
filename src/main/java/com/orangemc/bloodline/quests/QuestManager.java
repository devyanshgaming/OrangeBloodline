
package com.orangemc.bloodline.quests;

import com.orangemc.bloodline.OrangeBloodline;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;

public final class QuestManager implements Listener {

    private final JavaPlugin plugin;
    private final YamlConfiguration quests;
    private final YamlConfiguration progress;
    private final File progressFile;

    public QuestManager(JavaPlugin plugin) {
        this.plugin = plugin;

        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }

        File questFile = new File(plugin.getDataFolder(), "quests.yml");

        if (!questFile.exists()) {
            plugin.saveResource("quests.yml", false);
        }

        quests = YamlConfiguration.loadConfiguration(questFile);

        progressFile = new File(
                plugin.getDataFolder(), "quest-progress.yml"
        );

        progress = YamlConfiguration.loadConfiguration(progressFile);
    }

    public boolean startQuest(Player player, String questId) {
        if (!quests.isConfigurationSection("quests." + questId)) {
            return false;
        }

        String path = playerPath(player);

        if (progress.contains(path + ".active-quest")) {
            player.sendMessage("§cYou already have an active quest.");
            return false;
        }

        progress.set(path + ".active-quest", questId);
        progress.set(path + ".stage", 0);
        progress.set(path + ".amount", 0);

        save();

        player.sendMessage("§aStarted quest: §e" + questId);
        sendCurrentStage(player);

        return true;
    }

    @EventHandler
    public void onMobKill(EntityDeathEvent event) {
        Player player = event.getEntity().getKiller();

        if (player == null) return;

        Map<?, ?> stage = getCurrentStage(player);

        if (stage == null) return;

        if (!"KILL".equalsIgnoreCase(
                String.valueOf(stage.get("type")))) return;

        String required = String.valueOf(stage.get("entity"));

        if (!event.getEntityType().name().equalsIgnoreCase(required)) {
            return;
        }

        addProgress(player, 1);
    }

    @EventHandler
    public void onItemPickup(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;

        Map<?, ?> stage = getCurrentStage(player);

        if (stage == null) return;

        String type = String.valueOf(stage.get("type"));
        String requiredItem = String.valueOf(
                stage.containsKey("item-id") ? stage.get("item-id") : ""
        );

        if ("SPECIAL_ITEM".equalsIgnoreCase(type)) {

            boolean correctItem = plugin instanceof OrangeBloodline main
                    && main.getQuestItemManager().isQuestItem(
                            event.getItem().getItemStack(),
                            requiredItem
                    );

            if (!correctItem) return;

            // Confirm the item actually entered the player's inventory.
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (!player.isOnline()) return;

                boolean hasItem = player.getInventory()
                        .all(org.bukkit.Material.AIR).isEmpty();

                // Search inventory for the exact custom quest item.
                hasItem = false;

                if (plugin instanceof OrangeBloodline main) {
                    for (org.bukkit.inventory.ItemStack item :
                            player.getInventory().getContents()) {

                        if (main.getQuestItemManager()
                                .isQuestItem(item, requiredItem)) {
                            hasItem = true;
                            break;
                        }
                    }
                }

                if (hasItem) {
                    addProgress(player, 1);
                }
            });

            return;
        }

        if (!"COLLECT".equalsIgnoreCase(type)) return;

        String requiredMaterial = String.valueOf(
                stage.get("material")
        );

        String actualMaterial = event.getItem()
                .getItemStack().getType().name();

        if (!actualMaterial.equalsIgnoreCase(requiredMaterial)) {
            return;
        }

        addProgress(
                player,
                event.getItem().getItemStack().getAmount()
        );
    }

    private Map<?, ?> getCurrentStage(Player player) {
        String questId = getActiveQuest(player);

        if (questId == null) return null;

        List<?> stages = quests.getMapList(
                "quests." + questId + ".stages"
        );

        int index = progress.getInt(
                playerPath(player) + ".stage", 0
        );

        if (index < 0 || index >= stages.size()) return null;

        Object stage = stages.get(index);

        return stage instanceof Map<?, ?> map ? map : null;
    }

    private String getActiveQuest(Player player) {
        return progress.getString(
                playerPath(player) + ".active-quest"
        );
    }

    private String playerPath(Player player) {
        return "players." + player.getUniqueId();
    }

    private void addProgress(Player player, int amount) {
        Map<?, ?> stage = getCurrentStage(player);

        if (stage == null) return;

        String path = playerPath(player);

        int current = progress.getInt(path + ".amount", 0);
        int target = Integer.parseInt(
                String.valueOf(stage.get("amount"))
        );

        current = Math.min(current + amount, target);
        progress.set(path + ".amount", current);

        player.sendMessage(
                "§eQuest Progress: §a" + current + "§7/§a" + target
        );

        if (current >= target) {
            progress.set(
                    path + ".stage",
                    progress.getInt(path + ".stage", 0) + 1
            );

            progress.set(path + ".amount", 0);

            player.sendMessage("§aQuest stage completed!");

            if (getCurrentStage(player) == null) {
                player.sendMessage(
                        "§6All configured stages completed. "
                        + "Complete the final challenge next."
                );
            } else {
                sendCurrentStage(player);
            }
        }

        save();
    }

    public void sendCurrentStage(Player player) {
        Map<?, ?> stage = getCurrentStage(player);

        if (stage == null) {
            player.sendMessage("§eNo active quest stage found.");
            return;
        }

        player.sendMessage(
                "§6Current Objective: §e" + stage.get("description")
        );
    }

    public void showProgress(Player player) {
        String questId = getActiveQuest(player);

        if (questId == null) {
            player.sendMessage("§cYou don't have an active quest.");
            return;
        }

        Map<?, ?> stage = getCurrentStage(player);

        if (stage == null) {
            player.sendMessage(
                    "§aAll configured quest stages completed."
            );
            return;
        }

        int current = progress.getInt(
                playerPath(player) + ".amount", 0
        );

        int target = Integer.parseInt(
                String.valueOf(stage.get("amount"))
        );

        player.sendMessage("§6Quest: §e" + questId);
        player.sendMessage(
                "§6Objective: §e" + stage.get("description")
        );
        player.sendMessage(
                "§6Progress: §a" + current + "/" + target
        );
    }

    public boolean completeFinalChallenge(Player player) {
        String questId = getActiveQuest(player);

        if (questId == null) return false;

        Map<?, ?> stage = getCurrentStage(player);

        if (stage == null || !"FINAL_CHALLENGE".equalsIgnoreCase(
                String.valueOf(stage.get("type")))) {
            player.sendMessage("§cYou are not at a final challenge.");
            return false;
        }

        String bloodline = switch (questId.toLowerCase()) {
            case "dragon" -> "DRAGON";
            case "shadow" -> "SHADOW";
            case "thunder" -> "THUNDER";
            default -> null;
        };

        if (bloodline == null) return false;

        if (!(plugin instanceof OrangeBloodline main)) return false;

        if (!main.getBloodlineManager().unlock(player, bloodline)) {
            player.sendMessage("§cCould not unlock this bloodline.");
            return false;
        }

        String path = playerPath(player);

        progress.set(path + ".active-quest", null);
        progress.set(path + ".stage", null);
        progress.set(path + ".amount", null);

        save();

        return true;
    }

    public void save() {
        try {
            progress.save(progressFile);
        } catch (IOException exception) {
            plugin.getLogger().severe(
                    "Failed to save quest progress: "
                            + exception.getMessage()
            );
        }
    }
}
