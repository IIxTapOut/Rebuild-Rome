# Gesamt-Balance

Stand 22.12.2026. Hier stehen die Zahlen, die zusammenpassen müssen, und wie sie gemessen wurden. Wer eine davon ändert,
misst danach neu.

## Messen
| Was | Befehl | Log |
|---|---|---|
| KI-Welt: zehn Reiche über viele Tage, ohne Spieler, sechs Welten im Mittel | `./gradlew runGameTestServer -PworldBalance=200` | `[World]` |
| Schlachten Einheit gegen Einheit | `./gradlew runGameTestServer -PtacticsBalance[=filter]` | siehe `taktiken.md`, `reiterei.md` |

Die Welt-Messung lässt dieselben Klassen laufen wie das Spiel (Wachstum, Kriege, Feldzüge, Eroberungen). Heere werden dabei
nur gerechnet, nicht in echt ausgefochten; Handel und Karawanen (+0,3 Wohlstand je Ankunft) sind nicht dabei.

## KI-Welt
| Tag | Dorfstufe im Mittel | Reiche übrig (von 10) | größtes Reich | Kriege seit Beginn | Heere | eroberte Orte |
|---|---|---|---|---|---|---|
| 10 | 2,0 (vorher 3,0) | 9,8 | 1,2 Orte | 1,7 | 2 | 0,2 |
| 25 | 3,0 (vorher 4,7) | 9,0 | 1,8 | 5 | 9 | 1,0 |
| 50 | 3,9 (vorher 5,0) | 8,5 | 2,2 | 10 | 16 | 1,8 |
| 100 | 4,9 | 7,5 | 2,7 | 18 | 35 | 2,8 |
| 200 | 5,0 | 6,5 | 3,0 | 31 | 58 | 3,8 |

- **Wachstum:** 4 / 8 / 16 / 32 Tage je Stufe (vorher 2/4/7/11). Vorher waren alle Dörfer nach 24 Tagen Großstädte und
  schickten 21 Mann gegen eine Stadt, die selbst erst 8–14 Soldaten haben darf.
- **Verwüstet** (`WarRules.RAVAGED_DAYS` = 16 Tage nach einer Niederlage daheim): Nur ein verwüsteter Ort kann erobert werden
  (35 % + 10 % je Stufe Vorsprung). Vorher hing das am Wohlstand; der ist bei Stufe 5 immer 0, bei allen anderen fast nie.
  Es fielen also nur Großstädte, und die schon nach der ersten verlorenen Schlacht.
- **Garnison:** Gefallene werden ersetzt, ein Viertel der Sollstärke pro Tag (`MusterRules`), aber nicht, solange ein
  feindliches Heer stürmt oder ein Spieler, der im Krieg mit dem Ort ist, in der Nähe steht. Vorher kamen neue Männer erst
  beim nächsten Wachstum, bei Stufe 5 also nie.

## Geld
| Quelle | Denare |
|---|---|
| Markt | je Angebot 2 + 2 × Stufe Geschäfte am Tag (4 … 12). Alles verkauft, was Griechen kaufen: 64 (Stufe 1) … 192 (Stufe 5) |
| Lieferauftrag | etwa 12–48, Räuberlager 30–50, Geleit 15 |
| Karawane zur Kolonie | 4 + 2 × Stufe, dazu 10 fürs Geleiten |
| Tribut | 3 × Stufe je Provinz und Tag |
| Überfall abgewehrt / Heer geschlagen | 2 je Angreifer |
| Prägen | 1 Eisenbarren + 1 Goldnugget → **2** (vorher 4) |

Prägen bringt jetzt weniger als Eisen zu verkaufen (2,5–3 je Barren) und ist damit der Notnagel, nicht die Geldquelle. Vorher
ließ sich mit gekauftem Metall sogar Gewinn prägen. `MarketRulesTest` prüft das an den echten Preislisten, auch zum besten
Preis (eigene Provinz mit allen Handelsbauten).
Zwischen zwei Völkern darf man weiter am Preisunterschied verdienen (Eisen von den Galliern zu den Germanen), der Tagesvorrat
begrenzt es.

| Volle Legion | Mann | Preis (gemischt, mit Rabatt) |
|---|---|---|
| Oppidum | 8 | 48 |
| Municipium | 14 | 156 |
| Colonia | 24 | 342 |
| Urbs | 34 | 513 |
| Caput Imperii | 57 | 915 |

