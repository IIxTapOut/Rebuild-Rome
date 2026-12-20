# ADR-0005: Einzelspieler-Fokus und Hintergrund-Kriege zwischen KI-Fraktionen

**Status:** angenommen · **Datum:** 2026-12-20

## Kontext
Finn spielt ausschließlich allein. KI-Fraktionen sollen sich auch gegenseitig bekriegen, das muss aber nicht
sichtbar ausgespielt werden.

## Entscheidung
1. **Einzelspieler-Fokus.** Es gibt genau ein Spieler-Reich. Kein Rechte-/Team-Management, keine Balance für
   mehrere Spieler. Die Trennung Client/Server (integrierter Server) bleibt trotzdem sauber, weil NeoForge sie verlangt.
2. **KI-gegen-KI-Konflikte laufen abstrakt** im `settlement.sim`-/`diplomacy`-Tick (pro Ingame-Tag):
   Kriegserklärung, Schlacht und Belagerung werden über Stärke-Werte (Militär, Mauern, Moral, Zufall) aufgelöst.
   Es werden dafür **keine Einheiten gespawnt und keine Chunks geladen**.
3. **Der Spieler erfährt davon über Meldungen**: Chat-/Toast-Nachricht bei wichtigen Ereignissen
   („Die Gallier von Avaricon haben das griechische Kolonie Nikaia geplündert“) und eine **Chronik** im
   Imperium-Bildschirm (M8).
4. **Folgen werden in der Welt nachgezogen, sobald der Bereich geladen wird:** Besitzerwechsel (Banner, Soldaten
   der neuen Kultur), zerstörte Parzellen als Ruinen, ausgebrannte Gebäude, verschobene Gebietsgrenzen.
5. Ist der Spieler **in der Nähe** eines solchen Kampfes, darf er optional echt ausgespielt werden (Recruits-Einheiten).
   Das ist ein späteres Extra, kein Muss.

## Folgen
- Performance bleibt im Rahmen, weil Hintergrund-Kriege nur aus Zahlen bestehen.
- Die Siedlungs-Simulation braucht zusätzlich: Besitzer-Fraktion, Zerstörungsgrad je Parzelle, Ereignisprotokoll.
- Die Bau-Warteschlange muss auch „Abriss/Ruine“-Aufträge kennen.
