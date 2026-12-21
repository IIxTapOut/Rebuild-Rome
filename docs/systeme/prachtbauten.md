# Prachtbauten & Vorteile (M10)

## Baupläne
Alle Prachtbauten liegen im Structurize-Paket **„Roma“** (`src/main/resources/blueprints/rebuildrome/roma/`), erzeugt von
`python3 tools/roma/gen_roma.py` (Module: `gen_roma.py` = Wohnen/Forum/Thermen/Markthalle/Villa, `walls.py` = Mauerset,
`monuments.py` = Triumphbogen, Aquädukt, Brücke, Theater, Amphitheater, Circus, Pantheon, Leuchtturm, Hafen,
`military.py` = Limes, Kastell). Finns Baumeister baut sie als **Dekoration** (Bau-Werkzeug → Paket Roma).
Vorschau-Kompositionen nur für die Galerie: `rebuildrome/dev/*_preview` (kein Structurize-Paket).
Qualitätsmaßstab (Finn 21.12.): mindestens so gut wie gute MineColonies-Gebäude; jedes Gebäude einzeln im echten
Client prüfen (`tools/autotest.sh -Pscene=gallery -Pgallery=rebuildrome/roma/<pfad>`).

Regeln für neue Baupläne: Eingang nach Süden (+z); gerade Fassaden für Bögen (schräge/runde Flächen werden zackig –
Theater/Amphitheater nutzen deshalb Achteck-Schalen); flache römische Dächer (`details.low_hip_roof`); Teile, die ins
Wasser/den Boden reichen, setzen den Bodenhorizont per Anker-Y (Brücke, Kai: 3 Schichten, Limes: 2).

## Erkennung
MineColonies meldet fertige Dekorationen nicht. `monument/MonumentService` liest alle 5 s die Bauaufträge jeder
Kolonie (`ColonyAccess.structureOrders`): Roma-Aufträge werden gemerkt; ist ein Auftrag weg, wird der Bauplatz mit
dem Bauplan verglichen (Blockarten zählen, Drehung egal, ≥ 80 % = fertig). Einmal pro Ingame-Tag wird jeder Bau
erneut geprüft (< 50 % = zerstört, Vorteil weg). `/rebuildrome monuments` zeigt Bauten, Vorteile und laufende Aufträge.

## Vorteile (`data/rebuildrome/rebuildrome/monuments/*.json`)
`max` = so viele zählen (mehr dürfen stehen). Obergrenzen: Werbegeld 50 %, Händlerpreise 30 %, Rationen 60 %, Ruf 5/Tag.

| Bau | Baupläne | max | Vorteil je Bau |
|---|---|---|---|
| Amphitheater | `entertainment/amphitheatrum` | 1 | Werbegeld −%10, Ansehen +12 |
| Aquädukt | `aqueduct/aquaeductus, aqueduct/aquaeductus_altus` | 10 | Ansehen +1 |
| Triumphbogen | `monuments/arcus` | 1 | Ruf/Tag +1, Ansehen +10 |
| Basilika | `civic/basilica` | 1 | Werbegeld −%5, Ansehen +6 |
| Kastell | `military/castellum` | 1 | Legion +6, Werbegeld −%15, Ansehen +8 |
| Wasserschloss | `aqueduct/castellum` | 1 | Rationen −%20, Ansehen +5 |
| Circus | `entertainment/circus` | 1 | Ruf/Tag +2, Ansehen +15 |
| Forum | `civic/forum` | 1 | Händlerpreise −%5, Ruf/Tag +1, Ansehen +8 |
| Hafenspeicher | `harbour/horrea_portus` | 2 | Händlerpreise −%3, Rationen −%5, Ansehen +2 |
| Markthalle | `civic/macellum` | 1 | Händlerpreise −%10, Ansehen +6 |
| Pantheon | `religion/pantheon` | 1 | Ruf/Tag +2, Ansehen +20 |
| Leuchtturm | `harbour/pharos` | 1 | Händlerpreise −%5, Ansehen +6 |
| Brücke | `bridge/pons` | 3 | Händlerpreise −%2, Ansehen +2 |
| Stadttor | `walls/porta` | 4 | Legion +2, Ansehen +5 |
| Tempel | `religion/temple` | 2 | Ruf/Tag +1, Ansehen +6 |
| Theater | `entertainment/theatrum` | 1 | Ruf/Tag +1, Ansehen +8 |
| Thermen | `civic/thermae` | 1 | Rationen −%10, Ansehen +8 |
| Mauerturm | `walls/turris, walls/turris_angularis` | 8 | Legion +1, Ansehen +1 |
| Limes-Wachturm | `military/turris_limitis` | 4 | Legion +1, Ansehen +1 |
| Villa rustica | `civil/villa_rustica` | 2 | Rationen −%15, Ansehen +3 |

Wirkung: Legion = Armeelimit der Rekrutierungstafel; Werbegeld = Denare beim Anwerben; Händlerpreise = Preise der
Händler in fremden Siedlungen (bester Wert aller Kolonien des Spielers); Rationen = Essen pro Ration der Annona;
Ruf/Tag = täglicher Ruf mit allen Reichen (nicht im Krieg); Ansehen = Bedingung der Stadtstufen Colonia (10), Urbs (30),
Caput Imperii (60) und Anzeige auf der Tafel.
