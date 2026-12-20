# Architektur der Codebasis

## Leitprinzipien
1. **Schichten:** `core` → reine Fachlogik (`culture`, `terrain`, `settlement`, `empire`, `diplomacy`) →
   Adapter (`integration/*`) → Minecraft/NeoForge.
2. **Fachlogik kennt keine Fremd-Mods.** Sie spricht über Interfaces aus `api/` (z. B. `ColonyAccess`,
   `FactionAccess`). Die Implementierungen liegen in `integration/minecolonies`, `integration/recruits` usw.
   und werden beim Start nur registriert, wenn der Mod geladen ist (`ModList.isLoaded`).
3. **Daten statt Code:** Kulturen, Einheiten, Bauplanpools, Stadtstufen, Loot, Handelswaren = JSON im
   Datapack, geladen per Reload-Listener, validiert über Codecs.
4. **Reine Algorithmen sind Level-frei** (eigene Datentypen wie `HeightGrid`) und haben Unit-Tests.
5. **Persistenz** über `SavedData` pro Dimension, versioniert (Feld `dataVersion` + Migration).

## Paketstruktur
```
io.github.iixtapout.rebuildrome
├── RebuildRome.java              Mod-Einstieg, verdrahtet Module
├── core/                         Config, Registries (Blöcke, Items, Entities), Netzwerk, Logging
├── api/                          Interfaces zu Fremdsystemen (ColonyAccess, FactionAccess, GearAccess)
├── culture/                      CultureDefinition (JSON), CultureRegistry, Namensgeneratoren
├── terrain/                      HeightGrid, TerrainFitter (Plan), TerrainApplier (setzt Blöcke), SiteScorer
├── settlement/
│   ├── plan/                     SettlementPlanner: Straßennetz, Parzellen, Mauern (Masterplan)
│   ├── gen/                      Worldgen-Struktur (Kern bei Gründung), Bauplatzwahl
│   ├── sim/                      SettlementState, SettlementManager (SavedData), Tages-Simulation
│   └── build/                    PlacementQueue, BlueprintPlacer (Structurize), Bau-Animation
├── empire/                       Stadtstufen des Spielers, Provinzen, Tribute, Freischaltungen
├── diplomacy/                    Ruf, Verträge, Handel, Karawanen, Kriegsziele, KI-Entscheidungen
├── military/                     Einheiten-Rollen je Kultur, Loadouts, Armee-Obergrenzen
├── loot/                         Kultur-Loot, Anführer/Elite-Gegner, einzigartige Gegenstände
├── client/                       „Imperium“-Bildschirm, Karten-Overlays
├── gametest/                     Automatische In-Game-Tests (headless) + SceneExporter für Bild-Renders
└── integration/
    ├── minecolonies/             Events → Stadtstufen, Terrain-Pass nach Bau, Lager-Zugriff
    ├── recruits/                 KI-Fraktionen, Diplomatie-Sync, Anwerbe-Angebote
    ├── epicknights/              Ausrüstungs-Mapping für Loadouts
    └── structurize/              Blueprint laden/platzieren für KI-Siedlungen
```

## Zentrale Datenflüsse
### A) Fremde Siedlung entsteht
```
Worldgen: SiteScorer bewertet Gelände + Biom ↔ Kultur-Präferenz
  → SettlementPlanner erzeugt Masterplan (Straßen, Parzellen, Mauer)
  → TerrainFitter plant Erdarbeiten pro Parzelle
  → Kern-Gebäude werden platziert (Worldgen-Struktur, deterministisch aus Seed)
  → SettlementManager legt SettlementState an (+ Recruits-Fraktion über FactionAccess)
```
### B) Fremde Siedlung wächst
```
Täglicher Tick: SettlementState (Bevölkerung, Vorräte, Wohlstand, Bedrohung) wird simuliert
  → Schwelle erreicht → nächste reservierte Parzelle bekommt einen Bauauftrag
  → Chunk geladen? ja: sichtbarer Bau über PlacementQueue · nein: Auftrag wartet bis zum Laden
  → TerrainApplier passt Gelände an, BlueprintPlacer setzt Gebäude
```
### C) Spieler-Stadt entwickelt sich
```
MineColonies-Event (BuildingConstructionModEvent) → integration/minecolonies
  → TerrainFitter-Pass um das neue Gebäude (Böschungen, Fundament)
  → empire.CityTierService berechnet Stadtstufe neu → Freischaltungen (Einheiten, Diplomatie, Limits)
```
### D) Diplomatie & Krieg
```
diplomacy.* hält Ruf/Verträge ↔ synchronisiert mit Recruits-Diplomatiestatus (FactionAccess)
KI-Fraktion entscheidet periodisch (Ruf, Stärke, Gier, Kultur-Persönlichkeit): handeln / fordern / Krieg
Krieg → Armee-Gruppe (Recruits) marschiert → Belagerung → Sieg: Siedlung wird Provinz (Tribut ins Lager)
```

## Persistenz
| SavedData | Inhalt |
|---|---|
| `rebuildrome_settlements` | alle Siedlungen: Kultur, Masterplan, Bauzustand je Parzelle, Simulationswerte, Fraktions-ID |
| `rebuildrome_empire` | Spieler-Reich: Stadtstufe, Provinzen, Tribute, Freischaltungen |
| `rebuildrome_diplomacy` | Ruf je Paar, Verträge, Handelsrouten, Kriege |

## Konfiguration
- `rebuildrome-common.toml`: Siedlungsdichte, Wachstumsgeschwindigkeit, Terrain-Grenzwerte, Armee-Limits.
- Datapack-JSON: alles Inhaltliche (siehe `data/rebuildrome/`).

## Test-Strategie
- **Unit-Tests** (JUnit 5, `src/test`): TerrainFitter, SiteScorer, SettlementPlanner, Simulation, Codecs.
- **GameTests** (`./gradlew runGameTestServer`, kopflos, mit allen Kern-Mods): echte Blöcke/Entities in einer Testwelt,
  z. B. Gebäude auf Hang → keine Luftlöcher; verfeindete Recruits-Fraktionen kämpfen.
- **Bild-Renders** (`tools/render_scene.py`) der Test-Szenen zur optischen Selbstkontrolle.
- **Spieltest-Checkliste** in `docs/STATUS.md` je Meilenstein.
