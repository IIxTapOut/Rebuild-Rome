# System: Prozedurale Siedlungen fremder Kulturen

## Ziel
Kulturtypische Dörfer und Städte, die (a) natürlich ins Gelände passen, (b) über die Zeit wachsen,
(c) eine eigene Fraktion mit Diplomatie, Handel und Armee sind.

## Warum kein fertiger Mod?
- Millénaire hat lebendige Kulturdörfer, aber ein komplett eigenes NPC-/Wirtschaftssystem (zweites Spiel im Spiel).
- Recruits-Addons wie „Village Expansion“ / „Living Villages“ machen Vanilla-Dörfer zu Fraktionen, sind aber
  nicht für NeoForge 1.21.1 verfügbar und haben keine Kultur-Baustile. → **Als Ideenquelle nutzen.**
- Vanilla-Jigsaw kann Kulturdörfer erzeugen, aber nicht wachsen lassen.

## Konzept „Masterplan bei Gründung“
1. **Standortwahl** – Kultur-Präferenzen aus JSON (Biome, Küste, Hügel, Abstand zu anderen Siedlungen).
2. **Stadtplan nach Kultur-Layout**
   - Römer/Griechen: Raster (hippodamisch) auf flachem Land, angepasstes Raster am Hang mit Terrassen;
     Forum/Agora im Zentrum, Hauptstraßen (Cardo/Decumanus).
   - Gallier: Oppidum auf Hügelkuppe, Ringwall, organische Wege.
   - Germanen: lose Gehöfte entlang von Pfaden, Langhaus im Zentrum.
   Straßen folgen Höhenlinien (max. Steigung), Parzellen entlang der Straßen, jede mit Rolle
   (Wohnen, Handwerk, Militär, Tempel, Markt) und Größenklasse.
3. **Kern bauen** – Stufe 1 der Siedlung wird bei der Weltgenerierung gebaut.
4. **Wachstum** – Simulation füllt reservierte Parzellen in Prioritätsreihenfolge; Stufenaufstiege ersetzen
   Gebäude durch größere Varianten (z. B. Holzpalisade → Steinmauer).

## Umgesetzt (M5 Teil 1, 20.12.2026)
- **Wachstum von innen nach außen:** Jede Parzelle bekommt bei der Gründung einen Ring (`SettlementPlan.ringTiers`):
  Gebäude und Füller getrennt nach Abstand zur Agora sortiert; die innersten 35 % ab Stufe 1, dann +15 % je Stufe
  (Stufe 5 = alles). Landmarken immer ab Stufe 1. Eine Parzelle existiert ab max(Gebäude-`min_tier`, Ring).
- **Wohlstand:** `SettlementGrowth` (reine Logik) – Wohlstand wächst pro Ingame-Tag × `settlements.growthSpeed`;
  Stufe 1→2 nach 4 Tagen, 2→3 nach 8, 3→4 nach 16, 4→5 nach 32 (warum: `balance.md`). Läuft auch ohne Spieler in der Nähe (nur Zahlen).
- **Ausbau:** `SettlementGrowthService` baut die freigeschalteten Parzellen, sobald ein Spieler ≤ 220 Blöcke entfernt
  und das Gebiet geladen ist (`SettlementBuilder.expand`): fertige Gebäude + Agora geschützt, danach Straßen neu
  angeglichen (Straßennetz wird jetzt gespeichert). Garnison wird auf die neue Stufe aufgefüllt; zwischendurch ersetzt der tägliche Appell Gefallene (`MusterRules`).
- Meldung an Spieler im Umkreis von 600 Blöcken; Befehl `/rebuildrome settlement grow` (nächste Siedlung, sofort).
- Noch offen: bestehende Gebäude auf höhere Ausbaustufen umbauen; Simulation mit Nahrung/Krieg (M6).

