# Mod-Stack (Stand 20.12.2026)

Zielplattform: **Minecraft 1.21.1 · NeoForge 21.1.x · Java 21** (Begründung: ADR-0001).
Versionen hier und in `gradle.properties` immer gemeinsam ändern.

Legende Rolle: **K** = Kern (ohne geht das Konzept nicht) · **E** = empfohlen · **O** = optional/später
Legende Lizenz: ARR = All Rights Reserved (nur als Abhängigkeit nutzen, nie Code übernehmen)

## Kern-Mods
| Mod | Version (geprüft) | Rolle | Wofür im Paket | Lizenz | Quelle |
|---|---|---|---|---|---|
| MineColonies | 1.1.1448-1.21.1 (Dez 2026) | K | Spieler-Stadt: Bürger bauen, sammeln, forschen; Stadtwachstum; Überfälle | GPL (LDTTeam) | CurseForge / LDTTeam-Maven |
| Structurize | 1.0.837-1.21.1 | K | Blueprint-Format & Platzierung (auch für unsere KI-Siedlungen) | GPL | LDTTeam-Maven |
| BlockUI, Domum Ornamentum, MultiPiston | lt. MineColonies-POM | K | Abhängigkeiten von MineColonies | GPL | LDTTeam-Maven |
| Villager Recruits | 1.15.2 (04.11.2026) | K | Armee: anwerben, Formationen, Befehle; Fraktionen, Diplomatie, Verträge, Claims, Belagerung, Weltkarte | ARR | Modrinth / CurseForge |
| Epic Knights: Shields, Armor and Weapons | 10.17 (1.21.1 NeoForge) | K | Waffen-/Rüstungsbasis (Basis für Antique Legacy) | ARR | Modrinth |
| Epic Knights: Antique Legacy | 1.14 (22.09.2026) | K | Römische & griechische Rüstungen/Waffen/Schilde (71 Rüstungsteile, 20 Waffen, 5 Schilde, 26 Deko) | ARR | Modrinth |

## Baustile (Blueprints für Spieler-Stadt **und** KI-Siedlungen)
| Mod | Rolle | Nutzung |
|---|---|---|
| Byzantine Styles Pack (v37) | **K** (entschieden) | Römer-Stil (Spieler + KI-Römer). ~1450 Baupläne; 48 von 52 MineColonies-Gebäudetypen mit allen 5 Stufen, Taverne Stufe 1–3, Torhaus & Stall fehlen (aus anderem Stil nehmen) |
| MineColonies-Stil „Ancient Athens“ (im Kern enthalten) | **K** | Griechen. 533 Baupläne, alle 52 Gebäudetypen (49 mit 5 Stufen), dazu Agora, Mauern, Straßen, Aquädukte, Häfen |
| MineColonies-Stile „Caledonia“ / „Nordic“ (im Kern enthalten) | **K** | Barbaren: gallische / germanische Variante |
| Stylecolonies (offiziell, enthält „Antique“) | E | Zusätzliche antike Gebäude |
| GAB's Styles Pack (Gaulish Village) | O | Gallische Siedlungen – noch in Entwicklung, prüfen |
| **Eigener Stil „Roma“** (in diesem Repo) | K (ab M5) | Echte römische Architektur: Domus, Insula, Forum, Basilika, Thermen, Tempel, Aquädukt |

## Belagerung & Militär-Erweiterung
| Mod | Rolle | Anmerkung |
|---|---|---|
| Siegeworks (0.1.0-beta.11) | E | Ballista, Katapult, Belagerungsturm; Recruits können sie bauen, versorgen, bedienen |
| Medieval Siege Machines (1.33, Magistu) | O | Alternative vom Epic-Knights-Autor; nur eines von beiden nehmen |
| Small Ships (2.0.2) | O | Galeeren/Seekrieg, mit Recruits kompatibel |
| Better Combat (2.4.0) | O | Animierter Nahkampf; mit Epic Knights Kompatibilitäts-Datapack testen |
| Corpse | O | Looten gefallener Soldaten |

