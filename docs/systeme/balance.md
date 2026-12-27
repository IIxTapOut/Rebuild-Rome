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
| Karawane zur Stadt | 4 + 2 × Stufe, dazu 10 fürs Geleiten |
| Tribut | 10 × Stufe je Provinz und Tag (bis 22.12.: 3) |
| Überfall abgewehrt / Heer geschlagen | 8 je Angreifer (bis 22.12.: 2) |
| Eroberung | Stadtkasse 260 / 540 / 940 / 1.460 / 2.100 (Stufe 1–5), dazu Waren des Volkes in den Staatsspeicher |
| Gefallener Soldat | 1–7, Elite bis 13 |
| Münzschmiede | 32 (Vicus) … 112 (Caput Imperii) am Tag, eine Eisenhütte liefert dafür genau genug Gold |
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

## Wirtschaft: Betriebe, Markt und Krieg
Finn (23.12. 00:03): Krieg soll reich machen, wie Cäsar in Gallien. Rechnung mit `tools/economy.py` und `CityMarketRulesTest`, noch nicht im Spiel erprobt.

| Eroberte Stadt | Kasse | volle Legion der eigenen Stufe | Kasse ÷ Legion |
|---|---|---|---|
| Stufe 1 | 260 | 48 | 5,4 |
| Stufe 2 | 540 | 156 | 3,5 |
| Stufe 3 | 940 | 342 | 2,7 |
| Stufe 4 | 1.460 | 513 | 2,8 |
| Stufe 5 | 2.100 | 915 | 2,3 |

| Material am Marktplatz | Denare |
|---|---|
| Pantheon | 330 |
| Triumphbogen | 300 |
| Circus | 270 |
| Forum, Markthalle | je 230 |
| Amphitheater | 230 |
| Thermen | 190 |
| Basilika | 150 |
| Theater | 150 |
| Tempel | 120 |
| Domus Stufe 1 | 45 |

- Eine Stadt der Stufe 3 bezahlt damit Forum, Basilika, Tempel, Thermen und Theater auf einmal.
- **Betriebe** liefern Ware, keine Denare. Der Tageswert zu Marktpreisen in einem Vicus: Steinbruch 26, Ziegelei 30, Sandgrube 32, Forsthof 44,
  Marmorbruch 51, Eisenhütte 263 (Eisen und Gold), zusammen 446. Zu Geld wird davon nur, was Münze und fremde Händler am Tag abnehmen.
- **Friedliche Einnahmen** (geschätzt): 60–100 Denare am Tag im Vicus, rund 380 in der Hauptstadt mit Münze, Handel und Provinzen. Eine Eroberung
  bringt drei bis sechs solcher Tage auf einmal, danach zahlt die Provinz jeden Tag.
- Ware vom eigenen Markt zu fremden Händlern zu tragen bringt am Tag weniger als die Hälfte einer Eroberung (Test).
- Teures für reiche Feldherren: Diamanten 24, Netheritplatten 150, Totem 220, goldener Zauberapfel 260.

## Tempo
Finn (22.12. 20:27–20:31): nichts soll ein Grind sein; 30 Punkte nach 2,5–3 Stunden, 60 nach etwa 5, der höchste Titel nach etwa 10; ein Leibwächter
kostet keine 5 Stunden. Annahme für eine Stunde gewöhnliches Spiel (**geschätzt**, nach dem Probespiel prüfen): 25 Monster zu 6, 10 Soldaten zu 13,
10 Siege der eigenen Soldaten (30 %), ein bis zwei Aufträge, Bauten oder Lager → rund 400 Ruhm.

| Ziel | Ruhm | Stunden |
|---|---|---|
| Weg wählen (30 Punkte) | 990 | 2,5 |
| 60 Punkte | 2.190 | 5,5 |
| Imperator (110 Punkte) | 4.190 | 10,5 |
| alles im Baum und ein Weg (181 Punkte) | 7.030 | 17,5 |
| Waffen-Meisterschaft Rang 10 | 1.650 Übung, etwa 180 Gegner | 5 |
| Leibwächter und Pferd Rang 12 | 2.640 Erfahrung | 10 |
| Schildwächter (200 Denare, ab Oppidum) | – | etwa 1 |
| Schwertwächter (400 Denare, ab Municipium) | – | 1–1,5 |

