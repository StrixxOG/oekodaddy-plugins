package com.oekodaddy.aufgaben;

import com.oekodaddy.api.Wirtschaft;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Platzhalter - wird vom Bauauftrag ersetzt. */
public final class Tagesaufgaben {

    /** Eine Aufgabenvorlage aus der Konfiguration. */
    public record Aufgabe(String id, String art, String text,
                          int ziel, double belohnung) { }

    /** Was ein Spieler heute vor sich hat. */
    public record Tagewerk(String datum, List<String> ids,
                           Map<String, Integer> stand,
                           Set<String> abgeholt) { }

    private final JavaPlugin plugin;
    private final Wirtschaft wirtschaft;
    private final Map<String, Aufgabe> vorrat = new LinkedHashMap<>();
    private final Map<UUID, Tagewerk> werke = new ConcurrentHashMap<>();
    private volatile boolean schmutzig = false;

    public Tagesaufgaben(JavaPlugin plugin, Wirtschaft wirtschaft) {
        this.plugin = plugin;
        this.wirtschaft = wirtschaft;
    }

    /** VORRAT AUS DER KONFIGURATION */
    public void vorratLesen() {
        vorrat.clear();
        ConfigurationSection sec = plugin.getConfig().getConfigurationSection("aufgaben");
        if (sec == null) return;
        for (String id : sec.getKeys(false)) {
            ConfigurationSection a = sec.getConfigurationSection(id);
            if (a == null) continue;
            vorrat.put(id, new Aufgabe(id,
                    a.getString("art", "ernten"),
                    a.getString("text", id),
                    Math.max(1, a.getInt("ziel", 10)),
                    a.getDouble("belohnung", 100.0)));
        }
        plugin.getLogger().info(vorrat.size() + " Aufgabenvorlagen geladen.");
    }

    /** DAS TAGEWERK */
    private static String heute() {
        return LocalDate.now().toString();     // z.B. 2026-10-24
    }

    /**
     * Die drei Aufgaben des Spielers fuer heute. Die Auswahl haengt an
     * Spieler UND Datum, nicht am Zufall des Augenblicks - sonst
     * wuerfelte jeder Serverneustart neue Aufgaben und niemand koennte
     * eine angefangene zu Ende bringen.
     */
    public List<Aufgabe> heutige(UUID spieler) {
        Tagewerk w = werke.get(spieler);
        if (w == null || !w.datum().equals(heute())) {
            w = wuerfeln(spieler);
            werke.put(spieler, w);
            schmutzig = true;
        }
        List<Aufgabe> aus = new ArrayList<>();
        for (String id : w.ids()) {
            Aufgabe a = vorrat.get(id);
            if (a != null) aus.add(a);
        }
        return aus;
    }

    private Tagewerk wuerfeln(UUID spieler) {
        List<String> alle = new ArrayList<>(vorrat.keySet());
        // Gleicher Spieler, gleicher Tag, gleiche Auswahl.
        Collections.shuffle(alle, new Random((spieler.hashCode() + "" + heute()).hashCode()));
        int wieviele = Math.min(plugin.getConfig().getInt("aufgaben-je-tag", 3), alle.size());
        return new Tagewerk(heute(),
                new ArrayList<>(alle.subList(0, wieviele)),
                new ConcurrentHashMap<>(),
                ConcurrentHashMap.newKeySet());
    }

    /** FORTSCHRITT */
    /**
     * Von aussen gerufen, wenn der Spieler etwas getan hat. Zaehlt bei
     * ALLEN heutigen Aufgaben mit passender Art mit.
     */
    public void fortschritt(UUID spieler, String art, int menge) {
        if (menge <= 0 || art == null) return;
        List<Aufgabe> heute = heutige(spieler);
        for (Aufgabe a : heute) {
            if (!a.art().equalsIgnoreCase(art)) continue;
            Tagewerk w = werke.get(spieler);
            if (w == null) continue;
            int vorher = w.stand().getOrDefault(a.id(), 0);
            if (vorher >= a.ziel()) continue;       // schon voll
            int nachher = Math.min(a.ziel(), vorher + menge);
            w.stand().put(a.id(), nachher);
            schmutzig = true;
            if (vorher < a.ziel() && nachher >= a.ziel()) {
                Player p = Bukkit.getPlayer(spieler);
                if (p != null) {
                    p.sendMessage("§a✔ Aufgabe geschafft: §f" + a.text()
                            + " §7– abholen mit §f/aufgaben");
                }
            }
        }
    }