## Wo und wann ein Dorf entsteht (24.12.)
- **Platz:** `SiteScout` (rein, Unit-Test) vergleicht je Zelle 14 Plätze nur anhand der Zahlen des Weltgenerators, ohne Gelände zu laden. Wasser in der Mitte oder auf mehr als
  einem Drittel schließt einen Platz aus, sonst gewinnt der ebenste. `SettlementSpawner` versucht die besten drei. Vorher wurde ein einziger Platz ausgelost: In vier
  Testwelten lagen 63 bis 86 % davon im Wasser. Messen: `RR_ARGS=-PvillageSeeds=4 tools/gametests.sh WorldgenPreviewTests` (Zeilen `[Villages]`).
- **Halle des Anführers** (25.12.): Findet sie keinen ebenen Platz, nimmt der Planer den am wenigsten steilen, bis 14 Blöcke Höhenunterschied (`leastSteep` in `OrganicPlanner`/`GridPlanner`), darunter
  steht ein Podest. Ohne Platz für die Halle wird der Dorfplatz verworfen, der nächste kommt dran. Unit-Test: 54 von 60 Dörfern auf sehr steilen Hügeln, vorher ein Drittel weniger.
- **Lichtung** (25.12., `settlement/build/Clearing`): läuft vor allen Bauten und bei jedem Wachstum. Bäume fallen als Ganzes (`TreeFeller`), wenn sie näher als 6 Blöcke an einem Haus oder 4 an einer Straße
  stehen; sonst bleibt alle 15 Blöcke einer stehen (Germanen 12). Die Lichtung reicht 10 Blöcke über das letzte Haus, bei Ringmauern 7 über die Mauer, mit unregelmäßigem Rand. Gärten fertiger Häuser
  bleiben unberührt. GameTest `a_village_in_the_forest_cuts_a_clearing`: Kronen über dem Dorf vorher 95 %, nachher 6 bis 8 %, der Wald ringsum bleibt.
- **Volk:** `Realms` wählt nach Land und Nähe zur Hauptstadt, siehe `hauptstaedte.md` (Reiche).
- **Zeitpunkt:** ab `REACH` = 380 Blöcken Entfernung. Das Land wird vorausgeladen (immer nur ein Platz zur Zeit) und bleibt geladen, bis das Dorf steht.
- **Rechenzeit:** `core/Surveyor` hat eigene Arbeitsfäden mit niedriger Priorität, `thread()` für die Suche nach Hauptstädten und `scout()` für Dorfplätze. Den gemeinsamen
  Arbeitsfaden von Minecraft darf so etwas nie belegen: Auf Rechnern mit wenigen Kernen steht sonst das Erzeugen der Welt still.
- **Licht:** Nach dem Bauen kannte der Client an manchen Stellen noch das alte Licht (schwarze Flecken am Boden, auf dem Server war alles hell). `LightCare` schickt zehn Minuten
  lang jedem, der einen Chunk des Dorfs bekommt, dessen Licht nach drei Sekunden noch einmal. Prüfen: Konsole der Entwicklerszene, `lightcheck`.

## Simulation (pro Ingame-Tag, abstrakt)
`SettlementState`: Bevölkerung, Nahrung, Baumaterial, Wohlstand, Militärstärke, Bedrohung, Ruf ggü. Spieler.
- Wachstum = f(Nahrung, Wohlstand, Frieden); Krieg/Belagerung bremst.
- Handel mit dem Spieler erhöht Wohlstand beider Seiten.
- Militärstärke bestimmt Patrouillen/Armeegröße (Recruits-Einheiten der Kultur).

## Bauten der Gallier (22.12.)
`python3 tools/roma/peoples_gallia.py` → `blueprints/rebuildrome/gallia/`. Kennzeichen: `reed()` = Halbwalmdach aus Reet mit
Rauchgiebel, `dormer()` = Vordach über der Tür, `murus()` = Murus Gallicus, Farbbänder aus Kaolin (Rot/Ocker/Gelb),
Eberstandarten. Der Pool `<volk>_old.json` hält ausgemusterte Baupläne für schon gegründete Dörfer bereit.

