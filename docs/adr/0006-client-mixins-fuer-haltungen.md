# ADR-0006: Eigene Client-Mixins für Soldaten-Haltungen

**Datum:** 2026-12-22 · **Status:** angenommen

## Kontext
Testudo, Schildwall und Phalanx leben davon, dass Schilde wirklich schließen und Speere waagerecht liegen. Recruits
zeichnet Soldaten mit dem Vanilla-`HumanoidModel` und `ItemInHandLayer`; Events (`RenderLivingEvent`) laufen vor bzw.
nach dem Posieren und erlauben keine eigene Armhaltung.

## Entscheidung
Zwei kleine Mixins in Vanilla-Klassen (`HumanoidModel.setupAnim` am Ende, `ItemInHandLayer.renderArmWithItem` am Anfang,
abbrechbar). Beide tun nichts, solange das synchronisierte Attachment `rebuildrome:stance` 0 ist. Keine Mixins in
Fremd-Mods, keine Mixins auf der Serverseite.

## Folgen
- `rebuildrome.mixins.json`, Eintrag in `neoforge.mods.toml`.
- Attachment-Sync braucht eine aktuelle NeoForge-Version: Mindestversion auf 21.1.268 gesetzt (Version des Pakets).
- Schild/Speer werden im Körper-Raum gezeichnet, unabhängig vom Arm – beim Ändern `StancePoses` anpassen und im
  Konsolen-Autotest ansehen.
