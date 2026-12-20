# System: Militär & Einheiten (Konzept für später – NOCH NICHT UMSETZEN)

Festgehalten am 20.12.2026 nach Finns Vorgaben. Umsetzung frühestens in M4/M6.

## Finns Anforderungen
1. **Verschiedene Soldatentypen** auf beiden Seiten (Spieler und KI-Reiche), jede Kultur mit eigenem Aufgebot.
2. **Schere-Stein-Papier-Prinzip:** Jeder Typ hat klare Stärken und Schwächen gegen andere Typen.
3. **Elite-Einheiten** zusätzlich zu den normalen Truppen.
4. **Eigene, gute Texturen:** Rüstungen und Waffen passend zum Reich, z. B. **Hopliten mit langen Speeren**.
5. Dafür bei Bedarf **weitere Waffen- und Rüstungsmods** ins Paket nehmen, die zum Stil passen.

## Entwurf Konter-System (zur Abstimmung)
| Typ | stark gegen | schwach gegen |
|---|---|---|
| Speerträger / Phalanx (Hopliten, Triarii, Speerkämpfer) | Reiterei | Fernkampf, Plänkler |
| Schwertkämpfer / Schildträger (Hastati, Principes, Krieger) | Speerträger | Reiterei (Flanke) |
| Fernkampf (Toxotes, Sagittarii, Schleuderer) | Speerträger, langsame Schwere | Reiterei, Plänkler |
| Plänkler (Peltasten, Velites, Speerwerfer) | Fernkampf | Schwertkämpfer |
| Reiterei (Hippeis, Equites, Adlige Reiter) | Fernkampf, Schwertkämpfer | Speerträger |
| Belagerung (Ballistarii, Siegeworks-Geräte) | Gebäude, Formationen | alles im Nahkampf |
Umsetzung: Schadensmultiplikatoren je Angreifer- und Zieltyp (JSON in `military/counters.json`), Reichweite über
Waffenattribute (lange Speere = mehr Reichweite), Rüstungswerte je Kultur-Ausrüstung.

## Elite-Einheiten (Entwurf)
- Je Kultur 1–2 Elite-Typen, erst ab hoher Stadtstufe bzw. für KI ab Siedlungsstufe 4–5: z. B. Spartanische Hopliten,
  Prätorianer, Gallische Adelsgarde, germanische Berserker/Gefolgschaft.
- Mehr Leben/Rüstung, eigene Ausrüstung (vergoldet/verziert), begrenzte Anzahl, teurer Unterhalt.

## Ausrüstungs-Basis (Ist-Stand)
- **Epic Knights: Antique Legacy** liefert schon viel: Doru, Sarissa (sehr lange Pike), Kopis, Xiphos, Gladius,
  Spatha, Triarii-Speer, Hoplon, Scuta, Pelta, korinthische/attische/chalkidische Helme, Muskelpanzer, Linothorax,
  Lorica Hamata/Segmentata/Squamata, keltische Helme/Tuniken u. v. m.
- Offene Recherche für später: weitere passende Waffen-/Rüstungsmods (1.21.1 NeoForge), ob Speere echte Reichweite
  bekommen (z. B. über Better Combat + Epic-Knights-Kompatibilität), eigene Texturen für Elite-Einheiten.
