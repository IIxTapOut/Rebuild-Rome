# Späher

Finn (22.12.): Garnison und Pläne eines Dorfs auskundschaften.

Rekrutierungstafel → **Reiche** → Dorf wählen → **Späher**. Er kostet 6 bis 14 Denare und ist nach zwei bis sechs Minuten zurück. Sein Bericht steht sechs Tage
lang an der Stelle der Chronik:

- **Garnison:** Männer zu Fuß und Reiter (gezählt, wenn das Dorf geladen ist, sonst die Sollstärke seiner Stufe),
- **Schatzkammer:** was eine Eroberung etwa einbringt,
- **Pläne:** ein Heer unterwegs (mit Ziel und Stärke, es erscheint auf der Karte), Kriegsvorbereitungen gegen dich oder nichts.

In 12 % der Fälle wird er erwischt: −6 Ruf und kein Bericht.

**Technik:** `scout/` (`ScoutState`, `ScoutService`). **Tests:** GameTest `HuntGameTests.captives_and_scouts`.
