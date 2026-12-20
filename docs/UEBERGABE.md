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

## Offene Fragen an Finn
Siehe Abschnitt „Rückfragen“ in der letzten Chat-Nachricht; Antworten hier eintragen:
- Nur Einzelspieler oder auch Multiplayer/Server mit Freunden? → _offen_
- Mythologie ja/nein/später? → _offen_
- Welche Fremdkultur zuerst (Vorschlag: Griechen)? → _offen_
- Eigener Roma-Stil früh (mehr Bauarbeit) oder erst Byzantine nutzen? → _offen_
- Sollen KI-Siedlungen sich auch gegenseitig bekriegen? → _offen_

## Blocker
Keine.
