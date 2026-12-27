# Gefolge: Leibwache, eigenes Pferd und Elefant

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

## Stall: Pferde und Elefant kaufen
Finn (23.12. 15:01): verschiedene Pferde mit verschiedenen Werten kaufen, teurere sind stärker, das vorhandene System nur erweitern; dazu ein
Elefant als festes Reittier zum Kaufen, mit Rüstung.

Es bleibt bei **einem eigenen Pferd** mit Namen, Rang und Eigenschaften. Neu ist der **Stall** (Knopf „Stall“ auf der Karte im Gefolge und am
Marktplatz): Dort stehen alle gekauften Rassen für immer, und der Sattel lässt sich jederzeit kostenlos wechseln. Harnisch, Name, Rang und gewählte
Fellfarbe je Rasse bleiben. Auch das selbst gezähmte Pferd behält seinen Platz im Stall.

| Rasse | Denare | ab Stadtstufe | Leben | Tempo (Blöcke/s) | Sprung (Blöcke) | Rüstung | von Natur aus | auch bei |
|---|---|---|---|---|---|---|---|---|
| Landpferd | 60 | Vicus | 36 | 11,7 | 3,3 | 0 | heilt 25 % schneller | – |
| Gallisches Schlachtross | 180 | Oppidum | 54 | 11,0 | 2,9 | 3 | Niederreiten 2 Schaden | Galliern |
| Numidischer Renner | 220 | Oppidum | 30 | 14,5 | 4,0 | 0 | – | Karthagern |
| Skythisches Steppenpferd | 300 | Municipium | 42 | 13,2 | 5,3 | 0 | heilt 40 % schneller | Skythen |
| Nisäer | 600 | Colonia | 56 | 14,7 | 5,3 | 4 | Niederreiten 2, 5 % mehr Schaden im Sattel | – |
| Elefant mit Decke | 900 | Colonia | 140 | siehe unten | – | 8 | Rüssel, Trampeln | Karthagern, Ägyptern |
| Bronzerüstung (nach der Decke) | 300 | Colonia | 160 | | – | 12 | | ebenso |
| Prunkrüstung mit Turm (nach Bronze) | 600 | Colonia | 180 | | – | 16 | Rüssel +4 | ebenso |

Dazu kommen Rang (+1 Leben je Rang, Elefant +5) und Eigenschaften. Gekauft wird in der eigenen Stadt mit Marktplatz (Stadtstufe zählt, Rabatte
des Marktes gelten) oder im Dorf des Volks: dort ohne Stadtstufe und 25 % billiger, dazu gilt der übliche Preis nach Vertrag und Bündnis, bei Krieg
gar nicht. Alle Werte stehen in `data/rebuildrome/rebuildrome/mount/*.json` (`MountBreed`).

**Elefant** (`elephas`, eigener Rang und eigene Eigenschaften, Naturalist nötig): Du lenkst, er kämpft. Er trampelt nieder, wer im Weg steht, und
schlägt alle 1,5 s von selbst mit dem Rüssel nach Feinden vor ihm (16 Schaden, Nebenstehende gut die Hälfte; je Rang +2 %). Nahkämpfer, die dich
nicht erreichen, gehen auf das Tier los; feindliche Pferde scheuen. Tödlich getroffen erholt er sich wie das Pferd (6 min). Ein Kriegselefant ohne
Treiber lässt sich nach der Schlacht einfangen und mit N zum eigenen machen. Die Decke trägt deine Farbe und einen Adler.
**Taste N** ruft das Tier, das du zuletzt geritten hast, schleichend das andere. Eigenschaften: Flink, Starkes Herz (je +25 Leben), Dickes Fell,
Rüsselschlag (je +3), Wucht (je +2 beim Trampeln), Schrecken (je 1 s gelähmt), Gutes Heilfleisch.

## Anwerben
In Welten mit Rom trifft man die beiden Leibwächter dort und muss sie überzeugen: `leibwache.md`. Die folgende Tabelle gilt nur ohne Rom (Stadtstufen gelten immer).

