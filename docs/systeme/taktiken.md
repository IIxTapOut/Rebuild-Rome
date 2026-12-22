# System: Taktiken (Schildwall, Testudo, Phalanx)

Stand 22.12.2026. Paket `military/tactics/`, Darstellung `client/tactics/` + zwei Client-Mixins (ADR-0006).

## Was der Spieler hat
- **Taste H** (`key.rebuildrome.legion_menu`): Menü „Legionsbefehle“ – Taktiken 1–3, Befehle 4–8 (Klick oder Ziffer).
  Dieselben Taktiken stehen im Reiter „Legion“ der Rekrutierungstafel (Antreten vor der Tafel).
- **Vorrücken** = Punkt, auf den man schaut (bis 64 Blöcke), **Folgen**, **Halten** (Front dreht zum Feind),
  **Sturmangriff** (löst auf, greift dort an, wohin man blickt), **Auflösen**.
- Rufweite 80 Blöcke. Bogenschützen/Plänkler stellen sich hinter den Block, Reiter an die Flanken und kämpfen normal.
- Plakette links am Bildschirm: Taktik, Männer, Modus („Flanke bedroht!“), Balken = Ordnung.
- Wer als Spieler **in** der eigenen Testudo/im Schildwall steht, ist mit gedeckt (90 % des Pfeilschutzes).

| Taktik | braucht | Pfeile | Nahkampf vorn | offen | Marsch |
|---|---|---|---|---|---|
| Schildwall | 4 Schildträger | 70 % abgewehrt (vorn) | −30 % Schaden | hinten +15 % | 2,3 Blöcke/s |
| Testudo | 6 Scuta | **97 %** (hinten 90 %) | −20 %, teilt nur 70 % aus | hinten +20 % | 1,5 Blöcke/s |
| Phalanx | 6 Speere/Sarissen | 35 % (vorn) | −25 %, hält Gegner auf Abstand | Flanke +15 %, hinten +30 % | 1,9 Blöcke/s |

Alles skaliert mit der **Ordnung** (Anteil der Männer am Platz: unter 40 % kein Schutz, ab 80 % voller Schutz).
Ein Pilum, das im Schild steckt, nimmt dem Mann 5 s die Deckung; Rhomphaia/Falx umgehen den Schild zur Hälfte.

## Aufbau
- `Tactic`, `Stance`, `FormationLayout` (Plätze, Zuteilung: Offizier vorn rechts, Schilde vorn, Sarissen dahinter,
  Adlerträger in die Mitte), `TacticRules` (Zahlen), `TacticChooser` (KI-Entscheidung) – rein, mit Unit-Tests.
- `Formation` (Anker = Mitte der Frontreihe, Blickrichtung, Modus), `FormationState` (SavedData; nur Spieler-Formationen
  werden gespeichert), `FormationService` (Marsch über echten Pfad, Schwenken, Lücken schließen, **Verengen an Toren**).
- `FormationGoal` ersetzt im Dienst **alle** Goals des Soldaten (werden beim Auflösen zurückgegeben) – so kann kein
  Recruits-Ziel die Reihe sprengen, ohne dass wir Recruits-Interna kennen müssen.
- `TacticsOrders` (Spielerbefehle), `TacticsAI` (Kommandant ohne Spieler: ≥4 Mann einer Fraktion, Feind in 32 Blöcken).
  Umgangene KI-Formationen lösen sich nach ~2 s auf, geschlagene Gegner werden verfolgt.
- Welche Taktik ein Volk kennt: `personality.tactics` in der Kultur-JSON (Rom alle drei, Griechen Phalanx+Schildwall,
  Barbaren Schildwall, Skythen keine).
- Haltung: Attachment `rebuildrome:stance` (synchronisiert), gezeichnet in `StancePoses`.

## Bemalte Schilde
`GearSpec`: `item@farbe;muster/farbe;…|andere Bemalung|…` – je Soldat wird eine Bemalung gezogen (Banner-Muster von
Minecraft und Epic Knights). Rom rot/gelb mit Strahlen, Hopliten je „Stadt“ ein Zeichen, Barbaren bunt.

## Messen und ansehen
- `./gradlew runGameTestServer -PtacticsBalance[=phalanx]` – Schlachten mit/ohne Taktik, Ergebnis `[Balance]` im Log.
- `tools/autotest.sh -Pscene=console` – ferngesteuerter Client: Zeilen an `run/autotest.cmd` anhängen
  (`scene testudo|shieldwall|phalanx|spartans|germans|arrows|battle|charge|legion`, `cam`, `wait`, `shot`, `order`, `quit`);
  Haltungen live nachstellen über `run/stances.properties` + `poses`.

Messung 22.12. (12 gegen 12, Überlebende): Phalanx–Gallier 12:0, Phalanx–Legion 0:8 (ohne Taktik 1:7),
Phalanx–Reiter 8:1 (ohne 12:0), Legion–Bogenschützen 12:0, Germanen–Legion 0:12. **Rom ist insgesamt klar stärker** –
gewollt für den Spieler, gehört aber in die Gesamt-Balance (Punkt 5 der Liste).

## Ideen für später
Keil (cuneus) für Germanen/Gallier, Kreis der Skythen, Orbis (Rundumverteidigung), Sold/Moral-Einfluss.
