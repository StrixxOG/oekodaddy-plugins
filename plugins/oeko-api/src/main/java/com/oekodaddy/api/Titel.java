package com.oekodaddy.api;

import java.util.UUID;

/**
 * Der Vertrag fuer gekaufte Namenstitel.
 *
 * OekoTitel meldet eine Umsetzung davon im ServicesManager an. OekoRechte
 * fragt hier nach, bevor es den Praefix der Gruppe benutzt:
 *
 *   Titel t = Bukkit.getServicesManager().load(Titel.class);
 *   String eigener = t == null ? "" : t.titelVon(spieler);
 *
 * Die Pruefung auf null ist Pflicht - OekoTitel darf fehlen duerfen, ohne
 * dass Chat und Spielerliste deshalb stehenbleiben.
 */
public interface Titel {

    /**
     * Der gewaehlte Titel eines Spielers, roh mit &-Farbcodes, zum
     * Beispiel "&6[Bergmann]". Leerer Text heisst: keiner gewaehlt,
     * dann gilt der Praefix seiner Gruppe.
     */
    String titelVon(UUID spieler);
}
