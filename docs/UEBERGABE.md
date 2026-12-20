# Übergabe

**Stand:** 2026-12-20 · zuletzt bearbeitet von: Claude (Opus 5.5)

## Zuletzt erledigt
- M0: Recherche, ADRs, Doku, Gradle-Gerüst, Kulturen, TerrainFitter.
- M1 komplett von der KI selbst getestet: kopfloser GameTest-Server mit MineColonies + Recruits + Byzantine,
  Recruits-KI-Fraktionen (Krieg/Bündnis bewiesen), TerrainSampler/Applier, eigener Blueprint-Leser/-Platzierer,
  SceneExporter + `tools/render_scene.py` (Bilder von Szenen und Bauplänen).

## Nächste Aufgaben (M2 → M3), in dieser Reihenfolge
1. **PlacementQueue** (`settlement/build`): Terrain + Blueprint über mehrere Ticks verteilen; GameTest.
2. **Spieler-Stadt-Terrain-Pass:** auf `BuildingConstructionModEvent` nur die Böschung *um* das fertige Gebäude
   anwenden (Fußabdruck nicht anfassen). Für den Test eine echte MineColonies-Kolonie im GameTest anlegen
   (Kolonie per API erstellen, Gebäude per Build-Tool-Logik platzieren) – Machbarkeit zuerst prüfen.
3. **Griechische Stil-IDs** finden (MineColonies-Kern-Jar: Ordner `blueprints/minecolonies/...` nach „athens“ durchsuchen)
   und in `cultures/greek.json` eintragen; Bauplan-Pools `blueprint_pools/greek/*.json` anlegen.
4. **SiteScorer + SettlementPlanner (M3):** Raster-Layout mit Agora, Straßen, Parzellen; Unit-Tests + GameTest,
   der ein ganzes Dorf auf Hügelgelände baut; Szene rendern und selbst prüfen.
5. **Worldgen-Einstieg** für griechische Siedlungen (Struktur-Typ, der den Kern beim Generieren baut).
6. Vor dem ersten Probespielen: `pack/` mit packwiz füllen und `.mrpack` für die Modrinth App bauen.

## Was Finn sich ansehen soll (nur Optik/Spielen)
- `Byzantine-Galerie.png` (im Chat geschickt): Gefallen die Gebäude als Römer-Stil? → _offen_
- Später: Renders der ersten griechischen Siedlung (M3).

## Entscheidungen von Finn (20.12.2026)
- **Nur Einzelspieler.** Kein Multiplayer-Aufwand (siehe ADR-0005).
- **Mythologie: später**, nicht vor dem Kern-Loop (frühestens nach M8).
- **Griechen sind die erste Fremdkultur** (M3).
- **Kulturen insgesamt: Römer, Griechen, Barbaren** – mehr braucht es nicht. Barbaren = eine Kulturfamilie mit
  zwei regionalen Varianten (gallisch: Wälder/Hügel, germanisch: Taiga) über die vorhandenen JSONs.
- **KI-Fraktionen bekriegen sich auch untereinander**, aber als **Hintergrundsimulation**: nicht sichtbar, nur
  Meldungen/Chronik; Folgen (Besitzerwechsel, Ruinen, Grenzen) sieht man beim Besuch (ADR-0005).

- **Römer nutzen zunächst den Byzantine-Stil**; eigener Roma-Stil frühestens M5.
- **Finn testet nicht selbst** – die KI testet alles Prüfbare (GameTests, Renders); Finn schaut nur Optik/Menüs an und spielt.

## Offene Fragen an Finn
- Keine.

## Blocker
Keine.
