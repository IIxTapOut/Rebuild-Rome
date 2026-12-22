# System: Kulturen, Gegner, Loot

## Kultur-Definition (JSON, `data/rebuildrome/rebuildrome/cultures/<id>.json`)
Eine Kultur bündelt alles, was eine Fraktion ausmacht:
- `display_name`, Farben/Banner
- `preferred_biomes`, `coastal_bias`, `hill_bias` → Standortwahl
- `layout` (`grid`, `hill_fort`, `scattered`) → Stadtplan
- `blueprint_style` → Bauplanpool
- `foundation_block` → Podium/Fundament beim Terrain-Pass; entweder ein Block oder `{"block": …, "terrace": {"courses": […], "coping": …}}`
  für Völker, die Hänge am Platz mit Mauerwerk verkleiden
- `unit_roles` → Einheiten + Loadouts
- `trade_goods` (Angebot/Nachfrage)
- `personality` (aggression, trade, pride)

Siehe Beispieldateien `roman.json`, `greek.json`, `gallic.json`, `germanic.json`.

## Gegner
- **Kultur-Soldaten** (Recruits-Einheiten mit Kultur-Loadout) – Patrouillen, Garnisonen, Feldarmeen.
- **Anführer/Elite** je Siedlung (Häuptling, Strategos, Rex) – stärker, eigener Loot, Tod beeinflusst Moral.
- **Banditen/Räuber** in der Wildnis (ohne Siedlung), Lager mit Beute.
- **Optional Mythologie:** über Greek Fantasy / Mythika in Ruinen und Tempeln.

## Loot
- Kulturspezifische Loot-Tables für Siedlungsgebäude (Schatzkammer, Tempel, Schmiede).
- Einzigartige benannte Gegenstände pro Anführer (z. B. „Torques des Vercingetorix“-artige Stücke, aber erfundene Namen).
- Lootr im Paket → jeder Spieler bekommt eigenen Kisten-Loot.
- Erbeutete Kultur-Ausrüstung kann eigene Einheiten ausrüsten (Auxiliartruppen!).