| Ruhm je Gegner (gemessen, `[Worth]`, ohne Rüstung) | |
|---|---|
| Spinne 4 · Skelett 5 · Zombie 6 · Creeper 7 · Hexe, Ghast, Shulker 9 · Endermann 12 · Piglin-Barbar 13 · Verwüster 25 · Großer Wächter 40 · Wither, Warden, Drache 150 | |
| leichte Fußsoldaten 9–12 · Reiter 14–16 · Offiziere 17–20 · Elite 23–33 | Rüstung bringt je 3 Punkte etwa 1 dazu |

- **Stadtstufen** brauchen weniger (Bürger / Gebäude / Ansehen): Municipium 15/10/–, Colonia 25/16/8, Urbs 40/24/25, Caput Imperii 60/34/50
  (vorher 18/12, 32/20/10, 55/30/30, 90/45/60).
- **Truppen früher (Finn, 24.12. 21:57):** Alle römischen Einheiten und beide Leibwächter kommen eine Stadtstufe früher, die Prätorianer drei: Finn will sie „relativ früh“ als Leibgarde, nicht erst als Imperator.
  Vicus: Veles, Hastatus, Auxiliar, Sagittarius. Oppidum: Princeps, Eques, Centurio, Schildwächter. Municipium: Triarius, Aquilifer, **Prätorianer** (Kaserne Stufe 2), Schwertwächter. Colonia: Eques Singularis.
  Gebremst werden sie nur noch vom Preis (45 Denare, 10 Eisen, 4 Gold) und vom Platz (14 Mann im Municipium). Preise und Werte sind unverändert.
- **Aufträge** zahlen ein Drittel mehr (Lieferung 2 × Warenwert + 4), Geleit 15 statt 10.
- **Taten** brauchen 25–60 % weniger, Eroberungen, Triumphe und Bündnisse haben zwei statt drei Ränge.
- Alles hat einen Faktor im Einstellungsmenü (`Pace`, `RRConfig`).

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

**Nachgemessen am 24.12.** mit den neuen Werten der Völker (`-PplayerBalance=hastati,praetoriani,…`): Am Spieler hat sich nichts verschoben.

| So viele auf einmal schafft er (24.12.) | Diamant IV/V | Netherit IV/V | Netherit IV/V + 60 Punkte | fünf Legenden | fünf Legenden + 60 Punkte |
|---|---|---|---|---|---|
| Hastati | 4 | 4 | 12 und mehr | 12 und mehr | 12 und mehr |
| Gallische Krieger | 3 | 4 | 12 und mehr | 12 und mehr | 12 und mehr |
| Hopliten | 1 | 2 | 12 und mehr | 12 und mehr | 12 und mehr |
| Equites | 2 | 2 | 10–12 | 12 und mehr | 12 und mehr |
| Prätorianer | 1 | 1 | 6–8 | 6 | 12 und mehr |

**Legenden mit vollen Fähigkeiten (25.12.):** `-PplayerBalance=praetoriani -PplayerKits=legends`, jetzt bis 20 Gegner auf einmal. Übrige Leben von 38, in Klammern Siege von 3.

| Prätorianer auf einmal | 8 | 10 | 12 | 16 | 20 |
|---|---|---|---|---|---|
| fünf Legenden + 60 Punkte, vorher | 38 (3) | 38 (3) | 38 (3) | 38 (3) | 36 (3) |
| fünf Legenden + 60 Punkte, jetzt | 31 (3) | 29 (3) | 30 (3) | 15 (2) | – (0) |
| Netherit IV/V + Schild + 60 Punkte | 13 (3) | – (0) | | | |
| Gladiator mit 90 Punkten, Netherit | 25 (3) | 12 (3) | 10 (3) | 4 (1) | |

