package com.oekodaddy.api;

import org.bukkit.plugin.java.JavaPlugin;

/**
 * Traegerplugin fuer die gemeinsamen Schnittstellen.
 *
 * Es laeuft nur, damit alle Oekodaddy-Plugins dieselben Klassen aus
 * demselben Classloader sehen. Ohne das waere ein Wirtschaft-Interface
 * aus Plugin A nicht dasselbe wie aus Plugin B und die Dienstsuche
 * ueber den ServicesManager wuerde ins Leere laufen.
 */
public final class OekoAPI extends JavaPlugin {

    @Override
    public void onEnable() {
        getLogger().info("Schnittstellen bereit (Wirtschaft, Gruenkonto).");
    }
}
