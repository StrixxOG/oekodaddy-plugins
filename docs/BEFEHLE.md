# Ökodaddy-Plugins — vollständige Befehlsliste

Stand 22.10.2026, 07:05 · Server `OekoSurvival01`, Paper 1.21.11 · **10 Plugins**

**Prüfspalte:** `✅` über die Serverkonsole bestätigt · `👤` nur im Spiel prüfbar (Befehl ist registriert und stürzt nicht ab)


---

## 💰 OekoWirtschaft — die Währung „Sprossen"

| Befehl | Was er tut | Recht | Geprüft |
|---|---|---|---|
| `/sprossen` | eigener Kontostand | — | 👤 |
| `/sprossen <Name>` | fremder Kontostand | — | ✅ |
| `/zahlen <Name> <Betrag>` | Sprossen überweisen | — | 👤 |
| `/bestenliste` | die zehn reichsten | — | ✅ |
| `/oekoeco give <Name> <Betrag>` | gutschreiben | `oeko.admin` | ✅ |
| `/oekoeco take <Name> <Betrag>` | abbuchen | `oeko.admin` | ✅ |
| `/oekoeco set <Name> <Betrag>` | Stand setzen | `oeko.admin` | ✅ |

`startguthaben: 50.0` · jede Buchung mit Zeitstempel in `plugins/OekoWirtschaft/kassenbuch.log`

---

## 🌱 OekoGruen — das Grünkonto

| Befehl | Was er tut | Geprüft |
|---|---|---|
| `/gruen [Name]` | Grünkonto ansehen | ✅ |
| `/gruenliste` | die zehn grünsten | ✅ |

**Ohne Befehl:** Setzling **+6 Punkte, +2 Sprossen** · Stamm **−1** · eigenen Setzling wieder abgebaut → alles zurückgebucht · unter **−10** zahlt grüne Arbeit nicht mehr

`punkte-pro-setzling: 6` · `punkte-pro-stamm: 1` · `lohn-pro-setzling: 2.0` · `bezahlte-setzlinge-pro-stunde: 30` · `sperrgrenze: -10` · `ruecknahme-fenster-minuten: 120`

**Mit echten Daten bestätigt:** MinenBauerTV 11 gefällt / 7 gepflanzt, MeyKi700 39 Punkte.

---

## 🌾 OekoGarten — „Grow a Garden" für Minecraft

| Befehl | Was er tut | Geprüft |
|---|---|---|
| `/gartenshop` | Samenladen (wechselt alle 15 Min) | 👤 |
| `/garten` | deine Pflanzen mit Restzeit | 👤 |
| `/garten verkaufen` | Ernte zu Geld machen | 👤 |
| `/gartenliste` | größte Ernten aller Zeiten | ✅ |

**Ohne Befehl:** Samen per Rechtsklick auf **Ackerboden** · reife Pflanze abbauen = ernten

**13 Sorten:** Karotte (4 Min / 12) · Weizen · Kartoffel · Rote Bete · Kürbis · Melone · **Hanf** (45 Min / 320) · Süßbeere · Kakao · Glühbeere · Bambusriese · Chorusfrucht · **Weltenbaum** (4 Std / 7.500)

**7 Mutationen, beim ERNTEN gewürfelt:** Regenbogen ×50 (0,2 %) · Golden ×20 (1 %) · Gewittert ×8 · Gefroren ×5 · Mondlicht ×3 · Nass ×2 · Sonnengeküsst ×1,8
Dazu Gewicht 0,65–1,45 kg und 3 % Prachtexemplar (×2,5).

**Das Wachstum läuft weiter, auch wenn niemand online ist.**

---

## 🏙️ OekoStadt — CityBuild-Grundstücke

`/plot` ist gleichbedeutend mit `/stadt`.

| Befehl | Was er tut | Geprüft |
|---|---|---|
| `/stadt` | Hilfe | 👤 |
| `/stadt info` | wem gehört dieses Grundstück | 👤 |
| `/stadt kaufen` | Grundstück unter dir kaufen | 👤 |
| `/stadt verkaufen` | zurückgeben (60 %) | 👤 |
| `/stadt mitglied hinzu\|weg <Name>` | mitbauen erlauben | 👤 |
| `/stadt liste` | deine Grundstücke | 👤 |
| `/stadt tp <Nummer>` | zum eigenen Grundstück | 👤 |

Raster **32×32** mit **5 Blöcken Straße** · erstes Grundstück **2.500**, jedes weitere **×1,6** (2.500 → 4.000 → 6.400 → 10.240 …) · max. 6 je Spieler · Rasterrechnung mit `floorDiv`/`floorMod` auch im Negativen nachgerechnet

⚠️ **`welt:` ist noch leer** — sobald die CityBuild-Instanz steht, den Weltnamen eintragen, sonst gilt das Raster überall.

---

## ⛏️ OekoEdit — der eigene Welteditor

Alles braucht **`oeko.edit`**.

| Befehl | Was er tut |
|---|---|
| *goldene Axt* | Linksklick = Ecke 1, Rechtsklick = Ecke 2 |
| `/pos1` `/pos2` | Ecke auf die eigene Position |
| `/anzahl` | Größe der Auswahl |
| `/fuelle <Block>` | Auswahl füllen |
| `/ersetze <von> <nach>` | nur einen Blocktyp ersetzen |
| `/waende <Block>` | nur die vier Seitenflächen |
| `/zylinder <Block> <Radius> <Höhe>` | Zylinder um dich |
| `/kugel <Block> <Radius>` | Kugel um dich |
| `/kopiere` `/fuege` | Zwischenablage |
| `/rueckgaengig` | letzte Aktion zurück (15 Schritte) |
| `/oekoedit` | Hilfe |

Grenze **200.000 Blöcke** je Aktion · Blöcke werden ohne Physik gesetzt, damit nichts nachrutscht · ersetzt WorldEdit durch Eigenbau (GPL-Umbenennung wurde abgelehnt)

---

## 🏪 OekoLaden — Spielershops

| Befehl | Was er tut | Geprüft |
|---|---|---|
| `/laden` | Anleitung | ✅ |
| `/laden liste` | deine Läden | ✅ |

