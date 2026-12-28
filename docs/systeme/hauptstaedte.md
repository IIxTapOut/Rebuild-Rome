# Hauptstädte und Weltwunder

Jedes fremde Volk hat eine einzige große Stadt, den Sitz seines Herrschers, und in ihrer Nähe ein Weltwunder (Finn, 23.12. 14:17).
**Fertig: alle acht Völker.** Dazu Rom als neunte Hauptstadt mit eigener Rolle, siehe `rom.md`.

| Volk | Hauptstadt | Herrscher | Weltwunder |
|---|---|---|---|
| Ägypter | Memphis | Pharao | Große Pyramide mit Kammern, Sphinx, Prozessionsstraße |
| Griechen | Rhodos | Basileus | Koloss von Rhodos über einem Hafen, innen begehbar |
| Karthager | Karthago | Sufet | Kothon: runder Kriegshafen mit Schiffshäusern und Insel des Admirals |
| Gallier | Bibracte | Rix | Ring der Riesen (Steinkreis) und Ganggrab |
| Germanen | Marobudum | König | Eiche des Donners: Treppe im Stamm, Plattform im Geäst, Ausguck in der Krone, Quelle unter den Wurzeln |
| Skythen | Gelonos | Großkönig | Kurgan des goldenen Hirsches: 34 hoch, Spiralweg, Grabkammer |
| Thraker/Daker | Sarmizegetusa | König | Berg der Sonne: fünf Terrassen, goldene Sonnenscheibe, Kammer im Berg |
| Illyrer | Skodra | König | Schlangen des Kadmos: zwei Steinschlangen um ein Rundgrab, 55 hoch |

## Im Spiel
- Der Platz steht von Anfang an fest. In jedem Dorf des Volks hört man davon („Dort herrscht Pharao … etwa 1.750 Blöcke, Richtung Süden“), danach steht die Stadt auf der Karte.
- Gebaut wird sie, sobald ein Spieler auf 700 Blöcke herankommt, also bevor man die Mauern sieht. Geplant wird sie vom **selben Stadtplaner wie die eigene Stadt**
  (`stadtplaner.md`): Terrassen, Straßen mit Stufen, Mauer mit Toren, alles zu Fuß erreichbar.
- **Memphis:** weiße Mauer mit Pylonentoren, Palast des Pharao, Tempel des Ptah, Basar, Haus des Lebens, Kasernen, Werft der heiligen Barke, heiliger See, Gärten,
  rund 40 Wohnhäuser.
- **Der Herrscher sitzt auf seinem Thron.** Rechtsklick öffnet die Audienz: was er von dir hält, wie stark er ist, dazu Geschenk, Handel, Bündnis, Krieg und Frieden.
- **Das ganze Volk folgt ihm:** Krieg mit ihm ist Krieg mit seinen treuen Dörfern, ein Bündnis öffnet sie. Dörfer, die mit dir verbündet sind, halten sich heraus.
- **Weltwunder:** Große Pyramide (107 × 107, 52 hoch) mit Eingang, Großer Galerie, Kammern von König und Königin und unfertiger Felsenkammer, Totentempel, Sphinx,
  drei Königinnenpyramiden, Mastabas und Prozessionsstraße auf einem Wüstenplateau. Eine Straße führt vom nächsten Stadttor hin.
- **Schätze:** Truhen in Palast und Pyramide sind gefüllt. Wer sie im Frieden öffnet, verliert Ruf beim Herrscher: 12 im Palast, 8 je Grab.

## Reiche: Dörfer rund um ihre Hauptstadt (24.12.)
Finn (24.12. 11:53): Die Hauptstadt muss in dem Gebiet liegen, in dem auch die Dörfer ihres Volks sind, Ägypter also in Wüstengegenden.

- **Vorher** richteten sich Dörfer und Hauptstädte nur nach der Landschaft an ihrem eigenen Platz und wussten nichts voneinander. In der ersten Testwelt gehörten 4 von 43 Dörfern im
  Umkreis von 1.600 Blöcken zum Volk der Hauptstadt.
- **Hauptstadt:** Bei der Platzsuche zählt jetzt auch das Land ringsum bis 1.400 Blöcke, ob ihr Volk dort leben kann (`CapitalSites.country`, `CapitalRules.COUNTRY`). Ab 20 Blöcken Höhenunterschied im Stadtgebiet zählt ein Hang dafür doppelt gegen den Platz. Hauptstädte halten
  1.900 Blöcke Abstand (vorher 1.100). Findet sich kein gutes Land, geht die Suche bis 7.150 Blöcke hinaus.
