package com.oekodaddy.tausch;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.plugin.java.JavaPlugin;
import com.oekodaddy.api.Wirtschaft;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class OekoTausch extends JavaPlugin implements Listener, CommandExecutor {

    private Wirtschaft wirtschaft;

    /** Offene Anfragen: wer wurde gefragt -> wer fragt. */
    private final Map<UUID, UUID> anfragen = new ConcurrentHashMap<>();

    /** Laufende Geschaefte: je Spieler sein Handel. */
    private final Map<UUID, Handel> laufend = new ConcurrentHashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        wirtschaft = getServer().getServicesManager().load(Wirtschaft.class);
        getServer().getPluginManager().registerEvents(this, this);
        PluginCommand c = getCommand("tausch");
        if (c != null) c.setExecutor(this);
        getLogger().info("OekoTausch bereit.");
    }

    @Override
    public void onDisable() {
        // Beim Herunterfahren bekommt jeder sein Eigenes zurueck -
        // sonst waeren die Sachen im Fenster verloren.
        for (Handel h : new java.util.HashSet<>(laufend.values())) {
            h.abbrechen("Der Server faehrt herunter - der Tausch wurde abgebrochen.");
        }
        laufend.clear();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("§cDas geht nur im Spiel.");
            return true;
        }
        if (args.length == 0) {
            hilfe(p);
            return true;
        }
        String a0 = args[0].toLowerCase();
        if (a0.equals("ja")) return annehmen(p);
        if (a0.equals("nein")) {
            UUID wer = anfragen.remove(p.getUniqueId());
            p.sendMessage(wer == null ? "§7Es liegt keine Anfrage vor."
                                      : "§7Anfrage ausgeschlagen.");
            return true;
        }
        if (a0.equals("ab")) {
            Handel h = laufend.get(p.getUniqueId());
            if (h == null) {
                p.sendMessage("§7Du tauschst gerade nicht.");
            } else {
                beenden(h, "§cDer Tausch wurde abgebrochen.");
            }
            return true;
        }
        if (a0.equals("geld")) {
            Handel h = laufend.get(p.getUniqueId());
            if (h == null) {
                p.sendMessage("§7Du tauschst gerade nicht.");
                return true;
            }
            if (args.length < 2) {
                p.sendMessage("§cVerwendung: §f/tausch geld <Betrag>");
                return true;
            }
            double betrag;
            try {
                betrag = Double.parseDouble(args[1].replace(",", "."));
            } catch (NumberFormatException ex) {
                p.sendMessage("§cDas ist keine Zahl.");
                return true;
            }
            if (betrag < 0) betrag = 0;
            if (wirtschaft != null && wirtschaft.stand(p.getUniqueId()) < betrag) {
                p.sendMessage("§cSo viele Sprossen hast du nicht.");
                return true;
            }
            h.geldSetzen(p, betrag);
            p.sendMessage("§aDu bietest jetzt §f" + betrag + "§a Sprossen.");
            return true;
        }
        return anfragen(p, args[0]);
    }

    private void hilfe(Player p) {
        p.sendMessage("§6=== Tausch ===");
        p.sendMessage("§a/tausch <Spieler> §7- Anfrage schicken");
        p.sendMessage("§a/tausch ja §7- annehmen");
        p.sendMessage("§a/tausch nein §7- ausschlagen");
        p.sendMessage("§a/tausch geld <Betrag> §7- Sprossen dazulegen");
        p.sendMessage("§a/tausch ab §7- abbrechen");
    }

    private boolean anfragen(Player p, String name) {
        Player ziel = Bukkit.getPlayerExact(name);
        if (ziel == null) {
            p.sendMessage("§cDieser Spieler ist nicht online.");
            return true;
        }
        if (ziel.getUniqueId().equals(p.getUniqueId())) {
            p.sendMessage("§cMit dir selbst tauschen geht nicht.");
            return true;
        }
        if (laufend.containsKey(p.getUniqueId()) || laufend.containsKey(ziel.getUniqueId())) {
            p.sendMessage("§cEiner von euch tauscht schon.");
            return true;
        }
        anfragen.put(ziel.getUniqueId(), p.getUniqueId());
        p.sendMessage("§aAnfrage an §f" + ziel.getName() + "§a geschickt.");
        ziel.sendMessage("§e" + p.getName() + " §möchte mit dir tauschen.");
        ziel.sendMessage("§7Annehmen mit §f/tausch ja§7, ablehnen mit §f/tausch nein§7.");
        return true;
    }

    private boolean annehmen(Player p) {
        UUID werId = anfragen.remove(p.getUniqueId());
        if (werId == null) {
            p.sendMessage("§7Es liegt keine Anfrage vor.");
            return true;
        }
        Player wer = Bukkit.getPlayer(werId);
        if (wer == null) {
            p.sendMessage("§cDerjenige ist nicht mehr online.");
            return true;
        }
        Handel h = new Handel(this, wirtschaft, wer, p);
        laufend.put(wer.getUniqueId(), h);
        laufend.put(p.getUniqueId(), h);
        wer.openInventory(h.getInventory());
        p.openInventory(h.getInventory());
        return true;
    }

    /** Raeumt einen Handel vollstaendig weg. */
    private void beenden(Handel h, String grund) {
        h.abbrechen(grund);
        laufend.remove(h.anbieter().getUniqueId());
        laufend.remove(h.gegenueber().getUniqueId());
    }

    @EventHandler
    public void aufKlick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Handel h)) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;
        Inventory geklickt = e.getClickedInventory();
        if (geklickt == null) { e.setCancelled(true); return; }

        if (!geklickt.equals(e.getView().getTopInventory())) {
            // Eigenes Inventar: Umschalt-Klick wuerde unkontrolliert
            // in die Mitte schieben, deshalb gesperrt.
            if (e.isShiftClick() || e.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY) {
                e.setCancelled(true);
            }
            return;
        }

        int platz = e.getRawSlot();
        if (platz == 46 || platz == 52) {
            e.setCancelled(true);
            h.bestaetigen(p);
            return;
        }
        if (platz == 49) {
            e.setCancelled(true);
            beenden(h, "§cDer Tausch wurde abgebrochen.");
            return;
        }
        if (!h.eigenerPlatz(p, platz)) {
            e.setCancelled(true);     // fremde Seite und Rahmen
            return;
        }
        // Eigener Platz: erlauben, aber beide muessen neu bestaetigen.
        getServer().getScheduler().runTask(this, () -> h.geaendert());
    }

    @EventHandler
    public void aufZiehen(InventoryDragEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof Handel h)) return;
        if (!(e.getWhoClicked() instanceof Player p)) return;
        int oben = e.getView().getTopInventory().getSize();
        for (int platz : e.getRawSlots()) {
            if (platz < oben && !h.eigenerPlatz(p, platz)) {
                e.setCancelled(true);
                return;
            }
        }
        getServer().getScheduler().runTask(this, () -> h.geaendert());
    }

    @EventHandler
    public void aufSchliessen(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof Handel h)) return;
        if (h.beendet()) return;
        // Schliesst einer, ist der Tausch vorbei - sonst koennte
        // jemand heimlich weiterklicken.
        getServer().getScheduler().runTask(this,
                () -> beenden(h, "§7Der Tausch wurde beendet."));
    }

    @EventHandler
    public void aufAbmelden(PlayerQuitEvent e) {
        anfragen.remove(e.getPlayer().getUniqueId());
        anfragen.values().remove(e.getPlayer().getUniqueId());
        Handel h = laufend.get(e.getPlayer().getUniqueId());
        if (h != null) beenden(h, "§cDer andere hat den Server verlassen.");
    }
}