**Ohne Befehl:** Truhe aufstellen, Ware hinein, Schild daran —
Zeile 1 `[Laden]`, Zeile 2 Menge, Zeile 3 Preis.
**Rechtsklick kauft · Shift-Rechtsklick verkauft an den Laden.**

---

## 🔑 OekoRechte — Gruppen und Berechtigungen

Alles braucht **`oeko.rechte`**.

| Befehl | Was er tut | Geprüft |
|---|---|---|
| `/rechte gruppe liste` | alle Gruppen | ✅ |
| `/rechte gruppe neu <Name>` | Gruppe anlegen | ✅ |
| `/rechte gruppe loeschen <Name>` | Gruppe löschen (`standard` nicht) | ✅ |
| `/rechte gruppe erbt <Gruppe> <Eltern>` | Vererbung setzen | ✅ |
| `/rechte gruppe setze <Gruppe> <Recht> <ja\|nein\|weg>` | Recht setzen | ✅ |
| `/rechte gruppe praefix <Gruppe> <Text>` | Chat-Präfix | ✅ |
| `/rechte spieler gruppe <Spieler> <Gruppe>` | Spieler zuordnen | ✅ |
| `/rechte spieler setze <Spieler> <Recht> <ja\|nein\|weg>` | Einzelrecht | ✅ |
| `/rechte spieler info <Spieler>` | wirksame Rechte | ✅ |
| `/rechte neuladen` | von der Platte neu laden | ✅ |

Gruppenkette von oben nach unten, persönliche Rechte stechen alles · **`nein` kann ein geerbtes `ja` abschalten** · Schutz gegen Vererbungs-Kreise (max. 20 Schritte) · Standardgruppe entsteht automatisch

---

## 🧭 OekoReisen — Heime, Warps, Teleport

| Befehl | Was er tut | Recht | Geprüft |
|---|---|---|---|
| `/setzeheim [Name]` | Heimatpunkt setzen | — | 👤 |
| `/heim [Name]` | dorthin zurück | — | 👤 |
| `/heimliste` | deine Heime | — | 👤 |
| `/warp <Name>` | zu einem Warp | — | 👤 |
| `/warps` | alle Warps | — | 👤 |
| `/setzwarp <Name>` | Warp anlegen | `oeko.warp.setzen` | 👤 |
| `/spawn` | zum Serverspawn | — | 👤 |
| `/setzspawn` | Serverspawn festlegen | `oeko.admin` | 👤 |
| `/tpa <Spieler>` | Teleport-Anfrage | — | 👤 |
| `/tpja` `/tpnein` | annehmen / ablehnen | — | 👤 |

`heime-pro-spieler: 3` · `tpa-frist-sekunden: 60` · `/spawn` fällt auf den Weltspawn zurück

---

## 🧑‍🌾 OekoBerufe — Arbeit, die sich lohnt

| Befehl | Was er tut | Geprüft |
|---|---|---|
| `/berufe` | alle Berufe | ✅ |
| `/beruf` | deine Berufe und dein Verdienst | ✅ |
| `/beruf waehle <id>` | Beruf annehmen | ✅ |
| `/beruf weg <id>` | Beruf ablegen | ✅ |
| `/beruf liste` | Bestenliste nach Verdienst | ✅ |

| Beruf | zahlt für |
|---|---|
| **gaertner** | Ernten und Pflanzen |
| **foerster** | Holz **1,0** — Nachpflanzen **3,0** |
| **imker** | Bienen, Honig, Blüten |
| **techniker** | Redstone, Kupfer, Automatisierung |
| **baumeister** | Bauen in der Siedlung |
| **fischer** | Angeln |

`berufe-pro-spieler: 2` · **kein Beruf fürs Erzgraben** — Geld gibt es fürs Aufbauen · derselbe Block zahlt höchstens **einmal je Minute**

---

## 🔑 Rechte auf einen Blick

| Recht | Wofür |
|---|---|
| `oeko.admin` | `/oekoeco`, `/setzspawn`, fremde Pflanzen und Grundstücke |
| `oeko.edit` | sämtliche OekoEdit-Befehle |
| `oeko.rechte` | sämtliche OekoRechte-Befehle |
| `oeko.warp.setzen` | `/setzwarp` |

Alles andere ist für jeden Spieler offen.

---

## Was noch aussteht

1. **Die 👤-Befehle im Spiel durchklicken** — von der Konsole aus nicht prüfbar
2. **`welt:` in OekoStadt setzen**, sobald die CityBuild-Instanz steht
3. Garten-, Stadt- und Reisen-Befehle schweigen auf der Konsole; OekoEdit und OekoLaden antworten dort „nur im Spiel" — das sollte überall gleich sein
4. In OekoStadt wird `wirtschaft.formatieren(...)` zweimal ohne Null-Prüfung aufgerufen
5. OekoGruen bestraft das Abreißen selbst gebauter Holzhäuser wie Rodung
6. Garten-Früchte tragen ihren Wert im Item — im Kreativmodus per Mittelklick vervielfältigbar

## Neu seit 22.10.2026

### Samenhändler (OekoGarten 1.1.0)
Kein Befehl — auf jeder Gartenparzelle steht ein Dorfbewohner am Grasrand.
Rechtsklick öffnet dasselbe Fenster wie `/gartenshop`. Er ist unverwundbar,
bewegt sich nicht und handelt nicht wie ein normaler Dorfbewohner. Jeder
sieht nur den auf der eigenen Parzelle; beim Besuch fremder Gärten ist er
ausgeblendet. Fehlt er, wird er binnen fünf Sekunden nachgesetzt.

### Straßenlaternen (OekoWelten 1.2.0)
| Befehl | Recht | Was es tut |
|---|---|---|
| `/welten laternen [radius]` | `oeko.admin` | Setzt Laternen rund um die eigene Position nach. Vorgabe 200, Grenze 16–512 Blöcke. |

Neu erzeugte Chunks bekommen die Laternen automatisch — in Garten UND Stadt.
Schon begangenes Gelände braucht diesen Befehl, weil der Generator nur beim
Erzeugen eines Chunks läuft. Bestehende Bauten werden nicht angetastet:
gesetzt wird nur, wo die Säule frei ist. **Achtung:** ein großer Radius lädt
viele Chunks auf einmal und lässt den Server kurz stocken — 200 ist sicher.

