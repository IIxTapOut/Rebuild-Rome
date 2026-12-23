# ADR-0011: Naturalist als Tierwelt

**Status:** angenommen · 2026-12-23

## Frage
Großwildjagd, Löwen in der Arena und später Kriegselefanten brauchen Tiere mit Modellen, Animationen und Verhalten. Selbst bauen oder eine Mod nutzen?

## Entscheidung
**Naturalist 2.0.7** (Modrinth, 1.21.1 NeoForge, ohne Abhängigkeiten, Lizenz MIT laut Mod-Datei, 12 Mio. Downloads) kommt ins Paket. Es bringt Löwe, Bär, Eber, Hirsch und
einen Elefanten, der Sattel, Truhe und Banner trägt und geritten werden kann. Das ist die Grundlage für Punkt 7.

- Wir sprechen die Tiere nur über ihre **Entity-IDs in JSON** an (`beasts/*.json`, `gladiators/lion.json`), es gibt keine Abhängigkeit im Code.
- Fehlt die Mod, fallen Bestien auf Vanilla-Tiere zurück oder entfallen, die Tierkämpfe der Laufbahn ebenso.
- Unpassende Tiere schaltet `pack/config/naturalist-server.toml` ab.

## Verworfen
- Alex's Mobs: nur inoffizielle Portierungen, viele Fantasietiere.
- Eigene Modelle: viel Arbeit für ein schlechteres Ergebnis.
