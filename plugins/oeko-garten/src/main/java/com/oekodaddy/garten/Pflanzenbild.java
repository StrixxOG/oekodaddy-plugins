package com.oekodaddy.garten;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;

public final class Pflanzenbild {

    private final JavaPlugin plugin;
    private final NamespacedKey keyBild;     // "pflanzenbild"
    private final NamespacedKey keyFeld;      // "pflanzenfeld"

    public Pflanzenbild(JavaPlugin plugin) {
        this.plugin = plugin;
        this.keyBild = new NamespacedKey(plugin, "pflanzenbild");
        this.keyFeld = new NamespacedKey(plugin, "pflanzenfeld");
    }

    /** Welche Modellnummer die Stufe dieser Sorte hat. */
    public int stufenNummer(int erntenummer, int stufe) {
        return 2001 + (erntenummer - 1001) * 10 + Math.max(1, Math.min(3, stufe));
    }

    /**
     * Welche Stufe eine Pflanze gerade hat: eins bis drei, nach
     * Anteil der abgelaufenen Zeit.
     */
    public int stufeAus(long gesetzt, long reif, long jetzt) {
        if (reif <= gesetzt) return 3;
        double anteil = (double) (jetzt - gesetzt) / (double) (reif - gesetzt);
        if (anteil >= 1.0) return 3;
        if (anteil >= 0.5) return 2;
        return 1;
    }

    /**
     * Erzeugt das Bild oder aendert nur sein Modell, wenn es schon
     * steht. Neu erzeugen bei jeder Stufe waere unnoetig teuer und
     * wuerde flackern.
     */
    public void setzen(Location ort, int erntenummer, int stufe) {
        if (ort == null || ort.getWorld() == null) return;
        if (!ort.getWorld().isChunkLoaded(ort.getBlockX() >> 4, ort.getBlockZ() >> 4)) return;
        int nummer = stufenNummer(erntenummer, stufe);
        Location mitte = ort.clone().add(0.5, hoehe(), 0.5);
        ItemDisplay da = finden(mitte);
        if (da != null) {
            ItemStack vorhanden = da.getItemStack();
            if (vorhanden != null && nummerVon(vorhanden) == nummer) return;   // nichts zu tun
            da.setItemStack(bauen(nummer));
            return;
        }
        ItemDisplay d = ort.getWorld().spawn(mitte, ItemDisplay.class);
        d.setItemStack(bauen(nummer));
        // Aufrecht und zum Betrachter gedreht - so sieht eine Pflanze
        // von jeder Seite richtig aus.
        d.setBillboard(Display.Billboard.VERTICAL);
        // Halbe Groesse: ein Item wird sonst einen ganzen Block hoch
        // ueberragt das Beet.
        Transformation t = d.getTransformation();
        t.getScale().set(groesse(), groesse(), groesse());
        d.setTransformation(t);
        d.setPersistent(true);
        d.setViewRange(0.6f);
        d.getPersistentDataContainer().set(keyBild, PersistentDataType.INTEGER, 1);
        feldSetzen(ort);
    }

    private ItemStack bauen(int nummer) {
        ItemStack it = new ItemStack(Material.PAPER);
        ItemMeta m = it.getItemMeta();
        if (m != null) {
            m.setCustomModelData(nummer);
            it.setItemMeta(m);
        }
        return it;
    }

    private int nummerVon(ItemStack it) {
        ItemMeta m = it.getItemMeta();
        if (m == null || !m.hasCustomModelData()) return -1;
        return m.getCustomModelData();
    }

    /** Unser Bild an dieser Stelle - oder null. */
    private ItemDisplay finden(Location mitte) {
        for (Entity e : mitte.getWorld().getNearbyEntities(mitte, 0.4, 0.6, 0.4)) {
            if (!(e instanceof ItemDisplay d)) continue;
            if (d.getPersistentDataContainer().has(keyBild, PersistentDataType.INTEGER)) {
                return d;
            }
        }
        return null;
    }

    public void entfernen(Location ort) {
        if (ort == null || ort.getWorld() == null) return;
        if (!ort.getWorld().isChunkLoaded(ort.getBlockX() >> 4, ort.getBlockZ() >> 4)) return;
        ItemDisplay d = finden(ort.clone().add(0.5, hoehe(), 0.5));
        if (d != null) d.remove();
        Location mitte = ort.clone().add(0.5, 0.0, 0.5);
        for (Entity e : mitte.getWorld().getNearbyEntities(mitte, 0.4, 1.0, 0.4)) {
            if (e instanceof Interaction
                    && e.getPersistentDataContainer().has(keyFeld, PersistentDataType.INTEGER)) {
                e.remove();
            }
        }
    }

    /**
     * Entfernt Bilder, unter denen nichts mehr waechst. Ohne das
     * bleiben nach einem Absturz Reste stehen.
     */
    public int aufraeumen(World w, java.util.function.Predicate<Location> lebt) {
        int weg = 0;
        for (Entity e : w.getEntitiesByClass(ItemDisplay.class)) {
            if (!e.getPersistentDataContainer().has(keyBild, PersistentDataType.INTEGER)) continue;
            Location l = e.getLocation().clone().subtract(0.5, hoehe(), 0.5);
            if (!lebt.test(l)) { e.remove(); weg++; }
        }
        for (Entity e : w.getEntitiesByClass(Interaction.class)) {
            if (!e.getPersistentDataContainer().has(keyFeld, PersistentDataType.INTEGER)) continue;
            if (!lebt.test(ortVonFeld(e))) { e.remove(); weg++; }
        }
        return weg;
    }

    /**
     * Wie hoch der Mittelpunkt der Anzeige ueber dem Block sitzt.
     * Einstellbar, weil sich das nur im Spiel beurteilen laesst.
     */
    public double hoehe() {
        return plugin.getConfig().getDouble("bild-hoehe", 0.15);
    }

    /** Wie gross die Anzeige ist. */
    public float groesse() {
        return (float) plugin.getConfig().getDouble("bild-groesse", 0.6);
    }

    /** Gehoert dieses Objekt zu einer unserer Pflanzen? */
    public boolean istPflanzenfeld(Entity e) {
        return e instanceof Interaction
            && e.getPersistentDataContainer().has(keyFeld, PersistentDataType.INTEGER);
    }

    /** Die Blockstelle unter einem Klickfeld. */
    public Location ortVonFeld(Entity e) {
        Location l = e.getLocation();
        return new Location(l.getWorld(), Math.floor(l.getX()), Math.floor(l.getY()),
                            Math.floor(l.getZ()));
    }

    /**
     * Unsichtbares Klickfeld ueber der Pflanze. Ein ItemDisplay hat
     * keinen Koerper, ohne dieses Feld liesse sich nicht ernten.
     */
    private void feldSetzen(Location ort) {
        Location mitte = ort.clone().add(0.5, 0.0, 0.5);
        for (Entity e : mitte.getWorld().getNearbyEntities(mitte, 0.4, 1.0, 0.4)) {
            if (e instanceof Interaction
                    && e.getPersistentDataContainer().has(keyFeld, PersistentDataType.INTEGER)) {
                return;          // steht schon
            }
        }
        Interaction i = mitte.getWorld().spawn(mitte, Interaction.class);
        i.setInteractionWidth(0.8f);
        i.setInteractionHeight(1.0f);
        i.setResponsive(true);
        i.setPersistent(true);
        i.getPersistentDataContainer().set(keyFeld, PersistentDataType.INTEGER, 1);
    }
}
