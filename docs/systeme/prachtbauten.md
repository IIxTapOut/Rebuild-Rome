# Prachtbauten & Vorteile (M10)

## Marmor
Finn (22.12. 21:55): eigener Marmor, der nicht auf Quarz beruht. Zwölf Blöcke (Marmor, glatt, Quader, gemeißelt, Säule, dazu Treppen, Stufen und eine Mauer),
alles aus `tools/marble.py` (Texturen, Modelle, Rezepte, Tags, Weltgenerierung).
- **Woher:** Diorit oder Kalzit im Ofen (1 → 1), große Adern im Gebirge neuer Gebiete (wie Granit), bei Griechen auf dem Markt (16 für 4 Denare).
- **Verarbeiten:** Werkbank oder Steinsäge; in der Kolonie Steinmetz und Steinschmelzer (Tags `minecolonies:stonemason_product` u. a.).
- **Baupläne:** Die Generatoren sprechen weiter von Quarz, `voxel.py` schreibt Marmor in die Datei. Ein Pantheon braucht 2.359 Blöcke, früher rund
  9.400 Netherquarz. Fertige Bauten aus Quarz bleiben, wie sie sind.

## Baupläne
Alle Prachtbauten liegen im Structurize-Paket **„Roma“** (`src/main/resources/blueprints/rebuildrome/roma/`), erzeugt von
`python3 tools/roma/gen_roma.py` (Module: `urbs.py` = Domus/Insula/Forum, `civic.py` = Basilika/Thermen, `gen_roma.py` =
Tempel/Markthalle/Villa, `ornament.py` = Ziegeldächer, Säulen, Reliefs aus Domum Ornamentum, `walls.py` = Mauerset,
`monuments.py` = Triumphbogen, Aquädukt, Brücke, Theater, Amphitheater, Circus, Pantheon, Leuchtturm, Hafen,
`military.py` = Limes, Kastell). Finns Baumeister baut sie als **Dekoration** (Bau-Werkzeug → Paket Roma).
Vorschau-Kompositionen nur für die Galerie: `rebuildrome/dev/*_preview` (kein Structurize-Paket).
Qualitätsmaßstab (Finn 21.12.): mindestens so gut wie gute MineColonies-Gebäude; jedes Gebäude einzeln im echten
Client prüfen (`tools/autotest.sh -Pscene=gallery -Pgallery=rebuildrome/roma/<pfad>`).

Regeln für neue Baupläne: Eingang nach Süden (+z); gerade Fassaden für Bögen (schräge/runde Flächen werden zackig –
Theater/Amphitheater nutzen deshalb Achteck-Schalen); Dächer nur über `ornament.gable/hipped/shed/tiles` (1:2, echte Ziegel);
Freistehende Säulen über `details.column(mat=, trim=)`, Pilaster in Wänden aus vollen Blöcken (schmale lassen Schlitze offen);
Gold immer als `rebuildrome:gilded_stone` (⅛ Goldbarren je Block, in der Domum-Materialliste); Wände Sockel Stein, Streifen
Rot, Putz weiß, Fries Ocker. Danach `python3 tools/roma/check_holes.py roma/civ` (Löcher) und
`python3 tools/roma/check_ways.py roma` (kommt man zu Fuß überall hin?, `-m` zeichnet Karten) laufen lassen; Teile, die ins
Wasser/den Boden reichen, setzen den Bodenhorizont per Anker-Y (Brücke, Kai: 3 Schichten, Limes: 2).

## Erkennung
MineColonies meldet fertige Dekorationen nicht. `monument/MonumentService` liest alle 5 s die Bauaufträge jeder
Kolonie (`ColonyAccess.structureOrders`): Roma-Aufträge werden gemerkt; ist ein Auftrag weg, wird der Bauplatz mit
dem Bauplan verglichen (Blockarten zählen, Drehung egal, ≥ 80 % = fertig). Einmal pro Ingame-Tag wird jeder Bau
erneut geprüft und mit dem letzten Wert verglichen (`Baseline`: unter 60 % davon = zerstört, Vorteil weg; hat eine neue
Mod-Version den Bauplan geändert, wird der heutige Zustand zum neuen Vergleichswert). `/rebuildrome monuments` zeigt Bauten, Vorteile und laufende Aufträge.

