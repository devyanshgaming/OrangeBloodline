
package com.orangemc.bloodline.quests;

import com.orangemc.bloodline.OrangeBloodline;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class QuestManager implements Listener {

    private static final long ABANDON_COOLDOWN_MS =
            10 * 60 * 1000L;

    private final JavaPlugin plugin;
    private final YamlConfiguration quests;
    private final YamlConfiguration progress;
    private final File progressFile;

    private final Map<UUID, String> pendingAbandon = new HashMap<>();

    public QuestManager(JavaPlugin plugin) {
        this.plugin = plugin;

        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }

        File questFile = new File(
                plugin.getDataFolder(),
                "quests.yml"
        );

        if (!questFile.exists()) {
            plugin.saveResource("quests.yml", false);
        }

        quests = YamlConfiguration.loadConfiguration(questFile);

        progressFile = new File(
                plugin.getDataFolder(),
                "quest-progress.yml"
        );

        progress = YamlConfiguration.loadConfiguration(progressFile);
    }

    public boolean startQuest(Player player, String questId) {

        questId = questId.toLowerCase(Locale.ROOT);

        if (!quests.isConfigurationSection("quests." + questId)) {
            player.sendMessage("§cUnknown quest.");
            return false;
        }

        if (plugin instanceof OrangeBloodline main
                && main.getBloodlineManager().hasBloodline(player)) {
            player.sendMessage(
                    "§cYou already have a permanent bloodline!"
            );
            return false;
        }

        String path = playerPath(player);

        long cooldownUntil = progress.getLong(
                path + ".abandon-cooldown-until",
                0L
        );

        long remaining = cooldownUntil - System.currentTimeMillis();

        if (remaining > 0) {

            long totalSeconds = (remaining + 999) / 1000;
            long minutes = totalSeconds / 60;
            long seconds = totalSeconds % 60;

            player.sendMessage(
                    "§cYou must wait §e"
                            + minutes + "m " + seconds + "s"
                            + " §cbefore starting another quest."
            );

            return false;
        }

        if (cooldownUntil > 0) {
            progress.set(
                    path + ".abandon-cooldown-until",
                    null
            );
        }

        if (progress.contains(path + ".active-quest")) {
            player.sendMessage("§cYou already have an active quest.");
            return false;
        }

        pendingAbandon.remove(player.getUniqueId());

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
                String.valueOf(stage.get("type")))) {
            return;
        }

        String required = String.valueOf(stage.get("entity"));

        if (event.getEntityType().name().equalsIgnoreCase(required)) {
            addProgress(player, 1);
        }
    }

    @EventHandler
    public void onItemPickup(EntityPickupItemEvent event) {

        if (!(event.getEntity() instanceof Player player)) return;

        Map<?, ?> stage = getCurrentStage(player);

        if (stage == null) return;

        String type = String.valueOf(stage.get("type"));

        if (!"COLLECT".equalsIgnoreCase(type)
                && !"SPECIAL_ITEM".equalsIgnoreCase(type)) {
            return;
        }

        String requiredMaterial = String.valueOf(stage.get("material"));

        String requiredItem = String.valueOf(
                stage.containsKey("item-id")
                        ? stage.get("item-id")
                        : ""
        );

        if ("COLLECT".equalsIgnoreCase(type)) {

            if (!event.getItem().getItemStack().getType().name()
                    .equalsIgnoreCase(requiredMaterial)) {
                return;
            }
        }

        if ("SPECIAL_ITEM".equalsIgnoreCase(type)) {

            if (!(plugin instanceof OrangeBloodline main)) return;

            if (!main.getQuestItemManager().isQuestItem(
                    event.getItem().getItemStack(),
                    requiredItem
            )) {
                return;
            }
        }

        int before = countQuestItems(
                player,
                type,
                requiredMaterial,
                requiredItem
        );

        plugin.getServer().getScheduler().runTask(plugin, () -> {

            if (!player.isOnline()) return;

            int after = countQuestItems(
                    player,
                    type,
                    requiredMaterial,
                    requiredItem
            );

            int pickedUp = Math.max(0, after - before);

            if (pickedUp > 0) {
                addProgress(player, pickedUp);
            }
        });
    }

    private int countQuestItems(
            Player player,
            String type,
            String material,
            String itemId
    ) {

        int total = 0;

        for (ItemStack item : player.getInventory().getContents()) {

            if (item == null) continue;

            if ("COLLECT".equalsIgnoreCase(type)) {

                if (item.getType().name().equalsIgnoreCase(material)) {
                    total += item.getAmount();
                }

            } else if ("SPECIAL_ITEM".equalsIgnoreCase(type)) {

                if (plugin instanceof OrangeBloodline main
                        && main.getQuestItemManager().isQuestItem(
                                item,
                                itemId
                        )) {
                    total += item.getAmount();
                }
            }
        }

        return total;
    }

    private Map<?, ?> getCurrentStage(Player player) {

        String questId = getActiveQuest(player);

        if (questId == null) return null;

        List<?> stages = quests.getMapList(
                "quests." + questId + ".stages"
        );

        int index = progress.getInt(
                playerPath(player) + ".stage",
                0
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

        if (amount <= 0) return;

        Map<?, ?> stage = getCurrentStage(player);

        if (stage == null) return;

        String path = playerPath(player);

        int current = progress.getInt(path + ".amount", 0);

        int target;

        try {
            target = Integer.parseInt(
                    String.valueOf(stage.get("amount"))
            );
        } catch (NumberFormatException exception) {
            return;
        }

        current = Math.min(current + amount, target);

        progress.set(path + ".amount", current);

        player.sendMessage(
                "§eQuest Progress: §a"
                        + current
                        + "§7/§a"
                        + target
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
                        "§6All configured quest stages completed."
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

    public void showQuestInfo(Player player) {

        player.sendMessage("§6§l===== BLOODLINE QUESTS =====");

        String[] questIds = {"dragon", "shadow", "thunder"};

        for (String questId : questIds) {

            String basePath = "quests." + questId;

            if (!quests.isConfigurationSection(basePath)) {
                continue;
            }

            String displayName = quests.getString(
                    basePath + ".display-name",
                    questId.toUpperCase(Locale.ROOT)
            );

            String description = quests.getString(
                    basePath + ".description",
                    "No description available."
            );

            String reward = quests.getString(
                    basePath + ".reward.bloodline",
                    questId.toUpperCase(Locale.ROOT)
            );

            int masteryXP = quests.getInt(
                    basePath + ".reward.mastery-xp",
                    0
            );

            player.sendMessage("");

            player.sendMessage(
                    "§6§l" + displayName.replace('&', '§')
            );

            player.sendMessage(
                    "§7" + description.replace('&', '§')
            );

            player.sendMessage("§eObjectives:");

            List<Map<?, ?>> stages = quests.getMapList(
                    basePath + ".stages"
            );

            int objectiveNumber = 1;

            for (Map<?, ?> stage : stages) {

                Object stageDescription = stage.get("description");

                if (stageDescription == null) {
                    continue;
                }

                player.sendMessage(
                        "§7" + objectiveNumber + ". §f"
                                + String.valueOf(stageDescription)
                                        .replace('&', '§')
                );

                objectiveNumber++;
            }

            player.sendMessage(
                    "§eReward: §a" + reward.toUpperCase(Locale.ROOT)
                            + " Bloodline"
            );

            player.sendMessage(
                    "§eBonus: §a" + masteryXP + " Mastery XP"
            );
        }

        player.sendMessage("");

        player.sendMessage(
                "§7Start a trial using §e/bloodline quest <dragon|shadow|thunder>"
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

        player.sendMessage("§6Quest: §e" + questId);

        player.sendMessage(
                "§6Objective: §e" + stage.get("description")
        );

        if ("FINAL_CHALLENGE".equalsIgnoreCase(
                String.valueOf(stage.get("type")))) {

            player.sendMessage(
                    "§6Defeat the matching Guardian to finish!"
            );

            return;
        }

        int current = progress.getInt(
                playerPath(player) + ".amount",
                0
        );

        int target;

        try {
            target = Integer.parseInt(
                    String.valueOf(stage.get("amount"))
            );
        } catch (NumberFormatException exception) {
            return;
        }

        player.sendMessage(
                "§6Progress: §a" + current + "/" + target
        );
    }

    public boolean requestAbandonQuest(Player player) {

        if (plugin instanceof OrangeBloodline main
                && main.getBloodlineManager().hasBloodline(player)) {
            player.sendMessage(
                    "§cYou already own a permanent bloodline."
            );
            return false;
        }

        String activeQuest = getActiveQuest(player);

        if (activeQuest == null) {
            player.sendMessage(
                    "§cYou don't have an active quest to abandon."
            );
            return false;
        }

        pendingAbandon.put(player.getUniqueId(), activeQuest);

        player.sendMessage(
                "§cAre you sure you want to abandon §e"
                        + activeQuest + "§c?"
        );

        player.sendMessage(
                "§eConfirm with §6/bloodline abandon confirm"
        );

        player.sendMessage(
                "§7Your quest progress will be permanently lost."
        );

        return true;
    }

    public boolean confirmAbandonQuest(Player player) {

        UUID uuid = player.getUniqueId();
        String requestedQuest = pendingAbandon.remove(uuid);

        if (requestedQuest == null) {
            player.sendMessage(
                    "§cYou haven't requested to abandon a quest."
            );
            return false;
        }

        String activeQuest = getActiveQuest(player);

        if (activeQuest == null
                || !activeQuest.equalsIgnoreCase(requestedQuest)) {

            player.sendMessage(
                    "§cYour active quest has changed. Request confirmation again."
            );
            return false;
        }

        if (plugin instanceof OrangeBloodline main
                && main.getBloodlineManager().hasBloodline(player)) {

            player.sendMessage(
                    "§cYou already own a permanent bloodline."
            );

            return false;
        }

        String path = playerPath(player);

        progress.set(path + ".active-quest", null);
        progress.set(path + ".stage", null);
        progress.set(path + ".amount", null);

        progress.set(
                path + ".abandon-cooldown-until",
                System.currentTimeMillis() + ABANDON_COOLDOWN_MS
        );

        save();

        player.sendMessage(
                "§cYour quest §e" + activeQuest
                        + " §chas been abandoned."
        );

        player.sendMessage(
                "§eYou must wait 10 minutes before starting another quest."
        );

        return true;
    }

    public boolean isOnFinalChallenge(
            Player player,
            String guardianId
    ) {

        String activeQuest = getActiveQuest(player);

        if (activeQuest == null || guardianId == null) {
            return false;
        }

        if (!activeQuest.equalsIgnoreCase(guardianId)) {
            return false;
        }

        Map<?, ?> stage = getCurrentStage(player);

        return stage != null
                && "FINAL_CHALLENGE".equalsIgnoreCase(
                        String.valueOf(stage.get("type"))
                );
    }

    public boolean completeFinalChallenge(
            Player player,
            String guardianId
    ) {

        if (!isOnFinalChallenge(player, guardianId)) {

            player.sendMessage(
                    "§cThis Guardian does not match your active final challenge."
            );

            return false;
        }

        String activeQuest = getActiveQuest(player);

        if (activeQuest == null) return false;

        String rewardPath = "quests." + activeQuest + ".reward";

        String rewardBloodline = quests.getString(
                rewardPath + ".bloodline"
        );

        if (rewardBloodline == null
                || !rewardBloodline.equalsIgnoreCase(guardianId)) {

            player.sendMessage(
                    "§cInvalid bloodline reward configuration."
            );

            plugin.getLogger().severe(
                    "Invalid bloodline reward for quest: " + activeQuest
            );

            return false;
        }

        int masteryXP = Math.max(
                0,
                quests.getInt(rewardPath + ".mastery-xp", 0)
        );

        if (!(plugin instanceof OrangeBloodline main)) {
            return false;
        }

        if (!main.getBloodlineManager().unlock(
                player,
                rewardBloodline
        )) {

            player.sendMessage(
                    "§cCould not unlock this bloodline. You may already own one."
            );

            return false;
        }

        if (masteryXP > 0) {

            main.getBloodlineManager().addMasteryXP(
                    player,
                    masteryXP
            );
        }

        pendingAbandon.remove(player.getUniqueId());

        String path = playerPath(player);

        progress.set(path + ".active-quest", null);
        progress.set(path + ".stage", null);
        progress.set(path + ".amount", null);

        save();

        player.sendMessage(
                "§6Your " + rewardBloodline.toUpperCase(Locale.ROOT)
                        + " Bloodline has been unlocked!"
        );

        player.sendMessage(
                "§eReward: §a" + masteryXP + " Mastery XP"
        );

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
