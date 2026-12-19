package com.oekodaddy.tausch;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import com.oekodaddy.api.Wirtschaft;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class Handel implements InventoryHolder {

    /** Plaetze der linken Seite - die des Anbieters. */
    public static final int[] LINKS = {
         0,  1,  2,  3,   9, 10, 11, 12,
        18, 19, 20, 21,  27, 28, 29, 30 };

    /** Plaetze der rechten Seite. */
    public static final int[] RECHTS = {
         5,  6,  7,  8,  14, 15, 16, 17,
        23, 24, 25, 26,  32, 33, 34, 35 };

    private static final int[] TRENNER = { 4, 13, 22, 31, 40 };
    private static final int GELD_LINKS = 39;
    private static final int GELD_RECHTS = 41;
    private static final int JA_LINKS = 46;
    private static final int JA_RECHTS = 52;
    private static final int ABBRUCH = 49;

    private final JavaPlugin plugin;
    private final Wirtschaft wirtschaft;
    private final Player a;
    private final Player b;
    private final Inventory fenster;

    private double geldA = 0.0;
    private double geldB = 0.0;
    private boolean jaA = false;
    private boolean jaB = false;
    private boolean beendet = false;

    public Handel(JavaPlugin plugin, Wirtschaft wirtschaft, Player a, Player b) {
        this.plugin = plugin;
        this.wirtschaft = wirtschaft;
        this.a = a;
        this.b = b;
        this.fenster = Bukkit.createInventory(this, 54, "§6Tausch");
        rahmenZeichnen();
    }

    @Override
    public Inventory getInventory() { return fenster; }

    public Player anbieter() { return a; }
    public Player gegenueber() { return b; }
    public boolean beendet() { return beendet; }

    /** Gehoert dieser Platz der Seite dieses Spielers? */
    public boolean eigenerPlatz(Player p, int platz) {
        int[] meine = p.getUniqueId().equals(a.getUniqueId()) ? LINKS : RECHTS;
        for (int i : meine) {
            if (i == platz) return true;
        }
        return false;
    }

    private Player anderer(Player p) {
        return p.getUniqueId().equals(a.getUniqueId()) ? b : a;
    }

    private void rahmenZeichnen() {
        ItemStack grau = knopf(Material.GRAY_STAINED_GLASS_PANE, " ", "");
        for (int i : TRENNER) fenster.setItem(i, grau);
        for (int i = 36; i <= 44; i++) {
            if (fenster.getItem(i) == null) fenster.setItem(i, grau);
        }
        for (int i = 45; i <= 53; i++) fenster.setItem(i, grau);
        auffrischen();
    }

    private ItemStack knopf(Material stoff, String name, String zeile) {
        ItemStack it = new ItemStack(stoff);
        ItemMeta m = it.getItemMeta();
        if (m != null) {
            m.setDisplayName(name);
            if (!zeile.isEmpty()) {
                List<String> l = new ArrayList<>();
                l.add(zeile);
                m.setLore(l);
            }
            it.setItemMeta(m);
        }
        return it;
    }

    /**
     * Schreibt Geld und Bestaetigungen neu. Wird nach jeder Aenderung
     * gerufen.
     */
    public void auffrischen() {
        String gA = wirtschaft == null ? String.valueOf(geldA) : wirtschaft.formatieren(geldA);
        String gB = wirtschaft == null ? String.valueOf(geldB) : wirtschaft.formatieren(geldB);
        fenster.setItem(GELD_LINKS, knopf(Material.GOLD_NUGGET,
                "§6" + a.getName(), "§f" + gA));
        fenster.setItem(GELD_RECHTS, knopf(Material.GOLD_NUGGET,
                "§6" + b.getName(), "§f" + gB));
        fenster.setItem(JA_LINKS, knopf(
                jaA ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE,
                jaA ? "§a✔ " + a.getName() + " ist bereit"
                    : "§c✘ " + a.getName() + " wartet",
                "§7Klicken zum Bestätigen"));
        fenster.setItem(JA_RECHTS, knopf(
                jaB ? Material.LIME_STAINED_GLASS_PANE : Material.RED_STAINED_GLASS_PANE,
                jaB ? "§a✔ " + b.getName() + " ist bereit"
                    : "§c✘ " + b.getName() + " wartet",
                "§7Klicken zum Bestätigen"));
        fenster.setItem(ABBRUCH, knopf(Material.BARRIER, "§cAbbrechen",
                "§7Jeder bekommt alles zurück"));
    }

    /**
     * Nach jeder Aenderung muessen beide neu bestaetigen. Ohne das
     * koennte jemand im letzten Moment etwas herausnehmen.
     */
    public void geaendert() {
        jaA = false;
        jaB = false;
        auffrischen();
    }

    public void geldSetzen(Player p, double betrag) {
        if (p.getUniqueId().equals(a.getUniqueId())) geldA = Math.max(0.0, betrag);
        else geldB = Math.max(0.0, betrag);
        geaendert();
    }

    public void bestaetigen(Player p) {
        if (leer()) {
            p.sendMessage("§cEs liegt nichts im Fenster. §7Mindestens eine Seite muss etwas enthalten.");
            return;
        }
        if (p.getUniqueId().equals(a.getUniqueId())) jaA = !jaA;
        else jaB = !jaB;
        auffrischen();
        if (jaA && jaB) abschliessen();
    }

    /** Ist auf beiden Seiten nichts - weder Ware noch Geld? */
    private boolean leer() {
        if (geldA > 0 || geldB > 0) return false;
        for (int i : LINKS) {
            if (fenster.getItem(i) != null) return false;
        }
        for (int i : RECHTS) {
            if (fenster.getItem(i) != null) return false;
        }
        return true;
    }

    /**
     * Erst alles PRUEFEN, dann erst bewegen. Fehlt Geld oder Platz,
     * passiert gar nichts und beide behalten ihr Eigenes.
     */
    private void abschliessen() {
        if (beendet) return;
        List<ItemStack> vonA = einsammeln(LINKS);
        List<ItemStack> vonB = einsammeln(RECHTS);
        if (wirtschaft != null) {
            if (geldA > 0 && wirtschaft.stand(a.getUniqueId()) < geldA) {
                scheitern("§c" + a.getName() + " hat nicht genug Sprossen.");
                return;
            }
            if (geldB > 0 && wirtschaft.stand(b.getUniqueId()) < geldB) {
                scheitern("§c" + b.getName() + " hat nicht genug Sprossen.");
                return;
            }
        }
        if (!passtRein(b, vonA) || !passtRein(a, vonB)) {
            scheitern("§cEiner von euch hat nicht genug Platz im Inventar.");
            return;
        }
        // Ab hier kann nichts mehr schiefgehen.
        beendet = true;
        if (wirtschaft != null) {
            if (geldA > 0) {
                wirtschaft.abbuchen(a.getUniqueId(), geldA, "Tausch mit " + b.getName());
                wirtschaft.gutschreiben(b.getUniqueId(), geldA, "Tausch mit " + a.getName());
            }
            if (geldB > 0) {
                wirtschaft.abbuchen(b.getUniqueId(), geldB, "Tausch mit " + a.getName());
                wirtschaft.gutschreiben(a.getUniqueId(), geldB, "Tausch mit " + b.getName());
            }
        }
        for (ItemStack it : vonA) geben(b, it);
        for (ItemStack it : vonB) geben(a, it);
        fenster.clear();
        a.closeInventory();
        b.closeInventory();
        a.sendMessage("§aTausch mit §f" + b.getName() + "§a abgeschlossen.");
        b.sendMessage("§aTausch mit §f" + a.getName() + "§a abgeschlossen.");
    }

    private void scheitern(String grund) {
        a.sendMessage(grund);
        b.sendMessage(grund);
        jaA = false;
        jaB = false;
        auffrischen();
    }

    private List<ItemStack> einsammeln(int[] plaetze) {
        List<ItemStack> aus = new ArrayList<>();
        for (int i : plaetze) {
            ItemStack it = fenster.getItem(i);
            if (it != null) aus.add(it.clone());
        }
        return aus;
    }

    /** Passen diese Sachen noch in das Inventar? */
    private boolean passtRein(Player p, List<ItemStack> was) {
        int frei = 0;
        for (ItemStack it : p.getInventory().getStorageContents()) {
            if (it == null) frei++;
        }
        return frei >= was.size();
    }

    private void geben(Player p, ItemStack it) {
        Map<Integer, ItemStack> rest = p.getInventory().addItem(it);
        for (ItemStack ueber : rest.values()) {
            p.getWorld().dropItemNaturally(p.getLocation(), ueber);
        }
    }

    /**
     * Gibt beiden Seiten zurueck, was ihnen gehoert. Wird beim
     * Abbrechen, beim Schliessen und beim Abmelden gerufen.
     */
    public void abbrechen(String grund) {
        if (beendet) return;
        beendet = true;
        for (ItemStack it : einsammeln(LINKS)) geben(a, it);
        for (ItemStack it : einsammeln(RECHTS)) geben(b, it);
        fenster.clear();
        a.closeInventory();
        b.closeInventory();
        if (grund != null && !grund.isEmpty()) {
            a.sendMessage(grund);
            b.sendMessage(grund);
        }
    }
}
