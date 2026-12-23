package io.github.iixtapout.rebuildrome.military.combat;

/**
 * Rock-paper-scissors between unit types, deliberately mild (Finn 21.12.: "must not be overpowered"): at most +25 %
 * damage for the right match-up, at most −15 % for the wrong one. Equipment, elite status and numbers stay more
 * important. Pure (unit-tested).
 *
 * Types: infantry, heavy_infantry, pikeman, skirmisher, archer, cavalry, horse_archer, elephant (null = player/other: neutral).
 */
public final class CounterRules {
    private CounterRules() {}

    public static final double MAX_BONUS = 1.25, MAX_MALUS = 0.85;

    /**
     * @param attacker      type of the attacking unit (null = not a unit)
     * @param target        type of the target unit (null = not a unit)
     * @param spear         the attacker holds a spear/pike
     * @param targetMounted the target sits on a horse (also players)
     */
    public static double multiplier(String attacker, String target, boolean spear, boolean targetMounted) {
        double m = 1.0;
        boolean horse = targetMounted || "cavalry".equals(target) || "horse_archer".equals(target);
        if (horse && (spear || "pikeman".equals(attacker))) m *= 1.25;              // spears and pikes stop riders
        if (attacker != null && target != null) {
            switch (attacker) {
                case "cavalry" -> {
                    if (target.equals("archer")) m *= 1.25;                          // riders run down archers
                    else if (target.equals("horse_archer")) m *= 1.15;               // … and horse archers they catch
                    else if (target.equals("skirmisher")) m *= 1.2;
                    else if (target.equals("pikeman")) m *= 0.85;                    // … but not into a wall of pikes
                }
                case "archer" -> {
                    if (target.equals("pikeman")) m *= 1.2;                          // slow pike blocks are easy targets
                    else if (target.equals("heavy_infantry")) m *= 0.85;             // heavy armour and big shields
                }
                case "horse_archer" -> {
                    if (target.equals("pikeman")) m *= 1.2;                          // shot from the saddle, out of reach
                    else if (target.equals("infantry")) m *= 1.1;
                    else if (target.equals("heavy_infantry")) m *= 0.85;
                }
                case "skirmisher" -> {
                    if (target.equals("archer")) m *= 1.2;
                    else if (target.equals("heavy_infantry")) m *= 0.9;
                }
                case "infantry" -> {
                    if (target.equals("pikeman")) m *= 1.2;                          // swordsmen get past the pike points
                    else if (target.equals("skirmisher")) m *= 1.1;
                }
                case "heavy_infantry" -> {
                    if (target.equals("infantry") || target.equals("skirmisher")) m *= 1.1;
                }
                case "pikeman" -> {
                    if (target.equals("infantry")) m *= 0.9;                          // swordsmen inside the pikes
                }
                case "elephant" -> {
                    if (target.equals("cavalry") || target.equals("horse_archer")) m *= 1.15;
                    else if (target.equals("skirmisher")) m *= 0.85;                  // light men jump out of the way
                }
                default -> { }
            }
            if (target.equals("elephant")) switch (attacker) {
                case "skirmisher" -> m *= 1.25;                                      // javelins from all sides
                case "archer", "horse_archer", "cavalry" -> m *= 0.85;               // thick hide, shying horses
                default -> { }
            }
        }
        return Math.max(MAX_MALUS, Math.min(MAX_BONUS, m));
    }

    /** Battle rage takes hold below this share of health: early in the chosen men, late in ordinary warriors. */
    public static float rageBelow(boolean elite) { return elite ? 0.5f : 0.35f; }

    /** Spartiates' shield wall: blows from the front are partly caught by the hoplon. */
    public static double shieldwall(double attackAngleDegrees) {
        return Math.abs(attackAngleDegrees) <= 60 ? 0.75 : 1.0;
    }
}
