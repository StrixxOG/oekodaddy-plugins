package com.oekodaddy.welten;

import org.bukkit.Bukkit;
import org.bukkit.Difficulty;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.GameRule;
import org.bukkit.plugin.java.JavaPlugin;
import java.util.*;

public final class OekoWelten extends JavaPlugin implements CommandExecutor, TabCompleter, org.bukkit.event.Listener {
    private final Map<String, WeltGenerator> generatoren = new LinkedHashMap<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        generatorenLesen();
        for (String name : generatoren.keySet()) {
            weltLaden(name);
        }
        PluginCommand cl = getCommand("stadtlaternen");
        if (cl != null) cl.setExecutor(this);
        abtrag = new Grundabtrag(this);
        for (String b : new String[] { "tag", "mittag", "nacht", "sonne",
                                       "regen", "gewitter", "biomglaetten",
                                       "bedrockweg" }) {
            PluginCommand pc = getCommand(b);
            if (pc != null) pc.setExecutor(this);
        }
        PluginCommand c = getCommand("welten");
        if (c != null) {
            c.setExecutor(this);
            c.setTabCompleter(this);
        }
        getLogger().info("OekoWelten bereit, " + generatoren.size() + " Welten.");
    }

    private void generatorenLesen() {
        ConfigurationSection sec = getConfig().getConfigurationSection("welten");
        if (sec == null) return;
        for (String name : sec.getKeys(false)) {
            ConfigurationSection sub = sec.getConfigurationSection(name);
            if (sub == null) continue;
            try {
                int feld = sub.getInt("feld");
                int weg = sub.getInt("weg");
                int hoehe = sub.getInt("hoehe");
                Material oben = material(sub, "oben");
                Material belag = material(sub, "belag");
                Material strich = material(sub, "strich");
                Material unter = material(sub, "unter");
                Material tief = material(sub, "tief");
                int rand = sub.getInt("rand", 0);
                Material beet = material(sub, "beet");
                Material wasser = material(sub, "wasser");
                Material pfosten = material(sub, "laterne-pfosten");
                Material licht = material(sub, "laterne-licht");
                int lampenHoehe = sub.getInt("laterne-hoehe", 4);
                // Inselwelt statt durchgehendem Raster: zwischen den
                // Parzellen bleibt nichts, und die Insel ist nur ein paar
                // Bloecke dick.
                boolean insel = sub.getBoolean("insel", false);
                int inselTiefe = sub.getInt("insel-tiefe", 5);
                String biom = sub.getString("biom", "PLAINS");

                // Im Inselmodus gibt es keine Wege - belag darf dort fehlen.
                // Gebraucht werden nur die Bloecke der Insel selbst.
                if (oben == null || unter == null || tief == null
                        || (!insel && belag == null)) {
                    getLogger().warning("Ungueltige Materialien fuer Welt " + name);
                    continue;
                }
                generatoren.put(name, new WeltGenerator(feld, weg, hoehe, oben, belag, strich, unter, tief, rand, beet, wasser, pfosten, licht, lampenHoehe, insel, inselTiefe, biom));
            } catch (Exception e) {
                getLogger().warning("Fehler beim Lesen der Welt " + name + ": " + e.getMessage());
            }
        }
    }

    private static Material material(ConfigurationSection sec, String schluessel) {
        String text = sec.getString(schluessel, "");
        if (text == null || text.isBlank()) return null;
        return Material.matchMaterial(text);
    }

    /**
     * Laedt die Welt oder legt sie an, wenn es sie noch nicht gibt.
     * Der Generator muss bei JEDEM Start mitgegeben werden - sonst wuerde
     * der Server die Welt beim naechsten Mal mit der Standarderzeugung
     * weiterbauen und das Raster waere ab dort zerrissen.
     */
    private World weltLaden(String name) {
        World da = Bukkit.getWorld(name);
        if (da != null) return da;
        WeltGenerator gen = generatoren.get(name);
        if (gen == null) return null;
        WorldCreator wc = new WorldCreator(name);
        wc.environment(World.Environment.NORMAL);
        wc.generator(gen);
        wc.generateStructures(false);
        World w = wc.createWorld();
        if (w != null) {
            w.setSpawnFlags(false, false);
            w.setGameRule(GameRule.DO_MOB_SPAWNING, false);
            w.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
            // Ohne Wetter faellt kein Schnee, und ohne Feuerausbreitung
            // brennt kein Beet ab.
            w.setGameRule(GameRule.DO_FIRE_TICK, false);
            w.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
            // Ohne Wettertakt bleibt das Wetter so stehen, wie es beim
            // Speichern war - ein Regentag waere sonst fuer immer.
            w.setStorm(false);
            w.setThundering(false);
            w.setWeatherDuration(Integer.MAX_VALUE);
            w.setClearWeatherDuration(Integer.MAX_VALUE);
            w.setTime(6000L);
            w.setDifficulty(Difficulty.PEACEFUL);
            getLogger().info("Welt " + name + " bereit.");
        } else {
            getLogger().warning("Welt " + name + " konnte nicht angelegt werden.");
        }
        return w;
    }

    /**
     * Wo darf kein Eis und kein Schnee entstehen? Vorgabe ist ueberall -
     * genau daran lag es, dass am Spawn das Wasser weiter zufror, denn
     * der liegt in der Hauptwelt und nicht in einer unserer eigenen.
     */
    private boolean eisVerboten(World w) {
        if (w == null) return false;
        if (getConfig().getBoolean("eisverbot-ueberall", true)) return true;
        return generatoren.containsKey(w.getName().toLowerCase());
    }

    /**
     * Setzt Tageszeit oder Wetter. Welcher Befehl gemeint war, steht im
     * Namen - so braucht es keine Unterbefehle.
     */
    private boolean befehlWetter(CommandSender sender, String name) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("§cDas geht nur im Spiel.");
            return true;
        }
        World w = p.getWorld();
        if (name.equals("tag")) {
            w.setTime(1000L);
            p.sendMessage("§aEs ist jetzt Tag.");
        } else if (name.equals("mittag")) {
            w.setTime(6000L);
            p.sendMessage("§aEs ist jetzt Mittag.");
        } else if (name.equals("nacht")) {
            w.setTime(14000L);
            p.sendMessage("§aEs ist jetzt Nacht.");
        } else if (name.equals("sonne")) {
            w.setStorm(false);
            w.setThundering(false);
            w.setClearWeatherDuration(Integer.MAX_VALUE);
            p.sendMessage("§aDie Sonne scheint.");
        } else if (name.equals("regen")) {
            w.setThundering(false);
            w.setStorm(true);
            w.setWeatherDuration(12000);
            p.sendMessage("§aEs regnet.");
        } else if (name.equals("gewitter")) {
            w.setStorm(true);
            w.setThundering(true);
            w.setThunderDuration(12000);
            p.sendMessage("§aEin Gewitter zieht auf.");
        } else {
            return false;
        }
        return true;
    }

    /**
     * Macht aus allen Biomen im Umkreis ein einziges mildes Biom. Nur so
     * hoert das Zufrieren dauerhaft auf: der Riegel auf die Ereignisse
     * haelt zwar Eis ab, aber im kalten Biom bleibt Schnee auf den
     * Bloecken und Wasser sieht falsch aus.
     */
    private Grundabtrag abtrag;

    /**
     * Traegt den Bedrockboden in bereits erzeugten Chunks ab. Der
     * Generator legt ihn im Inselmodus nicht mehr an, aber was einmal
     * erzeugt wurde, liegt weiter da.
     */
    private boolean befehlBedrock(CommandSender sender, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("§cDas geht nur im Spiel - der Mittelpunkt ist deine Position.");
            return true;
        }
        int radius = 200;
        if (args.length >= 1) {
            try {
                radius = Integer.parseInt(args[0]);
            } catch (NumberFormatException ex) {
                p.sendMessage("§cDas ist keine Zahl. §7/bedrockweg [Radius]");
                return true;
            }
        }
        if (radius < 16) radius = 16;
        if (radius > 2000) radius = 2000;
        abtrag.starten(p.getWorld(), p.getLocation().getBlockX(),
                       p.getLocation().getBlockZ(), radius, p);
        return true;
    }

    private boolean befehlBiom(CommandSender sender, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage("§cDas geht nur im Spiel - der Mittelpunkt ist deine Position.");
            return true;
        }
        int radius = 200;
        if (args.length >= 1) {
            try {
                radius = Integer.parseInt(args[0]);
            } catch (NumberFormatException ex) {
                p.sendMessage("§cDas ist keine Zahl. §7/biomglaetten [Radius]");
                return true;
            }
        }
        if (radius < 16) radius = 16;
        if (radius > 512) radius = 512;
        org.bukkit.block.Biome ziel = org.bukkit.Registry.BIOME.get(
                org.bukkit.NamespacedKey.minecraft(
                        getConfig().getString("biom", "plains").toLowerCase()));
        if (ziel == null) {
            p.sendMessage("§cDas Biom aus der Konfiguration gibt es nicht.");
            return true;
        }
        World w = p.getWorld();
        int mx = p.getLocation().getBlockX(), mz = p.getLocation().getBlockZ();
        int unten = w.getMinHeight(), oben = w.getMaxHeight() - 1;
        long n = 0;
        for (int x = mx - radius; x <= mx + radius; x++) {
            for (int z = mz - radius; z <= mz + radius; z++) {
                // Biome liegen in Saeulen von vier Bloecken Hoehe vor;
                // jede vierte Ebene zu setzen reicht und spart das meiste.
                for (int y = unten; y <= oben; y += 4) {
                    w.setBiome(x, y, z, ziel);
                }
                n++;
            }
        }
        p.sendMessage("§a" + n + " Spalten auf §f" + ziel.getKey().getKey()
                      + "§a gesetzt. §7Neu laden oder neu einloggen, damit du es siehst.");
        return true;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        String bn = cmd.getName().toLowerCase();
        if (bn.equals("tag") || bn.equals("mittag") || bn.equals("nacht")
                || bn.equals("sonne") || bn.equals("regen") || bn.equals("gewitter")) {
            if (!sender.hasPermission("oeko.welten.wetter")) {
                sender.sendMessage("§cDafür fehlt dir das Recht.");
                return true;
            }
            return befehlWetter(sender, bn);
        }
        if (!sender.hasPermission("oeko.admin")) {
            sender.sendMessage("§cDafür fehlt dir das Recht.");
            return true;
        }
        if (bn.equals("biomglaetten")) {
            return befehlBiom(sender, args);
        }
        if (bn.equals("bedrockweg")) {
            return befehlBedrock(sender, args);
        }
        if (cmd.getName().equalsIgnoreCase("stadtlaternen")) {
            return befehlLaternenMitte(sender, args);
        }
        if (args.length == 0) return befehlListe(sender);
        String a = args[0].toLowerCase();
        if (a.equals("liste")) return befehlListe(sender);
        if (a.equals("tp")) return befehlTp(sender, args);
        if (a.equals("neu")) return befehlNeu(sender, args);
        if (a.equals("laternen")) return befehlLaternen(sender, args);
        return befehlListe(sender);
    }


    /**
     * Haelt Eis und Schnee aus unseren Welten heraus.
     *
     * In einem kalten Biom gefriert stehendes Wasser - bei uns waren das die
     * Bewaesserungsrinnen in den Beeten, und darunter trocknete der
     * Ackerboden aus. Das Biom festzulegen hilft nur fuer neu erzeugte
     * Chunks; dieser Riegel wirkt auch im vorhandenen Gelaende.
     */
    @org.bukkit.event.EventHandler(ignoreCancelled = true)
    public void aufEisbildung(org.bukkit.event.block.BlockFormEvent e) {
        if (!eisVerboten(e.getBlock().getWorld())) return;
        org.bukkit.Material m = e.getNewState().getType();
        if (m == org.bukkit.Material.ICE || m == org.bukkit.Material.FROSTED_ICE
                || m == org.bukkit.Material.SNOW || m == org.bukkit.Material.SNOW_BLOCK) {
            e.setCancelled(true);
        }
    }

    /** Dasselbe fuer Schnee, der sich von Nachbarbloecken ausbreitet. */
    @org.bukkit.event.EventHandler(ignoreCancelled = true)
    public void aufAusbreitung(org.bukkit.event.block.BlockSpreadEvent e) {
        if (!eisVerboten(e.getBlock().getWorld())) return;
        org.bukkit.Material m = e.getNewState().getType();
        if (m == org.bukkit.Material.ICE || m == org.bukkit.Material.SNOW) {
            e.setCancelled(true);
        }
    }

    private boolean befehlListe(CommandSender s) {
        s.sendMessage("§2=== Ökodaddy-Welten ===");
        for (String name : generatoren.keySet()) {
            World w = Bukkit.getWorld(name);
            String status;
            if (w != null) {
                status = "§ageladen (" + w.getLoadedChunks().length + " Chunks)";
            } else {
                status = "§cnicht geladen";
            }
            s.sendMessage("§7- §f" + name + " " + status);
        }
        return true;
    }

    private boolean befehlTp(CommandSender s, String[] args) {
        if (!(s instanceof Player)) {
            s.sendMessage("§cNur Spieler duerfen sich teleportieren.");
            return true;
        }
        if (args.length < 2) {
            s.sendMessage("§cBitte gib einen Weltnamen an.");
            return true;
        }
        World w = weltLaden(args[1]);
        if (w == null) {
            s.sendMessage("§cDiese Welt kenne ich nicht.");
            return true;
        }
        ((Player) s).teleport(w.getSpawnLocation());
        s.sendMessage("§aDu wurdest zu " + w.getName() + " teleportiert.");
        return true;
    }

    private boolean befehlNeu(CommandSender s, String[] args) {
        if (args.length < 2) {
            s.sendMessage("§cBitte gib einen Weltnamen an.");
            return true;
        }
        String name = args[1];
        World w = weltLaden(name);
        if (w != null) {
            s.sendMessage("§aWelt " + name + " wurde erfolgreich geladen.");
        } else {
            s.sendMessage("§cWelt " + name + " konnte nicht angelegt werden.");
        }
        return true;
    }

    /**
     * Setzt Laternen rund um den Spieler nach. Der Generator baut sie nur
     * beim Erzeugen eines Chunks; schon begangenes Gelaende bleibt sonst
     * dunkel. Ein Weltreset kommt nicht in Frage - dort stehen Bauten.
     */
    /**
     * Versetzt die Laternen von der Ecke der Kreuzung in deren Mitte. Fuer
     * Gelaende, das schon mit der alten Regel erzeugt wurde - der Generator
     * selbst erreicht nur neue Chunks.
     */
    private boolean befehlLaternenMitte(CommandSender s, String[] args) {
        if (!(s instanceof Player p)) {
            s.sendMessage("§cDas geht nur im Spiel - der Mittelpunkt ist deine Position.");
            return true;
        }
        int radius = 200;
        if (args.length >= 1) {
            try {
                radius = Integer.parseInt(args[0]);
            } catch (NumberFormatException ex) {
                s.sendMessage("§cDas ist keine Zahl. §7/stadtlaternen [Radius]");
                return true;
            }
        }
        if (radius < 16) radius = 16;
        if (radius > 512) radius = 512;
        World w = p.getWorld();
        WeltGenerator g = generatoren.get(w.getName().toLowerCase());
        if (g == null) {
            s.sendMessage("§cFür die Welt " + w.getName() + " gibt es keinen eigenen Generator.");
            return true;
        }
        s.sendMessage("§7Versetze Laternen im Umkreis von §f" + radius + "§7 Blöcken ...");
        int versetzt = g.laternenUmsetzen(w, p.getLocation().getBlockX(),
                                          p.getLocation().getBlockZ(), radius);
        if (versetzt == 0) {
            s.sendMessage("§7Nichts versetzt - entweder stehen sie schon mittig, oder diese Welt hat keine Laternen.");
        } else {
            s.sendMessage("§a" + versetzt + " Laternen in die Mitte der Kreuzung gesetzt.");
        }
        return true;
    }

    private boolean befehlLaternen(CommandSender s, String[] args) {
        if (!(s instanceof Player p)) {
            s.sendMessage("§cDas geht nur im Spiel - der Mittelpunkt ist deine Position.");
            return true;
        }
        if (!p.hasPermission("oeko.admin")) {
            s.sendMessage("§cDafür fehlt dir das Recht.");
            return true;
        }
        int radius = 200;
        if (args.length >= 2) {
            try {
                radius = Integer.parseInt(args[1]);
            } catch (NumberFormatException ex) {
                s.sendMessage("§cDas ist keine Zahl.");
                return true;
            }
        }
        // Obergrenze, sonst steht der Server minutenlang still.
        if (radius < 16) radius = 16;
        if (radius > 512) radius = 512;

        World w = p.getWorld();
        WeltGenerator g = generatoren.get(w.getName().toLowerCase());
        if (g == null) {
            s.sendMessage("§cFür die Welt " + w.getName() + " gibt es keinen eigenen Generator.");
            return true;
        }
        s.sendMessage("§7Setze Laternen im Umkreis von §f" + radius + "§7 Blöcken ...");
        int gesetzt = g.laternenNachruesten(w, p.getLocation().getBlockX(),
                                            p.getLocation().getBlockZ(), radius);
        if (gesetzt == 0) {
            s.sendMessage("§7Nichts gesetzt - entweder hat diese Welt keine Laternen, oder es stehen schon welche.");
        } else {
            s.sendMessage("§a" + gesetzt + " Laternen nachgesetzt.");
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        if (args.length == 1) {
            return Arrays.asList("liste", "tp", "neu", "laternen");
        }
        if (args.length == 2) {
            String a = args[0].toLowerCase();
            if (a.equals("tp") || a.equals("neu") || a.equals("laternen")) {
                return new ArrayList<>(generatoren.keySet());
            }
        }
        return Collections.emptyList();
    }
}
