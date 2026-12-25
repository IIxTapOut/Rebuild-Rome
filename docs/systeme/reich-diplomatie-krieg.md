# System: Stadtentwicklung, Reich, Diplomatie, Handel, Krieg

## Stadtstufen des Spielers (`empire/`)
- Quelle: MineColonies-Kolonie (Bürgerzahl, Gebäude + Stufen, Forschung).
- `CityTierService` wertet die Bedingungen aus `data/rebuildrome/rebuildrome/city_tiers/*.json` aus.
- Freischaltungen je Stufe: Einheitentypen, max. Armeegröße, Diplomatie-Aktionen, Anzahl Handelsrouten,
  Provinz-Slots.
- Mehrere Kolonien/eroberte Siedlungen = **Provinzen** des Reiches; Hauptstadt = erste Kolonie.

## Armee (`military/`)
- Rollenteilung: MineColonies-Wachen verteidigen die Stadt, Recruits bilden die Feldarmee.
- Anwerbung in der Kaserne (MineColonies-Gebäude) → erzeugt Recruits-Einheit, Kosten aus dem Stadtlager
  (Nahrung, Ausrüstung, Denare).
- Einheiten-Rollen je Kultur aus JSON (z. B. Römer: Velites, Hastati, Principes, Triarii, Equites, Ballistarii)
  mit Loadouts aus Epic Knights / Antique Legacy.

## Diplomatie (`diplomacy/`)
- Ruf (-100 … +100) je Fraktionspaar. Zustände: Krieg · feindlich · neutral · Handelsabkommen · Bündnis · Klientelstaat.
- Synchron mit Recruits-Diplomatie (Freund/Neutral/Feind) und -Verträgen.
- KI-Persönlichkeit je Kultur (Aggression, Handelsfreude, Stolz) aus JSON.

## Handel
- Jede Siedlung hat Angebot/Nachfrage aus ihrer Kultur + Simulation (Griechen: Wein, Öl, Keramik; Gallier: Eisen, Pelze …).
- Handel per Händler-NPC in der Siedlung und später über **Karawanen** zwischen Spieler-Stadt und Partnern
  (Ware wird aus dem MineColonies-Lager entnommen/eingelagert).
- Währung: **Denar** (eigenes Item), damit alle Systeme dieselbe Währung nutzen.

## Krieg
- Kriegserklärung → Recruits-Status „Feind“; Kriegsziele: Tribut, Plünderung, Eroberung, Vasall.
- Eroberung: Siedlungszentrum halten (Recruits-Claim/Belagerung) → Siedlung wird Provinz, zahlt Tribut,
  wächst unter Spielerflagge weiter (behält ihren Baustil). Danach wird sie regiert: `provinzen.md`.
- Eine Siedlung, die gerade erst gebaut wird, hat noch keine Verteidiger und kann nicht erobert werden.
- KI greift ebenfalls an: Überfälle (MineColonies-Raid-System mit Kultur-Einheiten) bis hin zu echten Feldzügen.

## Kriege zwischen KI-Fraktionen (ADR-0005)
- Laufen als Zahlen-Simulation im Hintergrund: Stärke (Militär, Mauern, Moral) + Zufall entscheidet Schlachten.
- Ausgänge: Plünderung (Vorräte/Wohlstand sinken, Parzellen beschädigt), Eroberung (Besitzerwechsel), Frieden/Tribut.
- Spieler bekommt Meldungen + Chronik; kann das ausnutzen (geschwächte Siedlung angreifen, Verbündeten helfen,
  Waffen an beide Seiten verkaufen).
