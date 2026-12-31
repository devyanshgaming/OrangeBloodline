
package com.orangemc.bloodline.quests;

import com.orangemc.bloodline.OrangeBloodline;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.persistence.PersistentDataType;

import java.util.Locale;

public final class GuardianManager implements Listener {

    private final OrangeBloodline plugin;
    private final NamespacedKey guardianKey;

    public GuardianManager(OrangeBloodline plugin) {
        this.plugin = plugin;
        this.guardianKey = new NamespacedKey(plugin, "guardian_type");
    }

    public boolean spawnGuardian(Player player, String questId) {

        if (player == null || questId == null) {
            return false;
        }

        String id = questId.toUpperCase(Locale.ROOT);

        EntityType entityType;
        String guardianName;

        switch (id) {
            case "DRAGON" -> {
                entityType = EntityType.BLAZE;
                guardianName = "§6Dragon Guardian";
            }

            case "SHADOW" -> {
                entityType = EntityType.WITHER_SKELETON;
                guardianName = "§5Shadow Guardian";
            }

            case "THUNDER" -> {
                entityType = EntityType.ELDER_GUARDIAN;
                guardianName = "§bThunder Guardian";
            }

            default -> {
                return false;
            }
        }

        Location location = player.getLocation();

        Entity entity = player.getWorld().spawnEntity(
                location,
                entityType
        );

        entity.setCustomName(guardianName);
        entity.setCustomNameVisible(true);

        entity.getPersistentDataContainer().set(
                guardianKey,
                PersistentDataType.STRING,
                id
        );

        if (entity instanceof Mob mob) {

            mob.setRemoveWhenFarAway(false);

            AttributeInstance maxHealth =
                    mob.getAttribute(Attribute.MAX_HEALTH);

            if (maxHealth != null) {

                double bossHealth = switch (id) {
                    case "DRAGON" -> 200.0;
                    case "SHADOW" -> 160.0;
                    case "THUNDER" -> 180.0;
                    default -> 100.0;
                };

                maxHealth.setBaseValue(bossHealth);
                mob.setHealth(bossHealth);
            }
        }

        player.sendMessage(
                "§aYou have summoned the " + guardianName + "§a!"
        );

        plugin.getLogger().info(
                player.getName() + " summoned the " + id + " guardian."
        );

        return true;
    }

    @EventHandler
    public void onGuardianDeath(EntityDeathEvent event) {

        Entity entity = event.getEntity();

        String guardianId = entity.getPersistentDataContainer().get(
                guardianKey,
                PersistentDataType.STRING
        );

        if (guardianId == null) {
            return;
        }

        Player killer = entity.getKiller();

        if (killer == null) {
            return;
        }

        if (!plugin.getQuestManager().isOnFinalChallenge(
                killer,
                guardianId
        )) {
            killer.sendMessage(
                    "§cYou must complete the matching quest before defeating this guardian."
            );
            return;
        }

        boolean completed = plugin.getQuestManager()
                .completeFinalChallenge(killer, guardianId);

        if (completed) {
            killer.sendMessage(
                    "§6You defeated the " + guardianId + " Guardian!"
            );
        }
    }
}
