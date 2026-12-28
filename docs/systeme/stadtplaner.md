# Stadtplaner für die eigene Stadt

Finn (23.12. 00:20): „Ja, bau das gerne, der muss aber extrem gut funktionieren, das Gelände muss sinnvoll geebnet werden, Straßen und Gebäude natürlich
in die Welt gesetzt werden, genauso wie Mauern, das muss sehr gute Logik sein.“

## So spielt es sich
1. **Groma** (Rezept bzw. Kreativ-Tab, in Rom vom Konsul) dort aufstellen, wo die Stadt hin soll. Rechtsklick öffnet den **Stadtplan**.
2. Größe wählen (klein 90, mittel 120, groß 150 Blöcke Radius), **Land vermessen**. „Anderer Vorschlag“ zeichnet eine andere gute Stadt an derselben Stelle.
3. Die Karte zeigt Straßen, Bauplätze (Farbe = Rang, ab dem es sie gibt), Mauer, Türme und Tore, in der Welt stehen Umrisse mit ihren Eingängen. Klick auf einen Bauplatz: **Tauschen** oder **Frei lassen**.
4. **Stadt gründen.** Gelände, Straßen, Terrassen und Laternen des ersten Rings entstehen vor den Augen des Spielers, Bäume im Stadtgebiet werden samt Laub gefällt (`LooseLeaves`). Dann stehen die ersten Häuser.
5. Wie es weitergeht, steht in `stadt.md`: bauen, ausbauen, Speicher, Einwohner, Ränge.
6. Die **Mauer** gibt der Spieler im Stadtmenü in Auftrag, sie wächst von selbst.
Was steht, bleibt stehen, der Plan legt sich darum herum. Was ein Dorf braucht (Rang Vicus) und innen keinen Platz findet, etwa die Kaserne, kommt vor die Tore.

## Neue Gebäude aufnehmen
Die Stadt kennt genau die Gebäude aus `data/rebuildrome/rebuildrome/city_plan/*.json`. Ein neuer Bauplan wird mit einer Zeile Teil der Stadt:

    {"pack": "roma", "path": "civic/basilica", "site": "at_forum", "tiers": [2], "near": 0}

- `pack`: `roma` (eigene Bauten), am Anfang der Datei mit Namen und Pfad erklärt.
- `path`: Bauplan ohne Endung; `leveled: true` bei Ausbaustufen 1–5 (der Bauplatz ist so groß wie die größte).
- `site`: `forum`, `at_forum`, `town`, `outside` (vor den Toren), `slope` (an einem Hang), `shore` (am Wasser).
- `tiers`: Ring jeder Ausfertigung, `near`: gewünschte Entfernung zum Forum, `order`: Reihenfolge unter „Als Nächstes bauen“.
- `entrance`, `name`: nur, wenn die Vermessung danebenliegt oder der Name fehlt.
Größe, Bodenhöhe und Eingang misst `BuildingShape` selbst aus dem Bauplan. Wirkung und Symbol stehen in `town/roman.json` (`stadt.md`).

## Werkstätten und Wohnhäuser (`officina/`, 25.12.)
Eigener Stil: `tools/roma/officinae.py` → `blueprints/rebuildrome/roma/officina/`.

| Bauplan | Gebäude | Stufen | Besonderes |
|---|---|---|---|
| `faber` | Schmied | 5 | Esse mit Rauchfang, Ambosse, Erz und Kohle im Hof |
| `pistor` | Bäcker | 5 | Kuppelofen, Backtrog, Eselsmühle im Hof |
| `marmorarius` | Steinmetz | 5 | Tor für Karren, Säule in Arbeit, Kran |
| `materiarius` | Sägewerk | 5 | Tor für Karren, Sägegrube, Bretterstapel |
| `architectus` | Bauhof | 5 | Zeichentisch, Architektenschneider, Kran, bis 11 Regale |
| `thermopolium` | Restaurant | 5 | gemauerte Theke mit Krügen, je Stufe ein Herd, Tische unter Weinlaub |
| `caupona` | Taverne | 3 | Theke, Fässer, Gästebetten im Obergeschoss |
| `casa`, `casa_b` | Wohnhaus | 5 | je Stufe ein Bett, Garten, ab Stufe 3 ein Wasserbecken |

- **Ein Grundriss für alle Stufen** (17×19, Wohnhaus 13×15) mit demselben Anker, sonst risse der Ausbau das Haus ab. Test: `RomaPackTests`.
- **Stufe 1 braucht nur** Eiche, Fichte, Bruchstein und Andesit, weil es da noch keine Betriebe gibt. Danach kommen Putz und Ziegel, das Obergeschoss, Marmor, die Kolonnade.
- `DRESS` gibt jedem Handwerk andere Wände, anderes Holz und spiegelt manche Häuser.