## Bauten der Germanen (22.12.)
`python3 tools/roma/peoples_germania.py` → `blueprints/rebuildrome/germania/`, 24 Baupläne nach Grabungen an der Nordseeküste
und in Jütland (Feddersen Wierde, Hodde, Vorbasse). Vorher nutzten die Germanen den MineColonies-Stil „Nordic“ (Mittelalter).
- **`house1–5` Hallenhaus** (25×21): lang und niedrig, Reetdach bis fast zum Boden, Wohnteil mit Herd im Westen, Stallgasse mit
  Boxen im Osten, eigene Viehtür im Giebel. Wächst vom Katen bis zum Herrenhof mit Palisade, Speicher und Heuberg.
- **`hut1–3`**: Grubenhaus, kleines Pfostenhaus, Pfostenhaus mit Stallplatz. **`mead_hall1–5` Methalle** (29×25): Langfeuer, Bänke,
  Hochsitz im Westgiebel; ab Stufe 3 Bohlenwände, schräge Außenpfosten, Giebelvorbau, ab 4 Rauchfirst und Palisade.
- **Werkstätten:** `weavers` (zwei Grubenhäuser), `smithy` (Rennöfen, Meiler), `boatwright` (Einbaum), `brewer` (Met, Lehmofen),
  `granary` (Speicher auf Pfosten), `lookout`. Füller `cattle_pen`, `flax_field`. Platzmitte `thing_place`.
- **Heiligtümer:** `bog` (Opfermoor mit Bohlenweg und Pfahlgöttern, ab Stufe 3) und Prachtbau `great_grove` (ab Stufe 4): Rieseneiche
  mit Schrein, Steinallee, See und verhüllter Wagen der Nerthus nach Tacitus, Großsteingrab.
- `lowered()` legt eine Ebene unter den Boden (Grubenhäuser, Teiche): Bodenebene ist dann y = 1, `primary_offset.y` = 2.
- Alte Dörfer behalten ihren Stil (`germanic_old.json`), GameTest `old_villages_keep_their_style`.

## Bauten der Griechen (24.12.)
Finn hat die eigenen Entwürfe dem fremden Baupaket `ancientathens` vorgezogen; Dörfer und Rhodos stehen seither ganz aus eigenen Bauten in `blueprints/rebuildrome/greece/`.
Drei Generatoren mit denselben Helfern: `peoples_graecia.py` (die acht ersten), `peoples_graecia_homes.py` (übrige Stufen), `peoples_graecia_town.py` (Werkstätten, öffentliche Bauten, Gärten, Stände).

