# AGENTS.md – Einstieg für jedes KI-Modell und jeden Entwickler

> **Lies diese Datei zuerst.** Sie gilt für Claude, andere Modelle und Menschen gleichermaßen.
> `CLAUDE.md` verweist nur hierher.

## Projekt in einem Satz
**Rebuild Rome** ist ein Minecraft-Mod + kuratiertes Mod-Paket (NeoForge 1.21.1), in dem der Spieler
ein römisches Dorf zur Stadt, Großstadt und zum Imperium ausbaut, die Welt erkundet und auf
prozedural generierte Siedlungen anderer Kulturen (Griechen, Gallier, Germanen, …) trifft,
mit denen er handelt oder Krieg führt.

Besitzer: Finn (GitHub `IIxTapOut`). Privates Projekt: **keine Releases**, Updates werden
einfach nach `main` gepusht. Gespielt wird über die Modrinth App.

## Pflicht-Lesereihenfolge bei Sitzungsbeginn
1. `docs/STATUS.md` – **aktueller Entwicklungsstand** (was existiert, was funktioniert, was kaputt ist)
2. `docs/UEBERGABE.md` – **nächste konkrete Aufgaben**, offene Fragen, laufende Arbeit
3. `docs/ARCHITEKTUR.md` – Aufbau der Codebasis, Modulgrenzen, Datenflüsse
4. Bei Bedarf: `docs/VISION.md`, `docs/MODPACK.md`, `docs/ROADMAP.md`, `docs/systeme/*.md`, `docs/adr/*.md`

## Pflicht bei Sitzungsende (nicht überspringen!)
- `docs/STATUS.md` aktualisieren (Stand pro System, bekannte Fehler, Datum).
- `docs/UEBERGABE.md` aktualisieren (erledigt / als Nächstes / offene Fragen / Blocker).
- `CHANGELOG.md` um einen Eintrag ergänzen (Datum, was geändert wurde).
- Architekturentscheidungen als neue ADR in `docs/adr/` festhalten (nummeriert, nie löschen,
  ggf. als „ersetzt durch ADR-00xx“ markieren).
- Mod-Versionen nur in `gradle.properties` **und** `docs/MODPACK.md` gemeinsam ändern.

## Technischer Rahmen (fix, siehe ADR-0001)
| | |
|---|---|
| Minecraft | **1.21.1** |
| Loader | **NeoForge 21.1.x** |
| Java | **21** |
| Build | Gradle + ModDevGradle (`net.neoforged.moddev`) |
| Mod-ID | `rebuildrome` |
| Paket | `io.github.iixtapout.rebuildrome` |

## Arbeitsregeln
- **Sprache:** Code, Bezeichner, Kommentare in Code → Englisch. Doku, Commit-Beschreibungen,
  Spieltexte (de_de) → Deutsch. en_us-Lang-Datei immer mitpflegen.
- **Fremd-Mods: Decompilieren erlaubt, Kopieren nur bei privatem Repo.** Finn hat am 20.12.2026 erlaubt,
  Fremd-Mods zu decompilieren (z. B. CFR) und guten Code zu übernehmen – das Projekt ist reiner Eigengebrauch.
  **Aber:** Das GitHub-Repo ist derzeit **öffentlich**. Solange das so ist, keinen fremden Code wörtlich ins Repo
  übernehmen (Recruits/Epic Knights sind „All Rights Reserved“, MineColonies GPL) – stattdessen deren Klassen als
  Abhängigkeit aufrufen oder eigenen Code schreiben. Decompilierte Quellen nur außerhalb des Repos ablegen (/tmp).
- **Soft-Dependencies kapseln:** Jeder Zugriff auf MineColonies, Recruits, Epic Knights usw. läuft
  ausschließlich über `integration/<mod>/`. Kernlogik (`settlement`, `terrain`, `culture`, `empire`)
  kennt nur eigene Interfaces. So bricht beim Update eines Fremd-Mods nur eine Stelle.
