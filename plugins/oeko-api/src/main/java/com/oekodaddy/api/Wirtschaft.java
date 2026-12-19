package com.oekodaddy.api;

import java.util.List;
import java.util.UUID;

/**
 * Der Vertrag fuer die Sprossen-Waehrung.
 *
 * OekoWirtschaft meldet eine Umsetzung davon im Bukkit-ServicesManager an.
 * Alle anderen Oekodaddy-Plugins holen sie sich dort und reden nur ueber
 * dieses Interface - so haengt kein Plugin am Quelltext eines anderen.
 *
 *   Wirtschaft w = Bukkit.getServicesManager().load(Wirtschaft.class);
 */
public interface Wirtschaft {

    /** Kontostand in Sprossen. Unbekannte Spieler haben 0. */
    double stand(UUID spieler);

    /** true, wenn mindestens dieser Betrag vorhanden ist. */
    boolean hatGenug(UUID spieler, double betrag);

    /**
     * Bucht Sprossen auf. Negative Betraege werden abgelehnt.
     * @param grund kurzer Klartext fuers Kassenbuch, z.B. "Setzling gepflanzt"
     */
    boolean gutschreiben(UUID spieler, double betrag, String grund);

    /** Bucht ab. Gibt false zurueck, wenn das Konto nicht reicht. */
    boolean abbuchen(UUID spieler, double betrag, String grund);

    /** Ueberweisung von Spieler zu Spieler. false, wenn das Konto nicht reicht. */
    boolean ueberweisen(UUID von, UUID nach, double betrag);

    /** Betrag als Text, z.B. "128,50 Sprossen". */
    String formatieren(double betrag);

    /** Bestenliste, absteigend. */
    List<Eintrag> bestenliste(int anzahl);

    /** Ein Eintrag der Bestenliste. */
    record Eintrag(UUID spieler, String name, double stand) { }
}
