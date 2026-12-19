package com.oekodaddy.stadt;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import com.oekodaddy.api.Wirtschaft;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class Plotverkauf {

    /** Was die Hauptklasse beisteuern muss - mehr braucht es nicht. */
    public interface Stadt {
        /** Welches Grundstueck liegt hier - oder null. */
        OekoStadt.Plot plotAn(Location l);
        /** Besitzer wechseln, speichern, Besitzerschild auffrischen. */
        void uebertragen(OekoStadt.Plot plot, UUID neuerBesitzer);
    }

    /** Ein laufendes Angebot. bis = Zeitpunkt des Verfalls. */
    public record Angebot(int gx, int gz, UUID verkaeufer, double preis, long bis) { }

    private final JavaPlugin plugin;
    private final Stadt stadt;
    private final Wirtschaft wirtschaft;
    private final Map<UUID, Angebot> offen = new ConcurrentHashMap<>();
    private final Map<String, OekoStadt.Plot> gemerkt = new ConcurrentHashMap<>();

    public Plotverkauf(JavaPlugin plugin, Stadt stadt, Wirtschaft wirtschaft) {
        this.plugin = plugin;
        this.stadt = stadt;
        this.wirtschaft = wirtschaft;
    }

    private long frist() {
        return Math.max(30L, plugin.getConfig().getLong("angebot-sekunden", 120L)) * 1000L;
    }

    private static String schluessel(int gx, int gz) {
        return gx + ":" + gz;
    }

    /**
     * Der Besitzer bietet das Grundstueck an, auf dem er steht.
     * Gibt false zurueck, wenn etwas nicht stimmt - die Meldung geht
     * dann schon an den Spieler.
     */
    public boolean anbieten(Player verkaeufer, Player kaeufer, double preis) {
        if (kaeufer.getUniqueId().equals(verkaeufer.getUniqueId())) {
            verkaeufer.sendMessage("§cDir selbst kannst du nichts verkaufen.");
            return false;
        }
        if (preis < 0) {
            verkaeufer.sendMessage("§cDer Preis darf nicht unter null liegen.");
            return false;
        }
        OekoStadt.Plot plot = stadt.plotAn(verkaeufer.getLocation());
        if (plot == null || !plot.besitzer().equals(verkaeufer.getUniqueId())) {
            verkaeufer.sendMessage("§cStell dich auf dein eigenes Grundstück.");
            return false;
        }
        offen.put(kaeufer.getUniqueId(), new Angebot(plot.gx(), plot.gz(),
                verkaeufer.getUniqueId(), preis, System.currentTimeMillis() + frist()));
        gemerkt.put(schluessel(plot.gx(), plot.gz()), plot);
        String geld = wirtschaft == null ? String.valueOf(preis) : wirtschaft.formatieren(preis);
        verkaeufer.sendMessage("§aAngebot an §f" + kaeufer.getName()
                + "§a: Grundstück §f" + plot.gx() + ":" + plot.gz()
                + "§a für §6" + geld);
        kaeufer.sendMessage("§e" + verkaeufer.getName()
                + " §bietet dir Grundstück §f" + plot.gx() + ":" + plot.gz()
                + "§ für §6" + geld + "§ an.");
        kaeufer.sendMessage("§7Annehmen mit §f/stadt kaufen§7, ablehnen mit §f/stadt ablehnen§7.");
        return true;
    }

    /**
     * Nimmt ein vorliegendes Angebot an. Gibt false zurueck, wenn es
     * gar keines gab - dann soll der Aufrufer den gewoehnlichen Kauf
     * von der Stadt durchfuehren.
     */
    public boolean annehmen(Player kaeufer) {
        Angebot a = offen.get(kaeufer.getUniqueId());
        if (a == null) return false;
        if (System.currentTimeMillis() > a.bis()) {
            offen.remove(kaeufer.getUniqueId());
            kaeufer.sendMessage("§cDas Angebot ist abgelaufen.");
            return true;
        }
        OekoStadt.Plot ziel = findePlot(a);
        if (ziel == null || !ziel.besitzer().equals(a.verkaeufer())) {
            offen.remove(kaeufer.getUniqueId());
            kaeufer.sendMessage("§cDas Grundstück gehört dem Anbieter nicht mehr.");
            return true;
        }
        if (a.preis() > 0 && wirtschaft != null) {
            if (!wirtschaft.abbuchen(kaeufer.getUniqueId(), a.preis(), "Grundstück gekauft")) {
                kaeufer.sendMessage("§cDafür reichen deine Sprossen nicht.");
                return true;
            }
            wirtschaft.gutschreiben(a.verkaeufer(), a.preis(), "Grundstück verkauft");
        }
        offen.remove(kaeufer.getUniqueId());
        gemerkt.remove(schluessel(a.gx(), a.gz()));
        stadt.uebertragen(ziel, kaeufer.getUniqueId());
        String geld = wirtschaft == null ? String.valueOf(a.preis())
                                         : wirtschaft.formatieren(a.preis());
        kaeufer.sendMessage("§aGrundstück §f" + ziel.gx() + ":" + ziel.gz()
                + "§a gehört jetzt dir. §7Bezahlt: §6" + geld);
        Player v = Bukkit.getPlayer(a.verkaeufer());
        if (v != null) {
            v.sendMessage("§a" + kaeufer.getName() + " hat dein Grundstück gekauft. §7Erhalten: §6" + geld);
        }
        return true;
    }

    /** Holt das Grundstueck aus dem Angebot. */
    private OekoStadt.Plot findePlot(Angebot a) {
        return gemerkt.get(schluessel(a.gx(), a.gz()));
    }

    public boolean ablehnen(Player kaeufer) {
        Angebot a = offen.remove(kaeufer.getUniqueId());
        if (a == null) {
            kaeufer.sendMessage("§7Es liegt kein Angebot für dich vor.");
            return false;
        }
        gemerkt.remove(schluessel(a.gx(), a.gz()));
        kaeufer.sendMessage("§7Angebot abgelehnt.");
        Player v = Bukkit.getPlayer(a.verkaeufer());
        if (v != null) {
            v.sendMessage("§c" + kaeufer.getName() + " hat dein Angebot abgelehnt.");
        }
        return true;
    }

    /** Liegt fuer diesen Spieler ein gueltiges Angebot vor? */
    public boolean hatAngebot(UUID wer) {
        Angebot a = offen.get(wer);
        return a != null && System.currentTimeMillis() <= a.bis();
    }
}
