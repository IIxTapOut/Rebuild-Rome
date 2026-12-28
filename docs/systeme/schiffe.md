# Schiffe und Boote

Stand 2026-12-28 (0.9.1). Nur im Welttyp „Mare Nostrum“ und nur in Welten, die mit 0.9.1 oder später angelegt wurden. Code: `sea/`, `client/stage/Ship*`, `client/HarbourScreen`.
Werkzeuge: `tools/ships/` (Textur und Modelle), `tools/world/seaways.py` (Fahrplan).

Finn (28.12.): „die Schiffe müssen aber gut aussehen also müssen Größe, Model, fahr Physik etc. passen und die dürfen nicht zu viel Leistung kosten“, „Prüfe auch ob die Schiffe mit unter die
Brücken teilweise kommen“, „guck aber, dass alle häfen auch offen zum wasser sind“.

## Was fährt wo
| Schiff | Länge × Breite | wo |
|---|---|---|
| Kornfrachter (corbita) | 31 × 8,8 | Ostia – Syrakus – Alexandria, Ostia – Massalia |
| Griechischer Segler (holkas) | 27 × 7,2 | Piräus – Rhodos – Alexandria, Piräus – Pergamon – Ephesos, Syrakus – Piräus, Adria, Schwarzes Meer (Tomis – Neapolis – Sinope – Trapezus) |
| Punischer Händler (gaulos) | 27 × 8,2 | Karthago – Malta …, Karthago – Gades, Rhodos – Levante |
| Liburne, 50 Ruder | 33 × 5,6 | Ostia, Runde im Tyrrhenischen Meer |
| Nilbarke (baris), Mast umlegbar | 15 × 4,6 | Nil, Euphrat |
| Lastkahn (prahm), Mast umlegbar | 18 × 4,4 | Rhein, Donau, Rhone, Po, Tiber, Seine |
| Papyrusboot, Einbaum, Fischerboot | 7 – 7,6 | Nil, alle anderen Flüsse, Fischer vor 84 Dörfern |

**Seeschiffe fahren nie unter einer Brücke:** Sie bleiben auf dem Meer und in den sechs großen Häfen (Ostia, Alexandria, Syrakus, Karthago, Piräus, Rhodos). Vor anderen Küstenstädten ankern sie auf der Reede.
Umgekehrt planen die Straßen keine Brücke über einen Seeweg (`Seaways.lane`) und keine über den Platz eines Hafens, auch wenn er noch nicht gebaut ist. Die Schwarzmeerlinie bleibt deshalb jenseits der Meerengen: An Bosporus und
Dardanellen führen die Straßen von Europa nach Asien hinüber.

## Fahrplan
`seaways.py` sucht jede Linie auf der gezeichneten Karte (tief und breit genug, Rechtsverkehr, Kurven so weit, wie das Schiff lang ist), fährt sie mit Anfahren, Bremsen und Wenden ab und schreibt alle 2 s einen
Platz in `mare/seaways.bin`. Jede Runde dauert einen festen Bruchteil von 2 h, deshalb treffen sich dieselben Schiffe immer an denselben Stellen; die Abfahrten sind so gewählt, dass sich nie zwei berühren.
In den Häfen wird der ganze Rumpf samt Rah gegen den Bauplan geprüft.

**Wo ein Schiff ist, folgt allein aus der Weltzeit** (`Seaways.Track.pose`). Server und Client rechnen dasselbe aus, es gehen keine Positionen übers Netz. Hinkt der Server
hinterher, gleicht der Client das aus, indem das Schiff etwas schneller oder langsamer fährt, es springt nie. Erst wenn ein Spieler auf 236 Blöcke herankommt (Boote: 132),
entsteht das Schiff als `ShipEntity`; ab 284 verschwindet es wieder. Es wird nie gespeichert.

