
package com.orangemc.bloodline;

import com.orangemc.bloodline.commands.BloodlineCommand;
import com.orangemc.bloodline.core.BloodlineManager;
import com.orangemc.bloodline.quests.GuardianAbilityManager;
import com.orangemc.bloodline.quests.GuardianManager;
import com.orangemc.bloodline.quests.QuestItemManager;
import com.orangemc.bloodline.quests.QuestManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class OrangeBloodline extends JavaPlugin {

    private static OrangeBloodline instance;

    private QuestManager questManager;
    private BloodlineManager bloodlineManager;
    private QuestItemManager questItemManager;
    private GuardianManager guardianManager;
    private GuardianAbilityManager guardianAbilityManager;

    @Override
    public void onEnable() {
        instance = this;

        saveDefaultConfig();
        getLogger().info("Starting OrangeBloodline...");

        bloodlineManager = new BloodlineManager(this);
        questItemManager = new QuestItemManager(this);
        questManager = new QuestManager(this);
        guardianManager = new GuardianManager(this);
        guardianAbilityManager = new GuardianAbilityManager(this);

        getServer().getPluginManager().registerEvents(questManager, this);
        getServer().getPluginManager().registerEvents(guardianManager, this);
        getServer().getPluginManager().registerEvents(guardianAbilityManager, this);

        if (getCommand("bloodline") == null) {
            getLogger().severe("Bloodline command missing from plugin.yml!");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        getCommand("bloodline").setExecutor(new BloodlineCommand(this));

        getLogger().info("Bloodline Manager initialized!");
        getLogger().info("Quest Item Manager initialized!");
        getLogger().info("Quest Manager initialized!");
        getLogger().info("Guardian Manager initialized!");
        getLogger().info("Guardian Ability Manager initialized!");
        getLogger().info("OrangeBloodline enabled!");
    }

    @Override
    public void onDisable() {

        if (guardianManager != null) {
            guardianManager.shutdown();
        }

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

    public QuestItemManager getQuestItemManager() {
        return questItemManager;
    }

    public GuardianManager getGuardianManager() {
        return guardianManager;
    }

    public GuardianAbilityManager getGuardianAbilityManager() {
        return guardianAbilityManager;
    }
}