### Ränge und Präfixe (OekoRechte 1.2.0)
Präfixe erscheinen jetzt im Chat, in der Tab-Liste und auf dem Namensschild
über dem Kopf.

| Rang | Gruppe | Präfix | Rechte |
|---|---|---|---|
| Administrator | `oekodaddy` | `&4ÖKODADDY` | `oeko.admin`, `oeko.rechte` (+ geerbt) |
| Moderator | `bio-bauer` | `&2Bio-Bauer` | `oeko.edit`, `oeko.warp.setzen` (+ geerbt) |
| Benutzer | `bauer` | `&aBauer` | — (Vorgabegruppe für neue Spieler) |

So setzt du selbst etwas um:
```
/rechte gruppe praefix <gruppe> &4TEXT      Präfix, &4 = Farbe
/rechte gruppe setze <gruppe> <recht> ja    Recht geben (nein / weg)
/rechte gruppe erbt <gruppe> <eltern>       Vererbung
/rechte spieler gruppe <name> <gruppe>      Spieler einordnen
/rechte spieler info <name>                 Nachsehen
```
Es gibt genau vier Rechte-Knoten: `oeko.admin`, `oeko.edit`, `oeko.rechte`,
`oeko.warp.setzen`. Ein Platzhalter wie `*` wird nicht ausgewertet.

In welcher Gruppe neue Spieler landen, steht in
`plugins/OekoRechte/config.yml` unter `standard-gruppe` (derzeit `bauer`).
Diese Gruppe lässt sich nicht löschen.

## Stand 22.10.2026 (Abend)

### Garten — OekoGarten 1.3.0
| Befehl | Was es tut |
|---|---|
| `/garten` | Führt in den **Schau-Garten**: jede der 13 Sorten einmal in voller Reife mit Schild (Name, Seltenheit, Kaufpreis, Wert). |
| `/garten home` | Zur eigenen Parzelle. `/garten start` tut dasselbe. |
| `/garten liste` | Deine Pflanzen mit Restzeit (stand früher auf `/garten` ohne Angabe). |
| `/garten verkaufen` | Ernte verkaufen. |
| `/garten schau` | *(oeko.admin)* Baut den Schau-Garten neu auf und bringt dich hin. |
| `/gartenshop` | Samenladen. |

**Nur in der Gartenwelt.** Die Sperre sitzt in `Gartenshop` selbst, nicht nur in
den Befehlen — sie greift deshalb für JEDEN Weg in den Laden: `/gartenshop`, den
Rechtsklick auf den Samenhändler und den Kauf-Klick im Fenster. Dazu `/garten
verkaufen`, Pflanzen und Ernten. In der Stadt oder einer Farmwelt passiert
nichts. Sonst wäre der Garten dort beliebig wiederholbar.

Pflanzungen, die noch aus der Zeit davor außerhalb der Gartenwelt liegen, werden
beim Start verworfen — sie wären sonst weder erntbar noch entfernbar.

Der Schau-Garten steht bei `schau-x`/`schau-z` (Vorgabe 4000/4000), weit weg vom
Parzellenraster: die Vergabe läuft spiralförmig von 0:0 nach außen und erreicht
diese Gegend praktisch nie.

### Stadt — OekoStadt 1.4.0
| Befehl | Was es tut |
|---|---|
| `/stadt rand` | Öffnet ein **Auswahlfenster** mit 23 Randmaterialien plus Abräum-Knopf. |
| `/stadt rand <Material>` | Direkt, ohne Fenster. |
| `/stadt rand weg` | Rand abräumen. |
| `/stadt zusammenlegen` | Vereint mit dem Grundstück, **in das du schaust** — keine Himmelsrichtung nötig. 5.000 Sprossen. |
| `/stadt zusammenlegen <nord\|sued\|ost\|west>` | Weiterhin möglich, etwa wenn du nach unten schaust. |

**Zusammengelegte Grundstücke zählen als EINE Fläche.** Der aufgelöste Weg
dazwischen gehört zum Grundstück: dort darf gebaut werden, `/stadt info` und
`/stadt rand` erkennen ihn, und der Rand läuft außen um die **gesamte** Form —
auch bei Ketten aus drei oder mehr Grundstücken.

**Ein vorhandener Rand wird ersetzt, nicht überbaut.** Mehrfaches `/stadt rand`
stapelt also nichts mehr. Fremde Bauten auf der Grenze bleiben unangetastet,
und abgeräumt wird nur Randmaterial.

## Berechtigungen

Aufgebaut nach dem Vorbild von WorldEdit, PlotSquared, EssentialsX und
LuckPerms. Alle **39 Befehle** tragen einen Knoten; die Prüfung macht Bukkit
selbst, bevor der Code läuft.

### Vier übernommene Muster

**1. Je Befehl ein Knoten, gebündelt über `children:`** — wie WorldEdit mit
`worldedit.region.set` und `worldedit.region.*`. Vorher hing der ganze
Baukasten an einem einzigen `oeko.edit`; wer füllen durfte, durfte auch
kopieren und rückgängig machen.

```
oeko.edit                      der ganze Baukasten
├── oeko.edit.auswahl          /pos1, /pos2, goldene Axt
├── oeko.edit.info             /oekoedit, /anzahl
├── oeko.edit.rueckgaengig     /rueckgaengig
├── oeko.edit.region.*         /fuelle · /ersetze · /waende
├── oeko.edit.form.*           /zylinder · /kugel
└── oeko.edit.ablage.*         /kopiere · /fuege
```

**2. `.andere` für fremde Sachen** — wie `essentials.home.others` und
`plots.admin.interact.other`. Vorher hing jeder Zugriff auf fremden Besitz am
Pauschalknoten `oeko.admin`: Ein Moderator, der Grundstücke betreuen sollte,
bekam damit zwangsläufig auch `/sprossen give`.

| Knoten | erlaubt |
|---|---|
| `oeko.stadt.andere` | fremde Grundstücke verwalten |
| `oeko.garten.andere` | fremde Pflanzungen ernten |
| `oeko.laden.andere` | fremde Läden verwalten |

