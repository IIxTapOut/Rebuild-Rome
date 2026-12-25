# Stadtplaner für die eigene Stadt

Finn (23.12. 00:20): „Ja, bau das gerne, der muss aber extrem gut funktionieren, das Gelände muss sinnvoll geebnet werden, Straßen und Gebäude natürlich
in die Welt gesetzt werden, genauso wie Mauern, das muss sehr gute Logik sein.“

## So spielt es sich
1. **Groma** (römisches Vermessungsgerät, Rezept bzw. Kreativ-Tab) dort aufstellen, wo die Stadt hin soll. Rechtsklick öffnet den **Stadtplan**.
2. Größe wählen (klein 90, mittel 120, groß 150 Blöcke Radius) und **vorschlagen** lassen. Die Mod vermisst das Land, der Plan ist nach etwa einer Minute da
   (neues Land muss dafür erst entstehen). „Neuer Vorschlag“ zeichnet eine andere gute Stadt an derselben Stelle.
3. Auf der Karte sieht man Straßen, Bauplätze (Farbe = Ring), Mauer, Türme und Tore, in der Welt die Umrisse der Bauplätze mit ihren Eingängen.
   Ein Klick auf einen Bauplatz: Gebäude **tauschen**, Platz **freihalten** oder später **jetzt bauen**.
4. **Plan annehmen.** Gibt es noch keine Kolonie, gründet das Rathaus des Plans sie. Das Gebiet der Stadt wird beansprucht. Gelände, Straßen, Terrassen und
   Laternen des ersten Rings entstehen vor den Augen des Spielers.
5. Die **Baumeister** der Kolonie bekommen die Bauplätze der Reihe nach als Aufträge (zuerst ihre eigene Hütte, dann Förster, Wohnhäuser, Hof …). Die
   Hüttenblöcke kosten nichts, das Baumaterial holen die Baumeister wie immer. „Aufträge: von selbst“ lässt sich abschalten.
6. Mit jeder **Stadtstufe** öffnet sich der nächste Ring. Die **Mauer** gibt der Spieler in Auftrag, sobald er die Steinziegel hat (Lagerhaus oder
   Staatsspeicher); sie wächst von selbst.
Nichts davon ist Pflicht: Man kann weiter selbst bauen. Was steht, bleibt stehen, der Plan legt sich darum herum.

## Neue Gebäude aufnehmen
Die Stadt kennt genau die Gebäude aus `data/rebuildrome/rebuildrome/city_plan/*.json`. Ein neuer Bauplan wird mit einer Zeile Teil der Stadt:

    {"pack": "roma", "path": "civic/basilica", "site": "at_forum", "tiers": [2], "near": 0}

- `pack`: `roma` (eigene Bauten) oder `byzantine` (MineColonies-Stil), beide am Anfang der Datei mit Namen und Pfad erklärt.
- `path`: Bauplan ohne Endung; `leveled: true` bei Ausbaustufen 1–5 (der Bauplatz ist so groß wie die größte).
- `site`: `forum`, `at_forum`, `town`, `outside` (vor den Toren), `slope` (an einem Hang), `shore` (am Wasser).
- `tiers`: Ring jeder Ausfertigung, `near`: gewünschte Entfernung zum Forum, `order`: Reihenfolge bei den Baumeistern.
- `entrance`, `name`: nur, wenn die Vermessung danebenliegt oder der Name fehlt.
Größe, Bodenhöhe und Eingang misst `BuildingShape` selbst aus dem Bauplan. Das Bauwerkzeug zeigt nur noch die Stile, die in der Liste stehen
(Einstellung `build.onlyRomanStyles`, Finn 23.12.: „nur unsere Gebäude für Rom“, die byzantinischen dürfen bleiben).

## Römische Hütten (`officina/`, 25.12.)
Werkstätten und Wohnhäuser der Kolonie im eigenen Stil statt der byzantinischen: `tools/roma/officinae.py` → `blueprints/rebuildrome/roma/officina/`.