| | Stadtstufe | Preis |
|---|---|---|
| Schildwächter (`custos_scuti`) | Oppidum | 200 Denare, 16 Gold, 4 Diamanten, 24 Eisen |
| Schwertwächter (`custos_gladii`) | Municipium | 400 Denare, 32 Gold, 8 Diamanten, 32 Eisen |
| Pferd (`equus`) | – | ein gezähmtes Pferd oder eins aus dem Stall |
| Elefant (`elephas`) | Colonia (Kauf) | 900 Denare oder einer aus der Schlacht |

Nur in der eigenen Stadt; bezahlt wird aus den Taschen, dann aus dem Staatsspeicher. Der Einstellwert „Preise“ gilt. Leibwächter zählen nicht zur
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

**Nachgemessen am 24.12.** gegen die besten Männer aller Völker (`RR_ARGS="-PguardBalance=2 [-PguardFilter=scuti_12_]" tools/gametests.sh RetinueGameTests`, Zeilen `[Guard]`, je zwei Kämpfe,
der Wächter allein): So viele schafft er noch sicher.

| Gegner | Schildwächter Rang 1 | Schwertwächter Rang 1 | Schildwächter Rang 12 | Schwertwächter Rang 12 |
|---|---|---|---|---|
| Hastati | 4 | 4 | 8 und mehr | 8 und mehr |
| gallische Krieger | 4 | 4 | 8 und mehr | 6 |
| Prätorianer | 2 | 2 | 4 | 4 |
| Spartiaten, Soldurii, Heilige Schar, Pharaonengarde | 1–2 | 1–2 | 1–3 | 4 |
| Berserker | 3 | 3 | 6 | 5 |
| Rhomphaiai, Ardiaioi, Panzerreiter | 1–2 | 2 | 2–6 | 4–8 |

Der Schildwächter schlägt langsam: Gegen fünf Prätorianer war nach zwei Minuten noch nichts entschieden, er hatte da noch 70 bis 107 von 154 Leben. An der Leibwache wurde deshalb nichts geändert.

**Der Freigelassene** (`rudiarius`, 25.12., gleiche Messung mit `-PguardFilter=rudiarius_`, je zwei Kämpfe): So viele schafft er sicher.

| Gegner | Rang 1 | Rang 12 |
|---|---|---|
| Hastati | 4 | 8 und mehr |
| gallische Krieger | 5 | 8 und mehr |
| Prätorianer | 2 | 5 |
| Spartiaten, Soldurii, Heilige Schar / Pharaonengarde | 2 | 4 / 3 |
| Berserker | 2 | 5 |
| Rhomphaiai / Ardiaioi / Panzerreiter | 2 | 5 / 6 / 8 und mehr |

Im Nahkampf ist er damit der Stärkste der drei. Dafür hat er keine Pila, fängt keine Schläge für den Spieler ab, und man muss ihn erst selbst ausbilden.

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

**Freigelassener** (dritte Karte, erst wenn man einen hat; `gladiatorenschule.md`): Scharfe Klinge ×3, Zäh ×3, Leichtfüßig ×2, Tödlicher Stoß ×3, Herausforderung (Rang 3), Gnadenstoß ×2 (Rang 4), Vor den Kaiser! (Rang 6), Gutes Heilfleisch ×2.
Er beginnt je nach Können mit Rang 1 bis 6.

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
- `Stable` (kaufen, satteln, Aussehen), `ElephantRide` (Rüssel und Trampeln unter dem Spieler), `client/StableScreen`, Decken in acht Farben aus
  `tools/elephant_gear.py`.
- Tests: `RetinueRulesTest`; GameTests `RetinueGameTests` (6), `StableGameTests` (3). Autotest: `scene retinue <Erfahrung> [Farbe]`, `scene retinue_camp <Erfahrung>`,
  `retinue <Befehl>` (`retinue stable`, `retinue buy <Rasse>`), `mountcard 0|1`, `stabletab 0|1`, `press forward 1`, `retinuehover <wer>/<was>`, `ride [off]`, `settings`. Befehl `/rebuildrome retinue <Erfahrung>`.