| Bauplan | Grundfläche | Was es ausmacht |
|---|---|---|
| `house1–5` | 19 × 19 | Bauernhaus → Vorhalle (Pastas) → zwei Geschosse mit Balkon und Männersaal → Obergeschoss auch über dem Flügel → Kaufmannshaus von Delos mit Becken und blauem Fries |
| `hut1–3` | 13 × 13 | Hütte mit Weinlaube → Anbau mit Dachterrasse → Oberzimmer mit Steintreppe |
| `townhall1–5` | 33 × 30 | kleines Ratshaus mit Hof → zwei Pavillons (Gästetisch, Archiv) → große Ratshalle mit Flügeln → Laternengeschoss und Giebel → Sonnenwagen, Säulen, bunter Marmorboden |
| `villa` | 23 × 28 | Säulenhof mit Becken, Halle, Männersaal, Bibliothek, Küche, Bad, offene Galerie, Turm |
| `temple` | 25 × 36 | Zeustempel, sechs mal acht Säulen, bemalter Fries und Giebel, elf Blöcke hohes Sitzbild, Altar davor |
| `smithy`, `bakery` | 19 × 18, 17 × 18 | Esse, Schmelzofen mit Gießgrube und Kran; zwei Kuppelöfen, Laden, Dachterrasse, Eselsmühle |
| `pottery`, `mason`, `oil_press` | 17 × 17, 19 × 18, 19 × 16 | Brennofen, Drehscheiben, Tongrube; Bildhauerhof mit halbfertigem Koloss und Kran; Ölmühle mit Pressbalken und Vorratsgefäßen |
| `tavern` | 19 × 20 | Schankraum mit gemauerter Theke, Gästezimmer hinter einem Balkon, Hof unter Wein |
| `tower`, `barracks` | 11 × 12, 27 × 26 | Wachturm mit Signalfeuer; Kaserne mit Torturm, Exerzierhof, Rüstkammer, Schlafsälen |
| `library`, `school`, `bath` | 23 × 29, 23 × 24, 23 × 22 | Lesesaal mit Athena; Palästra mit Sandhof und Klassenraum; zwei Rundräume mit Sitzwannen unter Kuppeln, Kaltbecken |
| `asklepieion`, `cemetery` | 25 × 25, 21 × 22 | Heiligtum mit Tempel, Schlafhalle, Quelle und Kräutern; Gräberstraße nach dem Kerameikos |
| `vineyard`, `olive_garden`, `well_yard`, `herb_garden` | 15 × 15, 13 × 13, 7 × 7, 7 × 7 | Füller; dazu `capital/exedra`, `krene`, `olive`, `herm` |
| `agora_fountain`, `stall_fish/cloth/pots/food` | 9 × 9, 7 × 5 | Platzmitte und Marktstände |

Kennzeichen: Kalkputz auf Bruchstein, warme Ziegel (`kaolin_bricks`, `weather()`), sichtbare Sparren, blaugrüne Läden, Hofmauern mit Ziegelkappe. `o.tiles(…, flush=True)` legt den First bündig,
`cross_roof()` verschneidet zwei Satteldächer. `check_holes.py` meldet `smithy` (offener Ladentisch), `tower` (offenes Deck) und `asklepieion` (offene Schlafhalle): gewollt.
Alte Dörfer behalten ihren Stil (`greek_old.json`), GameTest `old_villages_keep_their_style`.

## Verteilung der Gebäude in Rasterstädten (24.12.)
`GridPlanner` füllte jede Lücke mit dem kleinsten Bau: drei Wachtürme je Dorf, dafür nie eine Schule. Jetzt gilt wie bei den verstreuten Dörfern `OrganicPlanner.share` (jede Art nur nach ihrem Gewicht,
höchstens das Doppelte, die häufigste Hütte unbegrenzt). Die ersten drei Häuser sind Arten ohne Mindeststufe, danach bekommen zwei späte Bauten (Schule, Kaserne …) ihren Platz, bevor Wohnhäuser ihn nehmen.
Gemessen über 200 Hügellandschaften (Dorfkern mit weniger als vier Häusern = Platz verworfen): Ägypter 4 → 1, Karthager 13 → 0, Griechen mit den neuen, größeren Bauten 0 (ohne die Regeln 51).
Bei Füllern gleicher Größe wechselt die Art. Schon gegründete Dörfer behalten ihren Plan.

## Terrassenmauern (22.12.)
Wo Platz, Straßen oder Häuser in den Hang schneiden, blieb nackter Fels stehen. Kulturen mit `foundation_block.terrace` (bisher
Griechen) verkleiden am Ende des Baus jede Stufe ab 2 Blöcken im Umkreis von 4 Blöcken mit Mauerwerk samt Abdeckstein, bis 14
Blöcke hoch; darüber gilt es als Felswand. Regeln `plan/TerraceRules` (Unit-Test), Bau `SettlementBuilder.terraceWalls`.
Dabei aufgefallen und behoben: Bambus und Kakteen galten als Boden (schwebende Erde), von gefällten Bäumen blieben Stämme in der Luft.