- **Dörfer** (`Realms`): Erst entscheidet das Land, dann die Hauptstadt. Bis 2.600 Blöcke um ihren Sitz siedelt ein Volk bevorzugt, am Rand immer weniger. Bis 1.700 Blöcke bekommt jede
  Zelle ein Dorf, und es sucht sich einen Platz, an dem das Volk leben kann. Wo es wirklich nicht hinpasst, siedelt weiter ein anderes.
- **Wo ein Volk leben kann:** Tags `<volk>_realm` (weit gefasst, gilt nur nahe der Hauptstadt), `preferred_biome_tags` der Kultur (überall), der erste Tag der Hauptstadt (Heimat).
- **Ergebnis** über fünf Welten: 214 von 308 Dörfern im Umkreis gehören zum eigenen Volk, jede der 40 Hauptstädte hat mindestens eins. Messen:
  `RR_ARGS=-PrealmSeeds=5 tools/gametests.sh WorldgenPreviewTests` (`[Realms]`), Landschaften mit Klima und Volk: `-PrealmBiomes` (`[Biome]`).
- **Tempo:** `core/ColumnNoise` merkt sich je Säule, was nur von x und z abhängt. Ein Blick auf den Boden kostet statt 1,4 ms noch 0,09 ms (gemessen, gleiche Werte,
  GameTest `a_quick_look_at_the_ground_is_exact`). Alle acht Hauptstädte sind damit in gut einer Minute gefunden. So lange warten neue Dörfer (`CapitalService.seats`).
- **Alte Welten:** Hauptstädte bleiben, wo sie sind; neue Dörfer richten sich nach ihnen.

## Stärke (`CapitalRules`)
| | Wert |
|---|---|
| Besatzung | 28 zu Fuß, 8 Reiter, dazu gehört die Palastwache |
| Heer im Feld | 24 |
| Nachschub | 4 Mann am Tag |
| Hilfe bei Angriff | 3 Mann je treuem Dorf, höchstens 15, alle drei Tage |
| Verlorene Dörfer | −10 % Besatzung je Dorf, höchstens −40 % |

Wer erst seine Dörfer nimmt, hat es an der Hauptstadt leichter.

## Technik
- `capital/<volk>.json`: Name, Titel, Herrschernamen, Radius, Biome (der erste Tag ist die Heimat, die weiteren zählen nur zu einem Drittel; dazu das Umland, siehe Reiche), Entfernung, Palast, Thron, Weltwunder mit
  Bauteilen und Bodenbelag. Dazu `city_plan/<volk>.json` mit `people` und die Baupläne (`tools/roma/capital_<land>.py`, Weltwunder unter `wonder/`).
- **Sechs große Häfen in „Mare Nostrum“ (0.9.1):** Ostia (`portus`), Alexandria (`alexandria`, Pharos), Syrakus (`syracuse`, Kralle und Spiegel des Archimedes), alle in `tools/roma/harbours.py`, dazu Karthago, Piräus und Rhodos.
  Einfahrt überall 17 Blöcke breit ohne Kette, vor den Kaimauern bleibt das Meer, wie es ist (`SettlementBuilder.field(…, quay)`). Pier mit Glocke für die Schiffe (`schiffe.md`). `MareWaterTest` geht vom Pier bis ins offene Meer.
- **Häfen liegen immer am Meer** (Finn, 23.12. 21:22). `wonder.mouth` macht das Weltwunder zum Hafen (Rhodos, Karthago). Schon die Stadt wird nur dort gegründet, wo ihr Hafen eine Küste
  findet: offenes Wasser auf mindestens 110 Blöcke Tiefe, höchstens 56 Blöcke vor dem Becken. Fehlt im Heimatland eine Küste, zählt jedes Land an der Küste. Gibt es gar keine, entsteht
  die Stadt ohne Hafen, nie ein Hafen im Binnenland. Der Hafen dreht sich zum Wasser, liegt genau auf Meereshöhe, und `HarbourChannel` gräbt die Ausfahrt zwischen zwei Molen.
  **Seit 24.12. mit den echten Höhen geprüft:** In der Testwelt lagen Rhodos und Karthago an einer Wiese (`finds no open water`), weil die schnelle Höhenschätzung flache Wiesen für Wasser hielt (siehe
  `strassen.md`, Planung). Die Schätzung stimmt jetzt. Zusätzlich muss die Biomkarte dort Meer zeigen, und für den besten Platz werden bis zu zwölf Häfen mit den genauen Höhen des Weltgenerators nachgemessen
  (`CapitalSites.World.floor`, `channel`), bevor die Stadt gegründet wird. Gemessen über sechs Welten: alle zwölf Häfen am Meer, Ausfahrt 0 bis 56 Blöcke.
  Messen über viele Welten: `RR_ARGS=-PcapitalSeeds=6 tools/gametests.sh WorldgenPreviewTests` (`[Census]`).
