# Entwicklungsstand

**Letzte Aktualisierung:** 2026-12-20 · **Meilenstein:** M0 (Fundament) · **Mod-Version:** 0.0.1-M0

## Kurzfassung
Projekt neu aufgesetzt. Doku-System, Architektur und Machbarkeitsanalyse stehen. Gradle-Build
(NeoForge 21.1.268, ModDevGradle 2.0.151) kompiliert **gegen echte MineColonies- und Recruits-Jars**.
Erster Algorithmus (TerrainFitter) ist mit 6 Unit-Tests abgesichert. **Im Spiel noch nicht getestet.**
Rahmen von Finn festgelegt: Einzelspieler, Römer/Griechen/Barbaren, Griechen zuerst, Mythologie später,
KI-gegen-KI-Kriege als Hintergrundsimulation (ADR-0005).

## Stand je System
| System | Paket | Stand | Hinweise |
|---|---|---|---|
| Build / Gradle | – | ✅ grün (`./gradlew build`) | Wrapper Gradle 8.14.3 |
| Doku-System | `docs/` | ✅ | AGENTS.md ist Einstieg für alle Modelle |
| Config | `core/RRConfig` | 🟡 Grundwerte | Terrain- und Siedlungswerte, noch ungenutzt |
| Kulturen (JSON + Loader) | `culture/` | 🟡 geschrieben, nicht im Spiel getestet | Römer, Griechen, Barbaren (gallic + germanic als Varianten) |
| TerrainFitter (Planung) | `terrain/` | 🟡 Prototyp + Tests | Plan wird berechnet, aber noch nicht in der Welt angewendet (TerrainApplier = M2) |
| MineColonies-Brücke | `integration/minecolonies` | 🟡 Event-Abo auf `BuildingConstructionModEvent` | Kompiliert; Laufzeit ungetestet |
| Recruits-Brücke | `integration/recruits` | ⬜ Gerüst (TODO M1) | Manager-Klassen identifiziert |
| Stadtstufen | `empire/` | ⬜ nur Enum | M4 |
| Siedlungen (Plan/Gen/Sim/Bau) | `settlement/*` | ⬜ nur Paketbeschreibungen | M3/M5 |
| Diplomatie/Handel/Krieg | `diplomacy/` | ⬜ | M6 |
| Militär/Loadouts | `military/` | ⬜ | M4 |
| Loot/Gegner | `loot/` | ⬜ | M7 |
| Modpack-Definition | `pack/` | ⬜ nur README | M1 |

Legende: ✅ fertig · 🟡 begonnen · ⬜ offen · 🔴 kaputt

## Bekannte Probleme / Einschränkungen
- `blueprint_style`-IDs in den Kultur-JSONs (`byzantine`, `ancientathens`, `gaulish`, `nordic`) sind Platzhalter –
  die echten Stil-IDs der Stilpakete müssen im Spiel nachgeschlagen werden.
- TerrainFitter behandelt natürliche Klippen innerhalb der Übergangszone noch nicht gesondert (bleiben bestehen).
- Fremd-Mods sind im `neoforge.mods.toml` noch `optional`.

## Spieltest-Checkliste M0 (noch offen)
- [ ] `./gradlew runClient` startet mit MineColonies + Recruits (localRuntime einkommentieren)
- [ ] Log zeigt „Loaded 4 cultures“
- [ ] Log zeigt „MineColonies integration active“ / „Recruits integration active“
