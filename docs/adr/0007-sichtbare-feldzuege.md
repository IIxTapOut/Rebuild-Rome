# ADR-0007: Feldzüge der KI-Reiche sind sichtbar, wenn der Spieler in der Nähe ist

**Status:** angenommen · **Datum:** 2026-12-22 · ergänzt ADR-0005 (Punkt 2 und 5)

## Kontext
Kriege zwischen KI-Reichen wurden bisher einmal pro Tag ausgewürfelt, ohne dass davon etwas zu sehen war. Finn wünscht echte
Armeen, die über die Straßen marschieren und Feldlager aufschlagen (Liste vom 21.12., Punkt 4).

## Entscheidung
1. Ein Heer ist zuerst **ein Datensatz** (Weg, zurückgelegte Blöcke, Kopfzahl, Phase). Dafür werden weiterhin keine Chunks geladen.
2. **Kommt ein Spieler auf 112 Blöcke heran, erscheint das Heer wirklich**, ab 176 Blöcken Abstand verschwindet es wieder.
   Verluste bleiben erhalten.
3. **Ohne Zeugen entscheiden die Zahlen** (`WarRules`), vor den Augen des Spielers entscheidet der echte Kampf.
4. Soldaten eines Heeres werden **nie von der Platte geladen**; nach einem Neustart stellt das Heer sie neu auf.
5. Lagerblöcke merkt sich das Lager und stellt den Boden beim Abzug wieder her.

## Folgen
- Kriege dauern länger: Zwischen Aufbruch und Schlacht liegt der Marsch, und der Spieler kann eingreifen.
- Höchstens 6 Heere gleichzeitig, höchstens 24 Mann je Heer.