Nacheinander ausgetauscht (`-PplayerKits=part`) zeigte sich: Es lag am Gladius des Romulus. In der Menge fiel alle drei Sekunden jemand, und jeder gab 3 Leben zurück, mehr als alle zusammen
schlagen konnten. Jetzt heilt er höchstens alle 5 Sekunden und hat 1 Schaden weniger. Ohne Fähigkeiten schafft man mit fünf Legenden weiter 12 Hastati oder 6 Prätorianer.

- Schwere römische Rüstung liegt wie gewünscht auf Diamant-Niveau, unverzaubert.
- Die Fähigkeiten waren zuerst viel zu stark: Mit 60 Punkten blieb der Spieler gegen 12 Prätorianer unverletzt. Grund: Rüstung und
  die halbe Sekunde Unverwundbarkeit nach jedem Treffer lassen nur etwa 2 Lebenspunkte je Sekunde durch, Lebensraub gab mehr
  zurück. Deshalb die Grenze beim Lebensraub.

## Völker gegeneinander
**Ziel (Finn, 24.12. 11:53):** Locker spielbar. Die Gegner bleiben Gegner, in die man etwas Kraft stecken muss, aber Roms Truppen sind ein gutes Stück stärker (besser ausgebildet, besser
ausgerüstet), nicht doppelt so stark. Untereinander sind die Völker ähnlich stark, jedes mit eigenem Schwerpunkt (Finn, 23.12. 14:58).

Gemessen am 24.12. mittags mit `RR_ARGS="-PgreatBalance=<Stufe> -PbalanceRuns=<Kämpfe> [-PgreatMen=<Römer> -PgreatFoeMen=<Gegner>] [-PgreatFoes=…]" tools/gametests.sh BattleLoadTests`
(Zeilen `[Great]`): Aufgebote wie aus einer Stadt dieser Stufe, **bis zur Entscheidung**. Davor, wie viele Männer im Schnitt übrig sind (Rom : Gegner), in Klammern Siege von Kämpfen.

| Rom gegen | 36 : 36, Stufe 3 | 36 : 36, Stufe 5 mit Elite und Elefanten |
|---|---|---|
| Griechen | 16,8 : 1,8 (4 von 4) | 17,5 : 1,8 (4 von 4) |
| Gallier | 18,3 : 2,0 (4 von 4) | 7,4 : 3,2 (4 von 5) |
| Germanen | 19,8 : 1,8 (4 von 4) | 16,2 : 2,0 (6 von 6) |
| Thraker/Daker | 11,0 : 3,8 (3 von 4) | 12,2 : 2,6 (4 von 5) |
| Skythen | 14,5 : 2,0 (4 von 4) | 18,5 : 2,0 (4 von 4) |
| Illyrer | 15,3 : 2,0 (4 von 4) | 22,5 : 2,0 (4 von 4) |
| Karthager | 17,8 : 2,0 (4 von 4) | 10,5 : 1,8 (6 von 6) |
| Ägypter | 10,8 : 1,8 (4 von 4) | 11,4 : 2,0 (5 von 5) |
| **zusammen** | **31 von 32** | **37 von 39** |

**Gegen eine Übermacht** (Stufe 3, Gallier und Griechen): 30 gegen 33 gewinnt Rom 9 von 10 Kämpfen, 30 gegen 38 verliert Rom alle acht Kämpfe. Der Vorsprung liegt also grob zwischen einem Zehntel und einem Viertel mehr
Gegnern. Wer schlecht führt oder zu wenig Männer mitbringt, verliert weiterhin.

**Seit die Truppen eine Stufe früher kommen** (24.12. abends, Finns Wunsch), stehen auf Stufe 3 auch Triarier und Prätorianer in Roms Aufgebot. Nachgemessen am 25.12., je 3 Kämpfe 36 : 36: Rom gewinnt alle,
gegen sieben Völker bleiben ihm 23 bis 25 Mann (vorher 11 bis 20). Das ist mehr als „ein gutes Stück stärker“. Wer es knapper will, dreht am Leben der Römer (`cultures/roman.json`). In der Stadt bremst weiter der Preis:
Ein Aufgebot mit so vielen Prätorianern muss man sich erst leisten.

