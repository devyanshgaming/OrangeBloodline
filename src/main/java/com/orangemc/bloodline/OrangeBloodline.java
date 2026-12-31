
package com.orangemc.bloodline;

import com.orangemc.bloodline.commands.BloodlineCommand;
import com.orangemc.bloodline.core.BloodlineManager;
import com.orangemc.bloodline.quests.QuestManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class OrangeBloodline extends JavaPlugin {

    private static OrangeBloodline instance;

    private QuestManager questManager;
    private BloodlineManager bloodlineManager;

    @Override
    public void onEnable() {
        instance = this;

        saveDefaultConfig();

        getLogger().info("Starting OrangeBloodline...");

        // Initialize managers
        bloodlineManager = new BloodlineManager(this);
        questManager = new QuestManager(this);

        // Register quest events
        getServer().getPluginManager().registerEvents(
                questManager, this
        );

        // Register commands
        if (getCommand("bloodline") != null) {
            getCommand("bloodline").setExecutor(
                    new BloodlineCommand(this)
            );
        } else {
            getLogger().severe(
                    "Command 'bloodline' is missing from plugin.yml!"
            );
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        getLogger().info("Bloodline Manager initialized!");
        getLogger().info("Quest Manager initialized!");
        getLogger().info("OrangeBloodline enabled!");
    }

    @Override
    public void onDisable() {
        getLogger().info("OrangeBloodline disabled!");
    }

    public static OrangeBloodline getInstance() {
        return instance;
    }

    public QuestManager getQuestManager() {
        return questManager;
    }

    public BloodlineManager getBloodlineManager() {
        return bloodlineManager;
    }
}