**Nach jeder Änderung an Bauplänen:** `python3 tools/roma/check_holes.py [volk]` (mit `-v` samt Weg nach draußen). Es darf
kein Haus gemeldet werden, außer gewollt offene (Domus zum Hof, Kastell- und Mauertürme mit Zinnen). `check_ways.py` prüft die Wege. Der GameTest
`own_blueprints_use_only_existing_blocks` findet Blöcke, die es nicht gibt (so fehlten bis 22.12. alle Kronleuchter).

## Ausbaustufen
MineColonies-Gebäude haben 5 Stufen, jede ist ein eigener Bauplan (`…1.blueprint` … `…5.blueprint`).
KI-Siedlungen nutzen dieselben Stufen: Gründung mit Stufe 1, Wachstum = Umbau auf die nächste Stufe auf derselben
Parzelle (Parzelle wird bei Gründung für die größte Stufe reserviert). Nach jedem Umbau läuft der Terrain-Pass erneut.

## Blueprints
- Format: Structurize-Blueprints (gleiches Format wie MineColonies-Stilpakete) → wir können vorhandene
  Stile (Ancient Athens, Gaulish Village …) mitbenutzen und eigene ergänzen.
- Pool-Dateien je Kultur und Rolle in `data/rebuildrome/rebuildrome/blueprint_pools/`.
- Beim Platzieren ersetzt ein Processor MineColonies-Hüttenblöcke durch Deko-Blöcke.

## Umsetzung Raster-Layout (Stand 20.12.2026)
- `GridPlanner.Params.DEFAULT`: Radius 60, Agora 25×25, Hauptstraßen 3 breit, Seitenstraßen 2 breit, Blockgröße 38
  (gezählt ab Agora-Rand, damit große Landmarken wie das Rathaus 33×27 neben die Agora passen), max. Höhenspanne
  pro Bauplatz 7 (Landmarken 10), Abstand zwischen Parzellen 1.
- Reihenfolge: Landmarken an der Agora → Gebäude entlang der Straßen von innen nach außen (gewichtete Typen,
  alle Typen werden pro Platz probiert) → Füller (Gärten, Brunnen, Bäume) in Restflächen.
- Bau: Agora → Parzellen (je Parzelle: Gelände jetzt abtasten, anpassen, Gebäude) → Straßen zuletzt
  (folgen dem fertigen Gelände). Fertige Fußabdrücke sind geschützt.
- Debug: `PlanAsciiDump`-Test druckt den Stadtplan als ASCII-Karte.

## Wenn die Welt mitten im Bau verlassen wird (25.12.2026)
- Die Bau-Warteschlange lebt nur im Speicher. `SettlementState.Works` schreibt deshalb mit, was noch fehlt: offene Parzellen mit der Bodenhöhe, auf der ihr Haus begonnen wurde, Platz, und wie viele der Schritte danach (Straßen,
  Böschungen, Palisade, Tore …) fertig sind. Null heißt: alles steht.
- `SettlementService.onServerTick` setzt den Bau fort, sobald ein Spieler auf 380 Blöcke herankommt (`SettlementBuilder.resume`). Fertige Häuser bleiben, ein halbes wird auf **derselben** Höhe abgeräumt und neu gesetzt, sonst stünde
  das neue Haus auf dem alten. Während des Baus bleibt das Land geladen.
- **Alte Welten** (Datenstand < 2): Häuser ohne notierte Bodenhöhe wurden nie fertig. `look` vergleicht jeden Bauplan mit der Welt (`Placement.likeness`): über 80 % steht, über 30 % ist halb, darunter fehlt es.
- Wachstum merkt sich dasselbe (`SettlementGrowthService`). Eigene Merker haben Weltwunder (`Capital.pieces`), das Haus in Rom (`DomusState.unfinished`) und Bauten in Provinzen (`Province.half`). Alte Gräber sind in Sekunden gebaut und
  haben keinen.
