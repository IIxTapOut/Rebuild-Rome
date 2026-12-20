# Vision – Rebuild Rome

## Leitbild
Ein **Mod-Paket, das sich wie ein Spiel anfühlt**: Aufbau-Strategie, Erkundung und Kriegssimulation im
antiken Mittelmeerraum. Der Spieler gründet ein römisches Dorf und führt es über mehrere Stufen zum
Imperium. Die Welt ist voller anderer Völker, die eigene Siedlungen haben, wachsen, handeln und Krieg führen.

**Nicht verhandelbar:**
1. Alle Systeme greifen ineinander – kein „Mod A hier, Mod B da“-Gefühl.
2. Gebäude fügen sich **natürlich** in die Landschaft ein: keine schwebenden Häuser, keine senkrecht
   abgeschnittenen Berge, keine Erdplattformen mit Kanten.
3. Jede Aktion hat einen Zweck: Ressourcen → Stadtwachstum → Armee → Eroberung → neue Ressourcen/Loot.

## Kern-Loop
```
 Erkunden ──► Ressourcen & Loot ──► Stadt ausbauen ──► Armee aufstellen
    ▲                                                     │
    └──── Provinzen, Tribute, Handel ◄── Diplomatie/Krieg ◄┘
```
- **Selbst sammeln** (Spieler) *und* **automatisch sammeln** (Bürger der Stadt) laufen parallel.
- Wachstum der Stadt schaltet neue Gebäude, Einheiten, Diplomatie-Optionen und Reichweite frei.
- Eroberte oder verbündete Siedlungen liefern Tribute/Handelswaren und werden Teil des Reiches.

## Stadtstufen (Spieler)
| Stufe | Name | grobe Bedingung (Entwurf) | schaltet frei |
|---|---|---|---|
| 1 | Vicus (Dorf) | Rathaus, ~5 Bürger | Grundberufe, Miliz |
| 2 | Oppidum (befestigter Ort) | ~20 Bürger, Mauer/Kaserne | Hastati, erste Handelsroute |
| 3 | Municipium (Stadt) | ~50 Bürger, Forum, Markt | Diplomatie (Verträge), Legionärs-Kohorte |
| 4 | Colonia (Großstadt) | ~100 Bürger, Tempel, Thermen | Provinzen, Belagerungsgerät |
| 5 | Urbs (Metropole) | ~200 Bürger, Kolosseum, Aquädukt | große Legionen, Kaiserliche Garde |
| 6 | Caput Imperii (Imperium) | mehrere Provinzen | Triumphzug, Endgame-Kriege |

Die konkreten Werte werden in M4 balanciert und liegen dann als JSON vor.

## Kulturen (endgültiger Umfang: Römer, Griechen, Barbaren)
Mehr Kulturen sind nicht geplant. Der Spieler ist immer Römer; es kann aber auch KI-Römer geben.
| Kultur | Baustil | Lage-Präferenz | Kriegsstil | Spezial-Loot |
|---|---|---|---|---|
| Römer (Spieler + KI) | Forum, Insulae, Stein, Ziegel | überall, gern Flüsse/Hügel | Legion, Formationen, Belagerung | Gladius, Lorica |
| Griechen (**erste Fremdkultur, M3**) | Säulen, Marmor, Terrakotta | Küsten, Hügel | Hopliten-Phalanx, Bogenschützen | Bronzerüstung, Philosophen-Schriften |
| Barbaren – gallische Variante | Rundhütten, Palisaden, Oppida auf Hügeln | Wälder, Hügel | Kriegerhaufen, Streitwagen | Torques, Langschwerter |
| Barbaren – germanische Variante | Langhäuser, Holz, verstreute Gehöfte | Taiga, dichte Wälder | Hinterhalte, Speerwerfer | Pelz, Framea |

## Lebendige Welt im Hintergrund
KI-Fraktionen führen auch untereinander Krieg, schließen Bündnisse und plündern sich. Das läuft **unsichtbar als
Simulation**; der Spieler bekommt Meldungen und eine Chronik und sieht die Folgen (Besitzerwechsel, Ruinen,
neue Grenzen), wenn er die Gegend besucht. Siehe ADR-0005.

## Später: Mythologie
Erst nach dem fertigen Kern-Loop. Dann: seltene mythische Gegner (Minotaurus, Zyklop, Gorgone) in
Tempelruinen/Labyrinthen, Götter-Segen als Belohnung für Tempelbau. Fertige Mods dafür stehen in MODPACK.md.

## Spielmodus
Nur Einzelspieler (ADR-0005).

## Was es ausdrücklich NICHT werden soll
- Kein Fantasy-Mittelalter mit Römer-Skin.
- Kein „Gebäude per Klick erscheinen lassen“ als Standard – Bürger bauen sichtbar.
- Keine Systeme, die nur für sich allein existieren (jedes System braucht Input und Output im Kreislauf).
