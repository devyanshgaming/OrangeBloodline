
package com.orangemc.bloodline.quests;

import com.orangemc.bloodline.OrangeBloodline;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class GuardianManager implements Listener {

    private static final int MAX_ACTIVE_GUARDIANS = 3;

    private final OrangeBloodline plugin;
    private final NamespacedKey guardianKey;
    private final NamespacedKey guardianSpawnedAtKey;

    private final Map<UUID, BossBar> bossBars = new HashMap<>();
    private final BukkitTask maintenanceTask;

    public GuardianManager(OrangeBloodline plugin) {
        this.plugin = plugin;

        this.guardianKey = new NamespacedKey(plugin, "guardian_type");
        this.guardianSpawnedAtKey =
                new NamespacedKey(plugin, "guardian_spawned_at");

        this.maintenanceTask = Bukkit.getScheduler().runTaskTimer(
                plugin,
                this::maintainGuardians,
                20L,
                20L
        );
    }

    public boolean spawnGuardian(Player player, String questId) {

        if (player == null || questId == null) return false;

        String id = questId.toUpperCase(Locale.ROOT);

        EntityType entityType;
        String guardianName;
        double bossHealth;

        switch (id) {
            case "DRAGON" -> {
                entityType = EntityType.BLAZE;
                guardianName = "§6Dragon Guardian";
                bossHealth = 200.0;
            }
            case "SHADOW" -> {
                entityType = EntityType.WITHER_SKELETON;
                guardianName = "§5Shadow Guardian";
                bossHealth = 160.0;
            }
            case "THUNDER" -> {
                entityType = EntityType.ELDER_GUARDIAN;
                guardianName = "§bThunder Guardian";
                bossHealth = 180.0;
            }
            default -> {
                return false;
            }
        }

        int activeCount = 0;

        for (org.bukkit.World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {

                String existingId = entity.getPersistentDataContainer().get(
                        guardianKey,
                        PersistentDataType.STRING
                );

                if (existingId == null) continue;

                activeCount++;

                if (existingId.equalsIgnoreCase(id)) {
                    player.sendMessage(
                            "§cA " + id + " Guardian is already active!"
                    );
                    return false;
                }
            }
        }

        if (activeCount >= MAX_ACTIVE_GUARDIANS) {
            player.sendMessage(
                    "§cThe server already has the maximum of "
                            + MAX_ACTIVE_GUARDIANS + " active Guardians!"
            );
            return false;
        }

        Location spawnLocation = findSafeSpawnLocation(player);

        if (spawnLocation == null) {
            player.sendMessage(
                    "§cNo safe location found nearby. Move to an open area."
            );
            return false;
        }

        Entity entity = player.getWorld().spawnEntity(
                spawnLocation,
                entityType
        );

        entity.setCustomName(guardianName);
        entity.setCustomNameVisible(true);

        entity.getPersistentDataContainer().set(
                guardianKey,
                PersistentDataType.STRING,
                id
        );

        entity.getPersistentDataContainer().set(
                guardianSpawnedAtKey,
                PersistentDataType.LONG,
                System.currentTimeMillis()
        );

        if (entity instanceof Mob mob) {

            mob.setRemoveWhenFarAway(false);

            AttributeInstance maxHealth = mob.getAttribute(
                    Attribute.MAX_HEALTH
            );

            if (maxHealth != null) {
                maxHealth.setBaseValue(bossHealth);
                mob.setHealth(bossHealth);
            }
        }

        if (entity instanceof LivingEntity livingEntity) {
            createBossBar(livingEntity, id);
        }

        player.sendMessage("§aSummoned " + guardianName + "§a!");

        plugin.getLogger().info(
                player.getName() + " summoned the " + id + " guardian."
        );

        return true;
    }

    private void maintainGuardians() {

        long lifetimeMinutes = Math.max(
                1L,
                plugin.getConfig().getLong(
                        "guardians.lifetime-minutes",
                        15L
                )
        );

        long lifetimeMillis = lifetimeMinutes * 60_000L;
        long now = System.currentTimeMillis();

        for (org.bukkit.World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {

                String guardianId = entity.getPersistentDataContainer().get(
                        guardianKey,
                        PersistentDataType.STRING
                );

                if (guardianId == null) continue;

                Long spawnedAt = entity.getPersistentDataContainer().get(
                        guardianSpawnedAtKey,
                        PersistentDataType.LONG
                );

                // Give older Guardians a fresh lifetime.
                if (spawnedAt == null) {
                    entity.getPersistentDataContainer().set(
                            guardianSpawnedAtKey,
                            PersistentDataType.LONG,
                            now
                    );
                    continue;
                }

                if (now - spawnedAt >= lifetimeMillis) {

                    BossBar bossBar = bossBars.remove(
                            entity.getUniqueId()
                    );

                    if (bossBar != null) {
                        bossBar.removeAll();
                    }

                    entity.remove();

                    plugin.getLogger().info(
                            guardianId + " Guardian despawned after "
                                    + lifetimeMinutes + " minutes."
                    );

                    continue;
                }

                if (entity instanceof LivingEntity livingEntity) {
                    BossBar bossBar = bossBars.get(entity.getUniqueId());

                    if (bossBar != null) {
                        updateBossBar(livingEntity, bossBar);
                    }
                }
            }
        }

        // Remove boss bars belonging to entities that no longer exist.
        Iterator<Map.Entry<UUID, BossBar>> iterator =
                bossBars.entrySet().iterator();

        while (iterator.hasNext()) {
            Map.Entry<UUID, BossBar> entry = iterator.next();

            Entity entity = Bukkit.getEntity(entry.getKey());

            if (entity == null || !entity.isValid() || entity.isDead()) {
                entry.getValue().removeAll();
                iterator.remove();
            }
        }
    }

    private Location findSafeSpawnLocation(Player player) {

        Location base = player.getLocation();

        for (int radius = 3; radius <= 8; radius++) {

            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {

                    if (Math.abs(x) != radius && Math.abs(z) != radius) {
                        continue;
                    }

                    Location candidate = base.clone().add(x, 0, z);

                    int highestY = candidate.getWorld()
                            .getHighestBlockYAt(candidate);

                    candidate.setY(highestY + 1);
                    candidate.setYaw(base.getYaw());
                    candidate.setPitch(0);

                    if (!candidate.getBlock().isPassable()) continue;

                    if (!candidate.clone().add(0, 1, 0)
                            .getBlock().isPassable()) continue;

                    if (!candidate.clone().subtract(0, 1, 0)
                            .getBlock().getType().isSolid()) continue;

                    boolean occupied = false;

                    for (Entity nearby : candidate.getWorld()
                            .getNearbyEntities(candidate, 2, 2, 2)) {

                        if (nearby instanceof LivingEntity) {
                            occupied = true;
                            break;
                        }
                    }

                    if (!occupied) return candidate;
                }
            }
        }

        return null;
    }

    private void createBossBar(LivingEntity entity, String id) {

        String title = switch (id) {
            case "DRAGON" -> "§6Dragon Guardian";
            case "SHADOW" -> "§5Shadow Guardian";
            case "THUNDER" -> "§bThunder Guardian";
            default -> "§cGuardian";
        };

        BarColor color = switch (id) {
            case "DRAGON" -> BarColor.RED;
            case "SHADOW" -> BarColor.PURPLE;
            case "THUNDER" -> BarColor.BLUE;
            default -> BarColor.WHITE;
        };

        BossBar bossBar = Bukkit.createBossBar(
                title,
                color,
                BarStyle.SEGMENTED_10
        );

        bossBar.setVisible(true);
        bossBars.put(entity.getUniqueId(), bossBar);

        updateBossBar(entity, bossBar);
    }

    private void updateBossBar(
            LivingEntity entity,
            BossBar bossBar
    ) {

        AttributeInstance attribute = entity.getAttribute(
                Attribute.MAX_HEALTH
        );

        double maxHealth = attribute != null
                ? attribute.getValue()
                : entity.getHealth();

        double progress = Math.max(
                0.0,
                Math.min(1.0, entity.getHealth() / maxHealth)
        );

        bossBar.setProgress(progress);

        for (Player player : Bukkit.getOnlinePlayers()) {

            if (player.getWorld().equals(entity.getWorld())
                    && player.getLocation().distanceSquared(
                    entity.getLocation()) <= 64 * 64) {

                bossBar.addPlayer(player);

            } else {
                bossBar.removePlayer(player);
            }
        }
    }

    @EventHandler
    public void onGuardianDamage(EntityDamageEvent event) {

        Entity entity = event.getEntity();
        BossBar bossBar = bossBars.get(entity.getUniqueId());

        if (bossBar == null) return;
        if (!(entity instanceof LivingEntity livingEntity)) return;

        Bukkit.getScheduler().runTask(plugin, () -> {

            if (!livingEntity.isValid() || livingEntity.isDead()) return;

            updateBossBar(livingEntity, bossBar);
        });
    }

    @EventHandler
    public void onGuardianDeath(EntityDeathEvent event) {

        Entity entity = event.getEntity();

        String guardianId = entity.getPersistentDataContainer().get(
                guardianKey,
                PersistentDataType.STRING
        );

        if (guardianId == null) return;

        BossBar bossBar = bossBars.remove(entity.getUniqueId());

        if (bossBar != null) {
            bossBar.removeAll();
        }

        LivingEntity guardian = event.getEntity();
        Player killer = guardian.getKiller();

        if (killer == null) return;

        if (!plugin.getQuestManager().isOnFinalChallenge(
                killer, guardianId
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

    public void shutdown() {

        if (maintenanceTask != null) {
            maintenanceTask.cancel();
        }

        for (BossBar bossBar : bossBars.values()) {
            bossBar.removeAll();
        }

        bossBars.clear();
    }
}
