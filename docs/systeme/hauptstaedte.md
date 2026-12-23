# Hauptstädte und Weltwunder

Jedes fremde Volk hat eine einzige große Stadt, den Sitz seines Herrschers, und in ihrer Nähe ein Weltwunder (Finn, 23.12. 14:17).
**Fertig: alle acht Völker.**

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
- `capital/<volk>.json`: Name, Titel, Herrschernamen, Radius, Biome (der erste Tag ist die Heimat, die weiteren zählen nur zu einem Drittel), Entfernung, Palast, Thron, Weltwunder mit
  Bauteilen und Bodenbelag. Dazu `city_plan/<volk>.json` mit `people` und die Baupläne (`tools/roma/capital_<land>.py`, Weltwunder unter `wonder/`).
- **Häfen liegen immer am Meer** (Finn, 23.12. 21:22). `wonder.mouth` macht das Weltwunder zum Hafen (Rhodos, Karthago). Schon die Stadt wird nur dort gegründet, wo ihr Hafen eine Küste
  findet: offenes Wasser auf mindestens 110 Blöcke Tiefe, höchstens 56 Blöcke vor dem Becken. Fehlt im Heimatland eine Küste, zählt jedes Land an der Küste. Gibt es gar keine, entsteht
  die Stadt ohne Hafen, nie ein Hafen im Binnenland. Der Hafen dreht sich zum Wasser, liegt genau auf Meereshöhe, und `HarbourChannel` gräbt die Ausfahrt zwischen zwei Molen.
  Messen über viele Welten: `RR_ARGS=-PcapitalSeeds=6 tools/gametests.sh WorldgenPreviewTests` (`[Census]`).
- **Auf der Karte:** Der Platz steht fest, bleibt aber verborgen, bis ein Spieler in ein Dorf des Volks kommt (110 Blöcke). Dann ist die Hauptstadt markiert, auch in unerforschtem Land.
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
- Client: `city capital egyptian 0 0 city`, danach `citycam …`, `citycam … w` (am Weltwunder), `incam great_palace x y z tx ty tz`, `city audience`.
