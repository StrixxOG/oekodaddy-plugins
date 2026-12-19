package com.oekodaddy.aufgaben;

import com.oekodaddy.api.Wirtschaft;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class Treue {

    /** Was wir je Spieler merken. */
    public record Stand(String letzterTag, int serie, int gesamt) { }

    private final JavaPlugin plugin;
    private final Wirtschaft wirtschaft;
    private final Map<UUID, Stand> staende = new ConcurrentHashMap<>();
    private volatile boolean schmutzig = false;

    public Treue(JavaPlugin plugin, Wirtschaft wirtschaft) {
        this.plugin = plugin;
        this.wirtschaft = wirtschaft;
    }

    private static String heute() { return LocalDate.now().toString(); }
    private static String gestern() { return LocalDate.now().minusDays(1).toString(); }

    public Stand stand(UUID spieler) {
        return staende.getOrDefault(spieler, new Stand("", 0, 0));
    }

    public boolean heuteSchonAbgeholt(UUID spieler) {
        return heute().equals(stand(spieler).letzterTag());
    }

    /**
     * Welche Serie es beim naechsten Abholen waere. Nach einer Luecke
     * faengt sie wieder bei eins an - deshalb wird hier gerechnet und
     * nicht einfach serie plus eins genommen.
     */
    public int naechsteSerie(UUID spieler) {
        Stand s = stand(spieler);
        if (heute().equals(s.letzterTag())) return s.serie();
        if (gestern().equals(s.letzterTag())) return s.serie() + 1;
        return 1;
    }

    /** Betrag fuer eine bestimmte Serienlaenge, Meilenstein eingerechnet. */
    public double betragFuer(int serie) {
        double grund = plugin.getConfig().getDouble("treue.grundbetrag", 250.0);
        double mehr = plugin.getConfig().getDouble("treue.je-tag-mehr", 50.0);
        double hoechst = plugin.getConfig().getDouble("treue.hoechstbetrag", 1000.0);
        double b = Math.min(hoechst, grund + mehr * (serie - 1));
        ConfigurationSection m = plugin.getConfig().getConfigurationSection("treue.meilensteine");
        if (m != null) {
            String k = String.valueOf(serie);
            if (m.contains(k)) b += m.getDouble(k);
        }
        return b;
    }

    public boolean istMeilenstein(int serie) {
        ConfigurationSection m = plugin.getConfig().getConfigurationSection("treue.meilensteine");
        return m != null && m.contains(String.valueOf(serie));
    }

    /**
     * Holt die Belohnung des Tages ab. Gibt die Serienlaenge zurueck,
     * oder 0, wenn heute schon abgeholt wurde.
     */
    public int abholen(Player p) {
        UUID id = p.getUniqueId();
        if (heuteSchonAbgeholt(id)) return 0;
        int serie = naechsteSerie(id);
        Stand alt = stand(id);
        // Erst vermerken, dann zahlen: faellt die Buchung aus, laesst
        // sich die Belohnung trotzdem nicht zweimal holen.
        staende.put(id, new Stand(heute(), serie, alt.gesamt() + 1));
        schmutzig = true;
        if (wirtschaft != null) {
            wirtschaft.gutschreiben(id, betragFuer(serie), "Treuebelohnung Tag " + serie);
        }
        return serie;
    }

    private File datei() { return new File(plugin.getDataFolder(), "treue.yml"); }

    public void speichern() {
        if (!schmutzig) return;
        plugin.getDataFolder().mkdirs();
        YamlConfiguration y = new YamlConfiguration();
        y.options().pathSeparator('/');
        for (Map.Entry<UUID, Stand> e : staende.entrySet()) {
            String w = "spieler/" + e.getKey();
            y.set(w + "/letzterTag", e.getValue().letzterTag());
            y.set(w + "/serie", e.getValue().serie());
            y.set(w + "/gesamt", e.getValue().gesamt());
        }
        try {
            y.save(datei());
            schmutzig = false;
        } catch (IOException ex) {
            plugin.getLogger().warning("treue.yml nicht schreibbar: " + ex.getMessage());
        }
    }

    public void laden() {
        staende.clear();
        File f = datei();
        if (!f.exists()) return;
        YamlConfiguration y = new YamlConfiguration();
        y.options().pathSeparator('/');
        try {
            y.load(f);
        } catch (Exception ex) {
            plugin.getLogger().warning("treue.yml nicht lesbar: " + ex.getMessage());
            return;
        }
        ConfigurationSection sp = y.getConfigurationSection("spieler");
        if (sp == null) return;
        for (String id : sp.getKeys(false)) {
            try {
                ConfigurationSection s = sp.getConfigurationSection(id);
                if (s == null) continue;
                staende.put(UUID.fromString(id), new Stand(
                        s.getString("letzterTag", ""),
                        s.getInt("serie", 0),
                        s.getInt("gesamt", 0)));
            } catch (Exception ex) {
                plugin.getLogger().warning("Treue " + id + ": " + ex.getMessage());
            }
        }
    }
}
