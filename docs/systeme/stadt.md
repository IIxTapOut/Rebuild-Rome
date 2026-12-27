# Die eigene Stadt

Finn (27.12. 16:02): „Ich möchte gerne … den Start überspringen oder einfacher haben … Das gesamte MineColonies-Bauen dauert ewig lange … ob wir sonst MineColonies nicht mehr als Grundgerüst nehmen, sondern
etwas Eigenes, vielleicht Intuitiveres und Schöneres entwerfen.“ → Eigenes Stadtsystem (`town/`), MineColonies ist aus dem Paket (ADR-0013).

## So spielt es sich
1. **Groma** aufstellen, Land vermessen, Plan ansehen (`stadtplaner.md`), **Stadt gründen**.
2. Straßen und Plätze entstehen, danach **von selbst und kostenlos**: Rathaus, Bauhof, drei Wohnhäuser, Garküche, Bauernhof. Der Konsul gibt 1.200 Holz, 1.500 Stein, 800 Ziegel und 300 Denare mit.
3. **Taste G** öffnet das Stadtmenü (von überall, auch Rechtsklick auf die Groma). Bauplatz anklicken, Preis und Dauer sehen, **Bauen**. Ein Trupp zieht das Gebäude Schicht für Schicht hoch.
4. Einwohner ziehen von selbst in die Häuser, zahlen jeden Morgen Steuern und beleben die Straßen (`stadtleben.md`).
5. Rathaus, Kaserne und Einwohner bringen den nächsten **Rang** (Vicus, Oppidum, Municipium, Colonia, Urbs, Caput Imperii), der den nächsten Ring mit neuen Bauplätzen öffnet.

**Freies Bauland ist bepflanzt** (`city/LotGreen`, Finn 27.12.: „… wichtig ist nur, dass danach sauber darauf gebaut wird“): Gemüse, Wein, Wiese, Koppel oder Obstgarten, auch auf schon geebnetem Land späterer Ringe. Alles bleibt samt Kronen
im Bauplatz. Vor dem ersten Stein räumt `clearFor` ihn bis zum letzten Blatt. Bäume von außerhalb, deren Krone über einen Bauplatz oder eine Straße reicht, fallen im Ganzen (`TreeFeller.trunkOf`), damit keine halben stehen bleiben.

Niemand muss versorgt werden: kein Werkzeug, keine Kuriere, keine Forschung, kein Inventar von Bürgern.

## Das Menü (`client/TownScreen`)
- **Kopf:** Einwohner, Zufriedenheit, Stadtkasse, Holz, Stein, Ziegel, Marmor; mit der Maus darauf steht, was es bedeutet.
- **Karte:** alle Bauplätze mit Symbol. Rot = steht, hell = frei, blass = ab einem höheren Rang, orange = im Bau (füllt sich). Mausrad zoomt, Ziehen verschiebt.
- **Übersicht rechts:** „Als Nächstes bauen“ (die nützlichsten freien Plätze), Ziele des nächsten Rangs, Baut von selbst, Frei bauen, Stadtmauer, Staatsspeicher.
- **Bauplatz:** was das Gebäude jetzt und nach dem Ausbau bringt, Preis (Rot = fehlt im Speicher und wird gekauft), Dauer, Bauen/Ausbauen, Tauschen, Frei lassen, Abreißen (mit Umschalt).
- **Staatsspeicher:** alle Waren einzeln, Klick nimmt einen Stapel heraus (Umschalt: fünf), Material und Denare einlagern. Die Fässer im Gebäude öffnen dieselbe Seite.
- **Frei bauen** (`client/FreePlacer`, `city/FreeBuild`): Aquädukt, Brücke, Triumphbogen, Kai, Grenzturm und jedes Gebäude des Plans steht als durchscheinendes Abbild in der Welt. R dreht, Mausrad hebt, Rechtsklick baut, Linksklick
  beendet. Rot = da steht schon etwas oder es liegt auf einer Straße. Stücke derselben Art rasten aneinander ein. Der Boden wird vorher geebnet (`SettlementBuilder.plot`), Bäume werden gefällt.

## Ein guter Platz (`city/SiteRules` rein mit Unit-Test, `city/CitySites`)
Finn (27.12.): „… dass es einen sehr guten Platz findet und sonst eben auch die Erde und das Gebiet ein bisschen einebnen, dass es halt aber sinnvoll ins Gelände passt und gut aussieht.“
- **Der Konsul zeigt einen:** Mit der Gründungsurkunde suchen Kundschafter im Umkreis von 720 Blöcken das beste Land außerhalb der fremden Gebiete. Es steht als grüner Kranz auf der Karte und in der Welt, bis man gründet
  (gespeichert beim Spieler, überlebt Tod und Neustart).
- **An der Groma** nennt das Menü die Lage in fünf Stufen (eben, sanft hügelig, hügelig, steil, zu viel Wasser) mit dem Höhenunterschied und was daraus folgt. „Guten Platz suchen“ sucht von dort aus; ist nichts besser,
  sagt es das auch.
