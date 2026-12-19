package com.oekodaddy.schutz;

import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.block.data.Ageable;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Platzhalter - wird vom Bauauftrag ersetzt. */
public final class PruefBloecke implements Listener {

    private final JavaPlugin plugin;
    private final Verstoesse verstoesse;
    private final Map<UUID, Deque<Long>> abbauten = new ConcurrentHashMap<>();
    private final Map<UUID, Deque<Long>> ernten = new ConcurrentHashMap<>();

    public PruefBloecke(JavaPlugin plugin, Verstoesse verstoesse) {
        this.plugin = plugin;
        this.verstoesse = verstoesse;
    }

    /**
     * Im Kreativmodus ist alles erlaubt, Zuschauer fassen nichts an, und
     * wer das Recht hat, wird ausgenommen - sonst meldet sich der Schutz
     * bei jedem Aufraeumen des Teams.
     */
    private boolean pruefen(Player p) {
        if (p.getGameMode() != GameMode.SURVIVAL) return false;
        if (p.hasPermission("oeko.schutz.ausnahme")) return false;
        return plugin.getConfig().getBoolean("aktiv", true);
    }

    private void reichweite(Player p, Block b, String was) {
        double max = plugin.getConfig().getDouble("reichweite-max", 6.0);
        // Von den Augen zur Blockmitte messen, nicht zur Ecke.
        double d = p.getEyeLocation().distance(b.getLocation().add(0.5, 0.5, 0.5));
        if (d > max) {
            verstoesse.melden(p, "reichweite",
                    was + " auf " + String.format("%.1f", d) + " Blöcke");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void aufAbbau(BlockBreakEvent e) {
        Player p = e.getPlayer();
        if (!pruefen(p)) return;
        reichweite(p, e.getBlock(), "Abbau");

        long jetzt = System.currentTimeMillis();
        Deque<Long> liste = abbauten.computeIfAbsent(
                p.getUniqueId(), k -> new ArrayDeque<>());
        liste.addLast(jetzt);
        while (!liste.isEmpty() && jetzt - liste.peekFirst() > 1000L) {
            liste.pollFirst();
        }
        int grenze = plugin.getConfig().getInt("nuker-je-sekunde", 8);
        if (liste.size() > grenze) {
            verstoesse.melden(p, "nuker", liste.size() + " Blöcke je Sekunde");
        }

        if (e.getBlock().getBlockData() instanceof Ageable) {
            erntetakt(p, jetzt);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void aufSetzen(BlockPlaceEvent e) {
        Player p = e.getPlayer();
        if (!pruefen(p)) return;
        reichweite(p, e.getBlock(), "Setzen");
    }

    /**
     * Sammelt die Abstaende zwischen den Ernten und prueft ihre Streuung.
     * Ein Mensch schwankt deutlich; ein Bot liegt bei fast null. Gemeldet
     * wird nur, wenn genug Proben da sind UND der Takt schnell ist -
     * langsames, gleichmaessiges Ernten ist kein Beweis fuer irgendwas.
     */
    private void erntetakt(Player p, long jetzt) {
        Deque<Long> liste = ernten.computeIfAbsent(
                p.getUniqueId(), k -> new ArrayDeque<>());
        liste.addLast(jetzt);
        int proben = plugin.getConfig().getInt("erntebot-proben", 12);
        while (liste.size() > proben) {
            liste.pollFirst();
        }
        if (liste.size() < proben) return;

        List<Long> werte = new ArrayList<>(liste);
        List<Long> abstaende = new ArrayList<>();
        for (int i = 1; i < werte.size(); i++) {
            abstaende.add(werte.get(i) - werte.get(i - 1));
        }
        double mittel = 0;
        for (long a : abstaende) mittel += a;
        mittel /= abstaende.size();

        long maxTakt = plugin.getConfig().getLong("erntebot-takt-ms", 1500L);
        if (mittel > maxTakt) return;      // gemuetlich geerntet, alles gut

        double summe = 0;
        for (long a : abstaende) summe += (a - mittel) * (a - mittel);
        double streuung = Math.sqrt(summe / abstaende.size());

        double grenze = plugin.getConfig().getDouble("erntebot-streuung-ms", 45.0);
        if (streuung < grenze) {
            verstoesse.melden(p, "erntebot", "Takt " + Math.round(mittel)
                    + " ms, Streuung " + Math.round(streuung) + " ms");
            liste.clear();   // sonst meldet jede weitere Ernte sofort wieder
        }
    }

    /** Beim Verlassen aufraeumen, damit die Listen nicht wachsen. */
    @EventHandler
    public void aufVerlassen(PlayerQuitEvent e) {
        abbauten.remove(e.getPlayer().getUniqueId());
        ernten.remove(e.getPlayer().getUniqueId());
    }
}
