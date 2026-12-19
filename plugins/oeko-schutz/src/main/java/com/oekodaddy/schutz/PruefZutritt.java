package com.oekodaddy.schutz;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;

/** Platzhalter - wird vom Bauauftrag ersetzt. */
public final class PruefZutritt implements Listener {

    private final JavaPlugin plugin;

    // IP -> Zeitpunkte der letzten Versuche
    private final Map<String, Deque<Long>> versuche = new ConcurrentHashMap<>();
    // Zeitpunkte aller Anmeldungen, fuer die serverweite Bremse
    private final Deque<Long> alle = new ConcurrentLinkedDeque<>();

    public PruefZutritt(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Laeuft auf einem eigenen Thread, NICHT auf dem Hauptthread. Darin
     * darf nichts aus der Bukkit-Welt angefasst werden ausser dem, was
     * ausdruecklich nebenlaeufigkeitssicher ist.
     */
    @EventHandler(priority = EventPriority.LOWEST)
    public void aufZutritt(AsyncPlayerPreLoginEvent e) {
        if (!plugin.getConfig().getBoolean("zutritt.aktiv", true)) return;
        String ip = e.getAddress().getHostAddress();
        long jetzt = System.currentTimeMillis();

        // --- serverweite Bremse ---
        alle.addLast(jetzt);
        while (!alle.isEmpty() && jetzt - alle.peekFirst() > 1000L) {
            alle.pollFirst();
        }
        int proSekunde = plugin.getConfig().getInt("zutritt.serverweit-je-sekunde", 6);
        if (alle.size() > proSekunde) {
            abweisen(e, ip, "Anmeldeschwall: " + alle.size() + " in einer Sekunde",
                     "zutritt.text-ueberlastet",
                     "Gerade zu viele Anmeldungen. Bitte in einem Moment erneut versuchen.");
            return;
        }

        // --- je IP: Versuche im Zeitfenster ---
        long fenster = plugin.getConfig().getLong("zutritt.fenster-sekunden", 60L) * 1000L;
        Deque<Long> liste = versuche.computeIfAbsent(ip, k -> new ConcurrentLinkedDeque<>());
        liste.addLast(jetzt);
        while (!liste.isEmpty() && jetzt - liste.peekFirst() > fenster) {
            liste.pollFirst();
        }
        int maxVersuche = plugin.getConfig().getInt("zutritt.versuche-je-ip", 8);
        if (liste.size() > maxVersuche) {
            abweisen(e, ip, liste.size() + " Versuche in "
                     + (fenster / 1000L) + " Sekunden",
                     "zutritt.text-zu-oft",
                     "Zu viele Versuche. Bitte kurz warten.");
            return;
        }

        // --- je IP: gleichzeitige Konten ---
        int maxKonten = plugin.getConfig().getInt("zutritt.konten-je-ip", 2);
        int offen = 0;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getAddress() != null
                    && ip.equals(p.getAddress().getAddress().getHostAddress())) {
                offen++;
            }
        }
        if (offen >= maxKonten) {
            abweisen(e, ip, "schon " + offen + " Konten von dieser Adresse",
                     "zutritt.text-zu-viele-konten",
                     "Von dieser Adresse sind schon genug Spieler verbunden.");
        }
    }

    private void abweisen(AsyncPlayerPreLoginEvent e, String ip, String grund,
                          String pfad, String vorgabe) {
        e.disallow(AsyncPlayerPreLoginEvent.Result.KICK_OTHER,
                   Component.text(plugin.getConfig().getString(pfad, vorgabe)));
        plugin.getLogger().warning("Zutritt verweigert fuer " + e.getName()
                                   + " (" + ip + "): " + grund);
        // Benachrichtigen MUSS auf den Hauptthread - dieser Handler
        // laeuft nebenlaeufig.
        final String text = "§c[Schutz] §7Zutritt verweigert: §f"
                            + e.getName() + " §8(" + grund + ")";
        Bukkit.getScheduler().runTask(plugin, () -> {
            for (Player t : Bukkit.getOnlinePlayers()) {
                if (t.hasPermission("oeko.schutz.melden")) t.sendMessage(text);
            }
        });
    }

    /** Alte IP-Eintraege wegwerfen, damit die Tabelle nicht waechst. */
    public void aufraeumen() {
        long jetzt = System.currentTimeMillis();
        long fenster = plugin.getConfig().getLong("zutritt.fenster-sekunden", 60L) * 1000L;
        versuche.entrySet().removeIf(e -> {
            Deque<Long> d = e.getValue();
            while (!d.isEmpty() && jetzt - d.peekFirst() > fenster) {
                d.pollFirst();
            }
            return d.isEmpty();
        });
    }
}
