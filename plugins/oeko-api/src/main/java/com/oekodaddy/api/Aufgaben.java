package com.oekodaddy.api;

import java.util.UUID;

/**
 * Der Vertrag fuer die Tagesaufgaben.
 *
 * OekoAufgaben meldet eine Umsetzung davon im ServicesManager an. Andere
 * Plugins melden hier nur Fortschritt und muessen nicht wissen, welche
 * Aufgaben es gerade gibt:
 *
 *   Aufgaben a = Bukkit.getServicesManager().load(Aufgaben.class);
 *   if (a != null) a.fortschritt(spieler, "ernten", 1);
 *
 * Die Pruefung auf null ist Pflicht - OekoAufgaben darf fehlen duerfen,
 * ohne dass Garten oder Stadt deshalb stehenbleiben.
 */
public interface Aufgaben {

    /**
     * Meldet einen Schritt in Richtung einer Aufgabe.
     *
     * @param art   Art der Taetigkeit, z.B. "ernten", "pflanzen",
     *              "verkaufen" (Stueckzahl) oder "sprossen" (Betrag)
     * @param menge wieviel davon - bei "ernten" die Zahl der Pflanzen,
     *              bei "sprossen" der verdiente Betrag
     */
    void fortschritt(UUID spieler, String art, int menge);
}