## Welt, Terrain, Erkundung
| Mod | Rolle | Anmerkung |
|---|---|---|
| **Naturalist** (2.0.7) | E | Löwen, Bären, Eber, Hirsche, Elefanten für Jagd, Arena und Kriegselefanten (ADR-0011). Unpassende Tiere aus in `pack/config/naturalist-server.toml` |
| **Nature's Spirit** (2.4.3) | **K** | Mediterrane Biome: Zypressenfelder, Chaparral, Strauchland, trockene Ebenen, weiße Klippen, Oliven, Travertin. Braucht Lithostitched. Kulturen nutzen seine Biom-Tags (`natures_spirit:is_cypress`, `is_warm_lush_field`, `is_xeric`) |
| **Tectonic** (3.0.28) | O (empfohlen) | Schönere Täler/Küsten/Gebirge. **Eigenes Profil `pack/config/tectonic.json`**: kompaktere Gebirgszüge (erosion 0.4), etwas niedriger (vertical 1.0), mehr Ebenen (flat skew 0.35), Kontinente nicht zu groß (0.16), weniger Ozean (offset −0.65), Biome näher beieinander (0.35). Vergleich: `./gradlew runGameTestServer -PworldgenPreview` + `tools/render_worldgen.py` |
| Lithostitched (1.8.1) | E | Worldgen-Bibliothek (MIT), erleichtert eigene Strukturen |
| StructBlend | E | Glättet Terrain um *worldgen*-Strukturen (ARR) – unser eigener TerrainFitter deckt zusätzlich nachträgliches Bauen ab |
| Countered's Settlement Roads (3.1.0-beta) | O | Straßen zwischen Siedlungen; Alternative: eigene Römerstraßen |
| Via Romana (2.2.3) | E | Schnellreise über gebaute Straßen – passt perfekt zum Römer-Thema |
| Lootr | E | Spielerindividueller Loot in Kisten |
| Karte (Xaero's oder JourneyMap) | E | Recruits hat eine eigene Weltkarte; Minimap zusätzlich |

## Atmosphäre / optional
| Mod | Rolle | Anmerkung |
|---|---|---|
| Caupona | O | Griechisch-römische Küche |
| Greek Fantasy (Unofficial Port, GPL) | später (M9) | Mythologie: Gorgone, Minotaurus, Zyklop … |
| Mythika | später (M9) | Weitere griechische Mythenwesen (ARR) |
| Pathfinding Edition for MineColonies | O | Bessere Bürger-KI; offiziell *nicht* vom MineColonies-Team unterstützt → nur bei Problemen |

## Bewusst NICHT im Paket
| Mod | Grund |
|---|---|
| Villager Workers (talhanation) | Nur Forge 1.20.1; Wirtschaft übernimmt MineColonies |
| Millénaire 9 | Eigenes, konkurrierendes Dorf-/NPC-System → würde sich wie ein zweites Spiel anfühlen; außerdem Beta |
| Warhost / Ancient Warfare Reforged | Interessante All-in-one-Alternative (Fraktionen, NPC-Armeen, Belagerung), aber Beta mit vielen Fremdabhängigkeiten und überschneidet sich komplett mit MineColonies + Recruits. Als Plan B notiert (ADR-0002). |
| Frontier Cohorts | Inoffizieller Recruits-Nachbau – überflüssig, da Recruits selbst auf NeoForge 1.21.1 existiert |
| Weapons of Rome | Nur für Minecraft 26.x verfügbar |
| Terralith | Viel Fantasy (Lavendel-/Kirschblütentäler), sehr schroffe Gebirge, überschneidet sich mit Nature's Spirit |
| Vanilla-Dörfer & Plünderer-Außenposten | Später per Datapack/Structurify abschalten (passen nicht ins Szenario) |

## Komfort & Performance (im Paket)
| Mod | Anmerkung |
|---|---|
| JEI (+ mezzconfig) | Rezepte; MineColonies unterstützt es |
| Sodium | Bessere FPS (Client); mit MineColonies/Recruits im Client-Autotest gestartet |
| ModernFix, FerriteCore | Ladezeit/RAM |

## Paketverteilung
- Das Paket wird mit **packwiz** im Ordner `pack/` definiert.
- Achtung: MineColonies (und seine LDTTeam-Abhängigkeiten) sind für 1.21.1 nur auf CurseForge.
  Für die Modrinth App wird daher ein `.mrpack` gebaut, in dem diese Jars als `overrides` liegen –
  **nur für den privaten Gebrauch**, nicht weiterverteilen.
- Hinweis: Auf CurseForge existiert bereits ein fremdes Modpack namens „Rebuild Rome“
  (MineColonies + Byzantine). Für ein privates Projekt egal, bei Veröffentlichung umbenennen.
