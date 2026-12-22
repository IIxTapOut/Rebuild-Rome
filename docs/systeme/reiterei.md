# Reiterei

Code: `military/cavalry/` (`RiderRules` = reine Geometrie mit Unit-Tests, `RiderGoal` = Verhalten im Kampf,
`RiderService` = wer gerade kämpft, Wiederaufsitzen, herrenlose Pferde), `military/ai/GoalSwap` (gemeinsam mit den
Formationen: ein Ziel übernimmt den Soldaten ganz, danach bekommt er seine eigenen Ziele zurück).

## Verhalten
- **Reiterbogenschützen** (`horse_archer`): reiten auf einem Kreis von 13 Blöcken um ihr Ziel, das Ziel links, und
  schießen im Galopp (über `RangedAttackMob.performRangedAttack` der Recruits-Einheit). Kommt ein Fußsoldat näher als 7 oder ein
  Reiter näher als 11 Blöcke, reiten sie davon und schießen dabei weiter. **Köcher:** nach 16 Pfeilen ziehen sie das Schwert und
  reiten Angriffe wie die anderen, nach 20–25 s haben sie neue Pfeile. In dieser Zeit erreicht sie auch der Nahkampf.
- **Alle anderen Reiter** (`cavalry`): Anlauf (mindestens 12 Blöcke) → Angriff im Galopp → Durchreiten (15 Blöcke) → Wenden.
  Der Stoß wird mit der Geschwindigkeit stärker (bis +45 %, gegen Spieler +25 %) und wirft den Getroffenen zurück; wer im Weg
  steht, wird umgeritten. Ein geschlossener Schildwall nimmt dem Stoß die Kraft. **Gegenstoß:** Wer getroffen wird und noch steht,
  schlägt sofort zurück (Speer 90 %, Schwert 85 % seines Schadens, von hinten überrascht 40 % davon). Kein Platz (Gasse, Wald, Gedränge): Nahkampf, nach 5 s neuer Anlauf.
- **Speerfront:** Eine Phalanx wird nie von vorn angeritten. Die Reiter umreiten sie und greifen ab 110° zur Blickrichtung an.
- **Gelände:** Vor dem Pferd wird der Boden abgetastet (Wände, Wasser, Abgründe, Äste) und ausgewichen.
- **Tempo:** wird auf echte Blöcke pro Tick geregelt (Galopp 0,56 ≈ 11 m/s), egal welche Rasse, Effekte oder Mods mitwirken.
  Ohne diese Regelung liefen die Pferde 40–60 m/s.
- **Leine:** eigene Soldaten entfernen sich höchstens 26 Blöcke von ihrem Posten bzw. ihrem Feldherrn, KI-Reiter 48.
- **Haltungen:** Lanze eingelegt / aufrecht, Klinge erhoben (`Stance.LANCE`, `LANCE_UP`, `BLADE_HIGH`, Zeichnung in `StancePoses`).

## Pferde
- Reiter und Pferd kennen einander (`rebuildrome_mount`, `rebuildrome_warhorse`). Wer zu Fuß ist und keinen Feind vor sich hat,
  ruft sein Pferd oder nimmt das eines Gefallenen. Eigene Soldaten des Spielers sind ausgenommen (er kann „Absitzen“ befehlen).
- Fällt der Reiter, geht das Pferd durch, statt stehen zu bleiben. Nach 5 min verschwindet es, wenn kein Spieler in der Nähe
  ist; vorher kann man es einfangen.

## Messung (je 4 Kämpfe, Überlebende; `-PtacticsBalance=riders`)
| Kampf | eigene Reiter-KI | Recruits-Verhalten |
|---|---|---|
| 8 Bogenreiter – 8 Hastati | 8 : 4,8 (nach 75 s) | 7,8 : 0 |
| 8 Bogenreiter – 8 gallische Reiter | 0 : 8 | 0 : 8 |
| 8 Equites – 8 gallische Krieger | 8 : 0 (22 s) | 8 : 0 (10 s) |
| 8 Equites – 10 Bogenschützen | 8 : 0 | 8 : 0 |
| 8 Equites – 8 Hopliten | 3,3 : 2,3 | 8 : 0 |
| 5 Panzerreiter – 8 Hastati | 5 : 0 (34 s) | 5 : 0 (19 s) |

Gewollt: Bogenreiter schlagen langsames Fußvolk, Reiterei fängt Bogenreiter, Speere halten Reiterei auf.
**Noch zu stark:** Reiterei gegen Schwertkämpfer ohne Speere verliert niemanden – Punkt „Gesamt-Balance“.

## Offen
- Better-Combat-Animationen gibt es nur für Spieler; die Soldaten nutzen die eigenen Haltungen.
- Befehle für die eigene Reiterei im Legion-Menü (Flanke, Sammeln).
