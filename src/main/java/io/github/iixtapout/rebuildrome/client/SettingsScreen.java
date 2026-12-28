package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;
import java.util.Map;

/**
 * Settings of the mod in plain words: how fast one rises, what things cost, how the world behaves – with three ready-made
 * mixtures. Opened from the mod list and by the button in the skill menu; everything else is in NeoForge's own list of values.
 */
public final class SettingsScreen extends Screen {
    private static final double[] STEPS = {0.25, 0.5, 0.75, 1, 1.25, 1.5, 2, 3, 4, 5}, FROM_ZERO = {0, 0.5, 0.75, 1, 1.25, 1.5, 2, 2.5, 3};
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, DARK = 0xFFE2D1A6, CRIMSON = 0xFF7A1712, INK = 0x3B2414, MUTED = 0x7A6446;
    private static final int ROW = 16, W = 420;

    /** What can be switched off altogether begins at 0. */
    private record Factor(String key, ModConfigSpec.DoubleValue value) {
        double[] steps() { return key.equals("civilstrength") ? new double[]{0.25, 0.5, 0.75, 1, 1.25, 1.5, 2} : List.of("people", "romepeople", "rival", "affairs", "houseprice", "trade", "unrest", "usurpers").contains(key) ? FROM_ZERO : STEPS; }
    }
    private record Switch(String key, ModConfigSpec.BooleanValue value) {}

    private static final List<Factor> FACTORS = List.of(new Factor("glory", RRConfig.SKILLS_GLORY), new Factor("monsters", RRConfig.MONSTER_GLORY),
            new Factor("deeds", RRConfig.DEED_SPEED), new Factor("retinue", RRConfig.RETINUE_XP), new Factor("prices", RRConfig.PRICE_FACTOR),
            new Factor("rewards", RRConfig.REWARD_FACTOR), new Factor("industry", RRConfig.INDUSTRY_FACTOR), new Factor("recovery", RRConfig.RETINUE_RECOVERY), new Factor("growth", RRConfig.SETTLEMENT_GROWTH_SPEED),
            new Factor("people", RRConfig.LIFE_FACTOR),
            new Factor("buildspeed", RRConfig.BUILD_SPEED), new Factor("buildcost", RRConfig.BUILD_COST));
    private static final List<Switch> SWITCHES = List.of(new Switch("spawn", RRConfig.SPAWN_PROTECTION), new Switch("repairs", RRConfig.VILLAGE_REPAIRS), new Switch("bandits", RRConfig.BANDITS_ENABLED), new Switch("tombs", RRConfig.TOMBS_ENABLED), new Switch("pay", RRConfig.ARMY_PAY), new Switch("patrols", RRConfig.LIFE_PATROLS));
    /** The second page: Rome and its senate. */
    private static final List<Factor> ROME_FACTORS = List.of(new Factor("standing", RRConfig.SENATE_SPEED), new Factor("houseprice", RRConfig.DOMUS_COST), new Factor("romepeople", RRConfig.ROME_PEOPLE), new Factor("rival", RRConfig.ROME_RIVAL), new Factor("affairs", RRConfig.ROME_AFFAIRS), new Factor("trade", RRConfig.ROME_TRADE), new Factor("unrest", RRConfig.PROVINCE_UNREST),
            new Factor("civilstrength", RRConfig.CIVIL_STRENGTH), new Factor("usurpers", RRConfig.CIVIL_USURPERS));
    private static final List<Switch> ROME_SWITCHES = List.of(new Switch("rome", RRConfig.ROME), new Switch("romestart", RRConfig.ROME_START), new Switch("senate", RRConfig.SENATE), new Switch("elections", RRConfig.SENATE_ELECTIONS),
            new Switch("votes", RRConfig.SENATE_MOTIONS), new Switch("letters", RRConfig.SENATE_LETTERS), new Switch("lenient", RRConfig.SENATE_LENIENT), new Switch("rubicon", RRConfig.SENATE_RUBICON), new Switch("outfit", RRConfig.SENATE_OUTFIT),
            new Switch("house", RRConfig.DOMUS), new Switch("housefree", RRConfig.DOMUS_FREE), new Switch("romelife", RRConfig.ROME_LIFE), new Switch("figures", RRConfig.ROME_FIGURES), new Switch("carriage", RRConfig.ROME_CARRIAGE), new Switch("ships", RRConfig.SHIPS),
            new Switch("places", RRConfig.ROME_PLACES), new Switch("experts", RRConfig.ROME_EXPERTS), new Switch("ludus", RRConfig.ROME_LUDUS), new Switch("traces", RRConfig.ROME_TRACES), new Switch("provinces", RRConfig.PROVINCES), new Switch("civilwar", RRConfig.CIVIL_WAR));
    /** Ready-made mixtures, in the order of {@link #FACTORS}; what comes after them there stays as it is. */
    private static final Map<String, double[]> MIXTURES = new java.util.LinkedHashMap<>();
    static {
        MIXTURES.put("easy", new double[]{2, 1.5, 2, 2, 0.5, 1.5, 2, 0.5, 1, 1, 2, 0.5});
        MIXTURES.put("normal", new double[]{1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1});
        MIXTURES.put("hard", new double[]{0.5, 0.75, 0.5, 0.5, 1.5, 0.75, 0.5, 1.5, 1.25, 1, 0.75, 1.5});
    }

