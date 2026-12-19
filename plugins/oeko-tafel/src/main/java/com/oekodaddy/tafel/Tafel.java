package com.oekodaddy.tafel;

import org.bukkit.Bukkit;
import org.bukkit.Statistic;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.ScoreboardManager;
import com.oekodaddy.api.Wirtschaft;
import java.util.ArrayList;
import java.util.List;

public final class Tafel {

    private final JavaPlugin plugin;
    private final Wirtschaft wirtschaft;

    public Tafel(JavaPlugin plugin, Wirtschaft wirtschaft) {
        this.plugin = plugin;
        this.wirtschaft = wirtschaft;
    }

    /**
     * Der Bereichsname zur Welt. Die Zuordnung steht in der
     * Konfiguration unter bereiche.<weltname>, damit sie sich ohne
     * neues Jar aendern laesst.
     */
    public String bereichVon(World w) {
        if (w == null) return "Spawn";
        String s = plugin.getConfig().getString("bereiche." + w.getName());
        if (s != null && !s.isEmpty()) return s;
        String n = w.getName().toLowerCase();
        if (n.contains("garten")) return "Garten";
        if (n.contains("stadt")) return "Stadt";
        if (n.contains("farm")) return "Farm";
        return "Spawn";
    }

    /**
     * Baut die Zeilen von oben nach unten. Minecraft zeichnet die
     * Seitenleiste nach Punktzahl absteigend, deshalb wird die Liste
     * spaeter rueckwaerts eingetragen.
     */
    private List<String> zeilen(Player p) {
        List<String> z = new ArrayList<>();
        z.add("§8▶ §bBereich");
        z.add("§f" + bereichVon(p.getWorld()));
        z.add("");
        z.add("§8▶ §bKontostand");
        double geld = wirtschaft == null ? 0.0 : wirtschaft.stand(p.getUniqueId());
        z.add("§f" + (wirtschaft == null ? "0" : wirtschaft.formatieren(geld)));
        z.add(" ");
        z.add("§8▶ §bOnline");
        z.add("§f" + Bukkit.getOnlinePlayers().size() + "/" + Bukkit.getMaxPlayers());
        z.add("  ");
        z.add("§8▶ §bSpielzeit");
        long stunden = p.getStatistic(Statistic.PLAY_ONE_MINUTE) / 20L / 3600L;
        z.add("§f" + stunden + (stunden == 1 ? " Stunde" : " Stunden"));
        z.add("   ");
        z.add("§8▶ §bAdresse");
        z.add("§f" + plugin.getConfig().getString("adresse", "mc.oekodaddy.com"));
        return z;
    }

    /**
     * Schreibt die Leiste fuer einen Spieler. Es wird jedes Mal eine
     * neue Anzeigetafel gebaut - das ist einfacher als einzelne
     * Zeilen zu pflegen und bei fuenfzehn Zeilen guenstig genug.
     */
    public void zeichnen(Player p) {
        ScoreboardManager m = Bukkit.getScoreboardManager();
        if (m == null) return;
        Scoreboard b = m.getNewScoreboard();
        Objective o = b.registerNewObjective("oeko", Criteria.DUMMY,
                net.kyori.adventure.text.Component.text("§6§lÖKODADDY"));
        o.setDisplaySlot(DisplaySlot.SIDEBAR);
        // Ohne das stuende rechts neben jeder Zeile ihre Punktzahl.
        o.numberFormat(io.papermc.paper.scoreboard.numbers.NumberFormat.blank());
        List<String> z = zeilen(p);
        int punkt = z.size();
        for (String s : z) {
            // Gleiche Texte wuerden einander ueberschreiben, deshalb
            // sind die Leerzeilen unterschiedlich lang.
            o.getScore(s).setScore(punkt);
            punkt--;
        }
        p.setScoreboard(b);
    }

    /** Nimmt die Leiste wieder weg. */
    public void weg(Player p) {
        ScoreboardManager m = Bukkit.getScoreboardManager();
        if (m != null) p.setScoreboard(m.getNewScoreboard());
    }

    /** Frischt alle auf - wird im Takt gerufen. */
    public void takt() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            zeichnen(p);
        }
    }
}
