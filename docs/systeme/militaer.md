# System: Militär & Einheiten

## Finns Wünsche 21.12.2026 abends (jetzt umsetzen, Reihenfolge Militär-Überarbeitung)
1. **Mods suchen** (1.21.1 NeoForge): Rüstungen/Waffen/Schilde für die alten Nationen; prüfen, ob weitere Nationen
   enthalten sind, die man einbauen könnte (z. B. Ägypter, Karthager, Perser, Thraker…). Speere mit Reichweite über
   Better Combat (Kompatibilität Epic Knights / Antique Legacy prüfen).
2. **Jeder Typ vollständig und individuell ausgerüstet** (Helm, Körper, Beine, Füße, Waffe, Schild passend zur Rolle),
   2–3 Varianten je Typ, Offiziere (Centurio, Signifer, Aquilifer).
3. **Pferderüstung** für alle Reiter (Epic Knights: Kettenpanzer, Schabracke/Caparison, Barding).
4. **Elite-Einheit je Nation**, deutlich stärker.
5. **Waffen und Rüstungen im Loot** verstreut (Räuberlager, Siedlungstruhen, Ruinen) und **wirklich stark**: nicht
   schwächer als Eisen/Diamant, sonst nimmt man einfach Diamant. → Werte von Antique Legacy prüfen und ggf. per
   Attribut-Anpassung (Datapack/Event) auf Diamant-/Netherit-Niveau heben, gestaffelt nach Qualität.
6. **Signature-Taktiken (später, aber vormerken):** Rom: Testudo (Schildkröte) und Schildwall; Sparta/Griechen:
   Phalanx-Wall; je Volk eine eigene. Gut steuerbar für den Spieler und auch von der KI genutzt.
7. Räuber mit zusammengewürfelter Beute-Ausrüstung.

---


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
