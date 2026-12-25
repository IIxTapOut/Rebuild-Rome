# Rom, die Stadt

Rom liegt als eigene, größte Stadt in der Welt (Finn, 25.12.2026). Der Spieler gründet daneben seine eigene Stadt und steigt in Rom politisch auf (`senat.md`).

## Aufbau
- **Bauten:** `tools/roma/aeterna_*.py`, geschrieben von `capital_roma.py` nach `blueprints/rebuildrome/rome/`. Forum Romanum, Kapitol, Curia, Basiliken, Tempel, Kolosseum, Circus Maximus, Ludus Magnus,
  Traiansforum mit Säule, Pantheon, Thermen, Basilica Nova, Venus und Roma, Forum Boarium, Mausoleum, Gärten des Maecenas, drei Triumphbögen, Grundstück des Spielers auf dem Palatin (`palatin/area_domus`, `haus-in-rom.md`).
- **Stadtplan:** `tools/roma/rome_plan.py` → `city_plan/rome.json` (Volk `rome`, nicht `roman`: das ist der Plan für die Stadt des Spielers). Neu ist der Abschnitt `core`: Die großen Bauten haben feste
  Plätze wie im echten Rom (Norden oben), der Rest wächst wie in jeder Stadt drum herum. Code: `city/plan/CityCore`, `CityPlanner.core`.
- **Hauptstadt:** `capital/roman.json` mit `"home": true`, `"people": "rome"`, Radius 200, kein Weltwunder. Sonst läuft alles wie bei den anderen (`hauptstaedte.md`).
- **Senatoren** sitzen in der Curia (`rome/Curia`), Aussehen `senator` in `tools/peoples.py`. Garnison 44 zu Fuß und 12 Reiter.

## Der Platz
Der Kern kann dem Gelände nicht ausweichen, darum wird der Platz sorgfältig gesucht (`CapitalSites.home`):
1. Schneller Blick auf ein Raster (128 Blöcke): Biome (`roman_heart`, `roman_lands`), Höhenunterschied, Wasser. Ein Fluss im Westen zählt als Tiber.
2. Für die 48 besten die Erdarbeit der großen Bauten, für die sechs besten verschoben, bis sie am kleinsten ist.
3. Ganzer Probeplan auf dem echten Gelände. Der erste gute wird genommen.

**Neue Welt:** Die Suche läuft beim Erstellen (`rome/RomeStart`), der Startpunkt rückt vor ein Stadttor. Umkreis 5.200 Blöcke, sonst 9.000. **Alte Welt:** Rom kommt möglichst nah an den Startpunkt (ab 1.500 Blöcke), der bleibt.
Gemessen auf 2 Kernen: 12 bis 45 s, in allen 8 Testwelten Platz für alle 21 großen Bauten. Nachmessen: `RR_ARGS=-PromeSeeds=8 tools/gametests.sh WorldgenPreviewTests` (`[Census]`), die Gelände landen in
`rr_exports/rome/*.hmap` für `CityBench` mit `-Drome=true -Dlands.size=525`.

- **Schluchten** werden unter jeder Stadt aufgefüllt (`LandSurvey.ravines`), sonst fehlte der Circus. Was in unberührtem Land steht (Ameisenhügel, Portalschutt), räumt eine Hauptstadt weg.
- **Bauzeit:** etwa 2 Minuten, dazu das Erzeugen des Geländes. Ein Balken zeigt den Fortschritt (`rome/RomeService`).
- **Keine Gründung** näher als 220 Blöcke an den Mauern.

## Was dem Spieler dort gehören kann
Haus auf dem Palatin (`haus-in-rom.md`), Handelshaus (`handelshaus.md`), Gladiatorenschule (`gladiatorenschule.md`), Denkmäler, Name auf einem Bogen und Trophäen (`spuren.md`).

## Einstellungen
`rome.enabled`, `rome.startAtTheGates` (`core/RRConfig`).

## Tests
`RomeGameTests` (ganze Stadt, alle großen Bauten, Bögen, Wege zu Fuß, Senatoren), `SenateGameTests`. Im Client am 25.12. von allen Seiten angesehen.

## Offen
- Bildrate auf Finns Rechner, Ladezeit beim Erstellen der Welt.
- Via Romana 2.2.3 kann beim Laden einer Welt abstürzen (`tickPendingPathGraphSyncs`, `ConcurrentModificationException`), einmal am 25.12. auf der langsamen Testmaschine gesehen. Kein Fehler dieser Mod.
