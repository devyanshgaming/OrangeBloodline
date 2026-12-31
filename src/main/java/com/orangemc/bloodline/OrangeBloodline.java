
package com.orangemc.bloodline;

import com.orangemc.bloodline.quests.QuestManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class OrangeBloodline extends JavaPlugin {

    private static OrangeBloodline instance;
    private QuestManager questManager;

    @Override
    public void onEnable() {
        instance = this;

        saveDefaultConfig();

        getLogger().info("Starting OrangeBloodline...");

        saveResource("quests.yml", false);
        questManager = new QuestManager(this);

        getServer().getPluginManager().registerEvents(
                questManager, this
        );

        getLogger().info("Quest Manager initialized!");
        getLogger().info("OrangeBloodline enabled successfully!");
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
}
