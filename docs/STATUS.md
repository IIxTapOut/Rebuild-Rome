# Entwicklungsstand

**Letzte Aktualisierung:** 2026-12-28 · **Meilenstein:** M10 Schritte 1–14 ✅, Schritt 15 (Features) läuft · **Mod-Version:** 0.9.1 · 180 GameTests, 375 Unit-Tests

## Kurzfassung
**27.12.: MineColonies ist raus, die eigene Stadt hat ihr eigenes System** (`systeme/stadt.md`, ADR-0013): gründen, anklicken, bauen, in Minuten statt Stunden.

Alle drei riskanten Integrationspunkte sind **im echten Spiel (kopfloser Testserver) bewiesen**:
KI-Fraktionen in Recruits ohne Spieler-Anführer inkl. Krieg/Bündnis, Terrain-Anpassung in der Welt,
Baupläne per Code platzieren (auch gedreht, ohne Schweben).
**29 GameTests + 45 Unit-Tests grün; echter Client-Autotest mit Screenshots grün.** Griechische Dörfer entstehen beim Erkunden (biomabhängig), mit Namen, Recruits-Fraktion und Garnison (Torwachen, Wachen auf der Agora, Patrouillen, Reiter zu Pferd); alles wird gespeichert. Nature's Spirit + Tectonic (eigenes Profil) laufen konfliktfrei mit. Bau-Warteschlange (über Ticks verteilt) und Terrain-Pass für die Spieler-Stadt fertig. Bild-Renderer für Szenen und Baupläne vorhanden. **M4:** Spieler-Kolonien steigen in Stadtstufen auf (Vicus → Caput Imperii, aus JSON), Denar als Währung, Rekrutierungstafel mit eigenem Menü: Einheiten je Stufe/Kaserne, Kosten aus Lager + Inventar, Armeelimit.
Rahmen: Einzelspieler, Römer/Griechen/Barbaren, Griechen zuerst, Mythologie später, Byzantine als Römer-Stil,
KI-gegen-KI-Kriege als Hintergrundsimulation (ADR-0005).

**27.12. abends:** Freie Bauplätze sind bepflanzt (`city/LotGreen`), Shader und Purescale liegen im Paket (aus). 
**28.12.:** Der Welttyp **„Mare Nostrum“** ist fertig (`mare/`, `projekte/mare-nostrum.md`): das echte Mittelmeer mit 261 festen Orten, gezeichneten Städten, Vulkanen, Strömen und Namen auf der Karte.

**28.12. nachmittags, 0.9.1:** Schiffe und Boote fahren (`sea/`, `systeme/schiffe.md`), Häfen für Ostia, Alexandria und Syrakus, neue Landschaft (Alpenbogen, Flüsse, Felswände). Wirkt nur in neuen Welten.