- Eingestellt am 24.12.: Rom +7 % Leben, Germanen −5 %, Karthager −8 % (Heilige Schar −13 %), Gallier −5 % (Soldurii −9 %), Daker und Ägypter −3 %. Bis dahin gewann Rom bei gleicher Zahl 84 %
  (Stufe 3) und 66 % (Stufe 5).
- Vergleichsmaß: Rom gegen Rom, 36 : 36. Dem Sieger bleiben 4–14 Mann, im Schnitt 9. Kleine Vorteile schaukeln sich auf: Ein Vorsprung von 15 Mann heißt nicht „doppelt so stark“.
- Kleine Dorfkämpfe (12 : 12) sind seit der Änderung nicht neu gemessen; davor gewann Rom dort 69–77 %.
- Die ältere Messung (`-PtacticsBalance=army3|army5`, jedes Volk gegen jedes, Abbruch nach 75 s) taugt für den Vergleich der Völker untereinander: Am 24.12. lagen sie auf Stufe 3
  zwischen −2,5 (Ägypter, danach gestärkt) und +1,9 Mann (Germanen, danach etwas geschwächt). Für Rom ist sie irreführend, weil viele Kämpfe beim Abbruch noch offen sind.
- **Zenturio:** stützt nur noch Angeschlagene (unter 60 % Leben), höchstens sieben. Vorher galten die 20 % für jeden in 12 Blöcken, in großen Schlachten also für das ganze Heer.
  **Adler:** die 14 nächsten Männer. **Elefant:** Rüssel 21 (vorher 24), daneben 10 (vorher 13), Leben wie bisher 260: drei Tiere entschieden sonst jede Schlacht allein.

- Eingestellt wird über `minecraft:generic.max_health` je Einheit in `cultures/<volk>.json`. 3 % mehr Leben verschieben die Siegquote in kleinen Kämpfen grob um 10 Punkte.
- **Phalanx:** Von vorn hält sie 38 % Nahkampfschaden ab (bis 23.12.: 25 %, danach 32 %), dafür haben Hopliten etwas weniger Leben. Sonst verlor sie frontal jeden zweiten Kampf gegen zehn Krieger.
- **Kampfrausch** (Gallier, Germanen) greift bei Kriegern erst unter 35 % Leben, bei der Elite unter 50 %.

## Tagessold (Stipendium, 25.12.)
Jeden Morgen bekommt jeder Soldat ein Zwanzigstel dessen, was seine Anwerbung kostet (`StipendRules.SHARE`), nach der Münzschmiede und mit dem Preisregler.

| Volle Legion | Mann | Sold am Tag | Anteil an den Einnahmen (geschätzt) |
|---|---|---|---|
| Oppidum | 8 | 2 | 3 % |
| Municipium | 14 | 8 | 8 % |
| Colonia | 24 | 17 | 9 % |
| Urbs | 34 | 26 | 10 % |
| Caput Imperii | 57 | 46 | 12 % |

- **Woher:** erst aus dem Staatsspeicher, der Rest aus der Tasche des Stadtgründers. Ganz oder gar nicht: Reicht es nicht, bleibt alles liegen.
- **Kein Geld:** Der erste Tag ist verziehen. Ab dem zweiten schlagen die Soldaten 10 % schwächer zu, bis wieder gezahlt wird. Niemand läuft davon, Schulden gibt es nicht.
- **Wer zählt:** Soldaten in geladenem Land, solange jemand aus der Stadt online ist. Leibwächter bekommen keinen Sold.
- **Abschalten:** Einstellungen → „Tagessold“ (`army.dailyPay`). Anzeige: Rekrutierungstafel → Legion. Code: `military/recruit/Stipendium`, Tests `StipendRulesTest`,
  `recruitment_board_recruits_and_pays`.

## Offen
- Die Spielerseite ist gerechnet, nicht über viele Tage gespielt.
