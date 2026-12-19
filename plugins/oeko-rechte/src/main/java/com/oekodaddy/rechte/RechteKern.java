package com.oekodaddy.rechte;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class RechteKern {

    /** Eine Gruppe. rechte bildet Knoten auf ja/nein ab. */
    public record Gruppe(String name, String erbtVon, String praefix, Map<String, Boolean> rechte) { }

    /** Was zu einem Spieler gespeichert ist. */
    public record SpielerDaten(String gruppe, Map<String, Boolean> rechte) { }

    private final JavaPlugin plugin;
    private final Map<String, Gruppe> gruppen = new ConcurrentHashMap<>();
    private final Map<UUID, SpielerDaten> spieler = new ConcurrentHashMap<>();
    private final Map<UUID, String> namen = new ConcurrentHashMap<>();
    private volatile boolean schmutzig = false;
    private volatile String standardGruppe = "standard";

    /**
     * Pfadtrenner fuer rechte.yml. NICHT der Punkt: Rechte-Knoten wie
     * "oeko.admin" enthalten selbst Punkte und wuerden sonst zu einer
     * Verschachtelung zerlegt.
     */
    private static final char TRENNER = '/';

    public RechteKern(JavaPlugin plugin) { this.plugin = plugin; }

    public void laden() {
        standardGruppe = plugin.getConfig().getString("standard-gruppe", standardGruppe).toLowerCase();
        File file = new File(plugin.getDataFolder(), "rechte.yml");
        if (file.exists()) {
            YamlConfiguration cfg = new YamlConfiguration();
            cfg.options().pathSeparator(TRENNER);
            try {
                cfg.load(file);
            } catch (Exception e) {
                plugin.getLogger().warning("rechte.yml liess sich nicht lesen: " + e.getMessage());
            }
            ConfigurationSection gruppenSec = cfg.getConfigurationSection("gruppen");
            if (gruppenSec != null) {
                for (String name : gruppenSec.getKeys(false)) {
                    try {
                        ConfigurationSection gruppeSec = gruppenSec.getConfigurationSection(name);
                        if (gruppeSec != null) {
                            String erbtVon = gruppeSec.getString("erbt");
                            String praefix = gruppeSec.getString("praefix", "");
                            Map<String, Boolean> rechte = rechteLesen(gruppeSec.getConfigurationSection("rechte"));
                            gruppen.put(name.toLowerCase(), new Gruppe(name, erbtVon, praefix, rechte));
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
            }
            ConfigurationSection spielerSec = cfg.getConfigurationSection("spieler");
            if (spielerSec != null) {
                for (String uuidStr : spielerSec.getKeys(false)) {
                    try {
                        UUID uuid = UUID.fromString(uuidStr);
                        ConfigurationSection spielerSec2 = spielerSec.getConfigurationSection(uuidStr);
                        if (spielerSec2 != null) {
                            String gruppe = spielerSec2.getString("gruppe", standardGruppe);
                            Map<String, Boolean> rechte = rechteLesen(spielerSec2.getConfigurationSection("rechte"));
                            spieler.put(uuid, new SpielerDaten(gruppe, rechte));
                            String name = spielerSec2.getString("name");
                            if (name != null) {
                                namen.put(uuid, name);
                            }
                        }
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
            }
        }
        if (gruppe(standardGruppe) == null) {
            gruppen.put(standardGruppe, new Gruppe(standardGruppe, null, "", new ConcurrentHashMap<>()));
            schmutzig = true;
        }
    }

    public void speichern() {
        if (!schmutzig) return;
        plugin.getDataFolder().mkdirs();
        File file = new File(plugin.getDataFolder(), "rechte.yml");
        YamlConfiguration cfg = new YamlConfiguration();
        cfg.options().pathSeparator(TRENNER);
        for (Gruppe gruppe : gruppen.values()) {
            ConfigurationSection gruppeSec = cfg.createSection("gruppen" + TRENNER + gruppe.name());
            if (gruppe.erbtVon() != null) {
                gruppeSec.set("erbt", gruppe.erbtVon());
            }
            gruppeSec.set("praefix", gruppe.praefix());
            ConfigurationSection rechteSec = gruppeSec.createSection("rechte");
            for (Map.Entry<String, Boolean> rechte : gruppe.rechte().entrySet()) {
                rechteSec.set(rechte.getKey(), rechte.getValue());
            }
        }
        for (Map.Entry<UUID, SpielerDaten> spielerEntry : spieler.entrySet()) {
            UUID uuid = spielerEntry.getKey();
            SpielerDaten spielerDaten = spielerEntry.getValue();
            ConfigurationSection spielerSec = cfg.createSection("spieler" + TRENNER + uuid.toString());
            spielerSec.set("gruppe", spielerDaten.gruppe());
            spielerSec.set("name", namen.getOrDefault(uuid, "Unbekannt"));
            ConfigurationSection rechteSec = spielerSec.createSection("rechte");
            for (Map.Entry<String, Boolean> rechte : spielerDaten.rechte().entrySet()) {
                rechteSec.set(rechte.getKey(), rechte.getValue());
            }
        }
        try {
            cfg.save(file);
            schmutzig = false;
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public Gruppe gruppe(String name) {
        return gruppen.get(name == null ? "" : name.toLowerCase());
    }

    public Collection<Gruppe> alleGruppen() {
        return gruppen.values();
    }

    public boolean gruppeAnlegen(String name) {
        if (gruppen.containsKey(name.toLowerCase())) return false;
        gruppen.put(name.toLowerCase(), new Gruppe(name, standardGruppe, "", new ConcurrentHashMap<>()));
        schmutzig = true;
        return true;
    }

    public boolean gruppeLoeschen(String name) {
        if (standardGruppe.equalsIgnoreCase(name)) return false;
        Gruppe gruppe = gruppe(name);
        if (gruppe == null) return false;
        gruppen.remove(name.toLowerCase());
        for (Map.Entry<String, Gruppe> entry : gruppen.entrySet()) {
            if (entry.getValue().erbtVon() != null && entry.getValue().erbtVon().equalsIgnoreCase(name)) {
                gruppen.put(entry.getKey(), new Gruppe(entry.getValue().name(), standardGruppe, entry.getValue().praefix(), entry.getValue().rechte()));
            }
        }
        for (Map.Entry<UUID, SpielerDaten> entry : spieler.entrySet()) {
            if (entry.getValue().gruppe().equalsIgnoreCase(name)) {
                spieler.put(entry.getKey(), new SpielerDaten(standardGruppe, entry.getValue().rechte()));
            }
        }
        schmutzig = true;
        return true;
    }

    public boolean setzeErbt(String gruppe, String elternGruppe) {
        if (gruppe.equalsIgnoreCase(elternGruppe)) return false;
        Gruppe g = gruppe(gruppe);
        if (g == null) return false;
        Set<String> erbtVon = new HashSet<>();
        String aktuelleGruppe = elternGruppe;
        int schutz = 0;
        while (aktuelleGruppe != null && schutz < 20) {
            if (aktuelleGruppe.equalsIgnoreCase(gruppe)) return false;
            erbtVon.add(aktuelleGruppe.toLowerCase());
            Gruppe aktuelle = gruppe(aktuelleGruppe);
            aktuelleGruppe = aktuelle == null ? null : aktuelle.erbtVon();
            schutz++;
        }
        gruppen.put(gruppe.toLowerCase(), new Gruppe(g.name(), elternGruppe, g.praefix(), g.rechte()));
        schmutzig = true;
        return true;
    }

    public boolean setzeRecht(String gruppe, String knoten, Boolean wert) {
        // Bukkit vergleicht Rechte immer klein geschrieben. Legen wir sie
        // anders ab, trifft ein spaeterer Entzug den Eintrag nicht mehr.
        knoten = knoten == null ? "" : knoten.toLowerCase(java.util.Locale.ROOT);
        Gruppe g = gruppe(gruppe);
        if (g == null) return false;
        Map<String, Boolean> rechte = new ConcurrentHashMap<>(g.rechte());
        if (wert == null) {
            rechte.remove(knoten);
        } else {
            rechte.put(knoten, wert);
        }
        gruppen.put(gruppe.toLowerCase(), new Gruppe(g.name(), g.erbtVon(), g.praefix(), rechte));
        schmutzig = true;
        return true;
    }

    public boolean setzePraefix(String gruppe, String praefix) {
        Gruppe g = gruppe(gruppe);
        if (g == null) return false;
        gruppen.put(gruppe.toLowerCase(), new Gruppe(g.name(), g.erbtVon(), praefix, g.rechte()));
        schmutzig = true;
        return true;
    }

    public String gruppeVon(UUID id) {
        SpielerDaten sd = spieler.get(id);
        return sd == null ? standardGruppe : sd.gruppe();
    }

    public boolean setzeGruppe(UUID id, String name, String spielerName) {
        Gruppe g = gruppe(name);
        if (g == null) return false;
        spieler.put(id, new SpielerDaten(name, spieler.getOrDefault(id, new SpielerDaten(standardGruppe, new ConcurrentHashMap<>())).rechte()));
        namen.put(id, spielerName);
        schmutzig = true;
        return true;
    }

    public void setzeSpielerRecht(UUID id, String knoten, Boolean wert) {
        // Bukkit vergleicht Rechte immer klein geschrieben. Legen wir sie
        // anders ab, trifft ein spaeterer Entzug den Eintrag nicht mehr.
        knoten = knoten == null ? "" : knoten.toLowerCase(java.util.Locale.ROOT);
        SpielerDaten sd = spieler.get(id);
        if (sd == null) {
            spieler.put(id, new SpielerDaten(standardGruppe, new ConcurrentHashMap<>()));
            sd = spieler.get(id);
        }
        Map<String, Boolean> rechte = new ConcurrentHashMap<>(sd.rechte());
        if (wert == null) {
            rechte.remove(knoten);
        } else {
            rechte.put(knoten, wert);
        }
        spieler.put(id, new SpielerDaten(sd.gruppe(), rechte));
        schmutzig = true;
    }

    public String praefixVon(UUID id) {
        Gruppe g = gruppe(gruppeVon(id));
        return g == null ? "" : g.praefix();
    }

    /**
     * Rechnet alle Rechte eines Spielers zusammen: erst die Kette der
     * Gruppen von oben nach unten, dann seine eigenen Eintraege - die
     * stechen alles. Eine abgeleitete Gruppe kann ein geerbtes Recht
     * also wieder abschalten.
     */
    public Map<String, Boolean> berechne(UUID id) {
        Map<String, Boolean> aus = new LinkedHashMap<>();
        List<Gruppe> kette = new ArrayList<>();
        Gruppe g = gruppe(gruppeVon(id));
        int schutz = 0;
        while (g != null && schutz < 20) {
            kette.add(0, g);
            g = (g.erbtVon() == null || g.erbtVon().isEmpty()) ? null : gruppe(g.erbtVon());
            schutz++;
        }
        for (Gruppe k : kette) {
            aus.putAll(k.rechte());
        }
        SpielerDaten sd = spieler.get(id);
        if (sd != null) {
            aus.putAll(sd.rechte());
        }
        return aus;
    }

    public void merken(UUID id, String name) {
        namen.put(id, name);
        schmutzig = true;
    }

    public String nameVon(UUID id) {
        return namen.getOrDefault(id, "Unbekannt");
    }

    public Collection<UUID> alleSpieler() {
        return spieler.keySet();
    }

    /** Wie die Vorgabegruppe heisst. */
    public String standardGruppe() {
        return standardGruppe;
    }

    /**
     * Liest eine Rechte-Sektion ein. Alte Dateien haben "oeko.admin" als
     * Verschachtelung stehen; getKeys(true) findet solche Blaetter, und der
     * Trenner wird wieder zum Punkt gemacht. Dadurch reparieren sich
     * vorhandene Dateien beim ersten Start von selbst.
     */
    private Map<String, Boolean> rechteLesen(ConfigurationSection sec) {
        Map<String, Boolean> aus = new ConcurrentHashMap<>();
        if (sec == null) return aus;
        for (String pfad : sec.getKeys(true)) {
            Object wert = sec.get(pfad);
            if (!(wert instanceof Boolean)) continue;   // Zwischenstufen ueberspringen
            aus.put(pfad.replace(TRENNER, '.').toLowerCase(java.util.Locale.ROOT),
                    (Boolean) wert);
        }
        return aus;
    }
}
