# Veteranen

Soldaten des Spielers, die überleben, werden besser (Finn 22.12. 19:48). Gilt nur für angeworbene Soldaten, nicht für fremde Heere oder Leibwächter.

| Rang | Erfahrung | Schaden | erlittener Schaden | Leben | zu sehen an |
|---|---|---|---|---|---|
| Tiro | 0 | – | – | – | – |
| ★ Miles | 40 | +5 % | −4 % | +2 | Name |
| ★★ Veteranus | 120 | +10 % | −8 % | +4 | Lorbeerkranz am Helm |
| ★★★ Evocatus | 260 | +15 % | −12 % | +6 | goldener Kranz |

- **Erfahrung** ist der Ruhm-Wert des Gegners (8–33): voll für den Sieger, ein Fünftel für Kameraden im Umkreis von 16 Blöcken, auch wenn der Spieler
  selbst gewinnt. Eine Schlacht zehn gegen zehn bringt jedem im Schnitt etwa 35 (gerechnet). Ein Triumphzug bringt 25.
- **Aufrücken** (`promotes_to` in der Kultur-JSON): Veles → Hastatus → Princeps → Triarius. Wer Veteranus wird, rückt mit neuer Ausrüstung in die nächste
  Reihe auf, wenn seine Stadt diese Truppe schon anwerben darf, und beginnt dort als Miles. Vom Hastatus zum Triarius-Evocatus sind es etwa 10 Schlachten.
  Andere Truppen steigen in ihrer Waffe bis zum Evocatus.
- Die Werte liegen auf dem Soldaten (`rebuildrome_veteran`: xp, name, Helm ohne Kranz). Die Seite „Legion“ an der Rekrutierungstafel zeigt Sterne, Namen und
  den Weg zum nächsten Rang, Veteranen zuerst. Tempo: Regler „Erfahrung“ im Einstellungsmenü.
- Recruits hat eigene Stufen je Soldat (mehr Leben und Schaden durch Siege). Die laufen weiter mit, darum sind unsere Boni klein.
- Tests: `VeteranRulesTest`, GameTest `soldiers_become_veterans`. Autotest: `scene veterans <Einheit>`, `legionmenu`.