## Stand je System
| System | Paket | Stand | Getestet durch |
|---|---|---|---|
| Build / Gradle | – | ✅ | `./gradlew build` |
| GameTest-Infrastruktur | `gametest/` | ✅ | `./gradlew runGameTestServer` (Recruits und alle anderen Mods geladen) |
| Bild-Renderer | `tools/render_scene.py` | ✅ | Szenen + Baupläne, Texturfarben aus Client- und Domum-Jar |
| Kulturen (JSON + Loader) | `culture/` | ✅ lädt im Spiel | GameTest `cultures_loaded` |
| TerrainFitter (Planung) | `terrain/` | ✅ Prototyp | 6 Unit-Tests |
| TerrainSampler/Applier (Welt) | `terrain/` | ✅ spaltenweise, über PlacementQueue | GameTests `terrain_hillside`, `terrain_plateau_edge`, `terrain_bumpy_meadow` |
| Blueprint lesen/platzieren | `settlement/build/` | ✅ eigener Leser für .blueprint, Rotation, Hütten-Ersatz, Domum-Texturdaten, schrittweise | GameTests `byzantine_house_*` |
| PlacementQueue | `settlement/build/` | ✅ Terrain + Gebäude über Ticks (`build.blocksPerTick`) | GameTest `placement_queue_builds_house_over_ticks` |
| **Eigene Stadt** (Gründung, Bautrupps, Preise, Einwohner, Steuern, Speicher, frei bauen) | `town/`, `city/{CityMenu,CityOrders,FreeBuild}`, `client/{TownScreen,FreePlacer}`, `tools/roma/town.py` | ✅ `docs/systeme/stadt.md` | Unit `TownRulesTest`, `GrowthRulesTest`; GameTests `CityGameTests`, `RomaPackTests`, `IndustryGameTests`; im Client angesehen |
| Recruits-Brücke | `integration/recruits` | ✅ KI-Fraktion anlegen, Diplomatie, Entity zuordnen | GameTests `recruits_ai_factions`, `recruits_enemy_soldiers_fight`, `recruits_allied_soldiers_stay_peaceful` |
| Stadtstufen | `empire/CityTier*`, `EmpireState`, `city_tiers/*.json` | ✅ Aufstieg mit Titel/Chat/Sound | Unit `CityTiersTest`; GameTest (echte Kolonie = Vicus) |
| Denar (Währung) | `core/RRRegistries` | ✅ Item + Textur + Rezept (Eisenbarren + Goldnugget → 2, `docs/systeme/balance.md`) | – |
| Wachstum KI-Siedlungen (Ringe, Wohlstand, Ausbau, Garnison-Nachschub) | `settlement/sim/SettlementGrowth`, `settlement/SettlementGrowthService`, `SettlementBuilder.expand` | ✅ | Unit `SettlementGrowthTest`, `GridPlannerTest.settlementsGrowOutwardsTierByTier`; GameTest `settlement_grows_and_builds`; Client-Autotest `-Pscene=growth` (vorher/nachher) |
| Roma-Prachtbauten (Structurize-Paket „Roma“) | `tools/roma/`, `blueprints/rebuildrome/roma/` | ✅ 48 Baupläne: Tempel, Forum, Basilika, Thermen, Markthalle, Domus/Insula 1–5, Villa rustica, Mauerset (5), Triumphbogen, Aquädukt (3), Brücke (2), Limes (2), Kastell, Theater, Amphitheater, Circus, Pantheon, Hafen (4) | GameTest `roma_pack_readable_by_structurize`; Galerie `tools/autotest.sh -Pscene=gallery` |
| Barbaren-Siedlungen: Gallier (eigene Bauten `gallia/`, Hügelfestung + Palisade), Germanen (eigene Bauten `germania/`, verstreute Gehöfte) | `settlement/plan/OrganicPlanner`, `blueprint_pools/gallic|germanic.json` | ✅ | Unit `OrganicPlannerTest`; GameTests `gallic_village_on_hills`, `germanic_village_on_hills`; Client-Autotest |
| Diplomatie (Ruf, Verträge, Krieg/Frieden, Recruits-Sync, Spieler-Fraktion) | `diplomacy/` | ✅ | Unit `DiplomacyRulesTest`; GameTest `diplomacy_actions_sync_with_recruits` |
| Händler auf der Agora (Preise nach Status) | `trade/SettlementMarket` | ✅ | GameTest `merchant_prices_follow_diplomacy` |
| Wohnhäuser (Domus, Insula) wachsen mit der Stadtstufe | `monument/House{Rules,State,Service}` | ✅ Auftrag an die Bautrupps | GameTest `houses_grow_with_the_city`, Unit `HouseRulesTest` |
| Balance: Tagesvorrat der Händler, Nachschub der Garnison, Verwüstung | `trade/MarketRules`, `settlement/sim/MusterRules`, `diplomacy/WarRules` | ✅ `docs/systeme/balance.md` | GameTests `EconomyGameTests`, Unit `MarketRulesTest`; Messung `-PworldBalance` |
| Eroberung + Tribut | `diplomacy/ConquestService` | ✅ | GameTest `conquest_makes_a_province_that_pays_tribute` |
| KI-Kriege im Hintergrund + Chronik, KI erklärt Spieler Krieg | `diplomacy/WarSimulation`, `WarRules` | ✅ | Unit `WarRulesTest`; GameTest `ai_settlements_wage_background_wars` |
| Reiter „Reiche“ in der Tafel | `client/RecruitmentScreen` | ✅ | Client-Autotest `autotest_realms.png` |
| Legion: Übersicht + Befehle (Antreten/Folgen/Stillgestanden) | `RecruitmentService.armyCommand`, Reiter „Legion“ im Menü | ✅ | GameTest (Antreten erreicht Soldat, Übersicht); Client-Autotest Bild `autotest_legion.png` |
| Annona (Rationen aus dem Lager) | `military/recruit/Annona` | ✅ alle 5 min (`army.rationIntervalMinutes`) | GameTest: Soldat 0 → 2 Brot, Lager −2 |
| Anwerbung (Rekrutierungstafel + Menü) | `military/recruit/`, `client/RecruitmentScreen` | ✅ | Unit `RecruitmentRulesTest`; GameTest `recruitment_board_recruits_and_pays` (echte Kolonie mit Rathaus/Kaserne/Lager); Client-Autotest `-Pscene=recruit` (Menü-Screenshot) |
| **Stadtplaner für die eigene Stadt** (Groma, Plan, Bau, Aufträge, Mauer) | `city/`, `city/plan/`, `client/TownScreen` | ✅ `docs/systeme/stadtplaner.md` | Unit `CityPlannerTest` (32 Gelände), 7 `CityGameTests`, Prüfstand `CityBench`, Bilder im Client |
| **Hilfstruppen** (Provinzen und Verbündete schicken Krieger) | `military/recruit/Auxilia*` | ✅ `docs/systeme/hilfstruppen.md` | Unit `AuxiliaRulesTest`, GameTest `AuxiliaGameTests`, Bilder im Client |
| **Gladiatorenkämpfe** (Laufbahn, Herausforderung, Wetten, große Spiele) | `arena/`, `client/ArenaScreen` | ✅ `docs/systeme/arena.md` | Unit `ArenaRulesTest`, `ArenaGameTests` (ganze Laufbahn mit Testspieler), Messung `-ParenaBalance`, Bilder im Client |
| **Alte Gräber und Legenden** (Fallen, Wächter, Alte Karte) | `tomb/`, `tools/roma/tombs.py` | ✅ `docs/systeme/graeber.md` | `TombGameTests` (Wege, Fallen, Wächter, Wirkung), Bilder im Client |
| **Großwildjagd, Gefangene, Späher** | `hunt/`, `captive/`, `scout/` | ✅ `docs/systeme/jagd.md`, `gefangene.md`, `spaeher.md` | Unit `CaptiveRulesTest`, `HuntGameTests`, Bilder im Client |
| **Zierplätze** (Brunnen, Gärten, Obelisk, Schrein, Markt) im Stadtplan | `tools/roma/squares.py`, `roma/horti/`, `city/` | ✅ Stadt legt sie selbst an, `docs/systeme/stadtplaner.md` | `CityPlannerTest`, `CityGameTests`, Bilder im Client |
| **Lebendige Städte und Dörfer** (Bewohner, Tagesablauf, Kleidung je Volk) | `life/`, `client/life/`, `tools/townsfolk.py` | ✅ `docs/systeme/stadtleben.md`, 0,2–0,35 ms je Tick | Unit `LifeTest`, GameTests `LifeGameTests`, `SettlementGameTests` (Haustüren, Dorfplatz), Bilder im Client |
| **Volksmodelle** (Soldaten, Händler, Leibwache als Menschen ihres Volks) | `people/`, `client/people/`, `integration/recruits/client/`, `tools/peoples.py` | ✅ `docs/systeme/volksmodelle.md` | GameTest `PeopleGameTests`, Bilder im Client |
| **Erholung der Truppen** nach dem Kampf; Auxiliar und Eques Singularis | `military/recruit/Recovery`, `cultures/roman.json` | ✅ `docs/systeme/militaer.md` | GameTest `RecoveryGameTests`, `TacticsBalanceTests` `[new]` |
| **Keil, Gruppenbefehle, Verstand der Formation** | `military/tactics/{BattleMind,FormationMind}`, `client/tactics/` | ✅ `docs/systeme/taktiken.md` | Unit `BattleMindTest`; GameTests `WedgeGameTests`, `FormationRosterTests`, `ArcherSupportTests` |
| **Karthager, Ägypter** | `cultures/{carthaginian,egyptian}.json`, `blueprints/rebuildrome/{carthage,egypt}/` | ✅ `docs/systeme/siedlungen.md` | GameTests `carthaginian_town`, `egyptian_town`, Biomwahl; Bilder im Client |
| **Kriegselefanten** | `military/elephant/`, `client/elephant/`, `tools/elephant_gear.py` | ✅ `docs/systeme/kriegselefanten.md` | Unit `ElephantRulesTest`, GameTests `ElephantGameTests`, `[elephant]` in `TacticsBalanceTests` |
| **Hauptstädte und Weltwunder** (alle acht Völker) | `capital/`, `city_plan/<volk>.json`, `tools/roma/capital_*.py` | ✅ `docs/systeme/hauptstaedte.md` | Unit `CapitalRulesTest`, `CityPlannerTest`; GameTests `CapitalGameTests`; Bilder im Client |
| **Rom als Stadt** | `rome/`, `capital/roman.json`, `city_plan/rome.json`, `city/plan/CityCore`, `tools/roma/aeterna_*.py` | ✅ `docs/systeme/rom.md` | GameTest `RomeGameTests`; `-PromeSeeds`; Bilder im Client |
| **Schiffe, Boote, Stege, Mitfahren** | `sea/`, `client/stage/Ship*`, `client/HarbourScreen`, `tools/ships/`, `tools/world/seaways.py` | ✅ `docs/systeme/schiffe.md` | Unit `SeawaysTest`, `MareWaterTest`; GameTest `ShipGameTests`; Bilder im Client: alle neun Schiffe, sechs Häfen, Durchfahrten |
| **Welttyp „Mare Nostrum“** (Küsten, Klima, Flüsse, Vulkane, feste Orte, Namen) | `mare/`, `client/{LandBanner,SmokeColumns}`, `tools/world/` | ✅ `docs/projekte/mare-nostrum.md` | Unit `MareMapTest`, `MareClimateTest`, `MareWaterTest`, `TownPlansTest`; `CapitalGameTests`; Bilder im Client |
| **Kleine Orte in der Wildnis** (23 Arten) | `wild/`, `tools/roma/wild.py` | ✅ `docs/systeme/unterwegs.md` | GameTest `WildGameTests`; Bilder im Client |
| **Brücken je Volk** | `road/{BridgeRules,BridgeBuilder}` | ✅ `docs/systeme/strassen.md` | Unit `BridgeRulesTest`, `RoadGameTests`; Bilder im Client |
| **Musik der Völker** | `music/`, `client/music/`, `tools/music/` | ✅ `docs/systeme/musik.md`, 20 Stücke; Klang nur gemessen, Finns Ohr _offen_ | Unit `TunesTest`, GameTest `MusicGameTests`; Ton des Spiels mitgeschnitten und geprüft |
| **Rom lebt** (Kalender, Senatssitzung, Spiele, Rennen, Forum, Markttag, Triumphzug) | `rome/life/`, `rome/stage/`, `rome/race/`, `client/stage/`, `client/RomeScreen` | ✅ `docs/systeme/rom-lebt.md`, Passanten und Streifen 0,55 ms je Tick | Unit `RaceTest`; GameTest `RomeGameTests` (`RomeLife`); im Client angesehen |
| **Prachtstraße und Gärten in Rom** | `city/{Avenue,Evergreen,Gardens}`, `city/plan/`, `tools/roma/aeterna_via.py` | ✅ `docs/systeme/rom-lebt.md` | `CityBench` mit `-Drome=true`, `-PromeSeeds`, GameTest `RomeGameTests` |
| **Streifen** in Rom, Hauptstädten und der eigenen Stadt | `military/patrol/` | ✅ `docs/systeme/stadtleben.md` | GameTests `RomeGameTests`, `LifeGameTests`; im Client angesehen |
| **Menschen mit Namen und Rivale** | `rome/figures/`, `life/Regulars`, `client/FigureScreen` | ✅ `docs/systeme/roemer.md` | Unit `AffairTest`, GameTest `FigureGameTests`; Menü im Client |
| **Ereignisse in Rom** | `rome/affairs/`, `client/AffairScreen` | ✅ `docs/systeme/ereignisse.md` | Unit `AffairTest`, GameTest `FigureGameTests` (jeder Ausweg); Menü im Client |
| **Handelshaus am Tiber** | `rome/trade/`, `exchange/wares.json`, `client/TradeScreen`, `trade/caravan/` | ✅ `docs/systeme/handelshaus.md`; Preise nach dem Probespiel prüfen | Unit `TradeRulesTest`, GameTest `TradeGameTests`; Menü im Client |
| **Schreibstube** im Haus in Rom | `rome/desk/`, `client/DeskScreen`, `rome/domus/tabularium*` | ✅ `docs/systeme/haus-in-rom.md` | GameTest `DomusGameTests`; im Client gebaut und angesehen |
| **Orte in Rom** (Schenke, Thermen, Tempel, Bibliothek) | `rome/places/`, `client/PlaceScreen`, `tools/places.py` | ✅ `docs/systeme/orte.md` | Unit `PlaceRulesTest`, GameTest `PlaceGameTests`; Menüs im Client |
| **Fachleute** (Centurio, Feldarzt, Baumeister, Verwalter, Spion) | `rome/experts/`, `client/ExpertScreen` | ✅ `docs/systeme/fachleute.md`; Löhne nach dem Probespiel prüfen | Unit `ExpertRulesTest`, GameTests `PlaceGameTests`, `LifeGameTests` |
| **Provinzen** (Steuern, Besatzung, Statthalter, Bauten, Aufstände, Bürgerrecht) | `diplomacy/province/`, `client/ProvinceScreen` | ✅ `docs/systeme/provinzen.md`; Zahlen nach dem Probespiel prüfen | Unit `ProvinceRulesTest`, GameTests `ProvinceGameTests`; Menü und Tempel im Client |
| **Leibwächter mit Geschichte** (Scaeva, Dentatus, Arenalegenden) | `retinue/Legend`, `rome/figures/Oaths` | ✅ `docs/systeme/leibwache.md`; wie schwer Dentatus für einen echten Spieler ist, ist noch nicht erspielt |
| **Gladiatorenschule** (Ludus Magnus kaufen, ausbilden, Kolosseum, Holzschwert) | `rome/ludus/`, `client/LudusScreen` | ✅ `docs/systeme/gladiatorenschule.md`; Preise und Lerntempo nur gerechnet, nicht über viele Tage gespielt |
| **Eigene Spuren in Rom** (Denkmäler, Name auf dem Bogen, Trophäen) | `rome/traces/`, `client/TraceScreen` | ✅ `docs/systeme/spuren.md` |
| **Bürgerkrieg und Kaiserzeit** (Feldherren, Heer im Feld, Kampf um Rom, Regieren, Usurpatoren, Verschwörer) | `rome/civil/`, `client/CivilScreen`, `client/ParchmentScreen` | ✅ `docs/systeme/buergerkrieg.md`; Stärke der Heere nur gerechnet | Unit `CivilRulesTest`, GameTests `CivilGameTests`, `RomeWar`; im Client angesehen |
| **Unterbrochener Bau geht weiter** (auch in alten Welten) | `SettlementState.Works`, `SettlementBuilder.resume` | ✅ `docs/systeme/siedlungen.md` | GameTests `SettlementLifecycleTests`; im Client an einem halben Dorf |
| **Reisewagen** | `rome/travel/`, `client/TravelScreen`, `client/stage/CarriageRenderer` | ✅ `docs/systeme/reisewagen.md` | GameTest `TravelGameTests`; Fahrt mit Pferd im Client |
| **Senat** | `senate/`, `client/SenateScreen` | ✅ `docs/systeme/senat.md` | Unit `SenateRulesTest`; GameTests `SenateGameTests`; Menü im Client |
| **Haus in Rom** | `domus/`, `client/DomusScreen`, `tools/roma/aeterna_domus.py`, `blueprints/rebuildrome/rome/domus/` | ✅ `docs/systeme/haus-in-rom.md` | Unit `DomusRulesTest`; GameTests `DomusGameTests`; im Client gebaut und angesehen |
| **Stall**: Pferderassen, Reitelefant mit Rüstung | `retinue/{MountBreed,Stable,ElephantRide}`, `client/StableScreen` | ✅ `docs/systeme/gefolge.md` | GameTests `StableGameTests`; Bilder im Client |
| **Palatium** (Palast des Spielers, Thron, Ausruhen) | `palace/`, `tools/roma/palatium.py`, `civic/palatium` | ✅ `docs/systeme/palast.md` | GameTest `PalaceGameTests`, Unit `CityPlannerTest`; Bilder im Client |
| **Ausbau von selbst, alte Ruinen** auf dem Baugrund | `city/{CityGrowth,GrowthRules,Ruins}` | ✅ `docs/systeme/stadtplaner.md` | Unit `GrowthRulesTest`; GameTests `city_founds_a_colony_and_orders`, `city_on_hills` |
| Bauplan-Pools | `settlement/plan/BlueprintPool*` | ✅ JSON + Loader; Pool `greek` | GameTest `greek_village_on_hills` |
| Stadtplaner (Raster) | `settlement/plan/GridPlanner` | ✅ Agora, Hauptachsen, Seitenstraßen, Parzellen, Landmarken, Füller (Gärten/Brunnen) | 6 Unit-Tests + `PlanAsciiDump` (ASCII-Karte) |
| Siedlungsbau | `settlement/build/SettlementBuilder` | ✅ Agora (Pflaster, Brunnen, Marktstände), Gebäude mit Terrain, Straßen geglättet, Schutzbereiche | GameTest `greek_village_on_hills` + Render |
| Siedlungs-Persistenz | `settlement/sim/SettlementState/-Manager` | ✅ SavedData (Masterplan als Rechtecke, Stufe, Fraktion, bearbeitete Zellen) | GameTest `settlement_state_persists` |
| Gründung (Name, Fraktion, Bau, Garnison) | `settlement/SettlementService`, `military/Garrison` | ✅ | GameTest `founded_settlement_has_faction_and_garrison` |
| Garnisonsdienst (Torwachen, Agora-Posten, Patrouillen, Reiter) | `military/GuardPlan`, `military/Duty`, `api/UnitAccess` | ✅ | Unit `GuardPlanTest`; GameTest `garrison_guards_and_patrols`; Client-Autotest Bild 5 (Torwache) |
| Weltgenerierung (Zellen + Biom-Wahl) | `settlement/gen/SettlementCells/-Spawner` | ✅ Laufzeit-Spawner (Zellen 800 Blöcke, Chance 0.7, ≥400 vom Spawn, Wasser-Maske) | Unit-Tests `SettlementCellsTest`, GameTest `spawner_chooses_culture_by_biome`; echte Welt: Probespiel offen |
| Debug-Befehl | `core/RRCommands` | ✅ `/rebuildrome settlement found <kultur> [stufe]`, `/rebuildrome settlement list` | – |
| Client-Autotest (echter Client, Screenshots) | `client/dev/ClientAutotest` | ✅ kopflos mit Xvfb + Software-GL | `runClient -Pautotest` |
| Vanilla-Dörfer/Außenposten aus | `data/minecraft/worldgen/structure_set/` | ✅ frequency 0 (lädt nach Nature's Spirit) | GameTest `vanilla_villages_disabled` |
| Retaining walls / Landmarken auf Agora-Höhe / Laub-Aufräumen | `SettlementBuilder` | ✅ (gefunden durch Client-Screenshots) | Autotest-Screenshots |
| Prachtbauten-Vorteile | `monument/`, `data/rebuildrome/rebuildrome/monuments/` | ✅ 20 Definitionen, Erkennung über Bauaufträge + Blockzählung | Unit `MonumentRulesTest`, GameTest `monument_gives_bonus_and_is_lost_when_destroyed` |
| Karte (JourneyMap) | `map/`, `client/MapMarkers`, `integration/journeymap/` | ✅ Siedlungen + entdeckte Räuberlager als Wegpunkte mit Status-Farbe | Autotest `-Pscene=map` |
| **Reiche auf der Karte** (Name und ungefähre Gegend von Anfang an) | `settlement/gen/RealmMap`, `integration/journeymap/JourneyMapRealms` | ✅ `docs/systeme/hauptstaedte.md` | Unit `RealmMapTest`; GameTest `the_realms_are_on_the_map_from_the_beginning`; Bild im Client |
| **Eigene griechische Bauten** | `tools/roma/peoples_graecia*.py`, `blueprints/rebuildrome/greece/`, `blueprint_pools/greek.json`, `city_plan/greek.json` | ✅ seit 24.12. abends in Dörfern und Rhodos; alte Dörfer behalten ihren Stil (`greek_old.json`) | GameTests `own_blueprints_use_only_existing_blocks`, `old_villages_keep_their_style`, `greek_village_on_hills`; `check_ways.py`, `check_holes.py`; Client (Dorf und Rhodos) |
| Chronik-Buch | `chronicle/` | ✅ Item, Buchansicht mit Städten, Reichen, Einträgen | Autotest `-Pscene=chronicle` |
| Ämter/Titel | `empire/OfficeService`, `city_tiers/*.json` | ✅ 6 Ämter mit Vorteilen, Titel vor dem Namen | GameTest `office_title_in_front_of_name` |
| Räuberlager | `bandits/`, `blueprints/rebuildrome/bandits/` | ✅ Generierung, Latrones, Beute, Ausheben, Karte | GameTest `bandit_camp_is_manned_and_can_be_cleared`, Autotest `-Pscene=bandits` |
| Überfälle + KI-Eroberungen | `military/raid/`, `diplomacy/WarRules` | ✅ Trupps der Angreifer-Kultur, Abwehr/Plünderung, KI erobert verwüstete Siedlungen | GameTest `raid_party_is_repelled_or_plunders`, Unit `RaidRulesTest`, `WarRulesTest` |
| Karawanen | `trade/caravan/` | ✅ abstrakt unterwegs, echt in Spielernähe (Händler, Packmaultiere, Wachen), Eskorte, Raub | GameTest `caravan_materializes_and_arrives`, Unit `CaravanRulesTest`, Autotest `-Pscene=caravan` |
| Aufträge | `quest/` | ✅ Liefern, Räuberlager, Eskorte; Denare + Ruf | über Karawanen-/Lager-GameTests mitgeprüft |
| Römerstraßen | `road/` | ✅ Netz KI + Spieler, Hintergrund-Planung, Legen mit echten Höhen, Brücken, Meilensteine, Karawanen nutzen Straßen | Unit `RoadRulesTest`, GameTest `roman_road_crosses_hill_pond_and_wood`, Autotest `-Pscene=road` |
| Aquila, Feldlager, Triumphzug | `military/field/` | ✅ Moral-Aura, Lager + Marsch, Triumph nach Eroberung | GameTest `field_camp_and_triumph`, Unit `CastraRulesTest`, Autotest `-Pscene=castra` |
| Ausrüstung & Aufgebote | `military/gear/`, Kultur-JSONs, `pack/config/antiquelegacy/` | ✅ Balancing, Verzierungen, Varianten, Offiziere, Elite, Pferderüstung, Räuber-Beute | GameTest `ancient_gear_is_worth_wearing`, Unit `GearSpecTest`, Autotest `-Pscene=army` |
| Modpack `.mrpack` | `tools/build_mrpack.py`, `pack/modlist.json` | ✅ 26 Modrinth-Mods + Domum Ornamentum als Override + Tectonic-Profil | Hash-Prüfung aller Downloads |
| Weltgen-Vorschau | `gametest/WorldgenPreviewTests`, `tools/render_worldgen.py` | ✅ 4×4-km-Karte (Höhe + Biome inkl. Nature's Spirit) | nur mit `-PworldgenPreview` |
| Hill-Fort/Streusiedlung (Barbaren) | – | ⬜ | M7 |
| Diplomatie/Handel/Krieg | `diplomacy/` | ✅ `reich-diplomatie-krieg.md` | M6 |
| Feldzüge der KI (Heere, Nachtlager, Schlacht am Ziel) | `military/campaign/` | ✅ `docs/systeme/feldzug.md`, ADR-0007 | Unit `CampaignRulesTest`; GameTests `army_marches_camps_and_leaves_no_trace`, `unseen_campaign_ends_with_a_decision`, `army_fights_the_garrison_for_real`; Konsole `army` |
| Reiter-KI (Umkreisen, Galoppangriff, Wiederaufsitzen) | `military/cavalry/`, `military/ai/GoalSwap` | ✅ `docs/systeme/reiterei.md` | Unit `RiderRulesTest`; GameTests `horse_archers_circle_and_shoot`, `lancers_charge_ride_through_and_wheel`, `rider_gets_back_on_his_horse`; Messung `-PtacticsBalance=riders` |
| Völker Thraker/Daker, Skythen, Illyrer | Kultur-JSONs, `tools/roma/peoples*.py`, `blueprints/rebuildrome/{thracia,scythia,illyria}/` | ✅ Siedlungen, Einheiten, Ringmauern, Bauten mit Ausbaustufen, je ein Prachtbau | GameTests `thracian_village_on_hills`, `scythian_camp`, `illyrian_village`, `spawner_chooses_culture_by_biome`; Autotest `-Pculture=…` |
| Loot (antike Ausrüstung in Truhen) | `tools/gen_loot.py`, `loot_table/gear_*`, GLMs | ✅ 30 Vanilla-Truhen + Räuberlager | GameTest `ancient_gear_in_loot` |
| Konter-System (mild, 0,85–1,25) + Schildwall | `military/combat/CounterRules` | ✅ | Unit `CounterRulesTest`; GameTest `pikes_hurt_riders_more` |
| Elite-Fähigkeiten (Pilum/Speerwurf, Raserei, Sammeln, Adler) | `military/combat/UnitAbilities`, `PilumEntity` | ✅ | GameTest `praetorians_throw_pila_then_close_in`; Autotest `-Pscene=battle` |
| Fähigkeiten des Spielers (Ruhm, Skillbaum, Taste K; aktive Fähigkeiten auf Y/X/C/Alt, Wege, Taten) | `skill/`, `client/SkillScreen`, `client/SkillBar`, `skills/*.json` | ✅ `docs/systeme/faehigkeiten.md`; Tempo nach dem Probespiel prüfen | Unit `SkillRulesTest`; GameTests `SkillGameTests` |
| Gefolge: Leibwache und eigenes Pferd (Tasten O, N) | `retinue/`, `client/RetinueScreen`, `retinue/*.json` | ✅ `docs/systeme/gefolge.md`; Probespiel offen | Unit `RetinueRulesTest`; GameTests `RetinueGameTests` |
| Einstellungsmenü, Tempo | `client/SettingsScreen`, `core/Pace`, `core/RRConfig` | ✅ Stunden sind geschätzt, nach dem Probespiel prüfen | Unit `SkillRulesTest.theClimbTakesHoursNotWeeks` |
| Veteranen | `military/veteran/` | ✅ `docs/systeme/veteranen.md`; Probespiel offen | Unit `VeteranRulesTest`; GameTest `soldiers_become_veterans` |
| Übungsplatz | `military/training/`, `military/campus` | ✅ `docs/systeme/uebungsplatz.md`; Probespiel offen | Unit `TrainingRulesTest`; GameTests `TrainingGameTests` |
| Rohstoffgebäude, Staatsspeicher | `industry/`, `tools/roma/industry.py`, `industries/*.json` | ✅ `docs/systeme/rohstoffe.md`; Mengen nach dem Probespiel prüfen | Unit `IndustryRulesTest`; GameTests `IndustryGameTests` |
| Marktplatz, Kriegsbeute | `trade/market/`, `diplomacy/WarSpoils`, `diplomacy/SpoilsService`, `market/*.json` | ✅ `docs/systeme/markt.md`, `balance.md`; Preise nach dem Probespiel prüfen | Unit `CityMarketRulesTest`; GameTests `the_market_sells_for_denarii`, `conquest_makes_a_province_that_pays_tribute` |
| Marmor | `tools/marble.py`, `core/RRRegistries` | ✅ `docs/systeme/prachtbauten.md` | GameTest `marble_without_quartz` |
| Spawnschutz, Dorfwachen, Reparaturen | `settlement/safety/`, `military/Duty` | ✅ `docs/systeme/siedlungen.md` (Sicherheit) | Unit `SafeZoneTest`; GameTests `SafetyGameTests` |
| Münzschmiede | `trade/MintService`, `civic/moneta` | ✅ | Unit `MintRulesTest`; GameTest `the_mint_strikes_denarii` |
| Taktiken (Schildwall, Testudo, Phalanx) | `military/tactics/`, `client/tactics/` | ✅ Spielerbefehle (H), Tafel, HUD, KI | Unit `FormationLayoutTest`, `TacticRulesTest`; GameTests `testudo_…`, `shieldwall_…`, `ai_greeks_…`, `player_orders_…`; Client `-Pscene=console` |
| Feldherr der KI-Heere (Linie, Reserve, Flankenangriff) | `military/tactics/FieldCommand`, `FieldPlan` | ✅ `docs/systeme/taktiken.md` | Unit `FieldPlanTest`; GameTest `a_general_draws_up_his_army`; Messung `BattleLoadTests` |
| Höfe der Völker (Arbeitsplätze, Bäume, Blumen, Vorräte oben) | `tools/roma/yards.py`, eigene Stadt: `city/YardPlants` | ✅ | `check_ways.py`; GameTest `yards_of_finished_houses_turn_green` |
| Tore + durchgehende Hauptstraßen | `settlement/plan/MainStreets`, `settlement/build/GateBuilder` | ✅ | Unit `MainStreetsTest`; alle Dorf-GameTests (`waysOut`); Client `walk` |
| Militär/Loadouts | `military/` | 🟡 Loadouts je Kultur, Garnison, Anwerbung, Reiter sitzen sofort auf (Kriegspferde 36 HP); Reiter-KI siehe eigene Zeile | – |
| Loot/Gegner | `tomb/`, `bandits/`, `hunt/` | ✅ Gräber, Räuber, Jagd | M7 |


Legende: ✅ fertig · 🟡 begonnen · ⬜ offen · 🔴 kaputt

## Bekannte Probleme / Einschränkungen
- Stilpfade der Kulturen eingetragen und geprüft: Römer `byzantine/Byzantine_for_1.20`, Gallier und Germanen seit 22.12.,
  Griechen seit 24.12. eigene Bauten (alte Dörfer: `gallic_old.json` = Caledonia, `germanic_old.json` = Nordic, `greek_old.json` = Ancient Athens).
- Terrain-Pass an Gebäudegrenzen: Mauern/Zäune passen ihre Form an das neue Gelände an (gewollt).
- Stadtrand der Dörfer wirkt noch locker; ggf. Felder/Weiden als Füller am Rand.
- Siedlungen entstehen zur Laufzeit, seit 24.12. aus 380 Blöcken (`SettlementSpawner.REACH`, Land wird vorausgeladen). Wer sehr schnell fliegt, kann noch eine Baustelle sehen.
- Das Hängen beim Verlassen der Welt (ADR-0012) ließ sich am 25.12. nach dem Bau eines neuen Rom nachstellen und ist seitdem behoben. Tritt es wieder auf: Stapelabbild (`jstack`) ziehen.
- Dass ein Dorf ganz von selbst entsteht, ist im Client bisher zweimal beobachtet (gallisch, griechisch), die Platzwahl dagegen über vier Welten gemessen.
- Wer seine Stadt genau auf den Platz einer Hauptstadt setzt, die gerade gebaut wird (nur mit Teleport denkbar), verliert seine Bauhütte an sie. Der Stadtplaner prüft das nicht.
- KI-Kriege sind reine Zahlen (Plünderung = Wohlstand weg); KI-Eroberungen und Überfälle auf die Spieler-Kolonie sind inzwischen da (siehe oben).
- Rekrutierungstafel: Stadtstufe zählt aktuell Bürger, Rathaus-Stufe, Gebäudezahl, Kaserne – Provinzen/Forschung noch nicht.
- Recruits-Sold (`RecruitsPayment`) ist standardmäßig aus; Recruits-Upkeep-Kisten funktionieren nicht mit dem
  MineColonies-Warenhaus (braucht vanilla `Container`) → eigene Annona-Versorgung. Recruits-Einheitenlimit (100) bleibt.
- Natürliche Klippen innerhalb der Böschungszone bleiben bestehen (gewollt, aber noch nicht feinjustiert).
- Fremd-Mods sind im `neoforge.mods.toml` noch `optional`.

## Letzter Testlauf
2026-12-26 01:21: voller Lauf, 175 von 176 GameTests grün, der letzte (`horse_archers_circle_and_shoot`, hing am Überleben der Reiter) danach auch; alle 357 Unit-Tests grün. Leibwache, Zweikampf und Rüstungen im Client angesehen.

2026-12-25 20:37: voller Lauf, 172 von 173 GameTests grün, der letzte (`field_camp_and_triumph`, stand zu nah an den Dörfern neuer Tests) danach auch; alle 348 Unit-Tests grün. Bürgerkrieg im Client angesehen.
2026-12-25 18:27: voller Lauf, 169 von 170 GameTests grün, der letzte (`people_and_affairs_of_rome`, Test kannte das neue Versprechen nicht) danach auch; alle 341 Unit-Tests grün. Provinzen und ein nachträglich fertig gebautes Dorf im Client angesehen.
2026-12-25 17:32: voller Lauf, alle 165 GameTests und alle 335 Unit-Tests grün. Schenke, Thermen, Tempel, Bibliothek und Fachleute im Client angesehen.

2026-12-25 16:27: voller Lauf, 161 von 163 GameTests grün. Die zwei übrigen (`recruitment_board_recruits_and_pays`, `the_wagon_goes_to_rome_and_back`) danach berichtigt und einzeln grün, alle 325 Unit-Tests grün.

2026-12-25 06:47: voller Lauf, alle 156 GameTests und alle 304 Unit-Tests grün, dazu Rom und das Senatsmenü im Client.

2026-12-24 23:28: voller Lauf, alle 149 GameTests und alle 296 Unit-Tests grün. Client am Abend: Rom, alle acht fremden Hauptstädte mit Weltwunder und je ein Dorf angesehen, Griechen ganz in den neuen Bauten.
Häfen über sechs Welten gemessen (`-PcapitalSeeds=6`): alle zwölf am Meer.
