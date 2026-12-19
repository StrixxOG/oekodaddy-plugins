package com.oekodaddy.rechte;

import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.ScoreboardManager;
import org.bukkit.scoreboard.Team;
import java.util.List;
import java.util.UUID;

public final class Anzeige implements Listener {

    private final JavaPlugin plugin;
    private final RechteKern kern;

    private static final LegacyComponentSerializer AMPERSAND =
            LegacyComponentSerializer.legacyAmpersand();

    public Anzeige(JavaPlugin plugin, RechteKern kern) {
        this.plugin = plugin;
        this.kern = kern;
    }

    /** Ein Stueck Text aus der Konfiguration, mit & als Farbzeichen. */
    private Component ausConfig(String pfad, String vorgabe) {
        return AMPERSAND.deserialize(plugin.getConfig().getString(pfad, vorgabe));
    }

    /** Praefix der Gruppe, leer wenn keiner gesetzt ist. */
    private Component praefix(Player p) {
        com.oekodaddy.api.Titel t =
                Bukkit.getServicesManager().load(com.oekodaddy.api.Titel.class);
        String eigener = (t == null) ? null : t.titelVon(p.getUniqueId());
        if (eigener != null && !eigener.isBlank()) {
            return AMPERSAND.deserialize(eigener);
        }
        String roh = kern.praefixVon(p.getUniqueId());
        if (roh == null || roh.isBlank()) return Component.empty();
        return AMPERSAND.deserialize(roh);
    }

    /**
     * Rang, Trenner und Name - die Form, die im Chat und in der
     * Spielerliste benutzt wird. Ohne Rang entfaellt auch der Trenner,
     * sonst stuende da ein nackter Strich vor dem Namen.
     */
    private Component rangUndName(Player p, Component name) {
        Component pre = praefix(p);
        if (pre.equals(Component.empty())) {
            return name;
        }
        return pre.append(ausConfig("chat.trenner", " &8| &f")).append(name);
    }

    @EventHandler(priority = EventPriority.NORMAL, ignoreCancelled = true)
    public void aufChat(AsyncChatEvent e) {
        e.renderer((quelle, anzeigename, nachricht, leser) ->
                rangUndName(quelle, anzeigename)
                        .append(ausConfig("chat.pfeil", " &8» &7"))
                        .append(nachricht));
    }

    private String teamName(String gruppe) {
        String roh = "oeko_" + gruppe.toLowerCase().replaceAll("[^a-z0-9_]", "");
        return roh.length() > 16 ? roh.substring(0, 16) : roh;
    }

    /** Muss auf dem Hauptthread laufen. */
    public void auffrischen(Player p) {
        p.playerListName(rangUndName(p, Component.text(p.getName())));

        ScoreboardManager sm = Bukkit.getScoreboardManager();
        if (sm == null) return;
        Scoreboard sb = sm.getMainScoreboard();
        Team alt = sb.getEntryTeam(p.getName());
        if (alt != null) alt.removeEntry(p.getName());
        String tn = teamName(kern.gruppeVon(p.getUniqueId()));
        Team t = sb.getTeam(tn);
        if (t == null) t = sb.registerNewTeam(tn);
        // Ueber dem Kopf nur der Rang mit einem Leerzeichen - dort ist
        // wenig Platz, der Trenner wuerde den Namen abdraengen.
        Component pre = praefix(p);
        t.prefix(pre.equals(Component.empty())
                 ? Component.empty() : pre.append(Component.space()));
        t.addEntry(p.getName());

        kopfUndFuss(p);
    }

    /**
     * Zeilen aus der Konfiguration, Platzhalter ersetzt. Die Liste wird
     * regelmaessig neu geschickt, damit sich Online-Zahl und Welt
     * aktualisieren.
     */
    private void kopfUndFuss(Player p) {
        Component kopf = zeilen("tab.kopf", p);
        Component fuss = zeilen("tab.fuss", p);
        p.sendPlayerListHeaderAndFooter(kopf, fuss);
    }

    private Component zeilen(String pfad, Player p) {
        List<String> roh = plugin.getConfig().getStringList(pfad);
        Component aus = Component.empty();
        boolean erste = true;
        for (String z : roh) {
            String fertig = z
                    .replace("%spieler%", p.getName())
                    .replace("%online%", String.valueOf(Bukkit.getOnlinePlayers().size()))
                    .replace("%max%", String.valueOf(Bukkit.getMaxPlayers()))
                    .replace("%welt%", p.getWorld().getName())
                    .replace("%rang%", kern.gruppeVon(p.getUniqueId()))
                    .replace("%ping%", String.valueOf(p.getPing()));
            if (!erste) aus = aus.append(Component.newline());
            aus = aus.append(AMPERSAND.deserialize(fertig));
            erste = false;
        }
        return aus;
    }

    public void alleAuffrischen() {
        for (Player p : Bukkit.getOnlinePlayers()) auffrischen(p);
    }

    @EventHandler
    public void aufBeitritt(PlayerJoinEvent e) {
        auffrischen(e.getPlayer());
    }

    @EventHandler
    public void aufVerlassen(PlayerQuitEvent e) {
        ScoreboardManager sm = Bukkit.getScoreboardManager();
        if (sm == null) return;
        Team t = sm.getMainScoreboard().getEntryTeam(e.getPlayer().getName());
        if (t != null) t.removeEntry(e.getPlayer().getName());
    }
}
