
package com.orangemc.bloodline;

import org.bukkit.plugin.java.JavaPlugin;

public final class OrangeBloodline extends JavaPlugin {

    private static OrangeBloodline instance;

    @Override
    public void onEnable() {
        instance = this;

        saveDefaultConfig();

        getLogger().info("--------------------------------");
        getLogger().info("       OrangeBloodline");
        getLogger().info("       Starting up...");
        getLogger().info("--------------------------------");

        getLogger().info("OrangeBloodline has been enabled!");
    }

    @Override
    public void onDisable() {
        getLogger().info("OrangeBloodline has been disabled!");
    }

    public static OrangeBloodline getInstance() {
        return instance;
    }
}
