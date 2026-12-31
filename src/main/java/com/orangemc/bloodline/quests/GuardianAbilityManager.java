
package com.orangemc.bloodline.quests;

import com.orangemc.bloodline.OrangeBloodline;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.Sound;
import org.bukkit.Particle;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.Locale;

public final class GuardianAbilityManager implements Listener {

    private final OrangeBloodline plugin;
    private final NamespacedKey guardianKey;

    private final Map<UUID, Long> cooldowns = new HashMap<>();

    public GuardianAbilityManager(OrangeBloodline plugin) {
        this.plugin = plugin;
        this.guardianKey = new NamespacedKey(plugin, "guardian_type");

        Bukkit.getScheduler().runTaskTimer(
                plugin,
                this::runGuardianAttacks,
                20L,
                20L
        );
    }

    private void runGuardianAttacks() {

        if (!plugin.getConfig().getBoolean(
                "guardians.attacks.enabled", true)) {
            return;
        }

        long now = System.currentTimeMillis();

        long cooldownMs = plugin.getConfig().getLong(
                "guardians.attacks.cooldown-seconds",
                8
        ) * 1000L;

        double range = plugin.getConfig().getDouble(
                "guardians.attacks.range",
                12.0
        );

        removeInvalidGuardians();

        for (World world : Bukkit.getWorlds()) {

            for (Entity entity : world.getEntities()) {

                if (!(entity instanceof LivingEntity guardian)) continue;

                String guardianId = guardian.getPersistentDataContainer().get(
                        guardianKey,
                        PersistentDataType.STRING
                );

                if (guardianId == null) continue;

                UUID guardianUUID = guardian.getUniqueId();

                long lastAttack = cooldowns.getOrDefault(
                        guardianUUID,
                        0L
                );

                if (now - lastAttack < cooldownMs) continue;

                Player target = findTarget(guardian, range);

                if (target == null) continue;

                cooldowns.put(guardianUUID, now);

                switch (guardianId.toUpperCase(Locale.ROOT)) {
                    case "DRAGON" -> fireBurst(guardian);
                    case "SHADOW" -> shadowCurse(target);
                    case "THUNDER" -> thunderStrike(target);
                    default -> cooldowns.remove(guardianUUID);
                }
            }
        }
    }

    private void removeInvalidGuardians() {

        Iterator<UUID> iterator = cooldowns.keySet().iterator();

        while (iterator.hasNext()) {

            UUID uuid = iterator.next();
            Entity entity = Bukkit.getEntity(uuid);

            if (entity == null || !entity.isValid() || entity.isDead()) {
                iterator.remove();
            }
        }
    }

    private Player findTarget(LivingEntity guardian, double range) {

        Player nearest = null;
        double nearestDistance = range * range;

        for (Entity nearby : guardian.getNearbyEntities(
                range,
                range,
                range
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

        float power = (float) plugin.getConfig().getDouble(
                "guardians.attacks.dragon.explosion-power",
                2.0
        );

        boolean breakBlocks = plugin.getConfig().getBoolean(
                "guardians.attacks.dragon.break-blocks",
                false
        );

        guardian.getWorld().playSound(
                guardian.getLocation(),
                Sound.ENTITY_BLAZE_SHOOT,
                2.0f,
                0.7f
        );

        guardian.getWorld().spawnParticle(
                Particle.FLAME,
                guardian.getLocation(),
                50,
                2.0,
                1.0,
                2.0,
                0.1
        );

        guardian.getWorld().createExplosion(
                guardian.getLocation(),
                power,
                true,
                breakBlocks,
                guardian
        );

        for (Entity nearby : guardian.getNearbyEntities(5, 5, 5)) {

            if (nearby instanceof Player player) {
                player.setFireTicks(60);
                player.sendMessage(
                        "§6The Dragon Guardian unleashed Fire Burst!"
                );
            }
        }
    }

    private void shadowCurse(Player target) {

        int darknessDuration = plugin.getConfig().getInt(
                "guardians.attacks.shadow.darkness-duration",
                100
        );

        int witherDuration = plugin.getConfig().getInt(
                "guardians.attacks.shadow.wither-duration",
                60
        );

        target.getWorld().playSound(
                target.getLocation(),
                Sound.ENTITY_WITHER_HURT,
                1.5f,
                0.8f
        );

        target.getWorld().spawnParticle(
                Particle.PORTAL,
                target.getLocation(),
                60,
                1.0,
                1.0,
                1.0,
                0.2
        );

        target.addPotionEffect(new PotionEffect(
                PotionEffectType.DARKNESS,
                darknessDuration,
                0
        ));

        target.addPotionEffect(new PotionEffect(
                PotionEffectType.WITHER,
                witherDuration,
                0
        ));

        target.sendMessage(
                "§5The Shadow Guardian unleashed Shadow Curse!"
        );
    }

    private void thunderStrike(Player target) {

        double damage = plugin.getConfig().getDouble(
                "guardians.attacks.thunder.damage",
                5.0
        );

        target.getWorld().playSound(
                target.getLocation(),
                Sound.ENTITY_LIGHTNING_BOLT_THUNDER,
                2.0f,
                1.0f
        );

        target.getWorld().spawnParticle(
                Particle.ELECTRIC_SPARK,
                target.getLocation(),
                40,
                1.0,
                1.0,
                1.0,
                0.2
        );

        target.getWorld().strikeLightningEffect(
                target.getLocation()
        );

        target.damage(damage);

        target.sendMessage(
                "§bThe Thunder Guardian unleashed Thunder Strike!"
        );
    }

    @EventHandler
    public void onGuardianDeath(EntityDeathEvent event) {
        cooldowns.remove(event.getEntity().getUniqueId());
    }
}