## Die Logik (`city/plan/`, reine Rechnung ohne Welt, mit Unit-Tests)
**Karte** (`CityMap`): natürlicher Boden, Wasser, Bestand. Kleine Tümpel dürfen verfüllt werden, Flüsse, Seen und Meer nicht.

**Achsen und Forum:** Cardo und Decumanus (7 breit) kreuzen sich an der Groma, bis 24 Blöcke verschoben, wenn das viel Erdarbeit spart. Das Forum liegt in der
ebensten Ecke der Kreuzung.

**Viertel und Insulae:** Jedes der vier Viertel hat eigene Koordinaten (`Frame`) und wächst in Streifen nach außen, deren Straßen quer zum Hang laufen, also
Terrassen bilden (steil: schmale Streifen mit einer Hausreihe). `BlockPacker` füllt jeden Streifen Block für Block mit den Gebäuden, die dort am besten
passen: Fassade zur Straße, gewünschte Lage, wenig Erdarbeit, wenig Verschnitt.

**Mauer:** Umriss der Insulae mit langen geraden Seiten (`Outline`, mindestens 26 Blöcke), nie im Wasser. Tore dort, wo die Hauptstraßen hinausführen, Türme an
Ecken und alle etwa 30 Blöcke, dahinter eine Mauergasse. Ein abseits liegendes Viertel kommt mit dem Land dazwischen in denselben Ring (`Outline.join`). Jede Kurtine hat eine Höhe, Sprünge liegen an Türmen, der Wehrgang steigt dort in Stufen.

**Höhen gemeinsam** (`StreetNet`, `LevelSolver`): Alle Straßenquerschnitte und Bauplätze zusammen, kleinste Quadrate gegen das natürliche Gelände, höchstens
eine Stufe je Block Straße, Eingang immer auf Straßenhöhe.

**Freie Ecken** werden Gärten: Beete, Zypressen, Obstbäume, Bänke (`Gardens`). **Sumpf, schmale Bäche und Pfützen** legt der Planer nur trocken, wenn sonst
weniger als 60 % der Bauten Platz fänden. **Lavabecken** in der Stadt werden aufgefüllt. Jeder Bauplatz öffnet sich mit der Stadtstufe seines Gebäudes,
nicht erst mit dem Ring, in dem er liegt; die Straße dorthin entsteht mit.

**Zierplätze** (`tools/roma/squares.py`, `roma/horti/`): Prunkbrunnen, Straßenbrunnen, Brunnenhaus, Gärten, Exedra, Obelisk, Larenschrein und kleiner Markt.
Die Stadt legt sie selbst an, ohne Trupps und ohne Kosten (`"laid": true` in der Gebäudeliste, Phase `SQUARES` in `CityWorks`). Die großen sind normale
Bauplätze, die kleinen (`filler`) kommen nach den Häusern in die Lücken an den Straßen und öffnen sich mit ihrer Insula. `room` ist der kleinste
Stadtradius, ab dem ein Platz vorgeschlagen wird. Sitzbänke, Brunnenränder und Treffpunkte sind im Bauplan als `spots` markiert, siehe `stadtleben.md`.

**Dazwischen** (`Grading`): Der Boden bleibt, wie er ist, wo er kann. Neben Straßen und Häusern wird er geböscht, wo es zu eng ist, hält eine Stützmauer. An
Berghängen wird der Anschnitt nach wenigen Blöcken steil, statt den halben Berg abzutragen.

**Vor den Toren** (`Outskirts`): Höfe, Steinbrüche, Circus, Amphitheater, mit einem Weg zum nächsten Tor. Die Ausfallstraßen bleiben frei.

**Regeln** (`PlanCheck`): Jeder Eingang und jedes Tor ist zu Fuß vom Forum erreichbar, die Mauer hat keine Lücke, nichts steht im Wasser, auf einer Straße oder
auf Bestand, höchstens ein Block Stufe.

## Ausführung in der Welt (`city/`)
| Klasse | Aufgabe |
|---|---|
| `LandSurvey` | liest die Spalten (Boden unter Bäumen, Wasser, fremde Bauwerke); eigene Straßen und Laternen erkennt sie wieder (`City.laid`) |
| `CityWorks` | baut einen Ring: Bäume fällen (`TreeFeller`, immer ganz), Boden, Pflaster mit Stufen, Terrassenmauern, Laternen, zuletzt die Mauer |
| `WallBuilder` | Türme und Tore als Baupläne, Kurtinen Scheibe für Scheibe, Fundamente bis auf den Boden |
| `CityOrders` | Bauplätze, Reihenfolge, Aufträge, „Baut von selbst“ |
| `CityOrders`, `GrowthRules` | Bauplätze und Aufträge, „Baut von selbst“ (`stadt.md`) |
| `Ruins` | findet Reste der Weltgenerierung auf dem Baugrund (Portalruinen, verlassene Lager und Städte) und trägt sie ab |
| `CityWalls` | meldet Türme und Tore an Prachtbauten, Schutzgebiet und Straßennetz |
| `CityService` | Vermessung → Plan → Bau, Neustart mitten im Bau, nächster Ring |
| `CityMenu`, `client/TownScreen`, `client/CityOutlines` | Karte, Knöpfe, Umrisse in der Welt |

