# System: Kriegselefanten

Finn (22.12., Punkt 7; 23.12. 15:01): Kriegselefanten auf Grundlage einer Mod. Tier: `naturalist:elephant` (ADR-0011), angesprochen nur über die ID. Fehlt die Mod,
kämpft der Mann zu Fuß.

## Was der Spieler sieht
- **Karthager ab Dorfstufe 4** halten einen, ab Stufe 5 zwei Elefanten vor den Toren. In Feldzügen und großen Überfällen reiten sie mit.
- **Als Hilfstruppe** aus einer karthagischen Stadt (Provinz oder Bündnis, Stufe 4) für 80 Denare. Im Befehlsmenü gehören sie zu den Reitern.
- **Angriff:** Anlauf ab 7 Blöcken, wer im Weg steht, wird niedergetrampelt, dann Rüssel und Stoßzähne alle 1,5 s. Der Mann im Turm wirft acht Speere.
- **Schwächen:** Speere und Wurfspeere +25 %, Feuer und schwere Wunden (unter 35 % Leben, einmal). Dann geht er durch und trampelt Freund und Feind nieder.
- **Pferde scheuen** auf 7 Blöcke für gut eine Sekunde, danach hat der Reiter sie kurz im Griff.
- **Ohne Reiter** läuft er vom Feld. Hat er sich beruhigt (10 s), kann man ihn anklicken: Er gehört dann dem Spieler, gesattelt, mit Decke und Turm.

## Werte
| | |
|---|---|
| Leben / Rüstung | 260 / 12 |
| Rüssel / wer danebensteht | 24 / 13, gegen Spieler 55 % davon |
| Niedertrampeln | 3 + 34 × Tempo (im Anlauf 13) |
| Tempo | Schritt 3, Trab 4, Angriff 5,8 Blöcke/s |
| Turm | hält 45 % der Pfeile von der Besatzung ab |

| 1 Elefant gegen (`-PtacticsBalance=[elephant]`, je 4 Kämpfe) | Überlebende |
|---|---|
| 4 Hastati, 6 Hastati, 4 Veliten, 4 Equites | 1 : 0 |
| 4 Triarier | 0 : 3,5 |
| 4 Prätorianer | 0 : 4 |

## Technik (`military/elephant/`)
- Ein gerittener Naturalist-Elefant läuft dahin, wohin sein Reiter **blickt**, und so schnell, wie der sich **nach vorn** lehnt (`yRot`, `zza`). `ElephantGoal` sitzt
  deshalb auf dem Tier, lenkt aber den Reiter. Es darf **keine Flags** haben: Vanilla sperrt Bewegungs-Goals eines Tieres, das ein Mob reitet.
- Außerhalb des Kampfes folgt das Tier dem Pfad, den die Befehle des Reiters gesetzt haben (die Navigation eines Reiters ist die seines Reittiers). So funktionieren
  Halten, Folgen, Streife und Marsch ohne eigenen Code.
- `WarElephants` hält alles zusammen: Mannschaft, Panik, Einfangen; Feinde, die den Mann im Turm angreifen, bekommen das Tier als Ziel. Treffer zählen als Treffer des
  Reiters (Seiten, Konter, Erfahrung).
- Bild: `client/elephant/HowdahLayer` hängt Decke, Turm, Stirnplatte und Mahut an die Modellteile `body` und `neck`, gefunden über ihren Namen. Textur
  `tools/elephant_gear.py`. Welche Elefanten geschmückt sind, sagt das Attachment `PEOPLE`.
- Tests: `ElephantRulesTest`, `ElephantGameTests` (Befehl, Angriff, Pferde, Feuer und Einfangen). Bild: Konsole `scene hannibal`, `people one carthaginian war_elephant`.