**3. Zahlengrenzen am Rang** — wie `plots.plot.<N>` bei PlotSquared. Vorher
stand die Grenze fest in der config.yml und galt für alle gleich.

| Knoten | Wirkung |
|---|---|
| `oeko.stadt.limit.<N>` | so viele Grundstücke |
| `oeko.garten.limit.<N>` | so viele Pflanzen gleichzeitig |
| `oeko.<bereich>.limit.unbegrenzt` | keine Grenze |

Es gilt die **größte** Zahl, die der Spieler hat — ein höherer Rang hebt die
geerbte Grenze also einfach an. Ohne passenden Knoten greift weiterhin der
Wert aus der config.yml.

**4. Ein Hauptknoten `oeko.*`** — mit der Warnung aus der LuckPerms-Praxis:
**niemals an eine Spielergruppe hängen.** Er steckt nur im Verwaltungsrang.
`oeko.admin`, `oeko.rechte` und `oeko.welten` stehen dort zusätzlich
ausdrücklich, damit der Rang auch dann trägt, wenn an der Bündelung etwas
klemmt.

### Ränge

| Rang | Gruppe | Präfix | Eigene Rechte |
|---|---|---|---|
| Administrator | `oekodaddy` | `&4ÖKODADDY` | `oeko.*`, `oeko.admin`, `oeko.rechte`, `oeko.welten`, beide `limit.unbegrenzt` |
| Moderator | `bio-bauer` | `&2Bio-Bauer` | `oeko.edit`, `oeko.warp.setzen`, die drei `.andere`, `oeko.stadt.limit.5` |
| Benutzer | `bauer` | `&aBauer` | `oeko.stadt.limit.2`, `oeko.garten.limit.40` |

Vererbung: `oekodaddy` → `bio-bauer` → `bauer` → `standard`.

### Nachsehen und ändern

```
/rechte gruppe info <Gruppe>              Präfix, Vererbung, eigene und geerbte Rechte
/rechte gruppe setze <Gruppe> <Knoten> ja|nein|weg
/rechte spieler gruppe <Name> <Gruppe>
```
`nein` sticht eine Vorgabe — damit lässt sich einem Rang auch etwas entziehen,
das sonst alle dürfen. Ein direkt gesetztes Recht sticht ein geerbtes.

## Neu am 24.10.2026

Angeregt durch den Vergleich mit GrieferGames und der SkyBlock-Generation —
aber zugeschnitten auf zwölf Plätze statt auf tausende.

### Tagesaufgaben und Treue — OekoAufgaben 1.0.0

| Befehl | Was es tut |
|---|---|
| `/aufgaben` | Fenster mit den drei Aufgaben des Tages und der Treuebelohnung |
| `/aufgaben liste` | dasselbe als Text |
| `/taeglich` | Treuebelohnung abholen |

Drei Aufgaben je Tag aus einem Vorrat von sieben. Die Auswahl hängt an
Spieler **und** Datum — ein Serverneustart würfelt also nicht neu, und eine
angefangene Aufgabe bleibt bis Mitternacht dieselbe.

Fortschritt zählt der Garten: `ernten`, `pflanzen` und `sprossen` (verdienter
Erntewert). Gemeldet wird über den ServicesManager, nicht über einen direkten
Aufruf — der Garten läuft also weiter, wenn OekoAufgaben gar nicht installiert
ist.

**Treuebelohnung:** täglich abholbar, 250 Sprossen plus 50 je Serientag,
gedeckelt bei 1.000. Meilensteine an Tag 7, 10, 25 und 50. Ein ausgelassener
Tag setzt die Serie zurück.

### Grundstücks-Einstellungen — OekoStadt 1.9.0

| Befehl | Was es tut |
|---|---|
| `/stadt flaggen` | Fenster mit sechs Schaltern für dein Grundstück |
| `/stadt auto` | nimmt das nächste freie Grundstück und bringt dich hin |

| Schalter | Vorgabe | Wirkung |
|---|---|---|
| Betreten | an | dürfen Fremde herein |
| Mobs | an | spawnen Monster und Tiere |
| Explosionen | **aus** | richten Creeper und TNT Schaden an |
| Anfassen | **aus** | dürfen Fremde Türen und Truhen benutzen |
| Feuer | **aus** | breitet sich Feuer aus |
| PvP | **aus** | dürfen sich Spieler schlagen |

Besitzer, Mitglieder und Admins sind von Betreten und Anfassen immer
ausgenommen. Explosionen werden **blockweise** behandelt, nicht pauschal —
eine Explosion reicht über Grundstücksgrenzen hinweg, und ein pauschaler
Abbruch würde die Nachbarn mitbetreffen.

`/stadt auto` sucht spiralförmig vom Mittelpunkt nach außen, damit die Stadt
zusammenhängend wächst statt zu zerfasern.

### Garten-Level — OekoGarten 1.11.0

| Befehl | Was es tut |
|---|---|
| `/garten level` | deine Stufe, dein Inselwert und die besten fünf Gärten |

Inselwert = Wert aller Pflanzen, die gerade wachsen, plus dein größter je
erzielter Erntewert. So zählt beides: wer viel anbaut und wer einmal einen
seltenen Treffer gelandet hat. Die Stufe ist die Wurzel daraus, damit die
Abstände nach oben hin fair bleiben.

## Spawn und Hologramme

### Schwebende Texte — OekoSchrift 1.0.0

Vorbild DecentHolograms, umgesetzt mit Display-Wesen (seit 1.19.4 der richtige
Weg; Rüstungsständer mit unsichtbaren Namen waren der alte Behelf).

| Befehl | Was es tut |
|---|---|
| `/schrift neu <Name> <Text>` | legt eine Schrift auf Augenhöhe an |
| `/schrift plus <Name> <Text>` | Zeile anhängen |
| `/schrift zeile <Name> <Nr> <Text>` | Zeile ändern |
| `/schrift minus <Name> <Nr>` | Zeile entfernen |
| `/schrift her <Name>` | zu dir holen |
| `/schrift hin <Name>` | dich hinteleportieren |
| `/schrift weg <Name>` | entfernen |
| `/schrift liste` | alle mit Ort und Zeilenzahl |

