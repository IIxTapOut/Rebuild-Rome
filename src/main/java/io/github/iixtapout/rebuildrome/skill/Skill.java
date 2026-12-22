package io.github.iixtapout.rebuildrome.skill;

import java.util.List;

/**
 * One node of the skill tree (data/&lt;ns&gt;/rebuildrome/skills/&lt;branch&gt;.json).
 *
 * @param effect    what it does: "attribute" (with {@code attribute} and {@code operation}), a key handled in {@link SkillService},
 *                  or for active skills a key handled in {@link ActiveSkills}
 * @param amount    value per rank
 * @param unit      how the menu shows the value: "percent", "points", "hearts", "seconds" or "number"
 * @param cooldown  seconds between two uses; more than 0 makes it an active skill (set off with a key)
 * @param deed      not empty = cannot be bought: its ranks come from deeds counted under this name ({@link Deeds})
 * @param goal      how many deeds the first rank needs; rank n needs n times as many more
 */
public record Skill(String id, String branch, int row, int column, String icon, int ranks, List<String> requires, String effect,
                    String attribute, String operation, double amount, String unit, int cooldown, String deed, int goal) {

    public boolean active() { return cooldown > 0; }

    public boolean earned() { return !deed.isEmpty(); }

    /**
     * A banner of the tree.
     *
     * @param page   "tree", "ways" or "deeds"
     * @param way    a way of life: of all such branches only one can be followed
     * @param points points that must have been gathered before anything here can be learnt
     * @param gates  per row: ranks needed in the rows above
     */
    public record Branch(String id, int order, String icon, int color, String page, boolean way, int points, List<Integer> gates, List<Skill> skills) {
        public int gate(int row) { return gates.isEmpty() ? 0 : gates.get(Math.min(row, gates.size() - 1)); }
    }
}
