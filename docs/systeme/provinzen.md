# Provinzen regieren

Baustein 4 aus `../konzept/rom-und-reich.md`: Eine eroberte Stadt zahlt nicht mehr nur Tribut, sie will regiert werden. Code: `diplomacy/province/` (Regeln ohne Minecraft in `ProvinceRules`), Menü `client/ProvinceScreen`.

## Hinkommen
`/rom provinzen`, Knopf im Kalender oder die Zeile „Provinzen“ in der Schreibstube. Mit dem Mausrad blättert man durch die Städte. Wie man eine Stadt erobert: `reich-diplomatie-krieg.md`.

## Unruhe und Treue
- **Unruhe** (0–100) bewegt sich jeden Tag ein Sechstel auf den Wert zu, der sich aus Steuern, Soldaten, Statthalter, Bauten, Entfernung und Kriegen ergibt. Fährt man mit der Maus darüber, steht jede Ursache mit ihrer Zahl da. Eine frisch
  eroberte Stadt beginnt bei 45, ab 70 kommt eine Warnung, ab 85 kann sie sich jeden Tag erheben. Soldaten und ein Kastell können den Aufstand niederschlagen.
- **Aufstand:** Die Stadt gehört wieder ihrem alten Volk und ist mit dir im Krieg. Der Statthalter kommt verärgert zurück, das Ansehen sinkt etwas.
- **Treue** wächst in ruhigen Zeiten, schneller mit römischen Bauten. Bei 100 werden die Leute **römische Bürger**: viel ruhiger, 25 % mehr Einnahmen und je 6 Stimmen im Senat (höchstens drei Städte). Das bleibt so.
- Wer mit sechs eigenen Soldaten durch eine unruhige Stadt reitet, löst die Aufgabe „selbst hinreiten“ aus dem Ereignis Aufruhr.

## Was man bestimmt
| Steuern | Einnahmen | Unruhe |
|---|---|---|
| milde | halb | −12 |
| üblich | 10 Denare je Stadtstufe | +6 |
| hart | +70 % | +42 |

| Soldaten | Kosten am Tag | Unruhe | Wachen in der Stadt |
|---|---|---|---|
| keine | 0 | 0 | wie bisher |
| Kohorte | 4 | −14 | +30 % |
| Legion | 9 | −27 | +70 % |

- **Statthalter** (ab Quästor): sechs Senatoren aus `roemer.md`, jeder regiert anders. Varro hält Ordnung, Gallus ist beliebt, Naso gewinnt Treue, Corvus bringt 40 % mehr Geld und Klagen. Er freut sich über das Amt, ist aber nicht in Rom:
  keine Stimme, kein Gespräch. Den **Rivalen** kann man ab dem Ädil fortschicken. Dann stört er keine Wahl, wird aber jedes Mal reicher und stärker. Ohne Statthalter machen die Steuerpächter, was sie wollen (+9).
- **Abgaben** in Münzen (Tribut) oder in Waren des Volks: Die liegen dann im Lager des Handelshauses und sind 15 % mehr wert.
- **Römische Bauten**, bezahlt mit Denaren und Baustoffen aus der eigenen Stadt:

| Bau | Wirkung |
|---|---|
| Straße | Einnahmen +10 %, Unruhe −4, wird wirklich gebaut |
| Tempel | Unruhe −8, Treue |
| Markt | Einnahmen +25 % |
| Thermen | Unruhe −11, Treue |
| Kastell | Unruhe −8, Soldaten 40 % billiger, schlägt Aufstände leichter nieder |

Die Gebäude stehen danach **wirklich** in der Provinz (`ProvinceWorks`): Gesucht wird freier, ebener Boden neben den Häusern, bei Hauptstädten vor der Mauer. Gebaut wird, sobald jemand in der Nähe ist. Findet sich kein Platz, gilt nur die Wirkung.

## Ereignisse
Drei neue in `ereignisse.md`: Aufruhr in der Provinz, Klage gegen den Statthalter (nur Corvus), Gesandte aus einer treuen Provinz.

## Technik
- `ProvinceState` je Stadt (Steuer, Soldaten, Statthalter, Unruhe, Treue, Bauten, altes Reich). `ConquestService.payTribute` ruft einmal am Tag `ProvinceService.onNewDay`. Es zählen nur Reiche, von denen ein Spieler online ist.
- Provinzen aus alten Welten beginnen mit Unruhe 30.
- `FigureService` fragt `ProvinceService.away`, `SenateService.people` zählt `votes` dazu, `Garrison` nimmt `men`.

## Einstellungen
`diplomacy.provinces` (aus: einfacher Tribut wie früher) und `diplomacy.provinceUnrest` (0 bis 2, bei 0 gibt es keine Aufstände). Einstellungen → „Rom und Senat …“.

## Tests
Unit `ProvinceRulesTest`, GameTests `ProvinceGameTests`. Konsole: `conquer [n]`, `rome province [uuid] tax|watch|governor|kind|build …`.
