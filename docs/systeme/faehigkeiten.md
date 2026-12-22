# System: Fähigkeiten des Spielers

Stand 22.12.2026, Finns Wunsch vom selben Tag („lieber mich stärker machen als die Gegner schwächer“). Eigenes System statt
eines fertigen Mods, siehe ADR-0008. Paket `skill/`, Menü `client/SkillScreen`.

## So funktioniert es
- **Ruhm** gibt es für besiegte Feinde: Fußsoldat 10, Schütze/Plänkler 8, Reiter und schwere Infanterie 14, Offizier 20, Elite 25,
  Räuber 10. Monster je nach Leben 1–15, Bosse 100. Nichts gibt es für Verbündete, eigene Leute, Tiere und Monster aus Spawnern.
- Fällt der Feind durch einen **eigenen Soldaten** im Umkreis von 48 Blöcken, bekommt der Spieler 20 % davon.
- Der erste **Punkt** kostet 20 Ruhm, jeder weitere 1 mehr, höchstens 40. Ziel (Finn 22.12. 20:31): 30 Punkte nach 2,5–3 Stunden, 60 nach
  etwa 5, der höchste Titel nach etwa 10. Rechnung und Annahmen in `balance.md` (Abschnitt Tempo).
- **Ruhm nach Stärke:** Leben, Rüstung und Schlagkraft des Gegners (`SkillRules.glory`), Soldaten mehr als Monster, Reiter, Offiziere und Elite am
  meisten. Dazu Ruhm für Eroberungen (150), Triumphe (80), Prachtbauten und Bündnisse (60), Räuberlager (40), Aufträge (20), jedes fertige
  Gebäude (15) und Handel (1).
- **Einstellungen** (Knopf im Menü oder über die Mod-Liste, `client/SettingsScreen`): Faktoren für Ruhm, Monster, Taten, Gefolge, Preise,
  Belohnungen, Erholung und Dorfwachstum, drei fertige Mischungen; auf fremden Servern gelten die Werte des Servers.
- Tiefere Reihen eines Zweigs brauchen zusätzlich Ränge darüber (2, 5, 8, 12; Feld `gates`).
- **Taste K** öffnet das Menü mit drei Seiten: **Fähigkeiten**, **Wege**, **Taten**. Klick lernt einen Rang, Rechtsklick legt eine aktive
  Fähigkeit auf die nächste Taste, Ziehen oder Mausrad verschiebt das Pergament. **Neu verteilen** kostet 25 Denare (Taten bleiben).
- Titel nach Punkten: Tiro, Miles (6), Optio (18), Centurio (35), Tribunus (55), Legatus (80), Imperator (110).
- Ruhm und Ränge bleiben beim Tod erhalten.

## Der Baum
86 Fähigkeiten in 14 Zweigen in `data/rebuildrome/rebuildrome/skills/<zweig>.json` (Seite, Reihe, Spalte, Symbol, Ränge,
Voraussetzungen, Wirkung, Wert je Rang, `cooldown` für aktive, `deed`/`goal` für Taten). Neue Attribut-Fähigkeiten brauchen nur
JSON und zwei Sprachschlüssel (`rebuildrome.skill.<id>` und `.desc`), andere passive Wirkungen einen Schlüssel in `SkillService`,
aktive einen in `ActiveSkills`.

