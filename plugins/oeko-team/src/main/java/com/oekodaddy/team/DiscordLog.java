package com.oekodaddy.team;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

public final class DiscordLog {

    private final JavaPlugin plugin;

    public DiscordLog(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    // JSON-Strings maskieren (Falle: Anfuehrungszeichen und Backslash)
    private String maskiere(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"");
    }

    /**
     * Sende eine Massnahme als Discord-Einbettung.
     * Laeuft asynchron. Bei leerem Webhook oder HTTP-Fehler: ruhig verfahren.
     */
    public void melden(String titel, int farbe, String spieler,
                       String team, String grund, String dauer) {
        String url = plugin.getConfig().getString("discord.webhook", "");
        if (url == null || url.isEmpty()) return;

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                String ts = DateTimeFormatter.ISO_INSTANT.format(
                        Instant.now().atZone(ZoneOffset.UTC).toInstant());

                String mSpieler  = maskiere(spieler);
                String mTeam     = maskiere(team);
                String mGrund    = maskiere(grund);
                String mDauer    = maskiere(dauer);
                String mTitel    = maskiere(titel);

                // Kein Java-Textblock (nie drei Anfuehrungszeichen hintereinander)
                String json = "{\"username\":\"\u00d6kodaddy Team-Log\","
                        + "\"embeds\":["
                        + "{\"title\":\"" + mTitel + "\","
                        + "\"color\":" + farbe + ","
                        + "\"fields\":["
                        + "{\"name\":\"Spieler\",\"value\":\"" + mSpieler + "\",\"inline\":true},"
                        + "{\"name\":\"Von\",\"value\":\"" + mTeam + "\",\"inline\":true},"
                        + "{\"name\":\"Dauer\",\"value\":\"" + mDauer + "\",\"inline\":true},"
                        + "{\"name\":\"Grund\",\"value\":\"" + mGrund + "\"}"
                        + "],"
                        + "\"timestamp\":\"" + ts + "\"}"
                        + "]}\n";

                HttpClient client = HttpClient.newBuilder()
                        .connectTimeout(java.time.Duration.ofSeconds(10))
                        .build();

                HttpRequest req = HttpRequest.newBuilder()
                        .uri(java.net.URI.create(url))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(json))
                        .build();

                HttpResponse<Void> resp = client.send(req, HttpResponse.BodyHandlers.discarding());
                int status = resp.statusCode();
                if (status != 204 && status != 200) {
                    plugin.getLogger().warning("Discord-Webhook antwortete mit " + status);
                }
            } catch (Exception ex) {
                // DISCORD-AUSFALL darf keinen Bann verhindern
                plugin.getLogger().warning("Discord-Log fehlgeschlagen: " + ex.getMessage());
            }
        });
    }
}