    public int stand(UUID spieler, String id) {
        Tagewerk w = werke.get(spieler);
        return w == null ? 0 : w.stand().getOrDefault(id, 0);
    }

    public boolean abgeholt(UUID spieler, String id) {
        Tagewerk w = werke.get(spieler);
        return w != null && w.abgeholt().contains(id);
    }

    /** ABHOLEN */
    /** Zahlt aus, wenn fertig und noch nicht abgeholt. */
    public boolean abholen(Player p, String id) {
        Aufgabe a = vorrat.get(id);
        if (a == null) return false;
        heutige(p.getUniqueId());
        Tagewerk w = werke.get(p.getUniqueId());
        if (w == null || !w.ids().contains(id)) return false;
        if (w.abgeholt().contains(id)) return false;
        if (w.stand().getOrDefault(id, 0) < a.ziel()) return false;
        // Erst merken, dann zahlen: faellt die Buchung aus, ist die
        // Aufgabe trotzdem nicht doppelt abholbar.
        w.abgeholt().add(id);
        schmutzig = true;
        if (wirtschaft != null) {
            wirtschaft.gutschreiben(p.getUniqueId(), a.belohnung(), "Tagesaufgabe");
        }
        return true;
    }

    /** SPEICHERN UND LADEN */
    private File datei() {
        return new File(plugin.getDataFolder(), "tagewerk.yml");
    }

    public void speichern() {
        if (!schmutzig) return;
        plugin.getDataFolder().mkdirs();
        YamlConfiguration y = new YamlConfiguration();
        y.options().pathSeparator('/');
        for (Map.Entry<UUID, Tagewerk> e : werke.entrySet()) {
            String w = "spieler/" + e.getKey();
            Tagewerk t = e.getValue();
            y.set(w + "/datum", t.datum());
            y.set(w + "/ids", new ArrayList<>(t.ids()));
            y.set(w + "/abgeholt", new ArrayList<>(t.abgeholt()));
            for (Map.Entry<String, Integer> s : t.stand().entrySet()) {
                y.set(w + "/stand/" + s.getKey(), s.getValue());
            }
        }
        try {
            y.save(datei());
            schmutzig = false;
        } catch (IOException ex) {
            plugin.getLogger().warning("tagewerk.yml nicht schreibbar: " + ex.getMessage());
        }
    }

    public void laden() {
        werke.clear();
        File f = datei();
        if (!f.exists()) return;
        YamlConfiguration y = new YamlConfiguration();
        y.options().pathSeparator('/');
        try {
            y.load(f);
        } catch (Exception ex) {
            plugin.getLogger().warning("tagewerk.yml nicht lesbar: " + ex.getMessage());
            return;
        }
        ConfigurationSection sp = y.getConfigurationSection("spieler");
        if (sp == null) return;
        for (String id : sp.getKeys(false)) {
            try {
                ConfigurationSection s = sp.getConfigurationSection(id);
                if (s == null) continue;
                Map<String, Integer> stand = new ConcurrentHashMap<>();
                ConfigurationSection st = s.getConfigurationSection("stand");
                if (st != null) {
                    for (String k : st.getKeys(false)) stand.put(k, st.getInt(k));
                }
                Set<String> ab = ConcurrentHashMap.newKeySet();
                ab.addAll(s.getStringList("abgeholt"));
                werke.put(UUID.fromString(id), new Tagewerk(
                        s.getString("datum", ""),
                        new ArrayList<>(s.getStringList("ids")), stand, ab));
            } catch (Exception ex) {
                plugin.getLogger().warning("Tagewerk " + id + ": " + ex.getMessage());
            }
        }
    }
}