| Bauplan | Hütte in MineColonies | Stufen | Besonderes |
|---|---|---|---|
| `faber` | Schmied | 5 | Esse mit Rauchfang, Ambosse, Erz und Kohle im Hof |
| `pistor` | Bäcker | 5 | Kuppelofen, Backtrog, Eselsmühle im Hof |
| `marmorarius` | Steinmetz | 5 | Tor für Karren, Säule in Arbeit, Kran |
| `materiarius` | Sägewerk | 5 | Tor für Karren, Sägegrube, Bretterstapel |
| `architectus` | Baumeister | 5 | Zeichentisch, Architektenschneider, Kran, bis 11 Regale |
| `thermopolium` | Restaurant | 5 | gemauerte Theke mit Krügen, je Stufe ein Herd, Tische unter Weinlaub |
| `caupona` | Taverne | 3 | Theke, Fässer, Gästebetten im Obergeschoss |
| `casa`, `casa_b` | Wohnhaus | 5 | je Stufe ein Bett, Garten, ab Stufe 3 ein Wasserbecken |

- **Ein Grundriss für alle Stufen** (17×19, Wohnhaus 13×15) mit demselben Hüttenblock, sonst risse der Ausbau das Haus ab. Test: `roman_huts_have_what_the_colony_needs`.
- **Stufe 1 braucht nur** Eiche, Fichte, Bruchstein und Andesit, weil es da noch keine Betriebe gibt. Danach kommen Putz und Ziegel, das Obergeschoss, Marmor, die Kolonnade.
- `Model.hut` in `tools/roma/voxel.py` schreibt die Daten, die MineColonies im Hüttenblock sucht (Art, Pfad, Sitzplätze mit der Markierung `sit`).
- `DRESS` gibt jedem Handwerk andere Wände, anderes Holz und spiegelt manche Häuser.
- **Alte Städte:** Die ersetzten byzantinischen Hütten stehen am Ende von `city_plan/roman.json` mit leeren `tiers`. Pläne in alten Welten finden sie noch, neue bekommen sie nicht mehr. Nicht löschen.
- **Noch byzantinisch:** Rathaus, Lagerhaus, Post, Wachturm, Eck- und Reihenhäuser (Insulae), Kaserne, Krankenhaus, Schule, Bibliothek,
  Universität, beide Schmelzen, Bogner, Färber, Glasbläser, Mörtelmischer, Florist, Höfe und Ställe, Mine, Förster.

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
Die Stadt legt sie selbst an, ohne Baumeister und ohne Kosten (`"laid": true` in der Gebäudeliste, Phase `SQUARES` in `CityWorks`). Die großen sind normale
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
| `CityOrders` | gibt den Baumeistern je zwei Aufträge, verfolgt Stand und Abbruch |
| `CityGrowth`, `GrowthRules` | „Ausbau: von selbst“: hebt Hütten und Wohnhäuser nacheinander auf die nächste Stufe |
| `Ruins` | findet Reste der Weltgenerierung auf dem Baugrund (Portalruinen, verlassene Lager und Kolonien) und trägt sie ab |
| `CityWalls` | meldet Türme und Tore an Prachtbauten, Schutzgebiet und Straßennetz |
| `CityService` | Vermessung → Plan → Bau, Neustart mitten im Bau, nächster Ring |
| `CityMenu`, `client/CityPlanScreen`, `client/CityOutlines` | Karte, Knöpfe, Umrisse in der Welt |

- **Kein Platz fürs Rathaus** (sehr uneben, viel Wasser): Ohne Rathaus gibt es keine Kolonie. `CityMenu.hall` prüft das beim Annehmen und rät, die Groma ein Stück weiter aufzustellen
  (bis 24.12. hieß es dann irreführend, man habe vielleicht schon eine Kolonie).
- **Natürlich oder gebaut?** `RoadBuilder.natural` mit den Tags `natural_ground` und `natural_growth`. Pflanzen und Erze neuer Weltmods dort eintragen, sonst
  hält der Planer eine Wiese für ein Haus (so geschehen mit Moosteppich und Seepocken). Das Protokoll nennt nach jeder Vermessung, was als gebaut galt.
- **Überlandstraßen** beginnen am Ende der Hauptstraße vor dem günstigsten Tor (`CityWalls.exits`). Alte Straßen, die in der Kolonie endeten, werden beim
  Annehmen ans Tor umgelegt, der Rest wird zurückgebaut (`RoadService.throughGates`).