- Tests: `founding_goes_on_after_a_restart`, `old_unfinished_villages_are_finished`, `growth_goes_on_after_a_restart`, `roman_buildings_stand_in_the_province`.

## KI gegen KI (entschieden, ADR-0005)
- Siedlungen führen untereinander Krieg – **nur abstrakt** im Tages-Tick, ohne Einheiten und ohne Chunk-Laden.
- `SettlementState` bekommt dafür: `ownerFaction` (kann von `originCulture` abweichen), Zerstörungsgrad je Parzelle,
  Ereignisprotokoll.
- Beim nächsten Laden zieht die Bau-Warteschlange die Folgen nach: Banner/Soldaten der neuen Besitzer,
  Ruinen-Varianten zerstörter Gebäude, Wiederaufbau über Zeit.
- Meldungen an den Spieler bei wichtigen Ereignissen + Chronik.

## Offene Designfragen
- Wie viele Siedlungen pro Region? (Config, Start: ~1 pro 1000×1000 Blöcke)


## Tore und Hauptstraßen (22.12.2026)
- **Fehler vorher:** Die Hauptstraßen endeten bei Radius 56, die Ringmauer stand geschlossen bei 58 – Gallier, Daker und
  Illyrer hatten **kein einziges Tor**. Jetzt laufen alle Hauptstraßen (N/O/S/W) durch ein Tor bis an den Planrand.
- `plan/MainStreets` (rein, Unit-Test): verlängert die Straßen; kein Tor zum Meer oder an einer Klippe (Steigung > 0,85),
  aber immer mindestens zwei Tore.
- `build/GateBuilder`: Pylon mit Sonnenscheibe und Fahnenmasten (Ägypter), weiße Zinnentürme mit Purpurband (Karthager), Holz-Torhaus (Gallier), Stein-Torhaus mit Zinnen und Fallgitter (Daker, Illyrer), Propylon
  (Griechen), geschnitzte Pfosten (Germanen, Skythen). 5 Blöcke frei, 4 hoch – Reiter und Formationen passen durch.
- Straßenhöhen: Mittel aus „nur graben“ und „nur aufschütten“ (Dämme max. 4), Ränder 1:1 abgeböscht (`banks`) – keine
  Schluchten und keine Erdwände mehr.
- Wachstum gräbt nicht mehr an Ringmauer und Toren (`protectRing`).
- Tests: jeder Dorf-GameTest läuft alle Hauptstraßen vom Platz bis nach draußen ab (`waysOut`). Im Client:
  `-Pscene=console` mit `village <kultur> <stufe> <dx> <dz>`, `busy`, `link`, `walk`, `gate <dorf> <n>`, `vcam …`.

## Bauten der drei neuen Völker
Generatoren in `tools/roma/`: `peoples_parts.py` (gemeinsame Bauteile), `peoples_dacia.py`, `peoples_illyria.py`,
`peoples_scythia.py` (Wohnhäuser, Fürstensitze, Prachtbau), `peoples_crafts.py` (Werkstätten, Türme, Schreine, Füller).
Ändern: Skript anpassen, ausführen (schreibt nach `blueprints/rebuildrome/<volk>/`), im Konsolen-Autotest ansehen:
`gallery illyria/house5,…` → `building 0` → `vcam …` → `shot name` (liest die Dateien ohne Neustart neu ein).

