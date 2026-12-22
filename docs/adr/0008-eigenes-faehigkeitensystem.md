# ADR-0008: Eigenes Fähigkeitensystem statt eines fertigen RPG-Mods

**Status:** angenommen · **Datum:** 2026-12-22

## Kontext
Finn möchte Skillpunkte für besiegte Gegner, einen breiten Skillbaum und ein schönes Menü. Zur Wahl standen ein fertiger Mod
oder ein eigenes System („fände ich, glaube ich, ganz gut“).

## Entscheidung
Eigenes, kleines System im Hauptmod (`skill/`).

## Gründe
1. Fertige Mods kennen unsere Soldaten nicht. Wert der Gegner (Elite, Offizier, Reiter), Anteil an den Siegen der eigenen Legion,
   Werbekosten und Armeelimit gibt es nur mit eigenem Code.
2. Allgemeine RPG-Mods verändern oft auch Monster, Beute und Ausrüstung und würden die gemessene Balance verschieben.
3. Der Baum ist reines JSON, Werte lassen sich ohne neuen Code anpassen.
4. Keine weitere Abhängigkeit, die bei einem Update brechen kann.

## Folgen
- Balance der Fähigkeiten liegt bei uns (`docs/systeme/faehigkeiten.md`, Messung `-PplayerBalance`).
- Wer lieber einen anderen Mod nutzt, schaltet es mit `skills.enabled = false` ab.