## Brücken
- Jede Brücke hat in der Mitte eine **breite Öffnung für Boote** (`BridgeRules.passage`: 8,6 + L/10, höchstens 13 Blöcke; bis 13 Blöcke Länge ein einziger Bogen).
- `BridgeRules.lane` prüft den **Umriss** des Boots (`outline` in `ships.json`: Höhe je Viertelblock neben der Mittellinie, Mast unten, Rah längs) gegen Bögen, Rippen und Balken. Reicht die Höhe nicht, wird die Brücke
  beim Vermessen um 1 bis 4 Blöcke **höher** gebaut (`lift`), möglichst so, dass zwei Boote nebeneinander durchpassen.
- Die Öffnung liegt dort, wo die Boote fahren (`Span.mid`), nicht unbedingt in der Mitte der Brücke.
- `ShipService.crossings` sucht alle 10 s, wo gebaute Brücken die Wege kreuzen, und führt das Boot **gerade hindurch** (`Seaways.Shift`). 34 Blöcke vorher legt es den Mast um.
- Vor Stegen werden keine Brücken geplant (`Seaways.berth`).

## Modelle und Bewegung
`shipyard.py` baut jedes Modell aus Flächen (Spanten, Planken, Rahsegel, Tauwerk, Ladung, Mannschaft), rechnet Licht und Schatten hinein und schreibt `ships/<name>.ship`. `ShipRenderer` zeichnet das direkt:
Segel fallen und füllen sich, Ruder im Takt der Fahrt, Steuerruder, Wimpel; Dünung, Kurvenlage, Kielwasser genau dort, wo das Schiff gefahren ist. Ab 84 Blöcken (Boote 44) nur noch die großen Flächen.
Bilder ohne Spiel: `python3 tools/ships/shipyard.py corbita --look bild.jpg`.

## Mitfahren
- **Glocke am Kai** oder Rechtsklick auf ein Schiff: Ziele, Fahrgeld (2 Denare + 1 je 700 Blöcke), Wartezeit. „Mitfahren“, wenn es am Kai liegt; „Abkürzen“ jederzeit, mit Reittier und Gefolge.
- An Bord zeigt ein Rechtsklick die Restzeit; am Ziel geht man von selbst an Land. Wer unterwegs das Spiel verlässt, ist beim nächsten Mal am Ziel.
- Steht der Zielhafen noch nicht, wird er während der Fahrt gebaut; ist er bei der Ankunft nicht fertig, bringt ein Boot den Reisenden an den Strand daneben.
- Der Reisende kommt erst an, wenn das Land dort geladen ist (Vorhang mit Schiff), es stockt also nichts.
- Auf dem Deck kann man stehen und gehen, auch ohne Fahrgeld (`ShipDeck`).

## Stege
159 Stege auf Pfählen vor Dörfern und Städten, jeder einmal gebaut, sobald jemand auf 150 Blöcke herankommt (`Jetties`).

## Schalter
`mare.ships` (Einstellungen → „Schiffe“).

## Prüfen
- Unit `SeawaysTest`: ruhige Fahrt, Stillliegen am Kai, kein Zusammenstoß in der ganzen Runde, jedes Boot unter jeder Brückenlänge, gerade Durchfahrt. `MareWaterTest`: alle sechs Häfen offen bis zum Meer.
- GameTest `ShipGameTests`: Umriss jedes Boots gegen 56 wirklich gebaute Brücken aller Bauarten, die Öffnung auch außerhalb der Mitte; Deck begehbar.
- Konsole im Testclient: `hour <Linie> <Schiff> <Tick>`, `chase <Linie> <Schiff> x y z [Blickhöhe]`, `act sail …`.

**Kosten** (Testrechner, zwei Kerne ohne Grafikkarte): fünf Schiffe im Hafen von Ostia zeichnen dauert 0,35 ms je Bild, der Server braucht 0,05 bis 0,15 ms je Tick für die ganze Welt. Bildrate mit und ohne Schiffe gleich.