    private final Screen before;
    private final boolean rome;
    private final List<Factor> factors;
    private final List<Switch> switches;
    private int left, top, H;

    public SettingsScreen(Screen before) { this(before, false); }

    public SettingsScreen(Screen before, boolean rome) {
        super(Component.translatable(rome ? "rebuildrome.settings.rome.title" : "rebuildrome.settings.title"));
        this.before = before;
        this.rome = rome;
        factors = rome ? ROME_FACTORS : FACTORS;
        switches = rome ? ROME_SWITCHES : SWITCHES;
    }

    /** On somebody else's server the values belong to the server. */
    private static boolean mine() {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null || mc.hasSingleplayerServer();
    }

    private static int step(double[] steps, double v) {
        int best = 0;
        for (int i = 1; i < steps.length; i++) if (Math.abs(steps[i] - v) < Math.abs(steps[best] - v)) best = i;
        return best;
    }

    private static Component factor(double v) {
        String s = (v == Math.rint(v) ? Integer.toString((int) v) : Double.toString(v)).replace('.', Component.translatable("rebuildrome.settings.comma").getString().charAt(0));
        return Component.literal("× " + s);
    }

    private final class Slider extends AbstractSliderButton {
        private final Factor f;

        Slider(Factor f, int x, int y, int w) {
            super(x, y, w, ROW - 1, Component.empty(), step(f.steps(), f.value.get()) / (double) (f.steps().length - 1));
            this.f = f;
            updateMessage();
            setTooltip(Tooltip.create(Component.translatable("rebuildrome.settings." + f.key + ".hint")));
        }

        @Override protected void updateMessage() { setMessage(factor(f.value.get())); }

        @Override public void renderWidget(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float partial) { io.github.iixtapout.rebuildrome.client.RomanButton.slider(g, getX(), getY(), getWidth(), getHeight(), value, getMessage(), isHoveredOrFocused(), active); }

        @Override protected void applyValue() {
            double[] steps = f.steps();
            int i = (int) Math.round(value * (steps.length - 1));
            value = i / (double) (steps.length - 1);
            if (f.value.get() != steps[i]) f.value.set(steps[i]);
        }
    }

    /** The first page has a row of ready-made mixtures above. */
    private int from() { return rome ? 24 : 48; }

    /** The factors stand in two columns. */
    private int rows() { return (factors.size() + 1) / 2; }
    private int factorX(int k) { return k >= rows() ? W / 2 : 0; }
    private int factorY(int k) { return k % rows() * ROW; }

    private void small(GuiGraphics g, Component c, int x, int y, int most) {
        float s = Math.min(1, most / (float) Math.max(1, font.width(c)));
        g.pose().pushPose();
        g.pose().translate(x, y + (1 - s) * 4, 0);
        g.pose().scale(s, s, 1);
        g.drawString(font, c, 0, 0, INK, false);
        g.pose().popPose();
    }

