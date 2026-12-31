
package com.orangemc.bloodline.quests;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;
import java.util.Locale;

public final class QuestItemManager {

    private final NamespacedKey itemKey;

    public QuestItemManager(JavaPlugin plugin) {
        this.itemKey = new NamespacedKey(plugin, "quest_item");
    }

    public ItemStack createItem(String id) {
        String normalized = id.toUpperCase(Locale.ROOT);

        Material material;
        String name;
        List<String> lore;

        switch (normalized) {
            case "DRAGON_HEART" -> {
                material = Material.FIRE_CHARGE;
                name = "§6Dragon Heart";
                lore = List.of(
                        "§7A heart filled with ancient fire.",
                        "§8Bloodline Quest Item",
                        "§6Quest: Dragon"
                );
            }

            case "SHADOW_FRAGMENT" -> {
                material = Material.AMETHYST_SHARD;
                name = "§5Shadow Fragment";
                lore = List.of(
                        "§7A fragment from the realm of darkness.",
                        "§8Bloodline Quest Item",
                        "§5Quest: Shadow"
                );
            }

            case "STORM_CORE" -> {
                material = Material.HEART_OF_THE_SEA;
                name = "§bStorm Core";
                lore = List.of(
                        "§7A core containing storm energy.",
                        "§8Bloodline Quest Item",
                        "§bQuest: Thunder"
                );
            }

            default -> {
                return null;
            }
        }

        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();

        if (meta == null) {
            return null;
        }

        meta.setDisplayName(name);
        meta.setLore(lore);

        meta.getPersistentDataContainer().set(
                itemKey,
                PersistentDataType.STRING,
                normalized
        );

        item.setItemMeta(meta);
        return item;
    }

    public boolean isQuestItem(ItemStack item, String id) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }

        String stored = item.getItemMeta()
                .getPersistentDataContainer()
                .get(itemKey, PersistentDataType.STRING);

        return stored != null
                && stored.equalsIgnoreCase(id);
    }
}
