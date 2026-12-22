# Übungsplatz (Campus)

Soldaten üben im Frieden (Finn 22.12. 21:55). Bauplan `military/campus` im Paket Roma, 33 × 30, Ansehen +4.

- **Üben lassen:** Rekrutierungstafel → „Legion“ → Üben: Schild, Wurf, Marsch oder Klinge. Bis zu 20 Mann gehen an ihre Plätze (Pfähle, Zielscheiben,
  Rundweg, Aufstellung im Sand) und üben von Sonnenaufgang bis Abend (`TrainingRules.daytime`). Jeder andere Befehl beendet das Üben.
- **Wirkung nach etwa 15 Minuten** (mit Centurio 10), wächst gleichmäßig bis dahin:

| Schwerpunkt | voll beherrscht |
|---|---|
| Schild | 10 % weniger Schaden im Nahkampf |
| Wurf | 20 % mehr Schaden mit Pilum, Speer und Bogen |
| Marsch | 10 % schneller |
| Klinge | 10 % mehr Schaden im Nahkampf |

- Jeder Mann hat einen Schwerpunkt. Wechseln kostet die Hälfte des Gelernten. Üben bringt Erfahrung bis zum Miles (höchstens 60), nie zum Veteranus.
- **Technik:** `military/training/`. Die Stationen liest der Dienst aus Markierungsblöcken im gebauten Platz: geschälter Fichtenstamm = Pfahl, Zielscheibe,
  glatter Sandstein im Sand = Aufstellung, Schlammziegelboden = Rundweg. Wer den Bauplan ändert, muss sie behalten.
- Recruits bleibt etwa 2 Blöcke vor einem Haltepunkt stehen; die letzten Schritte macht `moveControl`.
- Tests: `TrainingRulesTest`, `TrainingGameTests`. Autotest: `scene drill`.
