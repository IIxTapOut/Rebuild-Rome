# Entwicklungsstand

**Letzte Aktualisierung:** 2026-12-20 · **Meilenstein:** M1 (Technik-Spikes) ✅ abgeschlossen · **Mod-Version:** 0.0.1-M0

## Kurzfassung
Alle drei riskanten Integrationspunkte sind **im echten Spiel (kopfloser Testserver) bewiesen**:
KI-Fraktionen in Recruits ohne Spieler-Anführer inkl. Krieg/Bündnis, Terrain-Anpassung in der Welt,
Byzantine-Baupläne per Code platzieren (ohne Kolonie, auch gedreht, ohne Schweben).
**10 GameTests + 6 Unit-Tests grün.** Bild-Renderer für Szenen und Baupläne vorhanden.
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
| TerrainSampler/Applier (Welt) | `terrain/` | ✅ synchron | GameTests `terrain_hillside`, `terrain_plateau_edge`, `terrain_bumpy_meadow` |
| Blueprint lesen/platzieren | `settlement/build/` | ✅ eigener Leser für .blueprint, Rotation, Hütten-Ersatz, Domum-Texturdaten | GameTests `byzantine_house_*` |
| MineColonies-Brücke | `integration/minecolonies` | 🟡 Event-Abo aktiv | GameTest `integrations_active`; Bau-Event selbst noch ungetestet (braucht echte Kolonie) |
| Recruits-Brücke | `integration/recruits` | ✅ KI-Fraktion anlegen, Diplomatie, Entity zuordnen | GameTests `recruits_ai_factions`, `recruits_enemy_soldiers_fight`, `recruits_allied_soldiers_stay_peaceful` |
| Stadtstufen | `empire/` | ⬜ nur Enum | M4 |
| Siedlungen Plan/Gen/Sim | `settlement/*` | ⬜ | M3/M5 |
| Diplomatie/Handel/Krieg | `diplomacy/` | ⬜ | M6 |
| Militär/Loadouts | `military/` | ⬜ | M4 |
| Loot/Gegner | `loot/` | ⬜ | M7 |
| Modpack-Definition | `pack/` | ⬜ nur README | vor erstem Probespielen |

Legende: ✅ fertig · 🟡 begonnen · ⬜ offen · 🔴 kaputt

## Bekannte Probleme / Einschränkungen
- `blueprint_style`-IDs in den Kultur-JSONs: `byzantine` stimmt (Pfad `byzantine/Byzantine_for_1.20/...`),
  `ancientathens`, `gaulish`, `nordic` sind noch Platzhalter.
- TerrainApplier arbeitet synchron (für Worldgen/Wachstum später über PlacementQueue verteilen).
- Natürliche Klippen innerhalb der Böschungszone bleiben bestehen (gewollt, aber noch nicht feinjustiert).
- Im GameTest-Server erscheint eine harmlose MineColonies-Fehlermeldung „Missing loot table cavalry_horse“.
- Fremd-Mods sind im `neoforge.mods.toml` noch `optional`.

## Letzter Testlauf
2026-12-20: `runGameTestServer` → **All 10 required tests passed**; `build` → 6/6 Unit-Tests grün.
