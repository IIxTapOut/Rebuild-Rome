# Gefolge: Leibwache und eigenes Pferd

Finn (22.12. 19:48–19:52): zwei Prätorianer als Leibwächter, stärker als normale, sterben nicht, sondern kommen verletzt ins Lager und
regenerieren dort; besondere Verzierungen, eigene Fähigkeiten, teuer oder an eine Stadtstufe gekoppelt. Dazu ein eigenes Pferd: stirbt nie
dauerhaft, jederzeit rufbar, verschiedene Rüstungen.

## Bedienung
- **Taste K → Seite „Gefolge“** (auch über die Seiten des Fähigkeiten-Menüs): drei Karten mit Bild, Rang, Zustand und Eigenschaften.
  Klick lernt, Rechtsklick nimmt den Punkt zurück. Name anklicken zum Umbenennen. Farbfelder färben Helmbusch, Umhang, Schild oder Schabracke;
  beim Pferd wechseln „Fell“ und „Muster“ das Aussehen.
- **Taste O** ruft die Leibwache; sind beide schon da, halten sie hier Wache. Folgende Leibwächter kommen von selbst nach (ab 40 Blöcken
  Abstand, auch in andere Dimensionen und bei Schnellreisen).
- **Taste N:** Auf einem gezähmten Pferd macht sie es zum eigenen. Danach pfeift sie es herbei: Es wird 12–18 Blöcke entfernt an einer
  sichtbaren Stelle abgesetzt und trabt heran. Zweimal N auf einem anderen Pferd tauscht (Name und Rang bleiben).
- **Rüstung fürs Pferd:** Inventar beim Reiten (E) oder schleichend mit der neuen Rüstung in der Hand anklicken (die alte kommt zurück).
  Es passen alle Rossharnische aus Minecraft und Epic Knights.

## Anwerben
| | Stadtstufe | Preis |
|---|---|---|
| Schildwächter (`custos_scuti`) | Municipium | 200 Denare, 16 Gold, 4 Diamanten, 24 Eisen |
| Schwertwächter (`custos_gladii`) | Colonia | 400 Denare, 32 Gold, 8 Diamanten, 32 Eisen |
| Pferd (`equus`) | – | ein gezähmtes Pferd |

Nur in der eigenen Stadt; bezahlt wird aus den Taschen, dann aus dem Lagerhaus. Der Einstellwert „Preise“ gilt. Leibwächter zählen nicht zur
Armee, brauchen kein Essen und gehorchen nicht den Taktik-Befehlen der Legion (sie bleiben beim Spieler).

## Werte (gemessen am 22.12., `[Guard]`)
| | Rang 1 | Rang 12 | Prätorianer |
|---|---|---|---|
| Leben Schildwächter | 80 | 124 (+30 mit „Zäh“) | 54–73 |
| Leben Schwertwächter | 70 | 108,5 | |
| Schaden je Hieb Schildwächter | 14,3 | 17,2 | 11–14 |
| Schaden je Hieb Schwertwächter | 19,1 | 22,3 (+24 % mit „Scharfe Klinge“) | |
| Rüstung / Härte | 18 / 8 | 18 / 8 | 19 / 9,5 |
| weniger Schaden | 20 % / 15 % | ebenso, Schild bis 35 % | – |

Schaden vor der Rüstung des Gegners, eigene Boni eingerechnet. Recruits gibt jedem Rekruten eine zufällige Stärke, darum schwanken Prätorianer; bei den
Leibwächtern wird der Zufall entfernt. Kämpfe allein gegen mehrere Prätorianer, je ein Durchgang:

| Gegner | Schildwächter Rang 1 | Schwertwächter Rang 1 | | Rang 12 mit Punkten, Gegner | Schild | Schwert |
|---|---|---|---|---|---|---|
| 1 | gewonnen, 80/80 | gewonnen, 70/70 | | 3 | gewonnen, 154/154 | gewonnen, 66/108 |
| 2 | gewonnen, 27/80 | gewonnen, 44/70 | | 5 | gewonnen, 86/154 | gewonnen, 36/108 |

## Ränge und Eigenschaften
- Erfahrung = Ruhm-Wert des Gegners (`SkillService.worth`): voll für eigene Siege, halb für Siege anderer im Umkreis von 32 Blöcken (Spieler
  oder der andere Wächter), beim Pferd voll für Siege aus dem Sattel. Rang n→n+1 kostet 40·n, höchster Rang 12 bei 2.640.
