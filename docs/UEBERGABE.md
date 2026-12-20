# Übergabe

**Stand:** 2026-12-20 (abends) · zuletzt bearbeitet von: Claude (Opus 5.5)

## Zuletzt erledigt
- M0: Recherche, ADRs, Doku, Gradle-Gerüst, Kulturen, TerrainFitter.
- M2: PlacementQueue, schrittweises Platzieren, Terrain-Pass für Spieler-Gebäude (MineColonies-Bauevent), Stilpfade.
- M1 komplett von der KI selbst getestet: kopfloser GameTest-Server mit MineColonies + Recruits + Byzantine,
  Recruits-KI-Fraktionen (Krieg/Bündnis bewiesen), TerrainSampler/Applier, eigener Blueprint-Leser/-Platzierer,
  SceneExporter + `tools/render_scene.py` (Bilder von Szenen und Bauplänen).

## Nächste Aufgaben (M2 → M3), in dieser Reihenfolge
1. ✅ PlacementQueue · ✅ Terrain-Pass Spieler-Stadt · ✅ Stilpfade aller Kulturen.
2. Optional: echte MineColonies-Kolonie im GameTest anlegen, um das Bauevent Ende-zu-Ende zu prüfen
   (sonst beim ersten Probespielen von Finn bestätigen lassen).
3. **Bauplan-Pools Griechen** `blueprint_pools/greek/*.json` (Wohnen, Handwerk, Militär, Tempel, Agora, Mauern) aus
   `minecolonies/ancientathens/...` zusammenstellen; Pool-Loader + Codec.
4. **SiteScorer + SettlementPlanner (M3):** Raster-Layout mit Agora, Straßen, Parzellen; Unit-Tests + GameTest,
   der ein ganzes Dorf auf Hügelgelände baut; Szene rendern und selbst prüfen.
5. **Worldgen-Einstieg** für griechische Siedlungen (Struktur-Typ, der den Kern beim Generieren baut).
6. Vor dem ersten Probespielen: `pack/` mit packwiz füllen und `.mrpack` für die Modrinth App bauen.

## Was Finn sich ansehen soll (nur Optik/Spielen)
- ✅ Byzantine-Galerie: gefällt Finn (20.12.2026).
- `Ancient-Athens-Galerie.png` (im Chat geschickt): Passt das für die Griechen? → _offen_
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
