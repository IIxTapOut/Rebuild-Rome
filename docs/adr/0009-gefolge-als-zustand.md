# ADR-0009: Leibwache und Pferd leben im Spielstand, nicht in der Entität

**Status:** angenommen (22.12.2026)

## Kontext
Leibwächter und Pferd sollen nie endgültig sterben, von überall gerufen werden können und verwundet im Lager liegen. Entitäten in nicht geladenen
Chunks sind aber nicht erreichbar, und Chunks dafür zu laden ist teuer und unzuverlässig.

## Entscheidung
Der Begleiter ist ein Eintrag in `RetinueState` (SavedData): Name, Rang, Eigenschaften, Zustand und ein NBT-Schnappschuss des Körpers. Die Entität in
der Welt ist nur seine Darstellung. Beim Rufen wird er aus dem Schnappschuss neu abgesetzt und seine Generationsnummer erhöht; Entitäten mit alter Nummer werden
beim Laden ihres Chunks verworfen. Tödlicher Schaden wird vor dem Tod abgefangen (`LivingDamageEvent.Pre`, zur Sicherheit auch `LivingDeathEvent`).

## Folgen
- Rufen geht aus jeder Entfernung und Dimension, Gegenstände können sich nicht verdoppeln.
- Was in den letzten höchstens 10 Sekunden vor einem Absturz am Begleiter geändert wurde, kann verloren gehen.
- Neue Begleiter brauchen nur JSON und Texte, neue Eigenschaften einen Schlüssel in `RetinueService`/`RetinueCombat`.
