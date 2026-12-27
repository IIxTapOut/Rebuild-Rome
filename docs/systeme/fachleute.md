# Fachleute

Baustein 3 aus `../konzept/rom-und-reich.md`. Finn (25.12.): keine einfachen Soldaten in Rom anwerben, dafür Leute, die etwas können. Code: `rome/experts/` (Regeln in `ExpertRules`), Menü `client/ExpertScreen`.

## Anwerben
- In jeder Schenke Roms (`orte.md`) suchen immer drei Leute Arbeit, alle drei Tage neue. Sie sitzen auch wirklich dort und lassen sich ansprechen. `/rom fachleute` zeigt die eigenen von überall.
- Jeder hat 1 bis 3 Sterne, eine Eigenart (sparsam, stolz, lernbegierig, bequem, treu) und einen Tageslohn (2, 4 oder 7 Denare, mal Eigenart und Preisregler). Fünf Tage zahlt man im Voraus. Mit jedem Amt kommen bessere.
- **Plätze:** einer, mit jedem Amt einer mehr, ohne Senat zählt die Stadtstufe. Von jedem Beruf nur einer.
- Der Lohn kommt morgens aus dem Staatsspeicher der Stadt, sonst aus dem Beutel. Ohne Lohn arbeitet er nicht und geht nach dem dritten Tag (treue nach dem siebten).
- Nach 10 und 20 Tagen Arbeit steigt er einen Stern auf. In der eigenen Stadt steht er tagsüber beim Rathaus.

## Was sie bringen (1 / 2 / 3 Sterne)
| Beruf | Wirkung in allen Städten des Spielers |
|---|---|
| Centurio | Soldaten lernen täglich 4 / 7 / 11 Erfahrung (nie bis zur Beförderung), neue beginnen mit 8 / 20 / 40 |
| Feldarzt | Soldaten heilen 40 / 80 / 140 % schneller, verwundete Leibwächter kommen 20 / 35 / 50 % früher zurück |
| Baumeister | Bautrupps lernen täglich dazu (bis 50 % schneller), jedes Gebäude braucht 8 / 16 / 25 % weniger Material |
| Verwalter | Rohstoffgebäude liefern 8 / 16 / 25 % mehr, der Sold kostet 5 / 10 / 15 % weniger |
| Spion | meldet angekündigte Überfälle und geht auf Reisen |

## Der Spion unterwegs
Ziele sind bis zu sieben fremde Städte, die unfreundlichsten und nächsten zuerst.

| Auftrag | Dauer, Preis | Gelingt | Folge |
|---|---|---|---|
| Ausspähen | 1 Tag, 3 | immer | Bericht wie von einem Späher (`spaeher.md`), ohne Risiko |
| Brand legen | 2 Tage, 10 | 60 / 75 / 90 % | gilt als Niederlage daheim, zwei Tage keine neuen Soldaten, geplante Überfälle fallen aus, Wohlstand −35 % |
| Zwietracht | 2 Tage, 14 | 60 / 75 / 90 % | Verhältnis zum nächsten anderen Volk −30, unter −50 bricht Krieg aus |

Misslingt es, wird er in 70 / 55 / 40 % der Fälle erkannt: Ruf dort −15, und er versteckt sich drei Tage. Unterwegs warnt er nicht.

## Einstellungen
`rome.experts` (Einstellungen → „Rom und Senat …“ → „Fachleute“).

## Tests
Unit `ExpertRulesTest`, GameTests `PlaceGameTests` (Anwerben, Lohn, Weggehen, Spion, Speichern) und `LifeGameTests` (er steht in der eigenen Stadt). Konsole: `rome expert [hire|fire|send] …`.
