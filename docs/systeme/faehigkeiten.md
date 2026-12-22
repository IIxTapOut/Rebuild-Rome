# System: Fähigkeiten des Spielers

Stand 22.12.2026, Finns Wunsch vom selben Tag („lieber mich stärker machen als die Gegner schwächer“). Eigenes System statt
eines fertigen Mods, siehe ADR-0008. Paket `skill/`, Menü `client/SkillScreen`.

## So funktioniert es
- **Ruhm** gibt es für besiegte Feinde: Fußsoldat 10, Schütze/Plänkler 8, Reiter und schwere Infanterie 14, Offizier 20, Elite 25,
  Räuber 10. Monster je nach Leben 1–15, Bosse 100. Nichts gibt es für Verbündete, eigene Leute, Tiere und Monster aus Spawnern.
- Fällt der Feind durch einen **eigenen Soldaten** im Umkreis von 48 Blöcken, bekommt der Spieler 20 % davon.
- Der erste **Punkt** kostet 30 Ruhm, jeder weitere 10 mehr, höchstens 200. Zwölf Punkte entsprechen etwa 100 Soldaten.
- **Taste K** öffnet das Menü. Klick lernt einen Rang, Ziehen oder Mausrad verschiebt das Pergament. **Neu verteilen** kostet
  25 Denare.
- Titel nach Punkten: Tiro, Miles (6), Optio (16), Centurio (28), Tribunus (42), Legatus (60), Imperator (80).
- Ruhm und Ränge bleiben beim Tod erhalten.

## Der Baum
36 Fähigkeiten, 123 Ränge, sechs Zweige in `data/rebuildrome/rebuildrome/skills/<zweig>.json` (Reihe, Spalte, Symbol, Ränge,
Voraussetzungen, Wirkung, Wert je Rang). Neue Attribut-Fähigkeiten brauchen nur JSON und zwei Sprachschlüssel
(`rebuildrome.skill.<id>` und `.desc`), andere Wirkungen einen Schlüssel in `SkillService`.

| Zweig | Fähigkeiten (voll ausgebaut) |
|---|---|
| Leben | +5 und +2 Herzen, Erholung nach 8 s Ruhe, weniger Hunger, Heilung je Sieg, einmal in 10 min dem Tod entgehen |
| Rüstung | +2,5 Rüstung, +1 Härte, 40 % weniger Rückstoß, −18 % Pfeilschaden, Gegenstoß nach dem Blocken +45 %, −8 % Nahkampfschaden |
| Nahkampf | +20 % Schaden, +12 % Tempo, +28 % kritisch, **Lebensraub 8 %** (höchstens ein halbes Herz alle 1,5 s), Gnadenstoß +21 %, Blutrausch 6 s |
| Fernkampf | +30 % Bogen, Pfeile zurück 60 %, +48 % Pilum, lähmende Pfeile 4 s, weite Schüsse +30 %, Durchschlag bis +30 % |
| Reiter | +15 % Tempo, −60 % Fallschaden, 12 % Ausweichen, +32 % vom Pferd, Pferd −45 % Schaden, über Blöcke steigen |
| Feldherr | eigene Soldaten in 24 Blöcken +15 % Schaden und −15 % erlittener Schaden, Werben −20 %, +8 Plätze, mehr Ruhm |

## Technik
- `SkillRules` (Punkte, Kosten, Voraussetzungen, Summen) ist rein und getestet. `SkillData` ist ein Attachment
  (`copyOnDeath`). Attribute werden als Modifikatoren `rebuildrome:skill/<id>` gesetzt (Login, Respawn, Änderung).
- Das Menü bekommt den ganzen Baum vom Server (`SkillNetwork.Menu`), der Client braucht die JSON-Dateien nicht.
- Config: `skills.enabled`, `skills.gloryFactor`. Befehl für Tests: `/rebuildrome glory <n>`.
- Tests: `SkillRulesTest`; GameTests `skill_tree_is_complete`, `victories_bring_glory_and_skills`, `skills_do_what_they_say`.
- Bilder: Konsole `skill learn <id>`, `skill menu`, `skillhover <id>`.

## Offen
- Erst nach echtem Spiel zeigt sich, ob das Tempo passt (zu schnell / zu langsam → `skills.gloryFactor`).
- Aktive Fähigkeiten auf Tasten (Kriegsruf, Schildstoß) wären möglich.
