# Übergabe

**Stand:** 2026-12-20 (abends) · zuletzt bearbeitet von: Claude (Opus 5.5)

## Zuletzt erledigt
- M0: Recherche, ADRs, Doku, Gradle-Gerüst, Kulturen, TerrainFitter.
- M3 (Teil 1): Bauplan-Pools, GridPlanner (Agora, Straßenraster, Parzellen, Füller), SettlementBuilder; komplettes
  griechisches Dorf auf Hügeln gebaut und gerendert.
- M2: PlacementQueue, schrittweises Platzieren, Terrain-Pass für Spieler-Gebäude (MineColonies-Bauevent), Stilpfade.
- M1 komplett von der KI selbst getestet: kopfloser GameTest-Server mit MineColonies + Recruits + Byzantine,
  Recruits-KI-Fraktionen (Krieg/Bündnis bewiesen), TerrainSampler/Applier, eigener Blueprint-Leser/-Platzierer,
  SceneExporter + `tools/render_scene.py` (Bilder von Szenen und Bauplänen).

## Nächste Aufgaben (Rest von M3), in dieser Reihenfolge
1. **Siedlungs-Persistenz:** `SettlementState` + `SettlementManager` (SavedData): Kultur, Masterplan (Rects), Bauzustand je
   Parzelle, Stufe, Recruits-Fraktions-ID. GameTest: speichern/laden.
2. **Fraktion je Siedlung:** beim Bau `FactionAccess.createAiFaction` (griechischer Stadtname aus Namensliste);
   Garnison: Recruits-Soldaten spawnen, ausgerüstet mit Antique-Legacy-Hoplitenausrüstung (Epic Knights + Antique Legacy
   als `localRuntime` hinzufügen, Item-IDs aus der Jar lesen). GameTest: Soldaten tragen Ausrüstung und gehören zur Fraktion.
3. **Weltgenerierung:** Standortwahl (SiteScorer: Biom-Präferenz aus Kultur-JSON, Hangneigung, Wasser, Abstand
   `settlements.spacing`), Auslösen beim ersten Laden eines passenden Gebiets → `SettlementBuilder` mit Tier 1.
4. **Eingangsseite:** Bauplan-Ausrichtung bestimmen (Tür-/Treppenseite) und Gebäude zur Straße drehen.
5. Debug-Befehl `/rebuildrome settlement build <culture> <tier>` für Finns Probespiel.
6. Vor dem ersten Probespielen: `pack/` mit packwiz füllen und `.mrpack` für die Modrinth App bauen.

## Was Finn sich ansehen soll (nur Optik/Spielen)
- ✅ Byzantine-Galerie: gefällt Finn (20.12.2026).
- ✅ Ancient Athens für die Griechen: gefällt Finn.
- `Griechisches-Dorf.png` / `Griechisches-Dorf-Nah.png` (im Chat geschickt): erstes generiertes Dorf → Feedback _offen_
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
