# Großwildjagd

Finn (22.12.): Löwe, Bär, Eber und Trophäen.

- **Tiere:** kommen aus der Mod **Naturalist** (ADR-0011): Löwen in Savannen, Bären und Eber in Wäldern, dazu Hirsche, Elefanten und viele andere. Was nicht
  nach Rom passt (Capybara, Truthahn, Komodowaran, Mammut …), ist im Paket abgeschaltet (`pack/config/naturalist-server.toml`).
- **Bestien:** Dörfer bitten um Hilfe gegen ein gefürchtetes Tier mit Namen, etwa den Kalydonischen Eber oder den Löwen von Nemea. Es haust 120 bis 250 Blöcke
  vom Dorf entfernt, ist auf der Karte markiert, größer und stärker als seine Artgenossen (80 bis 120 Leben) und greift an.
- **Lohn:** 40 bis 55 Denare, 12 Ruf, 40 Ruhm, ein Eintrag in der Chronik und sicher eine **Trophäe**.
- **Trophäen:** Löwen-, Bären-, Eber- und Hirschkopf für die Wand. Gewöhnliche Tiere lassen eine in einem von sechs Fällen fallen, die Arena schenkt beim
  ersten Sieg über Löwe und Bär ebenfalls eine.

**Technik:** `hunt/`: `BeastKind` (JSON `beasts/`, mit Ausweichtier, falls Naturalist fehlt), `HuntState`, `HuntService`, `TrophyBlock`; Auftrag `HUNT` in `quest/`.
Trophäen zeichnet `python3 tools/trophies.py`.
**Neues Tier:** JSON in `beasts/`, Namen `rebuildrome.beast.<id>.1` …, Trophäe in `tools/trophies.py` und `RRRegistries.TROPHIES`.
**Tests:** `HuntGameTests.beasts_attack_and_leave_trophies`.
