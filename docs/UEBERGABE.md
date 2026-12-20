# Übergabe

**Stand:** 2026-12-20 · zuletzt bearbeitet von: Claude (Opus 5.5)

## Zuletzt erledigt
- Recherche Basis-Mods + Versionsentscheidung (ADR-0001 bis 0004).
- Doku-Struktur, Architektur, Machbarkeit, Roadmap.
- Gradle-Gerüst, Kultur-JSONs + Loader, TerrainFitter mit Tests, MineColonies-Event-Abo.

## Nächste Aufgaben (M1 – Technik-Spikes), in dieser Reihenfolge
1. **Testclient einrichten:** in `build.gradle` die `localRuntime`-Zeilen aktivieren und Abhängigkeiten
   ergänzen (Structurize, BlockUI, Domum Ornamentum, MultiPiston, Epic Knights, Antique Legacy).
   Finn startet `./gradlew runClient` lokal und meldet Ergebnis der M0-Checkliste.
2. **Spike Recruits-KI-Fraktion:** per Debug-Befehl `/rebuildrome debug faction <name>` eine Fraktion ohne Spieler-
   Anführer anlegen, Diplomatie-Status setzen, Recruits patrouillieren lassen. Ergebnis als ADR festhalten.
3. **Spike Structurize:** per Debug-Befehl einen Blueprint aus einem installierten Stilpaket an Position X platzieren
   (ohne MineColonies-Kolonie). Hüttenblöcke durch Deko ersetzen.
4. **Spike Terrain:** `TerrainSampler` (Welt → HeightGrid) + einfacher `TerrainApplier`, Debug-Befehl
   `/rebuildrome debug fit <x1 z1 x2 z2>` zeigt Plan als Partikel / wendet ihn an.
5. Stil-IDs der Stilpakete herausfinden und in `cultures/*.json` eintragen.
6. `pack/` mit packwiz initialisieren (Kern-Mods aus MODPACK.md).

## Entscheidungen von Finn (20.12.2026)
- **Nur Einzelspieler.** Kein Multiplayer-Aufwand (siehe ADR-0005).
- **Mythologie: später**, nicht vor dem Kern-Loop (frühestens nach M8).
- **Griechen sind die erste Fremdkultur** (M3).
- **Kulturen insgesamt: Römer, Griechen, Barbaren** – mehr braucht es nicht. Barbaren = eine Kulturfamilie mit
  zwei regionalen Varianten (gallisch: Wälder/Hügel, germanisch: Taiga) über die vorhandenen JSONs.
- **KI-Fraktionen bekriegen sich auch untereinander**, aber als **Hintergrundsimulation**: nicht sichtbar, nur
  Meldungen/Chronik; Folgen (Besitzerwechsel, Ruinen, Grenzen) sieht man beim Besuch (ADR-0005).

## Offene Fragen an Finn
- Eigener Roma-Stil früh (mehr Bauarbeit) oder erst Byzantine nutzen? → _offen, Vorschlag: erst Byzantine, Roma-Stil in M5_

## Blocker
Keine.