- Bewertet wird mit der Schätzhöhe der Weltgenerierung, geladen werden muss dafür nichts: Höhenunterschied ohne Ausreißer, mittlere Steigung, Wasseranteil, trockene ebene Kreuzung, Weg dorthin.
- Wie die Stadt sich ins Gelände legt, steht in `stadtplaner.md` (Terrassen, Stützmauern, Böschungen). Am 27.12. auf Land mit 14, 26 und 34 Blöcken Höhenunterschied angesehen: Straßen als Treppen den Hang hinauf, die Mauer geht um den Felsen herum.

## Regeln (`town/TownRules`, rein, Unit-Test `TownRulesTest`)
| | |
|---|---|
| Preis | aus dem Bauplan gezählt (`BuildCost`): halbe Blockzahl je Stoff, Ausbau nur der Unterschied. Feines (Glas, Lampen, Stoff) kostet ein paar Denare |
| Fehlt etwas | wird gekauft: 64 Holz oder Stein 2, Ziegel 3, Marmor 5 Denare. Zuerst aus der Stadtkasse, dann aus der Tasche |
| Dauer | 20 + 4,2 · √Blöcke Sekunden: Wohnhaus 1:45, Tempel 5, Amphitheater 8 Minuten |
| Bautrupps | 2, je Bauhof einer mehr, höchstens 6. Je Stufe des besten Bauhofs 15 % schneller |
| Einwohner | Betten der Häuser × Zufriedenheit; bei schlechter Laune steht die Hälfte leer |
| Zufriedenheit | 45 + bestes Gebäude jeder Art (Garküche 4–8, Schenke 5–9, Tempel 8, Thermen 12, Theater 9, Amphitheater 10 …) |
| Steuern | 0,6 Denare je Einwohner und Tag × Zufriedenheit × Gebäude mit Steuerbonus |
| Höchststufe | Stadtstufe + 2, Wohnhäuser wie bisher |
| Abbruch | nicht verbautes Material kommt zurück, Abreißen gibt die Hälfte |

**Speicher:** ein einziger Vorrat je Stadt (`industry/IndustryState`), ohne Kisten. 2.048 Stück je Sorte, je Staatsspeicher 16.384. Betriebe (`rohstoffe.md`), Bauernhöfe, Weiden, Bäckerei und Schmiede liefern jeden Tag hinein.
Rekrutierung, Verpflegung, Sold, Fachleute, Handel und Marktplatz nutzen denselben Vorrat. Der Denar liegt als Ware darin und ist die Stadtkasse.

**Baut von selbst** (aus, bis man es einschaltet): ein Auftrag nach dem anderen, zuerst die Bauplätze, dann die Ausbaustufen, nur aus Speicher und Stadtkasse, nie aus der Tasche.

## Daten
- `data/rebuildrome/rebuildrome/town/*.json`: je Gebäude `role`, `icon`, `homes`, `mood`, `crews`, `yard`, `tax`, `goods`, `saves` (Werte je Stufe), dazu `free` (ohne Bauplatz, ab diesem Rang) und `raw` (ohne Erdarbeiten).
- `town_materials/*.json`: welcher Block als Holz, Stein, Ziegel oder Marmor zählt und wie viel er wert ist.
- `city_plan/roman.json`: was auf dem Plan steht; `start` = steht nach der Gründung kostenlos.
- Neues Gebäude: Bauplan, Zeile in beiden Dateien, `rebuildrome.building.<pfad>` und `.about` in beiden Sprachen.

## Aufbau
| Klasse | Aufgabe |
|---|---|
| `TownState` | gespeichert: Städte, Häuser, Baustellen |
| `TownService` | Takt, Trupps, Aufträge, Speicher, Kasse, Einwohner |
| `Construction` | ein Bauplan Schicht für Schicht, geht nach dem Laden weiter |
| `BuildCost`, `Materials`, `Stuff` | Preise |
| `TownBuilding`, `TownText` | Daten und Wirkung in Worten |
| `Towns` | `ColonyAccess` für den Rest der Mod (Stadt = „Kolonie“) |
| `city/CityOrders`, `city/CityMenu` | Bauplätze, Befehle und Daten des Menüs |

**Neue Baupläne** (`tools/roma/town.py`): Rathaus und Kaserne mit fünf Stufen, Bauernhof, Weide, Hospital, Schule und Bibliothek mit drei.

## Einstellungen
„Bautempo deiner Stadt“ (`build.speed`) und „Baukosten deiner Stadt“ (`build.cost`), auch in den drei fertigen Mischungen.

## Alte Welten
Eine Stadt aus MineColonies wird wieder zum Vorschlag: Groma öffnen, neu gründen. Ihre Häuser bleiben als Blöcke stehen, die Hütten sind weg. Empfohlen ist eine neue Welt.

## Prüfen
GameTests `CityGameTests.a_town_is_founded_and_grows` (Gründung, Preise, Kauf, Abbruch, Ausbau, Rang, frei gebautes Haus, Speichern), `RomaPackTests`, `IndustryGameTests`. Konsole: `city plan|accept|menu|select <n>|order <pfad>|finish|live <s>|stock|report`,
`free <pfad>`, `free place`.
