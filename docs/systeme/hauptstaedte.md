# Hauptstädte und Weltwunder

Jedes fremde Volk hat eine einzige große Stadt, den Sitz seines Herrschers, und in ihrer Nähe ein Weltwunder (Finn, 23.12. 14:17).
**Fertig: Ägypten** mit Memphis, Pyramide und Sphinx. Die anderen folgen nach demselben Muster.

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
  Bauteilen und Bodenbelag. Dazu `city_plan/<volk>.json` mit `people` und die Baupläne (`tools/roma/capital_aegyptus.py`).
- **Platzsuche** (`CapitalSites`) im Hintergrund, nur mit den Höhen des Weltgenerators: Ringe um den Startpunkt, Biomanteil, Ebenheit, Wasser, Höhe; die besten Plätze werden verschoben,
  bis der Boden am ebensten ist, und dann **zur Probe geplant**. Es zählt, ob Palast, Tempel, genug Häuser und zwei Tore Platz haben. Passt es vor Ort doch nicht, kommt der nächste Platz dran.
- **Bau** (`CapitalWorks`) in Schritten: Plan, Straßen und Mauer, Häuser, Menschen, Platz fürs Weltwunder, Plateau, Weltwunder. Geht nach einem Neustart weiter.
- **Große Gebäude im Stadtplan:** Was für einen gewöhnlichen Baublock zu groß ist (`CityPlanner.giants`), bekommt einen eigenen gegenüber dem Forum. Auch der römische Palast nutzt das (`palast.md`).
- Die Hauptstadt ist eine normale Siedlung mit Rang 6 (`SettlementState.rank`): Diplomatie, Händler, Heere, Eroberung und Beute laufen über dieselben Wege.
- Befehle: `/rebuildrome capital list` und `/rebuildrome capital found egyptian`. Einstellung `settlements.capitals`.

## Prüfen
- Unit `CapitalRulesTest`, `CityPlannerTest.palacesStandBesideTheForum` (31 Gelände).
- GameTests `CapitalGameTests`: Daten vollständig; Memphis auf Dünen gebaut, durch die Stadt bis vor den Thron gelaufen, Besatzung, Händler, Schatz, Krieg und Frieden des ganzen Volks.
- Client: `city capital egyptian 0 0 city`, danach `citycam …`, `citycam … w` (am Weltwunder), `incam great_palace x y z tx ty tz`, `city audience`.
