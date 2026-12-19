# Ökodaddy – Minecraft-Plugins

Eigene Paper-Plugins für den Minecraft-Server **Ökodaddy Survival** (`mc.oekodaddy.com`) – ein Survival-Server mit Wirtschaft, Gärten, Städten und Berufen. Teil des [Daddyverse](https://oekodaddy.com).

## Plugins

| Plugin | Zweck |
|---|---|
| `oeko-api` | Gemeinsame Schnittstellen aller Ökodaddy-Plugins. Tut selbst nichts. |
| `oeko-aufgaben` | Tagesaufgaben und Treuebelohnung |
| `oeko-berufe` | Berufe mit Lohn fuer Arbeit |
| `oeko-edit` | Eigener Welteditor - Auswahl, Fuellen, Ersetzen, Kopieren, Rueckgaengig |
| `oeko-farm` | Farmwelt mit geschuetztem Spawn, Nether und End |
| `oeko-garten` | Grow-a-Garden-Variante - Samen, Echtzeit-Wachstum, Mutationen |
| `oeko-gruen` | Grünkonto - nachpflanzen zahlt sich aus |
| `oeko-laden` | Spielershops per Truhe und Schild |
| `oeko-meilenstein` | Langzeit-Quests mit verzauberten Belohnungen |
| `oeko-rechte` | Rechte und Gruppen - Vorbild GroupManager, Code eigen |
| `oeko-reisen` | Heimatpunkte, Warps und Spielerteleport |
| `oeko-schrift` | Schwebende Texte in der Welt |
| `oeko-schutz` | Eigener AntiCheat: Reichweite, Nuker, Fly, Speed, Erntebots |
| `oeko-spawn` | Spawn mit Durchlauf-Portalen |
| `oeko-stadt` | CityBuild - Grundstuecke kaufen, erweitern, schuetzen |
| `oeko-tafel` | Seitenleiste mit Bereich, Kontostand und Spielzeit |
| `oeko-taschen` | Getrennte Inventare je Weltgruppe |
| `oeko-tausch` | Handel zwischen Spielern mit Items und Sprossen |
| `oeko-team` | Kick und Bann mit Pflichtbegruendung und Discord-Log |
| `oeko-titel` | Kaufbare Namenstitel |
| `oeko-welten` | Eigene Welten fuer Garten und Stadt, mit Strassenraster |
| `oeko-wirtschaft` | Sprossen – die Währung des Ökodaddy-Netzwerks |

Alle Befehle: [docs/BEFEHLE.md](docs/BEFEHLE.md) (Deutsch) · [docs/COMMANDS-EN.md](docs/COMMANDS-EN.md) (English)

## Bauen

Voraussetzung: Java 21 und Maven. Jedes Plugin ist ein eigenes Maven-Projekt; `oeko-api` zuerst bauen und lokal installieren:

```bash
cd plugins/oeko-api && mvn -q install
cd ../oeko-garten && mvn -q package   # Ergebnis: target/*.jar
```

Läuft auf Paper 1.21.x.

## Wie die Plugins entstehen

Die Plugins werden mit lokalen Sprachmodellen (Qwen auf einer eigenen GPU) gegen automatische Tests gebaut; Claude plant, schreibt die Tests und prüft die Ergebnisse. Jede Änderung muss einen Server-Neustart überstehen.

## Lizenz

MIT – siehe [LICENSE](LICENSE).