- **Datengetrieben vor hartcodiert:** Kulturen, Einheiten-Rollen, Bauplanpools, Loot und Handelswaren
  sind JSON im Datapack (`src/main/resources/data/rebuildrome/...`). Neue Kultur = neue JSON-Dateien,
  kein neuer Java-Code.
- **Reine Logik testbar halten:** Algorithmen (Terrain-Anpassung, Siedlungsplanung, Simulation) arbeiten
  auf eigenen Datenstrukturen ohne `Level`-Zugriff und haben Unit-Tests in `src/test`.
- **Server-Thread-Disziplin:** Weltänderungen nur auf dem Server-Thread, große Bauvorhaben über die
  `PlacementQueue` (verteilt auf Ticks), nie in einem Tick tausende Blöcke setzen.
- **Kleine Commits**, Build muss nach jedem Commit grün sein: `./gradlew build`.

## Build & Test – die KI testet selbst!
Finn will **nicht** selbst testen. Er schaut sich nur Optik (Gebäude, Menüs) an und spielt Meilensteine an.
Alles, was ohne Bildschirm prüfbar ist, prüft die KI selbst – in jeder Sitzung, vor jedem Push:
```bash
./gradlew build              # kompilieren + Unit-Tests (reine Logik)
./gradlew runGameTestServer  # kopfloser Minecraft-Server mit allen Kern-Mods, führt alle GameTests aus
python3 tools/render_scene.py "run/rr_exports/*.scene" --out renders   # Bilder der Test-Szenen ansehen
```
- **Jedes neue Feature bekommt einen GameTest** (`src/main/java/.../gametest/`), Template `empty` (44×24×44)
  oder `empty_small` (9×5×9) aus `data/rebuildrome/structure/`.
- Optische Ergebnisse (Terrain, Gebäude) zusätzlich als Szene exportieren (`SceneExporter`) und das gerenderte
  Bild selbst anschauen, bevor etwas als „fertig“ gilt.
- Weltgen-Einstellungen (Tectonic) prüfen: `./gradlew runGameTestServer -PworldgenPreview` + `tools/render_worldgen.py`.
- **Echter Client, kopflos:** `tools/autotest.sh [-Pculture=greek -Ptier=2] [-Pscene=growth|recruit|gallery|map|chronicle|bandits|caravan|road|road_hill|castra|army] [-Pgallery=pfad,…] [-PpackTest]` (startet Xvfb selbst, Log: `build/autotest.log`)
  → erstellt eine Welt, gründet eine Siedlung, macht Screenshots aus 4 Blickwinkeln nach `run/screenshots/autotest_*.png`
  und beendet sich (~5 min). Screenshots selbst ansehen! `-PpackTest` lädt zusätzlich JEI/Sodium/ModernFix/FerriteCore.
- Modpack bauen: `./gradlew build && python3 tools/build_mrpack.py` → `build/pack/RebuildRome-<version>.mrpack` (nicht committen).
- Kern-Mods + Byzantine-Stilpaket werden als `localRuntime` in `build.gradle` geladen (Versionen in `gradle.properties`).

## Wo was liegt
```
AGENTS.md / CLAUDE.md     Einstieg (diese Datei)
CHANGELOG.md              Chronik aller Änderungen
docs/STATUS.md            Ist-Stand (Single Source of Truth)
docs/UEBERGABE.md         Übergabe: nächste Aufgaben, offene Fragen
docs/VISION.md            Spielkonzept & Kern-Loop
docs/MACHBARKEIT.md       Machbarkeitsanalyse inkl. Risiken
docs/MODPACK.md           Mod-Stack mit Versionen, Rollen, Lizenzen
docs/ARCHITEKTUR.md       Codebasis-Architektur
docs/ROADMAP.md           Meilensteine
docs/systeme/             Detail-Designs je System
docs/adr/                 Architecture Decision Records
pack/                     Modpack-Definition (packwiz)
src/main/java/...         Mod-Code
src/main/resources/data   Datapack-Inhalte (Kulturen, Pools, Loot)
src/test/java/...         Unit-Tests
```