- **Auf der Karte:** Der Platz steht fest, bleibt aber verborgen, bis ein Spieler in ein Dorf des Volks kommt (110 Blöcke). Dann ist die Hauptstadt markiert, auch in unerforschtem Land.
- **Symbole auf beiden Karten** (27.12., `JourneyMapPlaces`, `tools/map_icons.py`): Rom, Hauptstädte, Städte, Dörfer, eigene Stadt, Gräber, Lager, Bestien und Heere als Bild mit Namen, unabhängig von den Wegpunkten.
- **Reiche auf der Karte** (Finn, 24.12. 15:53): Sobald alle Plätze feststehen (`CapitalService.seats`, gut eine Minute nach dem Start einer neuen Welt), zeigt die große Karte jedes Reich
  mit Name und ungefährer Gegend. `settlement/gen/RealmMap` (rein, Unit-Test) legt die Mitte 300 bis 650 Blöcke neben die Hauptstadt, in jeder Welt in eine andere Richtung, und zieht darum einen
  unregelmäßigen Umriss von rund 1.550 Blöcken; zwischen Nachbarn liegt die Grenze auf halbem Weg. Die Hauptstadt liegt immer im eigenen Gebiet, nie in der Mitte. Gezeichnet wird in
  `integration/journeymap/JourneyMapRealms`: drei Farbschichten, zum Rand hin blasser, nur auf der großen Karte. Farbe: `map_color` in `capital/<volk>.json`, Name: `rebuildrome.realm.<volk>`.
- **Stadtstil** (`city/CityStyle`, `road/RoadStyle`): Straßen, Stufen, Laternenpfosten, Mauersatz `<land>/walls` je Volk.
- **Holzmauern** der Germanen und Skythen: `TreeFeller` erkennt Gebautes (entrindete Stämme, Kontakt zu Handwerk) und fällt es nicht als Baum.
- Die Sonne der Daker ist eine schlichte Scheibe mit geraden Strahlen am Rand, kein Rad. Bei den Germanen gibt es weder Runen noch eine Irminsul.
- **Platzsuche** (`CapitalSites`) im Hintergrund, nur mit den Höhen des Weltgenerators: Ringe um den Startpunkt, Biomanteil, Ebenheit, Wasser, Höhe; die besten Plätze werden verschoben,
  bis der Boden am ebensten ist, und dann **zur Probe geplant**. Es zählt, ob Palast, Tempel, genug Häuser und zwei Tore Platz haben. Passt es vor Ort doch nicht, kommt der nächste Platz dran.
- **Bau** (`CapitalWorks`) in Schritten: Plan, Straßen und Mauer, Häuser, Menschen, Platz fürs Weltwunder, Plateau, Weltwunder. Geht nach einem Neustart weiter.
- **Große Gebäude im Stadtplan:** Was für einen gewöhnlichen Baublock zu groß ist (`CityPlanner.giants`), bekommt einen eigenen gegenüber dem Forum. Auch der römische Palast nutzt das (`palast.md`).
- Die Hauptstadt ist eine normale Siedlung mit Rang 6 (`SettlementState.rank`): Diplomatie, Händler, Heere, Eroberung und Beute laufen über dieselben Wege.
- Befehle: `/rebuildrome capital list` und `/rebuildrome capital found <volk>`. Einstellung `settlements.capitals`.

## Prüfen
- Unit `CapitalRulesTest`, `CityPlannerTest.palacesStandBesideTheForum` (31 Gelände).
- GameTests `CapitalGameTests`: Daten vollständig; jede der acht Städte auf Hügeln gebaut, durch die Stadt bis vor den Thron gelaufen (Holztüren gelten als offen), Besatzung, Händler, Schatz, Krieg und Frieden des ganzen Volks. `the_harbour_opens_to_the_sea`: Ein Boot kommt aus dem Kothon ins offene Meer.
- Unit `RealmMapTest` (Hauptstadt im Gebiet, nicht in der Mitte, keine Überschneidung), GameTest `the_realms_are_on_the_map_from_the_beginning`. Client: `bigmap 3` (große Karte, drei Stufen herausgezoomt).
- Client: `city capital egyptian 0 0 city`, danach `citycam …`, `citycam … w` (am Weltwunder), `incam great_palace x y z tx ty tz`, `city audience`.
