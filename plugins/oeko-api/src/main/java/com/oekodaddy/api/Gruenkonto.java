package com.oekodaddy.api;

import java.util.UUID;

/**
 * Der Vertrag fuers Gruenkonto - die Oekodaddy-Hausregel in Zahlen.
 *
 * Wer nachpflanzt, steigt. Wer rodet und liegen laesst, faellt.
 * OekoGruen meldet eine Umsetzung im ServicesManager an; OekoBerufe
 * fragt sie ab, um den Foerster-Lohn zu sperren, wenn jemand zu tief steht.
 */
public interface Gruenkonto {

    /** Aktueller Stand. Startwert ist 0, kann negativ werden. */
    int stand(UUID spieler);

    /** Veraendert den Stand um delta und gibt den neuen Stand zurueck. */
    int aendern(UUID spieler, int delta, String grund);

    /**
     * true, wenn der Spieler ueber der Sperrgrenze liegt.
     * Darunter zahlen gruene Berufe nicht mehr aus.
     */
    boolean darfErnten(UUID spieler);

    /** Die konfigurierte Sperrgrenze, z.B. -10. */
    int sperrgrenze();

    /** Wie viele Baeume der Spieler gefaellt und wie viele er ersetzt hat. */
    int gefaellt(UUID spieler);

    int gepflanzt(UUID spieler);
}