| Volk | Großes Haus (19×19) | Kleines Haus (13×13) | Fürstensitz (29×25) | Prachtbau (33×33, ab Stufe 4) |
|---|---|---|---|---|
| Daker | `house1–5`: Reethütte → Turmhaus mit Galerie | `hut1–3` | `chief_hall1–5` | `great_sanctuary` (Sarmizegetusa) |
| Illyrer | `house1–5`: Trockensteinhütte → Turmgehöft | `hut1–3` | `chief_tower1–5` | `royal_tombs` (Selca e Poshtme) |
| Karthager (`carthage/`, `tools/roma/peoples_punica.py`) | `house1–5`: weiß getünchte Turmhäuser mit Purpurband, Zinnen, Dachterrasse mit Sonnensegel | `hut1–3` | `byrsa1–5`: gestufte Burg mit Loggien und Hof | `baal_temple` (Tempel mit zwei Feuersäulen), `dyer` (Purpurfärberei), `elephant_stable`, `tophet`, `watch`, Platzmitte `tanit_well`, Füller `palm_garden` |
| Ägypter (`egypt/`, `tools/roma/peoples_aegyptus.py`) | `house1–5`: Lehmziegelhaus → Villa mit Säulenhalle, Dachlaube | `hut1–3` | `nomarch1–5`: Palast des Gaufürsten mit Pylon | `pylon_temple` (Fahnenmasten, Obelisken, Sphingen), `pyramid` (ab Stufe 4), `granary`, `brewery`, `chapel`, `watch`, Platzmitte `square_obelisk`, Füller `shaduf_garden` |
| Skythen | `yurt1–5`: Hirtenzelt → Jurte eines Adligen | `tent1–3` | `royal_yurt1–5` | `great_kurgan` (Kraggang, Grabkammer) |

- Alle Stufen eines Baus haben denselben Grundriss; fehlt eine Stufe, nimmt `blueprintFor` die nächstkleinere.
- Prachtbauten stehen in den Pools unter `landmarks`: Ihr Platz wird bei der Gründung reserviert und ab Dorfstufe 4 bebaut.
- `OrganicPlanner`: zuerst 5 Wohnhäuser, dann nach Gewicht. Jeder Typ außer dem häufigsten Wohnhaus ist auf seinen Anteil
  begrenzt (`share`), danach wird jede freie Stelle einmal auf ein weiteres Haus geprüft. Große Höfe (ab 280 Blöcken
  Grundfläche) brauchen weniger Abstand, weil sie ihren Hof mitbringen.

## Sicherheit in Dorf und Stadt (`settlement/safety/`)
- **Spawnschutz** (`SpawnGuard`, Fläche `SafeZone`): Im Ort erscheinen keine Monster, weder nachts noch in dunklen Häusern. Ab 5
  Blöcken vor Mauer oder Häusern dürfen sie wieder (`settlements.spawnMargin`). Höhlen tiefer als 8 Blöcke unter dem Ort bleiben
  gefährlich. Nicht betroffen: Spawner, Überfälle und was von draußen hereinläuft.
  - Fremde Dörfer: Ringmauer (Gallier, Daker, Illyrer), sonst die Hülle um die stehenden Häuser.
  - Stadt des Spielers: Hülle um die **Mauerteile aus dem Roma-Paket**, die die Baumeister fertiggestellt haben (`MonumentState.walls`,
    ab 4 Teilen), Gebäude außerhalb bekommen eine eigene Zone. Ohne solche Mauern gilt die Hülle um alle Gebäude. Von Hand
    gebaute und vor dem 22.12. fertiggestellte Mauern kennt das Spiel nicht.
- **Wachen** (`Duty.alarm`): Garnisonssoldaten greifen Monster im Umkreis von 20 Blöcken an, auch Creeper.
- **Reparaturen** (`RepairService`, `RepairState`): Explosionen in fremden Dörfern lassen nichts fallen. Alle zerstörten Blöcke
  werden mit Inhalt notiert; nach 15 s Ruhe und ohne Monster in der Nähe geht ein Mann der Garnison hin und setzt sie wieder ein,
  Boden und Wände zuerst. In der eigenen Kolonie verhindert MineColonies solche Schäden schon selbst.
- Tests: `SafeZoneTest`; GameTests `no_monsters_appear_inside_the_village`, `guards_hunt_monsters`,
  `villagers_close_the_holes_of_a_creeper`.