- **Kein Platz fürs Rathaus** (sehr uneben, viel Wasser): Ohne Rathaus gibt es keine Stadt. `CityMenu.hall` prüft das beim Annehmen und rät, die Groma ein Stück weiter aufzustellen
  (bis 24.12. hieß es dann irreführend, man habe vielleicht schon eine Stadt).
- **Natürlich oder gebaut?** `RoadBuilder.natural` mit den Tags `natural_ground` und `natural_growth`. Pflanzen und Erze neuer Weltmods dort eintragen, sonst
  hält der Planer eine Wiese für ein Haus (so geschehen mit Moosteppich und Seepocken). Das Protokoll nennt nach jeder Vermessung, was als gebaut galt.
- **Überlandstraßen** beginnen am Ende der Hauptstraße vor dem günstigsten Tor (`CityWalls.exits`). Alte Straßen, die in der Stadt endeten, werden beim
  Annehmen ans Tor umgelegt, der Rest wird zurückgebaut (`RoadService.throughGates`).
- **Alte Ruinen** auf dem Baugrund gelten als freies Land und verschwinden mit dem Ring, in dem sie liegen, immer im Ganzen; der Boden wird aufgefüllt. Ungeöffnete Truhen lassen ihren Inhalt fallen.
  Stehen bleiben Dörfer und Großbauten (Tag `worldgen/structure/city_stays`) und jede Ruine, in deren Kisten jemand etwas gelagert hat.

## Prüfstand und Tests
- **Prüfstand** (Sekunden, ohne Spiel): `CityBench` plant auf allen Geländen eines Ordners, druckt Kennzahlen und malt Karten. Gelände: 18 ausgedachte,
  Höhenkarten aus der Weltgenerierung (`RR_ARGS=-PcityTerrains=48 tools/gametests.sh WorldgenPreviewTests`) und echte Vermessungen aus dem Spiel (jede
  Vermessung im Testclient landet in `run/rr_exports/surveys`).
- `CityPlannerTest`: dieselben Regeln auf 14 echten und 18 ausgedachten Geländen in jedem Build.
- `CityGameTests`: ganze Städte auf Hügeln, am Fluss, am Steilhang, Ring für Ring gewachsen, mit Aufträgen, mit Überlandstraße. Alles wird
  zu Fuß abgelaufen.
- **Im Client:** `tools/autotest.sh -Pscene=console`, Befehle `city plan <x> <z> <radius> [variante]`, `city wait`, `city build <ring> [wall]`,
  `city fill <ring> <stufe>` (setzt alle Gebäude sofort), `city menu`, `citycam x y z tx ty tz` (relativ zur Kreuzung), `busy`.

## Fester Kern (Rom, 25.12.2026)
Ein Stadtplan kann mit `core` große Bauten an feste Plätze setzen: vier Viertel um die Kreuzung, darin Streifen (`depth`) mit Blöcken (`length`) und Bauplätzen, dazu Bögen über den Hauptstraßen (`arches`). Der Planer sucht nur noch
die beste Kreuzung und Höhe (`CityPlanner.crossingOfCore`), alles andere wächst wie sonst. Format: `CityCatalog`, Erzeuger: `tools/roma/rome_plan.py`. `spread` bei einem Gebäude sagt, wie viel weiter draußen jedes weitere davon stehen will.
Breite Straßen: `along` und `across` geben den Hauptstraßen je eine Promenade zu beiden Seiten, `street` an einem Block macht die Straße dahinter breit (`CityPlan.promenades`, bepflanzt von `city/Avenue`). Ein Bau, dessen Tür an einer
Hauptstraße läge, die dort schon zu Ende ist (Steilhang, Wasser), oder der jenseits eines Flusses läge, entfällt (`CityPlanner.beyond`, `waterReach`); die Suche nach der Kreuzung vermeidet das von vornherein.
**Eigene Alleen je Volk (28.12.):** Was an den Promenaden und in den Gärten steht, gibt es unter denselben Namen je Volk (`tools/roma/via_gentium.py` → `rome/via/<volk>/`): Sphingen, Obelisken und Palmen am Nil, Weihsteine und Granatäpfel in
Karthago, Eichen, Birken und geschnitzte Götter im Norden, Reitersteine und Trophäen in Thrakien und Illyrien, Steinfiguren, Rossschweife und Pappeln in der Steppe. Was einem Volk fehlt, kommt aus Rom (`Avenue.own`).
Schluchten bis 14 Blöcke Breite zählen für jede Stadt als ebenes Land und werden gefüllt (`LandSurvey.ravines`).