Farben mit `&`, Platzhalter `%online%` und `%max%` — die frischen sich alle
20 Sekunden selbst auf. Die Schriften überstehen Neustarts und drehen sich
immer zum Betrachter.

### Spawn — OekoSpawn 1.0.0

| Befehl | Was es tut |
|---|---|
| `/hub` | zum Spawn |
| `/portal bauen` | *(oeko.spawn.bauen)* baut den Spawn und setzt den Weltspawn |

Ein runder Platz mit Brunnen, Laternenkranz und **zwei Torbögen aus dunklem
Glas**, durch die man einfach hindurchläuft: links in den Garten, rechts in
die Stadt. Kein Befehl nötig, kein Menü.

Neue Spieler landen beim allerersten Betreten hier — verzögert, weil der
Server sonst den Spieler danach wieder umsetzt. Nach dem Durchlaufen gilt
drei Sekunden Sperre, sonst löst der erste Schritt am Ziel sofort wieder aus.

Ziele stehen in `plugins/OekoSpawn/config.yml` unter `ziele`. Ohne
Koordinaten gilt der Weltspawn der Zielwelt — der ist immer gültig, auch
wenn sich dort etwas ändert.

**Einmal aufbauen:** `/portal bauen` im Spiel. Das räumt den Bereich frei,
setzt rund 2.000 Blöcke und legt den Weltspawn auf die Platzmitte.

## Neu am 25.10.2026

### Startersets — OekoSpawn 1.3.0 und OekoGarten 1.27.0

| Befehl | Was es tut |
|---|---|
| `/startset` | das Farm-Set holen, falls es noch aussteht |
| `/startset neu <Spieler>` | *(oeko.startset.neu)* jemandem das Set erneut geben |

Beide Sets gibt es **einmal pro Spieler**, ganz ohne Befehl:

- **Farm** beim allerersten Beitritt: Steinwerkzeug, 16 Brot, 32 Fackeln,
  4 Eichensetzlinge, eine Truhe. Jedes Stück trägt die Beschreibung
  „Startgeschenk von Ökodaddy". Die Liste steht in
  `plugins/OekoSpawn/config.yml` unter `starter-farm.sachen`, je Zeile
  `"MATERIAL ANZAHL"`.
- **Garten** beim ersten Betreten der Gartenwelt: 3 Karotten-, 3 Weizen- und
  2 Kartoffelsamen plus eine Gießkanne. Einstellbar in
  `plugins/OekoGarten/config.yml` unter `starter-garten`.

Wer schon eines bekommen hat, steht in `startkiste.yml` bzw.
`startergarten.yml` im jeweiligen Plugin-Ordner.

Drei Dinge sind bewusst so gebaut, weil hier dauerhaft Werte vergeben werden:
Der Spieler wird **zuerst vorgemerkt und gespeichert, dann beschenkt** — ein
Absturz mittendrin darf das Set nicht verdoppeln. Was nicht ins Inventar
passt, **fällt vor die Füße** statt zu verschwinden, und zwar nur der Rest,
nicht der ganze Stapel. Ein unbekanntes Material oder eine falsche Anzahl in
der config wird übersprungen und im Log gemeldet, statt das ganze Set
abzubrechen.

### Neustartfest — OekoStadt 1.15.0 und OekoBerufe 1.2.0

Zwei Dinge überlebten einen Neustart nicht und tun es jetzt:

- **Plot-Tafeln** entstanden nur im Moment des Kaufs. War der Bereich damals
  nicht geladen oder hat jemand Entities aufgeräumt, kam die Tafel nie
  wieder. OekoStadt sieht jetzt alle 30 Sekunden nach und setzt fehlende
  Tafeln neu — nur für vergebene Grundstücke und nur in geladenen Chunks,
  sonst würde sie sich verdoppeln. Geprüft: Tafel abgeräumt, nach 40 s war
  sie zurück, genau eine.
- **Berufsdaten** wurden nach `berufe-daten.yml` geschrieben, aber nie
  zurückgelesen. Jeder Neustart hätte Berufswahl und Verdienst gelöscht.
  OekoBerufe lädt die Datei jetzt beim Start, vor dem Speichertakt — sonst
  hätte ein leerer Stand die Datei überschrieben.

Beim Durchsehen aller zwanzig Plugins war OekoBerufe das einzige, das
speicherte ohne zu laden. Alles andere, was nur als Objekt in der Welt
existiert, hat bereits einen Pflegetakt: Pflanzenbilder im Wachstumstakt
(20 s), Garten-Händler (5 s), Schwebetexte (20 s), Haustiere persistent mit
Rückhol-Takt.

### Spawnplatz sicher und hell — OekoSpawn 1.4.1

Der Platz schwebt ueber dem Meer, deshalb vier Aenderungen:

- **Gelaender ringsum ohne Luecke.** Vorher sparte der Code genau an den
  beiden Wegen eine Oeffnung aus — also dort, wo jeder zwangslaeufig
  hinlaeuft. Der helle Weg endet jetzt vor der Mauer.
- **Licht von unten:** alle 7 Bloecke eine Seelaterne im Boden, alle 6 auf
  dem Gelaender. Dadurch ist es hell genug, dass nichts spawnen kann, ohne
  dass Laternenmasten im Weg stehen.
- **Keine Mobs:** natuerliche Spawns werden im Schutzkreis abgebrochen.
  Gewollte bleiben erlaubt (Spawn-Ei, Zucht, Plugin), sonst koennte man am
  Spawn kein Tier setzen.
- **Zwei Netze darunter:** kein Sturz- und Leere-Schaden am Spawn, und wer
  doch unter die Platte geraet, wird zurueckgeholt. Die Abstandsgrenze
  (Radius + 40) ist noetig, sonst saugt die Rettung Spieler aus der ganzen
  Welt ein, sobald sie tief genug stehen.

Die Unterseite laeuft jetzt nach unten spitz zu statt glatt abgeschnitten,
und freigeraeumt wird 14 statt 8 Bloecke ueber den Rand hinaus — Baeume und
Erdreste ragten vorher in den Platz hinein.

`/portal bauen` geht neu **auch von der Serverkonsole**. Der Konsolenweg
liegt bewusst vor der Spielerpruefung, und teleportiert wird nur, wenn ein
Spieler den Befehl gibt.

