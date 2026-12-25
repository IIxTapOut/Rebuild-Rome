# Orte in Rom: Schenke, Thermen, Tempel, Bibliothek

Baustein 7 aus `../konzept/rom-und-reich.md`: Orte, die bisher Kulisse waren, haben einen Nutzen. Code: `rome/places/` (Regeln ohne Minecraft in `PlaceRules`), Menü `client/PlaceScreen`, Bilder darüber `tools/places.py`.

## Hinkommen
- `/rom orte` oder Knopf „Orte“ im Kalender zeigt alle vier: Entfernung, Richtung und was es dort heute gibt.
- Vor jedem steht von morgens bis abends jemand mit blauem Namen (`Haunt`): Bademeister, Priester, Bibliothekar. In der Schenke ist es Syrus. Ansprechen öffnet die Seite, ebenso `/rom schenke`, `thermen`, `tempel`, `bibliothek`.
- Man muss dort sein (16 Blöcke um das Gebäude). Ausnahmen: Die Bibliothek geht auch in der eigenen Bibliothek, der Tempel auch im eigenen Hausheiligtum (`haus-in-rom.md`).

| Ort | Gebäude |
|---|---|
| Schenke | `officina/caupona`, viermal in der Stadt |
| Thermen | `campus/thermae_maximae` |
| Tempel | `forum/capitolium` |
| Bibliothek | `campus/forum_traiani` |

## Schenke
- **Gerüchte** (täglich, 8 bis 20 Denare), alle wahr: ein Räuberlager kommt auf die Karte; der Bericht eines Spähers über eine fremde Stadt; welche Ware demnächst knapp wird; etwas, das dem Rivalen schadet (Stärke −6).
  Die knappe Ware ist echt: Alle fünf Tage fehlt eine drei Tage lang, zwei Tage vorher hört man davon (`TradeService.scarce`).
- **Runde ausgeben**, einmal am Tag: Gunst der Popularen +3, Syrus, Gallus und Brocchus +2.
- **Würfeln**, fünf Spiele am Tag, Einsatz 5, 10 oder 20: drei Würfel, einmal nachwerfen, danach der andere. Drei gleiche schlagen ein Paar, ein Paar schlägt die Augen. Fast gerecht, vernünftig gespielt −2 % (`PlaceRulesTest`).
- **Wer sucht Arbeit?** → `fachleute.md`.

## Thermen
Eintritt 2 Denare, einmal am Tag: heilt, nimmt schlechte Wirkungen, gibt zehn Minuten zusätzliche Herzen. Drinnen sind jeden Tag drei der Menschen mit Namen (`roemer.md`). Mit jedem kann man über eins von vier Themen reden. Zwei Themen liebt
jeder (+7), zwei mag er nicht (−4), der Rest bringt +2. Was man erfährt, steht beim nächsten Mal daneben (♥ ✖ ·).

## Tempel
Ein Opfer am Tag für einen von sechs Göttern. Günstige Zeichen: Der Gott ist drei Tage mit dir, unklare: halb so lange, sonst schweigt er. Ein neuer Gott löst den alten ab.

| Opfer | günstig |
|---|---|
| 16 Weizen und eine Honigflasche | 60 % |
| ein ausgewachsenes Tier an der Leine | 80 % |
| 4 Goldbarren | 92 % |

Dazu +5 % je Stufe des Hausheiligtums und +5 %, wenn die Vestalin Cornelia eine Freundin ist. Iuppiter hilft im Senat, Mars den Soldaten im Angriff, Minerva in der Abwehr, Mercurius beim Handel und gegen Räuber, Ceres den
Rohstoffgebäuden, Fortuna bei Aufträgen. Zahlen in `PlaceRules.God`.

## Bibliothek
Elf Schriften (`PlaceRules.Scroll`), 20 bis 50 Denare. Die Abschrift dauert zwei bis vier Tage, dann bringt sie ein Bote. Jede hilft **für immer** ein wenig, zum Beispiel Caesar +4 % Schaden der Soldaten oder Columella +10 % Rohstoffe.
Immer nur eine zugleich, mit einer Bibliothek im eigenen Haus zwei.

## Technik
- `Boons.value(Spieler, Wirkung)` zählt Schriften und Gott zusammen. `SkillService.value` rechnet es dazu, deshalb wirkt alles dort, wo auch die Fähigkeiten wirken. Vier Wirkungen gibt es nur hier: `industry`, `recovery`, `votes`, `safe_roads`.
- Neue Schrift oder neuer Gott: Eintrag im Enum, Texte `rebuildrome.scroll.<id>` oder `rebuildrome.god.<id>`, für eine neue Wirkung `rebuildrome.boon.<wirkung>`.
- Bilder über den Menüs: `python3 tools/places.py`, 344 × 50 Pixel.

## Einstellungen
`rome.places` (Einstellungen → „Rom und Senat …“ → „Orte in Rom“).

## Tests
Unit `PlaceRulesTest`, GameTest `PlaceGameTests`. Konsole: `rome place [ort] …`, `haunt <ort>` (davor), `city watch keeper:<ort> 0 5`.
