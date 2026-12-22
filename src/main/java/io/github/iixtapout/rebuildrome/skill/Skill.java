package io.github.iixtapout.rebuildrome.skill;

import java.util.List;

/**
 * One node of the skill tree (data/&lt;ns&gt;/rebuildrome/skills/&lt;branch&gt;.json).
 *
 * @param effect    what it does: "attribute" (with {@code attribute} and {@code operation}) or a key handled in {@link SkillService}
 * @param amount    value per rank
 * @param unit      how the menu shows the value: "percent", "hearts", "seconds" or "number"
 */
public record Skill(String id, String branch, int row, int column, String icon, int ranks, List<String> requires, String effect,
                    String attribute, String operation, double amount, String unit) {

    /** A branch of the tree: order on the parchment, icon and colour of its banner. */
    public record Branch(String id, int order, String icon, int color, List<Skill> skills) {}
}