- **Baumeister:** MineColonies verlangt einen Baumeister mit Hütte ab Stufe 1 im Umkreis von 100 Blöcken. Darum: erst dessen Hütte, dann der Rest; was weiter
  weg liegt, bekommt der nächste Baumeister namentlich. Was Forschung braucht, kommt später von selbst dran.

- **Ausbau von selbst** (Schalter im Stadtplan, Finn 23.12. 19:34; am Anfang an): die niedrigste Stufe zuerst, der Baumeister eine voraus (niemand baut höher als
  seine eigene Hütte), dann das Rathaus, dann der Rest. Neue Bauplätze gehen vor: Solange es welche gibt, bauen höchstens die Hälfte der Baumeister aus, danach alle.
  Höchststufe = Stadtstufe + 2 (Vicus 2 … ab Colonia 5), Wohnhäuser wie bisher Stadtstufe + 1. Was MineColonies ablehnen würde (Forschung, zu niedriger Baumeister, kein Bauplan),
  prüft `upgradeHut` vorher und fragt nach einem Tag wieder. Im Plan steht bei jedem Haus die Stufe.
- **Alte Ruinen** auf dem Baugrund gelten als freies Land und verschwinden mit dem Ring, in dem sie liegen, immer im Ganzen; der Boden wird aufgefüllt. Ungeöffnete Truhen lassen ihren Inhalt fallen.
  Stehen bleiben Dörfer und Großbauten (Tag `worldgen/structure/city_stays`) und jede Ruine, in deren Kisten jemand etwas gelagert hat.

## Prüfstand und Tests
- **Prüfstand** (Sekunden, ohne Spiel): `CityBench` plant auf allen Geländen eines Ordners, druckt Kennzahlen und malt Karten. Gelände: 18 ausgedachte,
  Höhenkarten aus der Weltgenerierung (`RR_ARGS=-PcityTerrains=48 tools/gametests.sh WorldgenPreviewTests`) und echte Vermessungen aus dem Spiel (jede
  Vermessung im Testclient landet in `run/rr_exports/surveys`).
- `CityPlannerTest`: dieselben Regeln auf 14 echten und 18 ausgedachten Geländen in jedem Build.
- `CityGameTests`: ganze Städte auf Hügeln, am Fluss, am Steilhang, Ring für Ring gewachsen, mit Kolonie und Aufträgen, mit Überlandstraße. Alles wird
  zu Fuß abgelaufen.
- **Im Client:** `tools/autotest.sh -Pscene=console`, Befehle `city plan <x> <z> <radius> [variante]`, `city wait`, `city build <ring> [wall]`,
  `city fill <ring> <stufe>` (setzt alle Gebäude sofort), `city menu`, `citycam x y z tx ty tz` (relativ zur Kreuzung), `busy`.

## Fester Kern (Rom, 25.12.2026)
Ein Stadtplan kann mit `core` große Bauten an feste Plätze setzen: vier Viertel um die Kreuzung, darin Streifen (`depth`) mit Blöcken (`length`) und Bauplätzen, dazu Bögen über den Hauptstraßen (`arches`). Der Planer sucht nur noch
die beste Kreuzung und Höhe (`CityPlanner.crossingOfCore`), alles andere wächst wie sonst. Format: `CityCatalog`, Erzeuger: `tools/roma/rome_plan.py`. `spread` bei einem Gebäude sagt, wie viel weiter draußen jedes weitere davon stehen will.
Breite Straßen: `along` und `across` geben den Hauptstraßen je eine Promenade zu beiden Seiten, `street` an einem Block macht die Straße dahinter breit (`CityPlan.promenades`, bepflanzt von `city/Avenue`). Ein Bau, dessen Tür an einer
Hauptstraße läge, die dort schon zu Ende ist (Steilhang, Wasser), oder der jenseits eines Flusses läge, entfällt (`CityPlanner.beyond`, `waterReach`); die Suche nach der Kreuzung vermeidet das von vornherein.
Schluchten bis 14 Blöcke Breite zählen für jede Stadt als ebenes Land und werden gefüllt (`LandSurvey.ravines`).
