# Eigene Spuren in Rom

Denkmäler mit dem Namen des Spielers, sein Name auf einem Bogen, Beute auf dem Kapitol. Code: `rome/traces/` (`TraceRules`: Preise, Bedingungen, Latein; `TraceService`: Ablauf; `Letters`: vergoldete Schrift), Menü `client/TraceScreen`.
Öffnen: bei Apollonios oder `/rom denkmal`.

## Denkmäler an den großen Straßen
Auf einer Karte wählt man einen Platz. Das sind die Statuen, Brunnen und Feuerschalen der Prachtstraßen (`rom.md`, `Avenue.places`), je nach Welt etwa zwanzig. Was dort steht, macht Platz und kommt wieder, wenn man das Denkmal abträgt.

| Denkmal | ab | Preis | bringt bei der Enthüllung |
|---|---|---|---|
| Brunnen | Quästor | 90 D | Popularen +8, Ansehen +2 |
| Statue | Ädil | 130 D | Ansehen +3, Popularen +3. Vergoldet, **mit dem Gesicht (Skin) des Spielers** |
| Siegessäule | Prätor und zwei Siege | 190 D | Militärs +8, Ansehen +3 |
| Reiterstandbild | Konsul und ein Triumph | 280 D | Ansehen +5, Militärs +6. Braucht einen breiten Platz. |

- Die Steinmetze brauchen bis zum nächsten Tag. Kommt der Spieler vorbei, wird enthüllt: Fanfare, Blüten, Eintrag in der Chronik.
- **Inschrift** in echtem Latein auf dem Sockel: `S · P · Q · R / NAME / CONSVL`, bei der Säule die Zahl der Siege. Im Menü sieht man sie vorher.
- Erlaubt sind Amt + 2 Denkmäler. Stehen zu viele Statuen, Säulen und Reiter herum, rümpfen die Optimaten die Nase (−4 und mehr). Ein Brunnen macht niemanden neidisch.
- Wer daneben jemanden anspricht, hört, was die Leute davon halten.

## Name auf dem Bogen
Nach einem Triumph in Rom wird der Name in den nächsten freien der drei Bögen gemeißelt, auf beiden Seiten.

## Trophäen auf dem Kapitol
Wer die erste Stadt eines Volks erobert, sieht dessen beste Rüstung auf dem Kapitol wieder, mit `DE · GALLIS` und so weiter darunter. Platz für acht Völker.

## Technik
- Schrift = Textanzeigen (`text_display`), Statue und Trophäen = Rüstungsständer. Sie werden gespeichert. Fehlt etwas, wird es neu gesetzt, sobald jemand in der Nähe und alles geladen ist.
- Bauteile: `tools/roma/aeterna_via.py` (`tua_*`, `tuus_*`). Die Statue ist nur der Sockel, der Mann kommt aus `TraceService.figure`.
- Die Statue hält ein Blatt in der Hand. Kein ausgestreckter Arm: Das könnte man falsch verstehen.
- Einstellung `rome.traces`. Konsole: `trace …` (`TraceConsole`). Tests: `RomeSchool` (Reiter, Brunnen, Statue, Bogen, Trophäen, Abtragen), `LudusGameTests.monuments_have_words_and_stones`.