## Wohnhäuser wachsen mit der Stadt
Domus und Insula gibt es in 5 Stufen mit gleicher Grundfläche und gleichem Ankerpunkt. Gebaut werden sie wie jede Dekoration
(Bau-Werkzeug → Paket Roma → `civil`). `monument/HouseService` merkt sich jedes fertige Haus mit Ausrichtung. Erlaubte Stufe
= Stadtstufe + 1 (Vicus 1, Oppidum 2 … ab Urbs 5). Steigt die Stadt auf, steht im Chat ein Knopf **[Ausbauen]**; er gibt den
Baumeistern für alle Häuser Ausbau-Aufträge an Ort und Stelle. Auch per Befehl für jeden Spieler: `/domus` (Übersicht) und
`/domus upgrade`. Ansehen: Stufe 3–4 je +1, Stufe 5 je +2, die besten 10 Häuser zählen.
Erkennung: Block für Block an der echten Stelle; beim Ausbau zählen nur die Blöcke, in denen sich die Stufen unterscheiden.
Noch nicht geprüft: ein Baumeister, der so einen Auftrag in einer laufenden Kolonie zu Ende baut (nur der Auftrag selbst).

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
| Moneta (Münzschmiede) | `civic/moneta` | 1 | prägt bis 4 Goldbarren/Tag (+2 je Stadtstufe) zu je 8 Denaren, Ansehen +5 |
| Pantheon | `religion/pantheon` | 1 | Ruf/Tag +2, Ansehen +20 |
| Leuchtturm | `harbour/pharos` | 1 | Händlerpreise −%5, Ansehen +6 |
| Brücke | `bridge/pons` | 3 | Händlerpreise −%2, Ansehen +2 |
| Stadttor | `walls/porta` | 4 | Legion +2, Ansehen +5 |
| Tempel | `religion/temple` | 2 | Ruf/Tag +1, Ansehen +6 |
| Theater | `entertainment/theatrum` | 1 | Ruf/Tag +1, Ansehen +8 |
| Thermen | `civic/thermae` | 1 | Rationen −%10, Ansehen +8 |
| Mauerturm | `walls/turris, walls/turris_angularis` (Innenecke: `turris_angularis_interna`, nur Stadtplaner) | 8 | Legion +1, Ansehen +1 |
| Limes-Wachturm | `military/turris_limitis` | 4 | Legion +1, Ansehen +1 |
| Villa rustica | `civil/villa_rustica` | 2 | Rationen −%15, Ansehen +3 |
| Übungsplatz | `military/campus` | 1 | Soldaten üben (`uebungsplatz.md`), Ansehen +4 |
| Rohstoffgebäude | `industry/*` (6) | 3 je Art | täglich Baumaterial (`rohstoffe.md`, dort zählen alle), Ansehen +1 |
| Marktplatz | `civic/mercatus` | 1 | Baustoffe für Denare (`markt.md`), Ansehen +4 |
| Staatsspeicher | `industry/horreum` | 2 | 16.384 Plätze je Sorte, Ansehen +3 |

Wirkung: Legion = Armeelimit der Rekrutierungstafel; Werbegeld = Denare beim Anwerben; Händlerpreise = Preise der
Händler in fremden Siedlungen (bester Wert aller Kolonien des Spielers); Rationen = Essen pro Ration der Annona;
Ruf/Tag = täglicher Ruf mit allen Reichen (nicht im Krieg); Ansehen = Bedingung der Stadtstufen Colonia (10), Urbs (30),
Caput Imperii (60) und Anzeige auf der Tafel.
