# Entwicklungsstand

**Letzte Aktualisierung:** 2026-12-20 · **Meilenstein:** M2 (Terrain in der Welt) ✅ im Testserver, Spieltest mit echter Kolonie offen · **Mod-Version:** 0.0.1-M0

## Kurzfassung
Alle drei riskanten Integrationspunkte sind **im echten Spiel (kopfloser Testserver) bewiesen**:
KI-Fraktionen in Recruits ohne Spieler-Anführer inkl. Krieg/Bündnis, Terrain-Anpassung in der Welt,
Byzantine-Baupläne per Code platzieren (ohne Kolonie, auch gedreht, ohne Schweben).
**12 GameTests + 7 Unit-Tests grün.** Bau-Warteschlange (über Ticks verteilt) und Terrain-Pass für die Spieler-Stadt fertig. Bild-Renderer für Szenen und Baupläne vorhanden.
Rahmen: Einzelspieler, Römer/Griechen/Barbaren, Griechen zuerst, Mythologie später, Byzantine als Römer-Stil,
KI-gegen-KI-Kriege als Hintergrundsimulation (ADR-0005).

## Stand je System
| System | Paket | Stand | Getestet durch |
|---|---|---|---|
| Build / Gradle | – | ✅ | `./gradlew build` |
| GameTest-Infrastruktur | `gametest/` | ✅ | `./gradlew runGameTestServer` (MineColonies, Recruits, Byzantine geladen) |
| Bild-Renderer | `tools/render_scene.py` | ✅ | Szenen + Baupläne, Texturfarben aus Client- und Domum-Jar |
| Kulturen (JSON + Loader) | `culture/` | ✅ lädt im Spiel | GameTest `cultures_loaded` |
| TerrainFitter (Planung) | `terrain/` | ✅ Prototyp | 6 Unit-Tests |
| TerrainSampler/Applier (Welt) | `terrain/` | ✅ spaltenweise, über PlacementQueue | GameTests `terrain_hillside`, `terrain_plateau_edge`, `terrain_bumpy_meadow` |
| Blueprint lesen/platzieren | `settlement/build/` | ✅ eigener Leser für .blueprint, Rotation, Hütten-Ersatz, Domum-Texturdaten, schrittweise | GameTests `byzantine_house_*` |
| PlacementQueue | `settlement/build/` | ✅ Terrain + Gebäude über Ticks (`build.blocksPerTick`) | GameTest `placement_queue_builds_house_over_ticks` |
| Terrain-Pass Spieler-Stadt | `terrain/BuildingTerrainPass` | ✅ an MineColonies-Bauevent gekoppelt | GameTest `player_building_terrain_pass` (simulierter Bau); echte Kolonie: Spieltest offen |
| MineColonies-Brücke | `integration/minecolonies` | 🟡 Event-Abo → Terrain-Pass | GameTest `integrations_active`; Bau-Event selbst noch ungetestet (braucht echte Kolonie) |
| Recruits-Brücke | `integration/recruits` | ✅ KI-Fraktion anlegen, Diplomatie, Entity zuordnen | GameTests `recruits_ai_factions`, `recruits_enemy_soldiers_fight`, `recruits_allied_soldiers_stay_peaceful` |
| Stadtstufen | `empire/` | ⬜ nur Enum | M4 |
| Siedlungen Plan/Gen/Sim | `settlement/*` | ⬜ | M3/M5 |
| Diplomatie/Handel/Krieg | `diplomacy/` | ⬜ | M6 |
| Militär/Loadouts | `military/` | ⬜ | M4 |
| Loot/Gegner | `loot/` | ⬜ | M7 |
| Modpack-Definition | `pack/` | ⬜ nur README | vor erstem Probespielen |

Legende: ✅ fertig · 🟡 begonnen · ⬜ offen · 🔴 kaputt

## Bekannte Probleme / Einschränkungen
- Stilpfade der Kulturen eingetragen und geprüft: Römer `byzantine/Byzantine_for_1.20`, Griechen `minecolonies/ancientathens`,
  Gallier `minecolonies/caledonia`, Germanen `minecolonies/nordic`.
- Terrain-Pass an Gebäudegrenzen: Mauern/Zäune passen ihre Form an das neue Gelände an (gewollt).
- Natürliche Klippen innerhalb der Böschungszone bleiben bestehen (gewollt, aber noch nicht feinjustiert).
- Im GameTest-Server erscheint eine harmlose MineColonies-Fehlermeldung „Missing loot table cavalry_horse“.
- Fremd-Mods sind im `neoforge.mods.toml` noch `optional`.

## Letzter Testlauf
2026-12-20 16:45: `runGameTestServer` → **All 12 required tests passed**; `build` → 7/7 Unit-Tests grün.