| Zweig | Fähigkeiten (voll ausgebaut) | Aktiv |
|---|---|---|
| Leben | +5 und +2 Herzen, Erholung nach 8 s Ruhe, weniger Hunger, Heilung je Sieg, einmal in 10 min dem Tod entgehen | Verband: 6 Herzen, Soldaten die Hälfte (90 s) |
| Rüstung | +2,5 Rüstung, +1 Härte, 40 % weniger Rückstoß, −18 % Pfeilschaden, Gegenstoß +45 %, −8 % Nahkampfschaden | Schildstoß (14 s) |
| Nahkampf | +20 % Schaden, +12 % Tempo, +28 % kritisch, Lebensraub 8 % (höchstens ½ Herz alle 1,5 s), Gnadenstoß +21 %, Blutrausch 6 s | Sturmlauf: 150 % Waffenschaden (18 s) |
| Fernkampf | +30 % Bogen, Pfeile zurück 60 %, +48 % Pilum, lähmende Pfeile 4 s, weite Schüsse +30 %, Durchschlag bis +30 % | Pilumsalve mit bis zu 12 Soldaten (75 s) |
| Reiter | +15 % Tempo, −60 % Fallschaden, 12 % Ausweichen, +32 % vom Pferd, Pferd −45 % Schaden, über Blöcke steigen | Donnerritt 9 s (50 s) |
| Feldherr | eigene Soldaten in 24 Blöcken +15 % Schaden und −15 % erlittener Schaden, Werben −20 %, +8 Plätze, mehr Ruhm | Kriegsruf 15 s (90 s) |
| Baumeister | +40 % Abbautempo, Marktpreise 15 % besser, 1 Block weiter bauen, +30 % Ansehen, Baumeister lernen täglich, +24 % Denare aus der Münze, 60 Ruhm je Gebäude, +45 % Lohn | – |

**Wege** (Seite 2, ab 30 gesammelten Punkten, nur einer): Legat (Ruf des Adlers, +6 Plätze, −12 %/+12 % für Soldaten), Gladiator
(Wirbelschlag, +3 % je Feind in der Nähe, größere Reichweite, −9 % Nahkampfschaden, Siege verkürzen Pausen), Reiterfürst (zwei Reiter für
60 s, +18 % Pferdetempo, +18 % Schaden, −15 % im Sattel), Jäger (Pfeilhagel, 30 % schneller spannen, +15 % Schaden, −15 % Pfeilschaden, +6 % Lauftempo).

**Taten** (Seite 3, kosten keine Punkte, `Deeds`): Waffen-Meisterschaft (Schwert, Speer, Axt, Bogen; je 10 Ränge zu +1,5 % Schaden, wächst
durch Treffer und Siege), Schlachten (Reiter, Elite, Monster, weite Schüsse, fünf Siege in 15 s, Siege der Soldaten) und Reich (Räuberlager,
Eroberungen, Triumphe, Prachtbauten, Handel, Bündnisse). Rang n braucht n-mal so viele weitere Taten wie der erste.

## Aktive Fähigkeiten
Vier Tasten, in der Steuerung änderbar: Y, X, C (deutsche Tastatur) und linke Alt-Taste. Leiste rechts neben der Schnellzugriffsleiste mit Pause.
Sie treffen nur Feinde (`ActiveSkills.foe`): fremde Soldaten, Räuber, Monster und wer den Spieler angreift – keine Bürger, Tiere, Verbündeten.

## Technik
- `SkillRules` (Punkte, Kosten, Voraussetzungen, Summen) ist rein und getestet. `SkillData` ist ein Attachment
  (`copyOnDeath`). Attribute werden als Modifikatoren `rebuildrome:skill/<id>` gesetzt (Login, Respawn, Änderung).
- Das Menü bekommt den ganzen Baum vom Server (`SkillNetwork.Menu`), der Client braucht die JSON-Dateien nicht.
- Config: `skills.enabled`, `skills.gloryFactor`. Befehl für Tests: `/rebuildrome glory <n>`.
- Tests: `SkillRulesTest`; GameTests `skill_tree_is_complete` (auch Texte und Erreichbarkeit), `victories_bring_glory_and_skills`,
  `skills_do_what_they_say`, `active_skills_and_ways`, `deeds_bring_ranks`.
- Bilder: Konsole `skill learn <id>`, `skill menu`, `skillhover <id>`, `skillpage 0–2`, `keys` (alle Tastenbelegungen).

## Offen
- Erst nach echtem Spiel zeigt sich, ob das Tempo passt (zu schnell / zu langsam → `skills.gloryFactor`).
