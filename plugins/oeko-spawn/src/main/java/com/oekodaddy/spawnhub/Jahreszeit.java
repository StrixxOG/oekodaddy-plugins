package com.oekodaddy.spawnhub;

import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

public final class Jahreszeit {
    private final JavaPlugin plugin;
    private boolean lastWinterState = false;
    private boolean initialized = false;

    public Jahreszeit(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Gilt gerade der Winterplatz? Liest "winter.ab" und "winter.bis"
     * als JJJJ-MM-TT.
     * ab gilt ab 00:00 dieses Tages, bis einschliesslich des ganzen
     * Tages "bis" - deshalb wird mit isAfter/isBefore auf LocalDate
     * verglichen und NICHT mit einem Zeitstempel.
     * Laesst sich ein Datum nicht lesen, false zurueckgeben und
     * einmal mit plugin.getLogger().warning melden - ein Tippfehler
     * in der config darf den Spawn nicht lahmlegen.
     * Steht bis VOR ab, gilt der Zeitraum ueber den Jahreswechsel
     * (z.B. 29.11. bis 06.01.): dann ist Winter, wenn heute NACH ab
     * ODER VOR bis liegt.
     */
    public boolean winter() {
        String abStr = plugin.getConfig().getString("winter.ab");
        String bisStr = plugin.getConfig().getString("winter.bis");
        if (abStr == null || bisStr == null) return false;

        LocalDate ab, bis;
        try {
            ab = LocalDate.parse(abStr, DateTimeFormatter.ISO_LOCAL_DATE);
            bis = LocalDate.parse(bisStr, DateTimeFormatter.ISO_LOCAL_DATE);
        } catch (DateTimeParseException e) {
            plugin.getLogger().warning("Config winter.ab oder winter.bis ungültig: " + e.getMessage());
            return false;
        }

        LocalDate heute = LocalDate.now();
        if (bis.isBefore(ab)) {
            // Logik für Jahreswechsel: Zeitraum erstreckt sich über das Kalenderjahr
            return !heute.isBefore(ab) || !heute.isAfter(bis);
        }
        return !heute.isBefore(ab) && !heute.isAfter(bis);
    }

    public int mitteX() {
        return winter() ? plugin.getConfig().getInt("winter.x") : plugin.getConfig().getInt("spawn.x");
    }

    public int mitteY() {
        return winter() ? plugin.getConfig().getInt("winter.y") : plugin.getConfig().getInt("spawn.y");
    }

    public int mitteZ() {
        return winter() ? plugin.getConfig().getInt("winter.z") : plugin.getConfig().getInt("spawn.z");
    }

    public int radius() {
        return winter() ? Math.max(12, plugin.getConfig().getInt("winter.radius")) : plugin.getConfig().getInt("spawn.radius");
    }

    /**
     * Liefert die Ankunftsposition.
     * Im Winter sieben Blöcke südlich der Mitte, damit Spieler nicht im Weihnachtsbaum stehen.
     */
    public Location ankunft(World welt) {
        if (winter()) {
            return new Location(welt, mitteX() + 0.5, mitteY() + 1, mitteZ() + 7.5, 180f, 0f);
        }
        return new Location(welt, mitteX() + 0.5, mitteY() + 1, mitteZ() + 0.5, 0f, 0f);
    }

    /** Abstand der Torbogen von der Mitte - immer Radius minus 6. */
    public int torAbstand() {
        return Math.max(4, radius() - 6);
    }

    public Location torLinks(World welt) {
        return new Location(welt, mitteX() - torAbstand() + 0.5, mitteY() + 1, mitteZ(), 0f, 0f);
    }

    public Location torRechts(World welt) {
        return new Location(welt, mitteX() + torAbstand() + 0.5, mitteY() + 1, mitteZ(), 0f, 0f);
    }

    /** Der dritte Durchgang steht im Süden - nur im Winter. */
    public Location torSued(World welt) {
        return new Location(welt, mitteX() + 0.5, mitteY() + 1, mitteZ() + torAbstand(), 0f, 0f);
    }

    /**
     * Erkennt Zustandswechsel, um den Weltspawn genau einmal umzusetzen.
     */
    public boolean hatGewechselt() {
        boolean aktuell = winter();
        if (!initialized) {
            lastWinterState = aktuell;
            initialized = true;
            return false;
        }
        boolean gewechselt = aktuell != lastWinterState;
        lastWinterState = aktuell;
        return gewechselt;
    }
}
