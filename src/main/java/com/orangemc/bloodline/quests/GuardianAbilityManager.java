
package com.orangemc.bloodline.quests;

import com.orangemc.bloodline.OrangeBloodline;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class GuardianAbilityManager implements Listener {

    private final OrangeBloodline plugin;
    private final NamespacedKey guardianKey;

    private final Map<UUID, Long> cooldowns = new HashMap<>();

    private static final long COOLDOWN_MS = 6000;

    public GuardianAbilityManager(OrangeBloodline plugin) {
        this.plugin = plugin;
        this.guardianKey = new NamespacedKey(plugin, "guardian_type");
    }

    @EventHandler
    public void onGuardianHit(EntityDamageByEntityEvent event) {

        Entity guardian = event.getEntity();

        String guardianId = guardian.getPersistentDataContainer().get(
                guardianKey,
                PersistentDataType.STRING
        );

        if (guardianId == null) return;

        Player target = getAttackingPlayer(event.getDamager());

        if (target == null) return;

        UUID guardianUUID = guardian.getUniqueId();
        long now = System.currentTimeMillis();

        long lastUse = cooldowns.getOrDefault(guardianUUID, 0L);

        if (now - lastUse < COOLDOWN_MS) return;

        cooldowns.put(guardianUUID, now);

        switch (guardianId.toUpperCase(Locale.ROOT)) {
            case "DRAGON" -> fireBurst(guardian, target);
            case "SHADOW" -> shadowCurse(target);
            case "THUNDER" -> thunderStrike(target);
        }
    }

    private Player getAttackingPlayer(Entity damager) {

        if (damager instanceof Player player) {
            return player;
        }

        if (damager instanceof Projectile projectile
                && projectile.getShooter() instanceof Player player) {
            return player;
        }

        return null;
    }

    private void fireBurst(Entity guardian, Player target) {

        guardian.getWorld().playEffect(
                guardian.getLocation(),
                org.bukkit.Effect.MOBSPAWNER_FLAMES,
                1
        );

        for (Entity nearby : guardian.getNearbyEntities(5, 5, 5)) {
            if (!(nearby instanceof Player player)) continue;

            player.damage(4.0, guardian);
            player.setFireTicks(60);
        }

        target.sendMessage("§6The Dragon Guardian unleashed Fire Burst!");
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

        target.sendMessage("§5The Shadow Guardian cursed you!");
    }

    private void thunderStrike(Player target) {

        target.getWorld().strikeLightningEffect(target.getLocation());

        target.damage(5.0);

        target.sendMessage("§bThe Thunder Guardian struck you with lightning!");
    }
}
