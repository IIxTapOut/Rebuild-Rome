# Lebendige Stadt

Finn (23.12.): „Können unsere NPCs auch natürliche Routinen haben, damit die Stadt auch bewohnt aussieht? Wichtig wäre, dass die sehr gut und glaubwürdig
sind und das aber auch nicht zu viel Leistung kostet und flüssig läuft.“

**Bewohner** sind eigene, sehr leichte Figuren, nur da, solange ein Spieler in der Nähe ist: in der eigenen Stadt, in Rom, in den Hauptstädten und seit 27.12. auch **in den Dörfern der anderen Völker**.

## So wirkt es im Spiel
| Tageszeit | Wer unterwegs ist |
|---|---|
| früh | Frauen und Kinder mit Amphoren am Brunnen, Händler bauen auf, Träger zu den Baustellen |
| Vormittag | Einkäufer mit Korb, Rufe der Händler, Reisende durchs Tor, Tempelbesuch |
| Mittag, Nachmittag | Bänke, Gespräche zu zweit und zu dritt, Thermen, Tavernen, spielende Kinder |
| Abend | Spaziergänge, Familien, die Händler schließen, alle gehen nach Hause |
| Nacht | vier Vigiles mit Laterne, wer noch aus der Taverne kommt |

- Alle kommen aus **echten Haustüren** (die Tür geht auf und zu) oder von den Hauptstraßen vor der Stadt. Niemand taucht vor den Augen des Spielers auf.
- Sie halten sich rechts, weichen einander und dem Spieler aus, drehen sich im Gehen, warten, gestikulieren, setzen sich.
- **Regen:** kaum jemand draußen. **Überfall** oder wenn der Spieler jemanden schlägt: Alle rennen ins nächste Haus.
- Wer nahe vorbeigeht, wird manchmal gegrüßt, mit Amt und Titel. Rechtsklick: ein Satz zu Wetter, Baustellen, Neuigkeiten aus der Chronik oder zur Stadt.
- Sie sind unverwundbar, tragen nichts zur Wirtschaft bei und zählen nirgends mit.

## Technik (`life/`)
| Klasse | Aufgabe |
|---|---|
| `Crowd` | Regie einer Stadt: wer kommt heraus, Pläne aus Schritten (gehen, bleiben, hinein, heraus, spielen), Gespräche, Gefahr |
| `Townsman` | die Figur: bewusst kein `Mob`, keine Wegsuche, keine Kollision, wird nicht gespeichert |
| `WalkMap` | Höhe je Spalte der Straßen und Plätze, **ein Richtungsfeld je Ziel, das alle gemeinsam nutzen** (reine Rechnung, Unit-Tests) |
| `LifeRules` | Tagesrhythmus: wie viele, welche Rolle zu welcher Stunde |
| `Door` | sucht den Weg von der Straße durch die Haustür ins Innere |
| `Spot` | Bank, Brunnenrand, Marktstand, Treffpunkt; im Bauplan markiert (`spot(…)` in `tools/roma/squares.py`) |
| `Place`, `CityPlace` | was eine Stadt liefern muss. Für fremde Dörfer genügt eine zweite Umsetzung |
| `VillagePlace` | dasselbe für Dörfer: Wege, Dorfplatz, Haustüren |
| `client/life/` | Modell und Zeichnung, Kleidung aus `tools/townsfolk.py` (39 Texturen) |

**Warum es wenig kostet:** Wege werden je Ziel einmal gerechnet statt je Person und Schritt. Weit entfernte Figuren werden seltener bewegt. Die Karte der
Straßen wird über viele Ticks gelesen und nur neu, wenn sich die Stadt ändert. Ohne Spieler in der Stadt läuft nichts.
Gemessen (`LifeGameTests`): 35 Menschen kosten **0,2 bis 0,35 ms je Tick**, das sind höchstens 0,7 % der 50 ms, die ein Tick dauern darf.

## Dörfer der anderen Völker (27.12.)
Finn (27.12. 13:02): „Hier im Dorf sind nur 2 Soldaten und 1 Händler, ist das normal.“
- Je nach Größe 8 bis 30 Bewohner: Sie kommen aus den Häusern, stehen auf dem Dorfplatz, gehen zum Händler, beten, spielen. Kleidung je Volk aus `tools/townsfolk.py`: Norden (Hosen, Karos, Bärte; Gallier, Germanen, Thraker, Illyrer,
  Skythen), Nil (Leinenschurz, Perücken, Halskragen), Punier (lange bunte Gewänder, Kappen), Griechen wie Römer ohne Toga.
- Wer mit dem Volk im Krieg ist, sieht nur Soldaten. Bei schlechtem Ruf sind die Leute unfreundlich.
- Garnison: 4 + 2 je Stufe Fußsoldaten (vorher 2 + 2).
- Schalter `life.villages`.

## Streifen (`military/patrol/`)
Finn (25.12. 11:01): „In meiner Stadt … als auch in Rom sollen da auch irgendwelche Einheiten irgendwie patrouillieren.“

- **Eigene Stadt:** Taste H → „Streife“. Die Männer in Rufweite (oder nur eine Gruppe) ziehen zu viert durch alle Straßen, Reiter zu zweit. „Folgen“, „Halten“ oder jede Formation ruft sie zurück.
  Nur in der eigenen geplanten Stadt. Der Befehl steht am Soldaten (`Duty.STREETS`) und überlebt Speichern und Laden.
- **Rom und Hauptstädte:** Wer von der Garnison keinen eigenen Posten hat (mehrere am selben Platz), geht von selbst Streife. An jedem Posten bleibt einer.
- **Ablauf:** Der Trupp sucht sich eine Straßenecke, die er lange nicht gesehen hat, bevorzugt in der Nähe des Spielers, geht dorthin, sieht sich um und geht weiter. Steht der Spieler im Weg, wartet er.
  Taucht ein Feind auf (17 Blöcke) oder wird einer getroffen, kämpfen alle, sammeln sich danach und gehen weiter.
- **Leistung:** Im Schritt haben sie keine eigene KI (`March`), sie werden auf einem Weg geführt, den dieselbe Karte wie für die Passanten liefert. Das kostet weniger als dieselben Männer auf Posten.

| Klasse | Aufgabe |
|---|---|
| `Patrols` | Trupps einer Stadt: wer gehört dazu, wer fehlt. Läuft nur mit Spieler in der Stadt (`Crowd.patrols`) |
| `Patrol` | ein Trupp: Weg, Reihe, Halt, Kampf, Sammeln |
| `March` | schaltet die eigene KI eines Mannes und seines Pferds aus und wieder ein, auch nach dem Laden |

## Einstellungen
`life.patrols` (Schalter „Streifen“), `life.factor` (Regler „Menschen in den Straßen“), `life.most` (höchstens 45 zugleich), `life.villages` (Bewohner in fremden Dörfern).

## Prüfen
- Unit `LifeTest`, GameTest `LifeGameTests` (ganzer Tag, Nacht, Gefahr, Kosten je Tick).
- Konsole: `city people` (wer tut gerade was), `city watch <Haltung|Rolle> <nr> <abstand> [höhe]` (Kamera auf jemanden), `city folk <nr> <abstand>` (Bewohner des nächsten Dorfs).

## Ideen für später
Feste nach einem Triumph, Marktschreier mit echten Preisen.
