
package com.orangemc.bloodline.quests;

import com.orangemc.bloodline.OrangeBloodline;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

public final class GuardianAbilityManager implements Listener {

    private final OrangeBloodline plugin;
    private final NamespacedKey guardianKey;

    private final Map<UUID, Long> cooldowns = new HashMap<>();

    private static final long COOLDOWN_MS = 8000;
    private static final double ATTACK_RANGE = 12.0;

    public GuardianAbilityManager(OrangeBloodline plugin) {
        this.plugin = plugin;
        this.guardianKey = new NamespacedKey(plugin, "guardian_type");

        Bukkit.getScheduler().runTaskTimer(plugin, this::runGuardianAttacks, 20L, 20L);
    }

    private void runGuardianAttacks() {
        long now = System.currentTimeMillis();

        Iterator<Map.Entry<UUID, Long>> iterator = cooldowns.entrySet().iterator();

        while (iterator.hasNext()) {
            Map.Entry<UUID, Long> entry = iterator.next();

            Entity entity = Bukkit.getEntity(entry.getKey());

            if (entity == null || !entity.isValid() || entity.isDead()) {
                iterator.remove();
            }
        }

        for (org.bukkit.World world : Bukkit.getWorlds()) {
            for (Entity entity : world.getEntities()) {
                if (!(entity instanceof LivingEntity guardian)) continue;

                String guardianId = guardian.getPersistentDataContainer().get(
                        guardianKey,
                        PersistentDataType.STRING
                );

                if (guardianId == null) continue;

                long lastAttack = cooldowns.getOrDefault(guardian.getUniqueId(), 0L);

                if (now - lastAttack < COOLDOWN_MS) continue;

                Player target = findTarget(guardian);

                if (target == null) continue;

                cooldowns.put(guardian.getUniqueId(), now);

                switch (guardianId.toUpperCase()) {
                    case "DRAGON" -> fireBurst(guardian);
                    case "SHADOW" -> shadowCurse(target);
                    case "THUNDER" -> thunderStrike(target);
                }
            }
        }
    }

    private Player findTarget(LivingEntity guardian) {
        Player nearest = null;
        double nearestDistance = ATTACK_RANGE * ATTACK_RANGE;

        for (Entity nearby : guardian.getNearbyEntities(
                ATTACK_RANGE,
                ATTACK_RANGE,
                ATTACK_RANGE
        )) {
            if (!(nearby instanceof Player player)) continue;
            if (player.isDead() || !player.isOnline()) continue;

            double distance = player.getLocation()
                    .distanceSquared(guardian.getLocation());

            if (distance < nearestDistance) {
                nearestDistance = distance;
                nearest = player;
            }
        }

        return nearest;
    }

    private void fireBurst(LivingEntity guardian) {
        guardian.getWorld().createExplosion(
                guardian.getLocation(),
                2.0F,
                true,
                false,
                guardian
        );

        for (Entity nearby : guardian.getNearbyEntities(5, 5, 5)) {
            if (nearby instanceof Player player) {
                player.setFireTicks(60);
            }
        }
    }

    private void shadowCurse(Player target) {
        target.addPotionEffect(new PotionEffect(
                PotionEffectType.DARKNESS,
                100,
                0
        ));

        target.addPotionEffect(new PotionEffect(
                PotionEffectType.WITHER,
                60,
                0
        ));

        target.sendMessage("§5The Shadow Guardian unleashed Shadow Curse!");
    }

    private void thunderStrike(Player target) {
        target.getWorld().strikeLightningEffect(target.getLocation());
        target.damage(5.0);

        target.sendMessage("§bThe Thunder Guardian unleashed Thunder Strike!");
    }

    @EventHandler
    public void onGuardianDeath(EntityDeathEvent event) {
        cooldowns.remove(event.getEntity().getUniqueId());
    }

    @EventHandler
    public void onGuardianDamaged(EntityDamageByEntityEvent event) {
        Entity damager = event.getDamager();

        if (damager instanceof Projectile projectile
                && projectile.getShooter() instanceof Player) {
            return;
        }
    }
}
