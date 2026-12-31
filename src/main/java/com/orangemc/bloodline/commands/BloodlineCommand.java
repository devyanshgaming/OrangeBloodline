
package com.orangemc.bloodline.commands;

import com.orangemc.bloodline.OrangeBloodline;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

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
        if (!(sender instanceof Player player)) {
            sender.sendMessage("This command is for players only.");
            return true;
        }

        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sendHelp(player);
            return true;
        }

        switch (args[0].toLowerCase()) {

            case "quest" -> {
                if (args.length < 2) {
                    player.sendMessage(
                            ChatColor.RED
                            + "Usage: /bloodline quest <dragon|shadow|thunder|progress>"
                    );
                    return true;
                }

                if (args[1].equalsIgnoreCase("progress")) {
                    plugin.getQuestManager().showProgress(player);
                    return true;
                }

                String questId = args[1].toLowerCase();

                if (!questId.equals("dragon")
                        && !questId.equals("shadow")
                        && !questId.equals("thunder")) {
                    player.sendMessage(ChatColor.RED + "Unknown quest!");
                    return true;
                }

                boolean started = plugin.getQuestManager()
                        .startQuest(player, questId);

                if (!started) {
                    player.sendMessage(
                            ChatColor.RED + "Could not start that quest."
                    );
                }
                return true;
            }

            default -> {
                player.sendMessage(
                        ChatColor.RED
                        + "Unknown command. Use /bloodline help"
                );
                return true;
            }
        }
    }

    private void sendHelp(Player player) {
        player.sendMessage(ChatColor.GOLD + "===== OrangeBloodline =====");
        player.sendMessage(ChatColor.YELLOW
                + "/bloodline quest dragon");
        player.sendMessage(ChatColor.YELLOW
                + "/bloodline quest shadow");
        player.sendMessage(ChatColor.YELLOW
                + "/bloodline quest thunder");
        player.sendMessage(ChatColor.YELLOW
                + "/bloodline quest progress");
    }
}
