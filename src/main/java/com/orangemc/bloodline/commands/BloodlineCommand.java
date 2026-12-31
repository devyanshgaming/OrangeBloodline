
package com.orangemc.bloodline.commands;

import com.orangemc.bloodline.OrangeBloodline;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class BloodlineCommand implements CommandExecutor {

    private final OrangeBloodline plugin;

    public BloodlineCommand(OrangeBloodline plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {

        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sendHelp(sender);
            return true;
        }

        if (args[0].equalsIgnoreCase("admin")) {
            return handleAdmin(sender, args);
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command is for players only.");
            return true;
        }

        if (args[0].equalsIgnoreCase("abandon")) {

            if (args.length == 1) {
                plugin.getQuestManager().requestAbandonQuest(player);
                return true;
            }

            if (args.length == 2
                    && args[1].equalsIgnoreCase("confirm")) {

                plugin.getQuestManager().confirmAbandonQuest(player);
                return true;
            }

            player.sendMessage(
                    "§cUsage: /bloodline abandon [confirm]"
            );

            return true;
        }

        if (args[0].equalsIgnoreCase("quest")) {

            if (args.length < 2) {
                player.sendMessage(
                        "§cUsage: /bloodline quest <dragon|shadow|thunder|progress|info>"
                );
                return true;
            }

            if (args[1].equalsIgnoreCase("progress")) {
                plugin.getQuestManager().showProgress(player);
                return true;
            }

            if (args[1].equalsIgnoreCase("info")) {
                plugin.getQuestManager().showQuestInfo(player);
                return true;
            }

            String questId = args[1].toLowerCase();

            if (!questId.equals("dragon")
                    && !questId.equals("shadow")
                    && !questId.equals("thunder")) {

                player.sendMessage("§cUnknown quest!");
                return true;
            }

            if (!plugin.getQuestManager().startQuest(player, questId)) {
                player.sendMessage("§cCould not start that quest.");
            }

            return true;
        }

        player.sendMessage(
                "§cUnknown command. Use /bloodline help"
        );

        return true;
    }

    private boolean handleAdmin(
            CommandSender sender,
            String[] args
    ) {

        if (!sender.hasPermission("orangebloodline.admin")) {
            sender.sendMessage("§cYou don't have permission.");
            return true;
        }

        if (args.length == 4
                && args[1].equalsIgnoreCase("giveitem")) {
            return giveQuestItem(sender, args[2], args[3]);
        }

        if (args.length == 3
                && args[1].equalsIgnoreCase("spawnguardian")) {

            if (!(sender instanceof Player player)) {
                sender.sendMessage(
                        "§cOnly an in-game player can spawn a guardian."
                );
                return true;
            }

            String guardianId = args[2].toUpperCase();

            if (!guardianId.equals("DRAGON")
                    && !guardianId.equals("SHADOW")
                    && !guardianId.equals("THUNDER")) {

                sender.sendMessage(
                        "§cValid guardians: dragon, shadow, thunder"
                );
                return true;
            }

            boolean spawned = plugin.getGuardianManager()
                    .spawnGuardian(player, guardianId);

            if (!spawned) {
                sender.sendMessage(
                        "§cCould not spawn that guardian."
                );
            }

            return true;
        }

        sender.sendMessage("§cAdmin commands:");
        sender.sendMessage(
                "§e/bloodline admin giveitem <player> <item>"
        );
        sender.sendMessage(
                "§e/bloodline admin spawnguardian <dragon|shadow|thunder>"
        );

        return true;
    }

    private boolean giveQuestItem(
            CommandSender sender,
            String playerName,
            String itemName
    ) {

        Player target = Bukkit.getPlayerExact(playerName);

        if (target == null) {
            sender.sendMessage("§cThat player is not online.");
            return true;
        }

        String itemId = switch (itemName.toLowerCase()) {
            case "dragon_heart" -> "DRAGON_HEART";
            case "shadow_fragment" -> "SHADOW_FRAGMENT";
            case "storm_core" -> "STORM_CORE";
            default -> null;
        };

        if (itemId == null) {
            sender.sendMessage(
                    "§cValid items: dragon_heart, shadow_fragment, storm_core"
            );
            return true;
        }

        ItemStack item = plugin.getQuestItemManager()
                .createItem(itemId);

        if (item == null) {
            sender.sendMessage(
                    "§cCould not create that item."
            );
            return true;
        }

        target.getInventory().addItem(item).values()
                .forEach(remaining ->
                        target.getWorld().dropItemNaturally(
                                target.getLocation(),
                                remaining
                        )
                );

        sender.sendMessage(
                "§aGave " + itemId + " to " + target.getName() + "."
        );

        target.sendMessage(
                "§6You received a special quest item!"
        );

        return true;
    }

    private void sendHelp(CommandSender sender) {

        sender.sendMessage(
                ChatColor.GOLD + "===== OrangeBloodline ====="
        );

        sender.sendMessage("§e/bloodline quest info");
        sender.sendMessage("§e/bloodline quest dragon");
        sender.sendMessage("§e/bloodline quest shadow");
        sender.sendMessage("§e/bloodline quest thunder");
        sender.sendMessage("§e/bloodline quest progress");
        sender.sendMessage("§e/bloodline abandon");
        sender.sendMessage("§e/bloodline abandon confirm");
        sender.sendMessage("§e/bloodline help");

        if (sender.hasPermission("orangebloodline.admin")) {

            sender.sendMessage(
                    "§c/bloodline admin giveitem <player> <item>"
            );

            sender.sendMessage(
                    "§c/bloodline admin spawnguardian <dragon|shadow|thunder>"
            );
        }
    }
}