Nachgemessen nach dem Neubau (3.376 Bloecke): Gelaender an allen vier
Himmelsrichtungen geschlossen, Bodenlaternen gesetzt, Unterbau laeuft zu,
Umfeld frei.

---

## 📋 Vollständige Befehlsübersicht (Stand 03.11.2026)

Direkt aus den `plugin.yml`-Dateien aller Projekte erzeugt — hier steht **jeder** Befehl, den der
Server kennt, auch die, die oben in den Datums-Abschnitten fehlen. Die Abschnitte darüber bleiben
als ausführliche Erklärung stehen; diese Liste ist die Vollständigkeits-Garantie.

Insgesamt **66 Befehle** in 19 Plugins.

### OekoAufgaben 1.0.2
*Tagesaufgaben und Treuebelohnung*

| Befehl | Kurzform | Was er tut | Recht |
|---|---|---|---|
| `/aufgaben` | quests,  tasks | Tagesaufgaben ansehen und abholen | `oeko.aufgaben` |
| `/taeglich` | daily | Treuebelohnung abholen | `oeko.aufgaben` |

### OekoBerufe 1.2.0
*Berufe mit Lohn fuer Arbeit*

| Befehl | Kurzform | Was er tut | Recht |
|---|---|---|---|
| `/beruf` | job | Eigenen Beruf ansehen oder wechseln | `oeko.beruf` |
| `/berufe` | jobs | Alle Berufe mit ihren Loehnen auflisten | `oeko.beruf` |

### OekoEdit 1.2.1
*Eigener Welteditor - Auswahl, Fuellen, Ersetzen, Kopieren, Rueckgaengig*

| Befehl | Kurzform | Was er tut | Recht |
|---|---|---|---|
| `/oekoedit` | oedit | Uebersicht aller Editor-Befehle | `oeko.edit.info` |
| `/pos1` | — | Erste Ecke der Auswahl setzen | `oeko.edit.auswahl` |
| `/pos2` | — | Zweite Ecke der Auswahl setzen | `oeko.edit.auswahl` |
| `/fuelle` | fill | Auswahl mit einem Block fuellen | `oeko.edit.region.fuelle` |
| `/ersetze` | replace | In der Auswahl einen Blocktyp durch einen anderen ersetzen | `oeko.edit.region.ersetze` |
| `/waende` | walls | Nur die vier Seitenflaechen der Auswahl setzen | `oeko.edit.region.waende` |
| `/zylinder` | cylinder,  cyl | Zylinder um die eigene Position bauen | `oeko.edit.form.zylinder` |
| `/kugel` | sphere | Kugel um die eigene Position bauen | `oeko.edit.form.kugel` |
| `/kopiere` | copy | Auswahl in die Zwischenablage kopieren | `oeko.edit.ablage.kopiere` |
| `/fuege` | paste | Zwischenablage an der eigenen Position einfuegen | `oeko.edit.ablage.fuege` |
| `/rueckgaengig` | undo | Letzte Aenderung zuruecknehmen, bis zu 15 Schritte | `oeko.edit.rueckgaengig` |
| `/anzahl` | count | Groesse der aktuellen Auswahl anzeigen | `oeko.edit.info` |

### OekoFarm 1.4.0
*Farmwelt mit geschuetztem Spawn, Nether und End*

| Befehl | Kurzform | Was er tut | Recht |
|---|---|---|---|
| `/farm` | farmwelt,  farmworld | Zur Farmwelt, in den Nether oder ins End | `oeko.farm` |

### OekoGarten 1.27.0
*Grow-a-Garden-Variante - Samen, Echtzeit-Wachstum, Mutationen*

| Befehl | Kurzform | Was er tut | Recht |
|---|---|---|---|
| `/garten` | garden | Uebersicht und Hilfe zum Garten | `oeko.garten` |
| `/gartenshop` | gardenshop,  seedshop | Samenladen, wechselt alle 15 Minuten | `oeko.garten` |
| `/gartenliste` | gardenlist | Die groessten Ernten aller Zeiten | `oeko.garten` |

### OekoGruen 1.2.1
*Grünkonto - nachpflanzen zahlt sich aus*

| Befehl | Kurzform | Was er tut | Recht |
|---|---|---|---|
| `/gruen` | green | Das eigene Gruenkonto ansehen | `oeko.gruen` |
| `/gruenliste` | greenlist | Die zehn gruensten Spieler | `oeko.gruen` |

### OekoLaden 1.2.2
*Spielershops per Truhe und Schild*

| Befehl | Kurzform | Was er tut | Recht |
|---|---|---|---|
| `/laden` | shop,  store | Eigenen Spielershop anlegen und verwalten | `oeko.laden` |

### OekoRechte 1.6.2
*Rechte und Gruppen - Vorbild GroupManager, Code eigen*

| Befehl | Kurzform | Was er tut | Recht |
|---|---|---|---|
| `/rechte` | perms,  permissions | Gruppen und Berechtigungen ansehen und aendern | `oeko.rechte` |

### OekoReisen 1.3.0
*Heimatpunkte, Warps und Spielerteleport*

| Befehl | Kurzform | Was er tut | Recht |
|---|---|---|---|
| `/heim` | myhome | Zum gesetzten Heim zurueckkehren | `oeko.reisen.heim` |
| `/setzeheim` | sethome | setze your home | `oeko.reisen.heim` |
| `/heimliste` | homes,  homelist | list your homes | `oeko.reisen.heim` |
| `/warp` | reise | teleport to warp | `oeko.reisen.warp` |
| `/setzwarp` | setwarp | set a warp | `oeko.warp.setzen` |
| `/warps` | warplist,  reisen | list warps | `oeko.reisen.warp` |
| `/tpa` | tpask | teleport request | `oeko.reisen.tpa` |
| `/tpja` | tpaccept,  tpyes | accept teleport | `oeko.reisen.tpa` |
| `/tpnein` | tpdeny,  tpno | deny teleport | `oeko.reisen.tpa` |
| `/zurueck` | back | Zurueck zum letzten Teleport oder Sterbeort | `oeko.reisen.zurueck` |
| `/spawn` | startpunkt | teleport to spawn | `oeko.reisen.spawn` |
| `/setzspawn` | setspawn | set spawn | `oeko.admin` |
| `/tpher` | tpahere | Einen Spieler zu sich holen | `oeko.reisen.tpa` |