- Je Rang ein Punkt (12 Punkte, 15–19 mögliche Ränge), +4 / +3,5 / +1 Leben, Wächter +2 % Schaden. Neue Ausrüstung bei Rang 5 und 9.
- Immer dabei: Der Schildwächter fängt neben dir (7 Blöcke) 10 % jedes Schlags ab. Beide greifen an, wer dich angreift und wen du angreifst,
  schlagen mit 30 % Chance einen abwehrenden Schild beiseite und stehen nie untätig vor dem Feind. Beide werfen 4 Pila je Kampf.
- **Zu Pferd (Finn 22.12. 21:41):** Steigt der Spieler auf ein Pferd, sitzen beide auf eigenen Pferden auf (Schabracke in der gewählten Farbe, `mount` im
  JSON), reiten links und rechts eine Pferdelänge hinter ihm (`EscortGoal`) und kämpfen aus dem Sattel (`RiderGoal`). Steigt er ab, steigen sie ab, und die
  Pferde werden weggeführt. Ein gefallenes Pferd ist nach einer Minute ersetzt.

| Schildwächter | | Schwertwächter | | Pferd | |
|---|---|---|---|---|---|
| Schützender Schild ×3 | je +7 % abgefangen | Scharfe Klinge ×3 | je +8 % Schaden | Flink ×3 | je +5 % Tempo |
| Zäh ×3 | je +10 Leben | Leichtfüßig ×2 | je +6 % Tempo | Starkes Herz ×3 | je +8 Leben |
| Eisern ×3 | je −5 % Schaden | Tödlicher Stoß ×3 | je 8 % Chance auf doppelten Schaden | Sprungkraft ×2 | je +12 % |
| Herausforderung (Rang 3) | zieht alle 10 s Feinde in 9 Blöcken auf sich | Mehr Pila ×2 | je +2 | Dickes Fell ×3 | je +2 Rüstung |
| Ausdauer ×2 (Rang 4) | je 1 Leben alle 3 s | Wache Augen (Rang 3) | Angreifer in 24 Blöcken leuchten | Niederreiten ×3 (Rang 3) | je 3 Schaden im Galopp |
| Vor den Kaiser! (Rang 6) | unter 30 % Leben: springt vor dich, 5 s −40 % für beide, alle 2 min | Gnadenstoß ×2 (Rang 4) | je +15 % unter 35 % Leben | Schlachtross ×3 (Rang 4) | je +5 % Schaden im Sattel |
| Gutes Heilfleisch ×2 | je −25 % Erholungszeit | Rache (Rang 6) | unter 40 % Leben: 8 s schneller und härter, jede Minute | Gutes Heilfleisch ×2 | je −25 % |
| | | Gutes Heilfleisch ×2 | je −25 % | | |

## Verwundung
Ein tödlicher Treffer lässt 1 Leben übrig; danach verschwindet der Begleiter vom Feld und erholt sich im nächsten eigenen Feldlager oder in der Stadt:
Wächter 8 min, Pferd 4 min, ohne Lager und Stadt doppelt so lange. Er ist dort zu sehen (im Feldlager in einem Zeltbett, unverwundbar, ab 60 %
steht er auf). Gesunde Wächter kommen von selbst zurück, das Pferd wartet auf den Pfiff.

## Technik
- Paket `retinue/`: `RetinueState` (SavedData; der Begleiter lebt im Zustand, `body` ist ein Schnappschuss der Entität), `RetinueService`,
  `RetinueCombat` (Ereignisse), `RetinueNetwork`, `RetinueRules` (rein, Unit-Test), `client/RetinueScreen`. Siehe ADR-0009.
- `Companion.generation` steht auch auf der Entität (`rebuildrome_retinue`). Kopien aus nicht geladenen Chunks haben eine alte Nummer und werden
  beim Laden verworfen (`onJoin`). So kann man immer rufen, ohne Chunks zu laden, und nichts verdoppelt sich.
- Daten: `data/rebuildrome/rebuildrome/retinue/*.json` (Preis, Stufe, Leben, Ausrüstung je Rang mit `{dye}`/`{hex}`, Eigenschaften).
- Fremde Reiter steigen nicht auf das eigene Pferd (`onMount`). Beim Teleportieren eines Spielers nimmt Recruits folgende Rekruten selbst mit.
- Tests: `RetinueRulesTest`; GameTests `RetinueGameTests` (5). Autotest: `scene retinue <Erfahrung> [Farbe]`, `scene retinue_camp <Erfahrung>`,
  `retinue <Befehl>`, `retinuehover <wer>/<was>`, `ride [off]`, `settings`. Befehl `/rebuildrome retinue <Erfahrung>`.
