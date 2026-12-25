# Gefangene

Finn (22.12.): Lösegeld, Arena, Dienst.

Besiegte Feinde ergeben sich manchmal: etwa jeder siebte Soldat, Elite jeder vierte, Offiziere vier von zehn, und vor dem Spieler selbst öfter als vor seinen
Männern. Der Mann kniet nieder, wird abgeführt und steht dann auf der Rekrutierungstafel unter **Hilfstruppen → Gefangene** (höchstens zehn).

| Was tun? | Wirkung |
|---|---|
| **Lösegeld** | 8 bis 60 Denare je nach Rang, +2 Ruf |
| **Dienst** | kämpft ohne Handgeld mit eigener Ausrüstung in deiner Legion (braucht einen freien Platz) |
| **Arena** | kämpft um seine Freiheit, +5 Gunst des Volkes; siegt er, ist er frei (+6 Ruf), sonst bleibt er und ruht einen Tag |
| **Frei** | +6 Ruf |

**Technik:** `captive/`: `CaptiveRules`, `CaptiveState`, `CaptiveService`. Für Garnison, Heer und Beute zählt der Mann als gefallen; der Kniende ist ein Doppelgänger
für vier Sekunden. **Tests:** Unit `CaptiveRulesTest`, GameTest `HuntGameTests.captives_and_scouts`.

## In die Gladiatorenschule
Wer die Schule in Rom besitzt (`gladiatorenschule.md`), kann Gefangene dort aufnehmen statt sie zu verkaufen oder freizulassen. Das kostet nichts, und wer genug Kämpfe gewinnt, wird frei.
