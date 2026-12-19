package com.oekodaddy.edit;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

public final class OekoEdit extends JavaPlugin implements Listener, CommandExecutor, TabCompleter {
    private EditKern kern;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        kern = new EditKern(this);
        getServer().getPluginManager().registerEvents(this, this);
        for (String n : new String[]{"oekoedit", "pos1", "pos2", "anzahl", "fuelle", "ersetze", "waende", "zylinder", "kugel", "kopiere", "fuege", "rueckgaengig"}) {
            PluginCommand c = getCommand(n);
            if (c != null) {
                c.setExecutor(this);
                c.setTabCompleter(this);
            }
        }
    }

    @EventHandler
    public void aufKlick(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (!p.hasPermission("oeko.edit.auswahl")) return;
        if (e.getHand() != EquipmentSlot.HAND) return;
        if (p.getInventory().getItemInMainHand().getType() != Material.GOLDEN_AXE) return;
        Block b = e.getClickedBlock();
        if (b == null) return;
        if (e.getAction() == Action.LEFT_CLICK_BLOCK) {
            kern.setzeEcke(p.getUniqueId(), 1, b.getLocation());
            e.setCancelled(true);
            p.sendMessage("§aEcke 1: §f" + kurz(b.getLocation()) + " §7(" + kern.anzahl(p.getUniqueId()) + " Blöcke)");
        } else if (e.getAction() == Action.RIGHT_CLICK_BLOCK) {
            kern.setzeEcke(p.getUniqueId(), 2, b.getLocation());
            e.setCancelled(true);
            p.sendMessage("§aEcke 2: §f" + kurz(b.getLocation()) + " §7(" + kern.anzahl(p.getUniqueId()) + " Blöcke)");
        }
    }

    private static String kurz(Location l) {
        return l.getBlockX() + ", " + l.getBlockY() + ", " + l.getBlockZ();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("Das geht nur im Spiel.");
            return true;
        }
        // Kein Pauschalrecht mehr: jeder Befehl traegt seinen eigenen
        // Knoten in der plugin.yml, Bukkit prueft ihn vor onCommand.
        String n = cmd.getName().toLowerCase();
        if (n.equals("pos1")) return befehlPos(p, 1);
        if (n.equals("pos2")) return befehlPos(p, 2);
        if (n.equals("anzahl")) return befehlAnzahl(p);
        if (n.equals("fuelle")) return befehlFuelle(p, args);
        if (n.equals("ersetze")) return befehlErsetze(p, args);
        if (n.equals("waende")) return befehlWaende(p, args);
        if (n.equals("zylinder")) return befehlZylinder(p, args);
        if (n.equals("kugel")) return befehlKugel(p, args);
        if (n.equals("kopiere")) return befehlKopiere(p);
        if (n.equals("fuege")) return befehlFuege(p);
        if (n.equals("rueckgaengig")) return befehlRueckgaengig(p);
        return befehlHilfe(p);
    }

    private boolean befehlPos(Player p, int nummer) {
        kern.setzeEcke(p.getUniqueId(), nummer, p.getLocation());
        p.sendMessage("§aEcke " + nummer + ": §f" + kurz(p.getLocation()));
        return true;
    }

    private boolean befehlAnzahl(Player p) {
        if (!kern.hatAuswahl(p.getUniqueId())) {
            p.sendMessage("§cMarkiere zuerst zwei Ecken mit der goldenen Axt.");
            return true;
        }
        int[] grenzen = kern.grenzen(p.getUniqueId());
        if (grenzen != null) {
            int minX = grenzen[0];
            int minY = grenzen[1];
            int minZ = grenzen[2];
            int maxX = grenzen[3];
            int maxY = grenzen[4];
            int maxZ = grenzen[5];
            p.sendMessage("§aAuswahl: §f" + kern.anzahl(p.getUniqueId()) + " Blöcke");
            p.sendMessage("§7Abmessungen: §f" + (maxX - minX + 1) + "x" + (maxY - minY + 1) + "x" + (maxZ - minZ + 1));
        }
        return true;
    }

    private boolean befehlFuelle(Player p, String[] args) {
        if (args.length < 1) {
            p.sendMessage("§cSo geht's: /fuelle <block>");
            return true;
        }
        if (!kern.hatAuswahl(p.getUniqueId())) {
            p.sendMessage("§cMarkiere zuerst zwei Ecken mit der goldenen Axt.");
            return true;
        }
        Material mat = Material.matchMaterial(args[0]);
        if (mat == null) {
            p.sendMessage("§cUnbekannter Block: " + args[0]);
            return true;
        }
        if (kern.zuGross(kern.anzahl(p.getUniqueId()))) {
            p.sendMessage("§cDie Auswahl ist zu gross.");
            return true;
        }
        int n = kern.aendern(p.getUniqueId(), "fuelle", kern.alleOrte(p.getUniqueId()), l -> mat.createBlockData());
        p.sendMessage("§aGefuellt: §f" + n + " Blöcke");
        return true;
    }

    private boolean befehlErsetze(Player p, String[] args) {
        if (args.length < 2) {
            p.sendMessage("§cSo geht's: /ersetze <von> <nach>");
            return true;
        }
        if (!kern.hatAuswahl(p.getUniqueId())) {
            p.sendMessage("§cMarkiere zuerst zwei Ecken mit der goldenen Axt.");
            return true;
        }
        Material von = Material.matchMaterial(args[0]);
        Material nach = Material.matchMaterial(args[1]);
        if (von == null || nach == null) {
            p.sendMessage("§cUnbekannter Block: " + (von == null ? args[0] : args[1]));
            return true;
        }
        if (kern.zuGross(kern.anzahl(p.getUniqueId()))) {
            p.sendMessage("§cDie Auswahl ist zu gross.");
            return true;
        }
        int n = kern.aendern(p.getUniqueId(), "ersetze", kern.alleOrte(p.getUniqueId()), l -> l.getBlock().getType() == von ? nach.createBlockData() : null);
        p.sendMessage("§aErsetzt: §f" + n + " Blöcke");
        return true;
    }

    private boolean befehlWaende(Player p, String[] args) {
        if (args.length < 1) {
            p.sendMessage("§cSo geht's: /waende <block>");
            return true;
        }
        if (!kern.hatAuswahl(p.getUniqueId())) {
            p.sendMessage("§cMarkiere zuerst zwei Ecken mit der goldenen Axt.");
            return true;
        }
        Material mat = Material.matchMaterial(args[0]);
        if (mat == null) {
            p.sendMessage("§cUnbekannter Block: " + args[0]);
            return true;
        }
        if (kern.zuGross(kern.anzahl(p.getUniqueId()))) {
            p.sendMessage("§cDie Auswahl ist zu gross.");
            return true;
        }
        int n = kern.aendern(p.getUniqueId(), "waende", kern.wandOrte(p.getUniqueId()), l -> mat.createBlockData());
        p.sendMessage("§aWaende: §f" + n + " Blöcke");
        return true;
    }

    private boolean befehlZylinder(Player p, String[] args) {
        if (args.length < 3) {
            p.sendMessage("§cSo geht's: /zylinder <block> <radius> <hoehe>");
            return true;
        }
        Material mat = Material.matchMaterial(args[0]);
        if (mat == null) {
            p.sendMessage("§cUnbekannter Block: " + args[0]);
            return true;
        }
        int radius;
        int hoehe;
        try {
            radius = Integer.parseInt(args[1]);
            hoehe = Integer.parseInt(args[2]);
        } catch (NumberFormatException e) {
            p.sendMessage("§cRadius und Hoehe muessen Zahlen sein.");
            return true;
        }
        List<Location> orte = kern.zylinderOrte(p.getWorld(), p.getLocation(), radius, hoehe);
        if (orte.isEmpty()) {
            p.sendMessage("§cKeine Blöcke in der Auswahl.");
            return true;
        }
        int n = kern.aendern(p.getUniqueId(), "zylinder", orte, l -> mat.createBlockData());
        p.sendMessage("§aZylinder: §f" + n + " Blöcke");
        return true;
    }

    private boolean befehlKugel(Player p, String[] args) {
        if (args.length < 2) {
            p.sendMessage("§cSo geht's: /kugel <block> <radius>");
            return true;
        }
        Material mat = Material.matchMaterial(args[0]);
        if (mat == null) {
            p.sendMessage("§cUnbekannter Block: " + args[0]);
            return true;
        }
        int radius;
        try {
            radius = Integer.parseInt(args[1]);
        } catch (NumberFormatException e) {
            p.sendMessage("§cRadius muss eine Zahl sein.");
            return true;
        }
        List<Location> orte = kern.kugelOrte(p.getWorld(), p.getLocation(), radius);
        if (orte.isEmpty()) {
            p.sendMessage("§cKeine Blöcke in der Auswahl.");
            return true;
        }
        int n = kern.aendern(p.getUniqueId(), "kugel", orte, l -> mat.createBlockData());
        p.sendMessage("§aKugel: §f" + n + " Blöcke");
        return true;
    }

    private boolean befehlKopiere(Player p) {
        if (!kern.hatAuswahl(p.getUniqueId())) {
            p.sendMessage("§cMarkiere zuerst zwei Ecken mit der goldenen Axt.");
            return true;
        }
        int n = kern.kopiere(p.getUniqueId(), p.getLocation());
        p.sendMessage("§aKopiert: §f" + n + " Blöcke");
        return true;
    }

    private boolean befehlFuege(Player p) {
        List<EditKern.Abzug> ablage = kern.ablageVon(p.getUniqueId());
        if (ablage.isEmpty()) {
            p.sendMessage("§cDeine Zwischenablage ist leer.");
            return true;
        }
        Map<Location, BlockData> plan = new HashMap<>();
        List<Location> orte = new ArrayList<>();
        Location basis = p.getLocation();
        for (EditKern.Abzug a : ablage) {
            Location l = new Location(p.getWorld(), basis.getBlockX() + a.dx(), basis.getBlockY() + a.dy(), basis.getBlockZ() + a.dz());
            plan.put(l, a.daten());
            orte.add(l);
        }
        int n = kern.aendern(p.getUniqueId(), "einfuegen", orte, plan::get);
        p.sendMessage("§aEingefuegt: §f" + n + " Blöcke");
        return true;
    }

    private boolean befehlRueckgaengig(Player p) {
        EditKern.Schritt s = kern.rueckgaengig(p.getUniqueId());
        if (s == null) {
            p.sendMessage("§cNichts zum Rueckgaengigmachen.");
            return true;
        }
        p.sendMessage("§aZurückgedreht: §f" + s.name() + " §7(" + s.bloecke().size() + " Blöcke)");
        return true;
    }

    private boolean befehlHilfe(Player p) {
        p.sendMessage("§a/oekoedit - Zeigt diese Hilfe");
        p.sendMessage("§a/pos1 - Setzt Ecke 1 an der aktuellen Position");
        p.sendMessage("§a/pos2 - Setzt Ecke 2 an der aktuellen Position");
        p.sendMessage("§a/anzahl - Zeigt die Anzahl der markierten Blöcke");
        p.sendMessage("§a/fuelle <block> - Fuellt die Auswahl mit dem angegebenen Block");
        p.sendMessage("§a/ersetze <von> <nach> - Ersetzt den Block <von> mit <nach>");
        p.sendMessage("§a/waende <block> - Fuellt die Waende der Auswahl mit dem angegebenen Block");
        p.sendMessage("§a/zylinder <block> <radius> <hoehe> - Erstellt einen Zylinder mit dem angegebenen Block");
        p.sendMessage("§a/kugel <block> <radius> - Erstellt eine Kugel mit dem angegebenen Block");
        p.sendMessage("§a/kopiere - Kopiert die Auswahl in die Zwischenablage");
        p.sendMessage("§a/fuege - Fuegt die Zwischenablage an der aktuellen Position ein");
        p.sendMessage("§a/rueckgaengig - Macht die letzte Aktion rueckgaengig");
        p.sendMessage("§7Die goldene Axt setzt Ecke 1 (Linksklick) und Ecke 2 (Rechtsklick).");
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String label, String[] args) {
        List<String> aus = new ArrayList<>();
        String n = cmd.getName().toLowerCase();
        boolean brauchtMaterial = n.equals("fuelle") || n.equals("ersetze") || n.equals("waende") || n.equals("zylinder") || n.equals("kugel");
        if (brauchtMaterial && args.length <= 2) {
            String teil = args.length == 0 ? "" : args[args.length - 1].toLowerCase();
            for (Material m : Material.values()) {
                if (!m.isBlock()) continue;
                String name = m.name().toLowerCase();
                if (name.startsWith(teil)) aus.add(name);
                if (aus.size() >= 40) break;
            }
        }
        return aus;
    }
}
