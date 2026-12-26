# Eigene Gladiatorenschule

Der Ludus Magnus neben dem Kolosseum war Kulisse. Jetzt kann man ihn kaufen. Code: `rome/ludus/` (Zahlen ohne Minecraft in `LudusRules`, Ablauf in `LudusService`, die Männer im Hof in `LudusYard`), Menü `client/LudusScreen`.
Öffnen: bei Brocchus, `/rom ludus`, oder einen Kämpfer im Hof anklicken.

## Kaufen und Männer aufnehmen
- **Preis:** 220 Denare, Freunde von Brocchus zahlen bis zu einem Drittel weniger. Zwei seiner Männer kommen mit. Ausbau für 140 und 240 Denare: 3, 5, 7 Zellen, und es kommen bessere Leute auf den Markt.
- **Markt:** alle drei Tage drei neue, immer drei verschiedene Kampfarten. Freie Römer mit Vertrag oder Leute aus anderen Völkern. Begabung (keine, etwas, begabt, außergewöhnlich) ist die Grenze: 55, 70, 85, 100.
- **Gefangene** aus den eigenen Städten (`gefangene.md`) kann man umsonst aufnehmen. Wer schon Soldat war, kann mehr.
- **Unterhalt:** 1 bis 3 Denare je Mann und Tag, aus der Kasse der Schule, sonst aus dem Beutel. Ohne Geld lernen sie nur ein Drittel.

## Ausbilden
Jeder hat drei Werte von 0 bis 100, einer davon wird jeden Tag geübt (die anderen wachsen ein wenig mit):
- **Kraft:** härtere Schläge. **Deckung:** mehr Leben, kürzer verletzt, eher begnadigt. **Auftritt:** mehr Ruhm und Preisgeld.
- 30 ist gewöhnlich. Mit 80/80 gewinnt er gegen einen gewöhnlichen Mann seiner Art neun von zehn Kämpfen (gemessen, siehe `arena.md`).
- Rang nach Können und Siegen: Neuling, Tiro, Veteran, Zweiter Pfahl, Erster Pfahl.
- Bei Tag üben sie im Hof, wenn jemand in der Nähe ist: Paare umkreisen sich, andere schlagen auf die Pfähle, der Lehrer schaut zu. Wer noch keine Schule hat, sieht dort die Männer von Brocchus.

## Kämpfen
- **Öffentliche Spiele** (`rom-lebt.md`): Die zwei Bekanntesten, die gesund sind und antreten dürfen, kämpfen mit. Wer im Kolosseum sitzt, sieht seinen Mann und kann auf ihn wetten. Sonst wird der Kampf am Morgen ausgerechnet.
- **Herausforderungen:** alle zwei Tage drei andere Schulen. Man bekommt einen Platz im Kolosseum, und der Kampf beginnt. Die Aussicht auf Sieg steht vorher da.

| Art | Preisgeld | Besonderes |
|---|---|---|
| Zweikampf | × 1 | |
| Zwei gegen zwei | × 1,9 | zwei eigene Männer, oder **der Spieler selbst neben seinem Kämpfer** |
| Tierkampf | × 1,15 | Löwe oder Bär |
| Ohne Gnade | × 2,1 | wer verliert, stirbt vielleicht (8 bis 60 %, weniger mit Deckung und Ruhm). Nur hier. |

- Manchmal kommt die Schule des Rivalen. Ein Sieg schadet ihm, eine Niederlage hilft ihm.
- Danach: Ruhm, Preisgeld in die Kasse, der Verlierer liegt ein bis drei Tage (ein Feldarzt verkürzt das, `fachleute.md`), ein Sieg am Tag bringt +1 Gunst der Popularen. Ruhm verblasst um 0,6 am Tag.

## Das Holzschwert
Ab fünf Siegen oder 60 Ruhm kann man einen Mann freilassen. Das Volk dankt es (Popularen +3 bis +15), Gallus auch. Was wird aus ihm?
- **Leibwache:** bekommt den Namen einer Arenalegende (`leibwache.md`) und wird dritter Leibwächter im Gefolge (`gefolge.md`, `retinue/rudiarius.json`), beginnt je nach Können mit höherem Rang. Einen gibt es, man kann ihn nicht anwerben.
- **Lehrer:** die anderen lernen bis zu 90 % schneller.
- **Soldat:** folgt als erfahrener Soldat ohne Sold.
- **Nach Hause:** noch mehr Dank.
- Ereignis **„Sie rufen nach …“** (`ereignisse.md`) ab 55 Ruhm: freilassen, an Corvus abgeben, Wein für alle oder die Tür zumachen.

## Verzahnt mit
- **Bürgerkrieg** (`buergerkrieg.md`): Im Kampf um Rom stehen bis zu vier gesunde Gladiatoren an der Seite des Spielers. Wer fällt, wird in die Schule getragen und liegt sechs Tage.
- **Passanten** reden über den Bekanntesten (ab 25 Ruhm).

## Technik
- Figuren im Hof sind `NoAi`, leben nur im Speicher und verschwinden, wenn niemand näher als 60 Blöcke ist. Höchstens sieben plus Lehrer.
- `ArenaMatch.Kind.SIDE` = Spieler und Mann zusammen. `Fighter` trägt Schlagkraft und Leben als Faktor.
- Einstellung `rome.ludus`. Konsole: `ludus …` (`LudusConsole`). Tests: `LudusRulesTest`, `LudusGameTests`, `RomeSchool` (Hof, zwei echte Kämpfe im Kolosseum).