Schätzung, nicht gemessen: Wer nebenbei ein Viertel des Marktes bedient und jeden zweiten Tag einen Auftrag erledigt, nimmt
anfangs rund 30 und später 100–150 Denare am Tag ein. Eine verlorene Legion kostet damit zwei bis sieben Tage Einnahmen.

## Heere im Vergleich
| Dorfstufe | Garnison (zu Fuß + Reiter) | Überfall | Feldzug |
|---|---|---|---|
| 1 | 4 + 0 | 5 | 9 |
| 2 | 6 + 1 | 7 | 12 |
| 3 | 8 + 2 | 9 | 15 |
| 4 | 10 + 3 | 11 | 18 |
| 5 | 12 + 4 | 12 | 21 |

## Spieler gegen Soldaten
`./gradlew runGameTestServer -PplayerBalance[=roman]`, Log `[Duel]`. Der Testspieler ist ein einfacher Kämpfer: Er geht auf den nächsten
Feind zu, schlägt, sobald die Waffe bereit ist, und jeder zweite Hieb ist kritisch. Kein Ausweichen, keine Tränke, kein Bogen,
satt, Schwierigkeit Normal. Je 3 Kämpfe. Ein geübter Spieler schneidet besser ab, auf „Schwer“ schlagen Soldaten 50 % härter zu.

| Siege von 3 (22.12.) | Eisen | Eisen + Schild | Diamant | Segmentata + Gladius | Diamant IV/V | Netherit IV/V |
|---|---|---|---|---|---|---|
| Bogenschützen, Schleuderer | 3 | 3 | 3 | 3 | 3 | 3 |
| Gallischer Krieger | 1 | 2 | 2 | 2 | 3 | 3 |
| Hastatus | 0 | 3 | 2 | 2 | 3 | 3 |
| Hoplit | 0 | 3 | 0 | 0 | 3 | 3 |
| Triarier | 0 | 2 | 0 | 0 | 3 | 3 |
| Equites | 0 | 1 | 2 | 2 | 3 | 3 |
| Reiterbogenschütze | 0 | 0 | 0 | 0 | 3 (vorher 0) | 3 (vorher 0) |
| Centurio | 0 | 1 | 0 | 0 | 3 | 3 |
| Prätorianer | 0 | 0 | 0 | 0 | 2 | 2 |
| Panzerreiter (Elite) | 0 | 0 | 0 | 0 | 2 | 3 |

| So viele auf einmal schafft er | Diamant | Diamant IV/V | Netherit IV/V | Diamant + 20 Punkte | Netherit IV/V + 60 Punkte |
|---|---|---|---|---|---|
| Hastati | 1–2 | 4 | 4–6 | 3 | 12 und mehr |
| Prätorianer | 0 | 1 | 1–2 | 0 | 8 |

- Schwere römische Rüstung liegt wie gewünscht auf Diamant-Niveau, unverzaubert.
- Die Fähigkeiten waren zuerst viel zu stark: Mit 60 Punkten blieb der Spieler gegen 12 Prätorianer unverletzt. Grund: Rüstung und
  die halbe Sekunde Unverwundbarkeit nach jedem Treffer lassen nur etwa 2 Lebenspunkte je Sekunde durch, Lebensraub gab mehr
  zurück. Deshalb die Grenze beim Lebensraub.

## Völker gegeneinander
`-PtacticsBalance=army3` bzw. `army5`: jedes Volk gegen jedes, 12 Mann, wie ein Dorf dieser Stufe sie stellt, je 4 Kämpfe.
Gewonnene Kämpfe auf Dorfstufe 3 (von 24):

| | Rom | Thraker | Gallier | Germanen | Illyrer | Griechen | Skythen |
|---|---|---|---|---|---|---|---|
| nach der Anpassung | 23 | 15 | 14 | 12 | 11 | 6 → danach gestärkt | 3 → danach gestärkt: 11 |

Vorher verloren die Gallier jeden Kampf mit 0 Überlebenden, jetzt schlagen sie Griechen und Illyrer. Rom gewinnt weiter fast immer,
aber es bleiben im Mittel 5 statt 7 von 12 Mann übrig. Das ist gewollt: Nur der Spieler führt Römer, und er bezahlt sie.
Nach der Stärkung der Griechen wurden nur ihre Kämpfe gegen die Skythen neu gemessen (5:1).

## Offen
- Es gibt keinen laufenden Sold. Spät im Spiel fehlt damit eine dauerhafte Ausgabe; möglich wäre ein kleiner Tagessold.
- Die Spielerseite ist gerechnet, nicht über viele Tage gespielt.
