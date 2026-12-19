package com.oekodaddy.schutz;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Platzhalter - wird vom Bauauftrag ersetzt. */
public final class Verstoesse {

    private final JavaPlugin plugin;

    // Spieler -> Pruefung -> Punkte
    private final Map<UUID, Map<String, Integer>> punkte = new ConcurrentHashMap<>();
    // Wann zuletzt gemeldet - fuer die Alarmbremse
    private final Map<UUID, Long> letzterAlarm = new ConcurrentHashMap<>();

    public Verstoesse(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Bucht einen Treffer und gibt den neuen Stand zurueck. Ab der in der
     * Konfiguration eingestellten Schwelle wird das Team benachrichtigt,
     * hoechstens aber einmal je Abkuehlzeit - sonst flutet ein ruckelnder
     * Spieler den Chat.
     */
    public int melden(Player p, String pruefung, String einzelheit) {
        Map<String, Integer> meins = punkte.computeIfAbsent(
                p.getUniqueId(), k -> new ConcurrentHashMap<>());
        int neu = meins.merge(pruefung, 1, Integer::sum);

        int schwelle = plugin.getConfig().getInt("schwelle." + pruefung,
                       plugin.getConfig().getInt("schwelle.standard", 8));
        if (neu < schwelle) return neu;

        long jetzt = System.currentTimeMillis();
        long bremse = plugin.getConfig().getLong("alarm-abkuehlung-sekunden", 20L) * 1000L;
        Long zuletzt = letzterAlarm.get(p.getUniqueId());
        if (zuletzt != null && jetzt - zuletzt < bremse) return neu;
        letzterAlarm.put(p.getUniqueId(), jetzt);

        String text = "§c[Schutz] §f" + p.getName() + "§7: §e"
                    + pruefung + " §7(" + neu + " Punkte) §8" + einzelheit;
        plugin.getLogger().warning(p.getName() + " " + pruefung + " " + neu
                                   + " " + einzelheit);
        for (Player t : Bukkit.getOnlinePlayers()) {
            if (t.hasPermission("oeko.schutz.melden")) {
                t.sendMessage(text);
            }
        }
        return neu;
    }

    public int punkte(Player p, String pruefung) {
        Map<String, Integer> meins = punkte.get(p.getUniqueId());
        return meins == null ? 0 : meins.getOrDefault(pruefung, 0);
    }

    /** Alle Pruefungen eines Spielers mit Stand groesser null. */
    public Map<String, Integer> uebersicht(UUID id) {
        Map<String, Integer> meins = punkte.get(id);
        if (meins == null) return new LinkedHashMap<>();
        Map<String, Integer> aus = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> e : meins.entrySet()) {
            if (e.getValue() > 0) aus.put(e.getKey(), e.getValue());
        }
        return aus;
    }

    public void zuruecksetzen(UUID id) {
        punkte.remove(id);
        letzterAlarm.remove(id);
    }

    /**
     * Wird regelmaessig gerufen und baut die Punkte wieder ab. Ohne das
     * wuerde sich ueber Stunden jede harmlose Unregelmaessigkeit zu einem
     * Alarm aufsummieren.
     */
    public void verfallen() {
        int ab = Math.max(1, plugin.getConfig().getInt("verfall-pro-takt", 1));
        for (Map<String, Integer> meins : punkte.values()) {
            for (Map.Entry<String, Integer> e : meins.entrySet()) {
                if (e.getValue() > 0) {
                    e.setValue(Math.max(0, e.getValue() - ab));
                }
            }
        }
    }

    /** Spieler, die gerade auffaellig sind. */
    public Set<UUID> auffaellige() {
        Set<UUID> aus = new LinkedHashSet<>();
        for (Map.Entry<UUID, Map<String, Integer>> e : punkte.entrySet()) {
            for (int v : e.getValue().values()) {
                if (v > 0) { aus.add(e.getKey()); break; }
            }
        }
        return aus;
    }
}
