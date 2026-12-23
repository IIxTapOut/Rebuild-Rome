# Alte Gräber, Ruinen und Legenden

Finn (22.12.): legendäre Waffen und Rüstungen, zu finden in alten Gräbern und Ruinen mit Fallen und Schätzen.

## Gräber
Sie entstehen beim Erkunden, höchstens eines je 700 × 700 Blöcke (Chance 60 %, `tombs.*`), mit Abstand zu Dörfern, Kolonien und Räuberlagern.

| Grab | Wo | Eigenart |
|---|---|---|
| Etruskisches Hügelgrab | Wälder, Hochland | Steintrommel mit Hügel, Bankettsaal, bemalte Grabkammer |
| Mykenisches Kuppelgrab | Savanne, Berge | das große Gewölbe ist geplündert, das echte Grab liegt darunter |
| Tempelruine mit Krypta | sonst überall | Säulenreste, hinter der umgestürzten Statue führt eine Treppe hinab |
| Hünengrab | Taiga, Schnee, dunkler Wald | langer Hügel aus Findlingen mit Seitenkammern |
| Kurgan der Steppe | Ebene, Wüste, Steppe | Einstieg durch den Schacht der Grabräuber, Pferdegräber, viel Gold |

- **Fallen:** Trittplatten lösen Pfeile aus, rissige Böden brechen über Spitzen ein (eine Leiter führt heraus), Truhen mit rotem Verschluss zischen Gift.
  **Wer schleicht, löst keine Falle aus.** Das steht auch im Chat, sobald man ein Grab entdeckt.
- **Grabwächter:** Skelette in alten Rüstungen, sie stehen auf, sobald jemand das Grab betritt.
- **Am Sarkophag** erhebt sich der **Wächter** (110 bis 120 Leben, Balken am oberen Rand). Er trägt das Fundstück selbst. Halb besiegt ruft er noch einmal
  zwei Wächter. Auf „friedlich“ liegt das Fundstück einfach im Sarkophag.
- **Beute:** Truhen mit Denaren, Gold, Diamanten, Büchern und Rüstungen, 40 bis 70 Denare vom Wächter, 60 Ruhm, Eintrag in der Chronik.
- **Finden:** selbst entdecken oder eine **Alte Karte** lesen. Räuberhauptmänner haben sie manchmal bei sich, jeder Händler verkauft täglich eine für 18 Denare.
  Die Karte setzt einen Wegpunkt auf das nächste unentdeckte Grab; dort steht dann sicher eines.

## Legenden
Zwölf Stücke, **jedes nur einmal je Welt**. Alle sind unzerbrechlich, brennen nicht und sind besser als Netherit. Sind alle gefunden, trägt der Wächter
zwei Netheritbarren.

| Stück | Wirkung |
|---|---|
| Gladius des Romulus | jeder Gefallene gibt Leben und Sättigung zurück |
| Ancile, Schild des Mars | wer darauf schlägt, verletzt sich selbst |
| Schwert des Brennus | Gefallene zahlen Denare |
| Harpe des Perseus | lässt alle 5 Sekunden einen Gegner erstarren |
| Speer des Achilles | große Reichweite, 4 Schaden durch jede Rüstung |
| Bogen des Odysseus | Pfeile durchschlagen mehrere Gegner und gehen nie aus |
| Sandalen des Merkur | schneller, über Blöcke steigen, sanft fallen |
| Helm des Pluto | Ducken macht 12 Sekunden unsichtbar |
| Löwenfell des Herkules | schützt und stärkt in Not |
| Keule des Herkules | wirft alle Gegner ringsum um |
| Goldhelm des Ateas | das Pferd läuft schneller und hält mehr aus |
| Rhomphaia des Zalmoxis | kein Schild hält sie auf |

## Technik
- Baupläne: `python3 tools/roma/tombs.py` → `blueprints/rebuildrome/tombs/`. Räume werden gegraben, Wände, Böden und Decken schließen sich von selbst darum.
  Markierungen im Bauplan stehen oben in der Datei (Wächter, Sarkophag, Fallen).
- `tomb/`: `TombService` (Fundort, Bau mit Geländeanpassung, Fallen, Wächter, Karte), `TombState`, `TombType` (JSON `tombs/`), `Legend` (JSON `legends/`),
  `LegendPowers`, `OldMapItem`.
- **Neue Legende:** JSON in `legends/` und Texte `rebuildrome.legend.<id>`, `.story`, `.power`. Attribute mit `%` am Ende multiplizieren.
- **Zweihandwaffen:** Epic Knights schreibt ihre Attribute neu, wenn die Nebenhand sich füllt oder leert. `Legend.onModifiers` legt den Zusatz der Legende wieder darauf.
- **Neues Grab:** Funktion in `tombs.py`, JSON in `tombs/`, Texte `rebuildrome.tomb.<id>` und `.guardian`.
- Zum Ansehen: `/rebuildrome tomb <art>` baut eines 45 Blöcke vor dir.

**Tests:** `TombGameTests` baut alle fünf Arten auf welligem Gelände, sucht zu Fuß den Weg zu jeder Truhe, jedem Wächter und zum Sarkophag, löst Pfeile und
Boden aus, besiegt den Wächter und prüft die Wirkung der Waffen.
