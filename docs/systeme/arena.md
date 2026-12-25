# Gladiatorenkämpfe im Amphitheater

Finn (22.12.): selbst kämpfen, zuschauen, wetten. Seit der Großwildjagd kämpfen auch Löwen, Bären und Gefangene.

**Ort:** ein fertiges Amphitheater in der eigenen Kolonie. Am Eingang steht der **Lanista**, Rechtsklick öffnet die Spiele.

## Selbst kämpfen
- **Laufbahn aus zwölf Kämpfen**, vom Tiro bis zum Primus Palus. Der nächste Kampf öffnet sich mit dem Sieg im letzten.
- Man kämpft mit der **eigenen Ausrüstung**. **Niemand stirbt:** Wer unterliegt, wird begnadigt und verliert weder Leben noch Gegenstände.
- Lohn: 10 bis 150 Denare, Ruhm und beim ersten Sieg ein Geschenk (Gladiatorenschwert, Dreizack, Helme, Armschutz, Lorbeerkranz). Der letzte Sieg bringt
  die **Rudis**, das Holzschwert der Freiheit: unzerbrechlich und so stark wie ein Diamantschwert.
- Gewonnene Kämpfe lassen sich wiederholen (40 % Preisgeld).
- Danach die **Herausforderung**: Mit jedem Sieg in Folge kommen stärkere Gegner.
- **Gunst des Volkes** (0–100): steigt mit jedem Sieg, bei knappen am meisten, und verdoppelt das Preisgeld im besten Fall. Sie sinkt um 4 am Tag.

| Gegner | Eigenart |
|---|---|
| Tiro | Anfänger ohne Helm und Schild |
| Thraex | Sica, greift um den Schild herum |
| Retiarius | wirft ein Netz: Wen es trifft, der kommt 2,5 Sekunden kaum vom Fleck. Ein Schild hält es auf |
| Murmillo, Secutor | großer Schild, viel Leben |
| Löwe, Bär | schnell mit einem Sprung heran, der Bär zäh und schwer (brauchen Naturalist) |
| Provocator | dazu ein Brustpanzer |
| Primus Palus | der Meister, verwundet schlägt er schneller |

Gladiatoren mit Schild geben sich alle 7 bis 9 Sekunden eine Blöße. Das ist der Moment zum Zuschlagen; ohne diese Lücken dauerte ein Kampf bis zu
eineinhalb Minuten.

**Gemessen** (Testspieler mit Schild, GameTest): In Eisen gewinnt er die ersten zwei bis sieben Kämpfe, in Diamant fast alle, in verzaubertem Netherit auch
den letzten. Ein Kampf dauert 5 bis 15 Sekunden, ein echter Spieler braucht eher das Doppelte. Die ganze Laufbahn bringt rund 1.000 Denare.

## Zuschauen und wetten
- Immer ein **nächstes Paar** mit Namen und Quote. Einsatz 5, 20 oder 50 Denare, oder nur zuschauen.
- Jeder hat gute und schlechte Tage (Leben und Kraft ± 20 %), deshalb gewinnt auch der Außenseiter.
- **Schilde:** Zwischen Gladiatoren entscheidet das Glück, ob ein Schild im Weg ist (50 %, gegen das krumme Schwert des Thraex 28 %, Feld `hook`). Vorher schlugen und deckten sie sich im Gleichtakt, und wer in jedem Tick zuerst
  dran war, verlor vier von fünf Kämpfen.
- Die Quoten kommen aus 60 gemessenen Kämpfen je Paar (`against` in den Gladiatoren-JSONs), 6 % behält der Lanista. Wetten macht Spaß, aber nicht reich.

## Gefangene
Ein Gefangener (`gefangene.md`) kämpft um seine Freiheit, gegen einen etwa gleich starken Gladiator oder ein wildes Tier. Gewinnt er, geht er frei und sein
Volk dankt es dir. Das bringt 5 Gunst.

## Große Spiele
100 Denare, alle drei Tage: drei Kämpfe hintereinander, zuletzt zwei Primi Pali. Dafür +25 Gunst, +25 Ruhm, vier Tage zufriedene Bürger und ein
Eintrag in der Chronik.

## Technik
- `arena/`: `Arena` (findet den Sand in jeder Drehung des Bauplans, Tore, Sitzplätze), `ArenaMatch` (ein Kampf vom Einzug bis zum Jubel), `ArenaService`
  (Lanista, Aufträge, Ereignisse), `ArenaRules` (Quoten, Preisgeld, Gunst), `ArenaState` (je Kolonie gespeichert), Menü `client/ArenaScreen`.
- Kämpfer und Publikum leben nur für den Kampf und werden nie gespeichert. Schaden von außen und nach außen zählt nicht.
- **Neue Gladiatoren:** JSON in `data/rebuildrome/rebuildrome/gladiators/` (Ausrüstung wie jede Einheit, `rating`, `net`, `against`) und Texte
  `rebuildrome.unit.<id>`, `rebuildrome.arena.kind.<id>`. Laufbahn: `arena/career.json`.
- **Nachmessen:** `RR_ARGS=-ParenaBalance=60 tools/gametests.sh ArenaGameTests` (Log `[Arena]`, zwei Minuten). Mit `-ParenaBalance=-60` misst es, was mehr Kraft und mehr Leben bei gleichen Gegnern wert sind (`LudusRules.WORTH`).

**Tests:** Unit `ArenaRulesTest`; `ArenaGameTests`: Amphitheater in zwei Drehungen, Wette, begnadigter Verlierer und die ganze Laufbahn mit einem Testspieler.
Bilder: Konsole `arena build|menu|do …` (`ArenaScenes`).