    @Override
    protected void init() {
        H = from() + rows() * ROW + (switches.size() + 2) / 3 * 18 + (mine() ? 18 : 32);
        left = (width - W) / 2;
        top = Math.max(4, (height - H) / 2);
        boolean mine = mine();
        int bw = (W - 24) / 3, i = 0;
        if (!rome) for (var m : MIXTURES.entrySet()) {
            Button b = RomanButton.builder(Component.translatable("rebuildrome.settings.mix." + m.getKey()), x -> {
                for (int k = 0; k < m.getValue().length; k++) FACTORS.get(k).value.set(m.getValue()[k]);
                rebuildWidgets();
            }).bounds(left + 8 + i++ * (bw + 4), top + 24, bw, 18).build();
            b.setTooltip(Tooltip.create(Component.translatable("rebuildrome.settings.mix." + m.getKey() + ".hint")));
            b.active = mine;
            addRenderableWidget(b);
        }
        Button music = RomanButton.builder(Component.translatable("rebuildrome.settings.music"), x -> minecraft.setScreen(new io.github.iixtapout.rebuildrome.client.music.MusicScreen(this))).bounds(left + W - 62, top + 1, 58, 16).build();
        music.setTooltip(Tooltip.create(Component.translatable("rebuildrome.settings.music.hint")));
        addRenderableWidget(music);
        for (int k = 0; k < factors.size(); k++) {
            Slider s = new Slider(factors.get(k), left + factorX(k) + 108, top + from() + factorY(k), 92);
            s.active = mine;
            addRenderableWidget(s);
        }
        for (int k = 0; k < switches.size(); k++) {
            Switch s = switches.get(k);
            Button b = RomanButton.builder(label(s), x -> {
                s.value.set(!s.value.get());
                x.setMessage(label(s));
            }).bounds(left + 8 + k % 3 * (bw + 4), top + from() + 1 + rows() * ROW + k / 3 * 18, bw, 17).build();
            b.setTooltip(Tooltip.create(Component.translatable("rebuildrome.settings." + s.key + ".hint")));
            b.active = mine;
            addRenderableWidget(b);
        }
        Button all = RomanButton.builder(Component.translatable("rebuildrome.settings.all"), x -> ModList.get().getModContainerById(RebuildRome.MOD_ID)
                .ifPresent(c -> minecraft.setScreen(new ConfigurationScreen(c, this)))).bounds(left + 8, top + H - 13, bw, 18).build();
        all.active = mine;
        addRenderableWidget(all);
        addRenderableWidget(RomanButton.builder(Component.translatable(rome ? "rebuildrome.settings.page.back" : "rebuildrome.settings.page.rome"), x -> {
            if (mine()) RRConfig.SPEC.save();
            minecraft.setScreen(new SettingsScreen(before, !rome));
        }).bounds(left + 12 + bw, top + H - 13, bw, 18).build());
        addRenderableWidget(RomanButton.builder(Component.translatable("gui.done"), x -> onClose()).bounds(left + W - 8 - bw, top + H - 13, bw, 18).build());
    }

    private static Component label(Switch s) {
        return Component.translatable("rebuildrome.settings." + s.key).append(": ").append(Component.translatable(s.value.get() ? "options.on" : "options.off"));
    }

    @Override
    public void onClose() {
        if (mine()) RRConfig.SPEC.save();
        minecraft.setScreen(before);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        if (minecraft.level == null) super.renderBackground(g, mx, my, partial);
        else renderTransparentBackground(g);
        int bottom = top + H + 10;
        g.fill(left - 4, top - 4, left + W + 4, bottom + 4, BORDER);
        g.fill(left - 2, top - 2, left + W + 2, bottom + 2, GOLD);
        g.fill(left, top, left + W, bottom, PARCHMENT);
        g.fill(left, top, left + W, top + 19, CRIMSON);
        g.fill(left, top + 18, left + W, top + 19, GOLD);
        for (int k = 0; k < rows(); k += 2) g.fill(left + 4, top + from() - 1 + k * ROW, left + W - 4, top + from() - 1 + (k + 1) * ROW, DARK);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        g.drawCenteredString(font, title, left + W / 2, top + 6, 0xFFE8C766);
        for (int k = 0; k < factors.size(); k++)
            small(g, Component.translatable("rebuildrome.settings." + factors.get(k).key), left + 10 + factorX(k), top + from() + 4 + factorY(k), 96);
        if (!mine()) g.drawCenteredString(font, Component.translatable("rebuildrome.settings.server").withColor(MUTED), left + W / 2, top + H - 24, MUTED);
    }
}