### OekoSchrift 1.0.1
*Schwebende Texte in der Welt*

| Befehl | Kurzform | Was er tut | Recht |
|---|---|---|---|
| `/schrift` | hologram,  holo | Schwebende Texte setzen | `oeko.schrift` |

### OekoSchutz 1.1.1
*Eigener AntiCheat: Reichweite, Nuker, Fly, Speed, Erntebots*

| Befehl | Kurzform | Was er tut | Recht |
|---|---|---|---|
| `/schutz` | protect,  guard | AntiCheat ansehen und steuern | `oeko.schutz` |

### OekoSpawn 1.4.1
*Spawn mit Durchlauf-Portalen*

| Befehl | Kurzform | Was er tut | Recht |
|---|---|---|---|
| `/hub` | lobby | Zum Spawn | `oeko.spawn` |
| `/portal` | gate | Spawn verwalten | `oeko.spawn` |
| `/startset` | starterkit,  kit | Das Starterset holen | — |

### OekoStadt 1.15.0
*CityBuild - Grundstuecke kaufen, erweitern, schuetzen*

| Befehl | Kurzform | Was er tut | Recht |
|---|---|---|---|
| `/stadt` | city,  town | Uebersicht und Hilfe zu den Grundstuecken | `oeko.stadt` |
| `/home` | zuhause,  plothome | Zum eigenen Grundstueck | `oeko.stadt` |
| `/plot` | grundstueck,  parcel | Grundstueck beanspruchen und verwalten | `oeko.stadt` |

### OekoTafel 1.0.0
*Seitenleiste mit Bereich, Kontostand und Spielzeit*

| Befehl | Kurzform | Was er tut | Recht |
|---|---|---|---|
| `/tafel` | sidebar,  leiste | Seitenleiste ein- oder ausblenden | `oeko.tafel` |

### OekoTaschen 1.0.0
*Getrennte Inventare je Weltgruppe*

| Befehl | Kurzform | Was er tut | Recht |
|---|---|---|---|
| `/taschen` | inventare | Zeigt die eigene Weltgruppe | `oeko.taschen` |

### OekoTausch 1.0.0
*Handel zwischen Spielern mit Items und Sprossen*

| Befehl | Kurzform | Was er tut | Recht |
|---|---|---|---|
| `/tausch` | trade,  handel | Mit einem Mitspieler tauschen | `oeko.tausch` |

### OekoTeam 1.0.1
*Kick und Bann mit Pflichtbegruendung und Discord-Log*

| Befehl | Kurzform | Was er tut | Recht |
|---|---|---|---|
| `/kick` | rauswurf | Spieler mit Begruendung hinauswerfen | `oeko.team.kick` |
| `/bann` | ban | Spieler mit Begruendung bannen | `oeko.team.bann` |
| `/entbannen` | unban,  entbann | Bann aufheben | `oeko.team.bann` |
| `/bannliste` | banlist,  banns | Alle laufenden Baenne | `oeko.team.bann` |

### OekoWelten 1.9.0
*Eigene Welten fuer Garten und Stadt, mit Strassenraster*

| Befehl | Kurzform | Was er tut | Recht |
|---|---|---|---|
| `/welten` | worlds,  world | Welten verwalten, nur fuer die Verwaltung | `oeko.welten` |
| `/stadtlaternen` | citylamps,  lanterns | Laternen in die Mitte der Kreuzung versetzen | `oeko.welten` |
| `/tag` | day | Tag machen | `oeko.welten.wetter` |
| `/mittag` | noon | Mittag machen | `oeko.welten.wetter` |
| `/nacht` | night | Nacht machen | `oeko.welten.wetter` |
| `/sonne` | sun,  clear | Wetter aufklaren | `oeko.welten.wetter` |
| `/regen` | rain | Regen machen | `oeko.welten.wetter` |
| `/gewitter` | storm,  thunder | Gewitter machen | `oeko.welten.wetter` |
| `/bedrockweg` | nobedrock | Bedrock in schon erzeugten Chunks abtragen | `oeko.welten` |
| `/biomglaetten` | smoothbiome | Alle Biome im Umkreis auf ein mildes setzen | `oeko.welten` |

### OekoWirtschaft 1.3.1
*Sprossen – die Währung des Ökodaddy-Netzwerks*

| Befehl | Kurzform | Was er tut | Recht |
|---|---|---|---|
| `/sprossen` | money,  balance,  bal | Kontostand ansehen, eigener oder fremder | `oeko.wirtschaft` |
| `/zahlen` | pay | Sprossen an einen Spieler ueberweisen | `oeko.wirtschaft.zahlen` |
| `/oekoeco` | eco,  economy | Konten verwalten: gutschreiben, abbuchen, setzen | `oeko.admin` |
| `/bestenliste` | baltop,  leaderboard | Die zehn reichsten Spieler | `oeko.wirtschaft` |


## Neu am 05.11.2026

### Meilenstein-Quests — OekoMeilenstein 1.0.0 (Idee von Justin)

| Befehl | Was es tut |
|---|---|
| `/meilenstein` | Fenster mit allen Quests und Fortschritt |
| `/meilenstein liste` | dasselbe als Textliste im Chat |

Zweitnamen: `/quests`, `/quest`, `/milestones`.

Langzeit-Quests als Gegenstück zu den Tagesaufgaben: Sie laufen über
Wochen, zählen lebenslang weiter und zahlen **kein Geld, sondern einen
verzauberten Gegenstand**. Jede Quest genau einmal pro Spieler.

| Quest | Ziel | Belohnung |
|---|---|---|
| Steinbrecher | 1000 Steinblöcke | Diamantspitzhacke, Effizienz IV, Haltbarkeit III, Reparatur |
| Schatzgräber | 250 Erze | Diamantspitzhacke, Glück III |
| Holzfäller | 500 Stämme | Diamantaxt, Effizienz IV |
| Erdbeweger | 2000 Erde/Sand/Kies | Diamantschaufel, Effizienz V |
| Baumeister | 3000 gesetzte Blöcke | Netheritspitzhacke, Effizienz V, Reparatur |

