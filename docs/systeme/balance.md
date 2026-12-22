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

## Offen
- Roms Legionen sind Mann gegen Mann deutlich überlegen (etwa 7:0 bis 12:0, siehe `taktiken.md`). So gewollt oder zu viel? →
  Finn nach dem Probespiel fragen.
- Es gibt keinen laufenden Sold. Spät im Spiel fehlt damit eine dauerhafte Ausgabe; möglich wäre ein kleiner Tagessold.
- Die Spielerseite ist gerechnet, nicht über viele Tage gespielt.