Ziele, Gegenstände und Verzauberungen stehen in
`plugins/OekoMeilenstein/config.yml` und lassen sich ohne Neubau ändern.

**Gegen das Erfarmen:** Selbst gesetzte Blöcke zählen beim Abbauen nicht.
Das Plugin merkt sich jeden gesetzten Block im **Chunk-Speicher** (dieselbe
Technik wie bei OekoGrün für selbstgepflanzte Bäume), nicht in einer Liste
im Arbeitsspeicher — der Vermerk übersteht also einen Neustart. Beim Abbauen
verschwindet er wieder, sonst würden die Chunkdaten endlos wachsen.
Im Kreativmodus zählt nichts, in der Gartenwelt auch nicht.

Belohnungen werden **erst vermerkt, dann ausgegeben** — ein Absturz
dazwischen darf nichts verdoppeln. Was nicht ins Inventar passt, fällt vor
die Füße. Verzauberungen kommen über `Registry.ENCHANTMENT`, nicht über die
in 1.21 entfernten `Enchantment`-Konstanten.

### Namenstitel — OekoTitel 1.0.0 (Idee von Justin)

| Befehl | Was es tut |
|---|---|
| `/titel` | Fenster mit allen Titeln: kaufen und anziehen |
| `/titel ab` | Titel abnehmen, es gilt wieder der Rang |
| `/titel liste` | alle Titel als Textliste |

Zweitnamen: `/title`, `/praefix`, `/prefix`.

Bezahlt wird mit Sprossen. Ein gekaufter Titel gehört dem Spieler
dauerhaft, er kann beliebig zwischen allen gekauften wechseln.

| Titel | Preis |
|---|---|
| Bergmann, Bauer | je 5.000 |
| Händler | 15.000 |
| Baumeister, Gärtner | je 25.000 |
| Abenteurer | 50.000 |
| Legende | 150.000 |
| Gründer | nicht kaufbar, braucht `oeko.titel.gruender` |

Texte, Preise und Gegenstände stehen in `plugins/OekoTitel/config.yml`.

**Wie es mit OekoRechte zusammenspielt:** Die beiden Plugins kennen
einander nicht. OekoRechte fragt in `Anzeige.praefix` über den
ServicesManager nach einem Titel und holt den Dienst dabei bei **jedem**
Aufruf frisch — so darf OekoTitel später geladen oder ganz abgeschaltet
werden, ohne dass OekoRechte etwas davon merkt; dann steht wieder der
Rang da. Dass ein gewechselter Titel sofort sichtbar wird, kostet keine
Kopplung: OekoRechte frischt die Anzeige ohnehin alle fünf Sekunden auf.

**Beim Kauf** wird erst geprüft (gibt es den Titel, Recht, schon im
Besitz, genug Geld), dann abgebucht, und nur wenn das Abbuchen wahr
liefert, eingetragen. Sonst hätte jemand bezahlt und nichts bekommen —
oder den Titel geschenkt bekommen, wenn das Geld fehlt.

**Offen:** Clans (gründen, einladen, Clan-Chat, Kürzel im Namen). Das
Kürzel wird dieselbe Titel-Mechanik benutzen.

### Winterspawn — OekoSpawn 1.6.1

Ein zweiter Ankunftsplatz, der **nur in der Weihnachtszeit** gilt. Der
normale Spawn bleibt daneben stehen; am Stichtag wird nur umgeschaltet.

| Befehl | Was es tut |
|---|---|
| `/portal winter` | *(oeko.spawn.bauen)* baut den Winterplatz auf — geht auch von der Konsole |
| `/portal bauen` | baut den normalen Platz |

Zeitraum, Lage und Größe stehen in `plugins/OekoSpawn/config.yml` unter
`winter`: ab 29.11.2026, bis 06.01.2027, Mitte `200/100/0`, Radius 24.

**Aufbau:** Schneeinsel mit Packeiskante und blauem Eis als zulaufender
Unterseite. Innen eine Quarzfläche, geräumte Wege aus poliertem Diorit,
sonst Schnee. Geländer ringsum geschlossen. In der Mitte ein 13 Blöcke
hoher Fichtenbaum mit Glaskugeln, Stern aus Endstäben und Seelaternen
**innen** im Geäst. Dazu Lagerfeuer mit Bänken (Nordost), Geschenkeberg
(Nordwest) und eine Eisfläche zum Schlittern (Südost).

**Drei Durchgänge** statt zwei: Garten (West), Stadt (Ost) und neu
**Farm (Süd)**. Der dritte wirkt nur im Winter — am normalen Spawn steht
dort kein Bogen.

**Die Ankunft liegt nicht in der Mitte,** sondern sieben Blöcke südlich
mit Blick auf den Baum. In der Mitte steht der Stamm.

**Schneefall** läuft über Partikel und nur für Spieler in der Nähe.
Lokales Wetter gibt es in Minecraft nicht — echtes Schneien träfe die
ganze Welt.

**Die Umschaltung** läuft über einen Takt (alle 10 Minuten), nicht nur
beim Serverstart — sonst käme der Winterspawn erst beim nächsten
Neustart. Der Weltspawn wird dabei genau einmal umgesetzt, nämlich beim
Wechsel. Der Zeitraum geht über den Jahreswechsel; deshalb gilt Winter,
wenn heute **nach** `ab` **oder vor** `bis` liegt — ein naiver Vergleich
"zwischen ab und bis" wäre an jedem Tag falsch.

**ACHTUNG, teuer gelernt:** `/portal winter` muss die Koordinaten aus
`winter.x/y/z` lesen und NICHT die der aktiven Jahreszeit. Beim ersten
Versuch tat es das — und weil im November noch kein Winter ist, baute es
den Winterplatz mitten auf den normalen Spawn und zerstörte ihn. Man
baut den Winterplatz zwangsläufig **vor** dem Stichtag auf; dieser eine
Befehl darf deshalb nie von der Jahreszeit abhängen. Wiederhergestellt
war der Spawn mit einem `/portal bauen` — der Grund, warum die Plätze
prozedural gebaut werden und nicht von Hand.
