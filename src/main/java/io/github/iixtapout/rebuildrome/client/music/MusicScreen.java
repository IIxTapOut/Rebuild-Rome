package io.github.iixtapout.rebuildrome.client.music;

import io.github.iixtapout.rebuildrome.core.RRClientConfig;
import io.github.iixtapout.rebuildrome.music.Tunes;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/** The music of the peoples: how loud, how often, and every piece to listen to. */
public final class MusicScreen extends Screen {
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, DARK = 0xFFE2D1A6, CRIMSON = 0xFF7A1712, INK = 0x3B2414, MUTED = 0x7A6446;
    private static final int W = 420, H = 259, ROW = 18, LIST = 74, NAMES = 88;

    private final Screen before;
    private final Set<String> peoples = new LinkedHashSet<>();
    private final List<Button> pieces = new ArrayList<>();
    private int left, top;

    public MusicScreen(Screen before) {
        super(Component.translatable("rebuildrome.music.title"));
        this.before = before;
        Tunes.ALL.forEach(t -> peoples.add(t.people()));
    }

    private static final class Slider extends AbstractSliderButton {
        private final DoubleFunction<Component> text;
        private final DoubleConsumer set;

        Slider(int x, int y, int w, double v, DoubleFunction<Component> text, DoubleConsumer set) {
            super(x, y, w, 17, Component.empty(), v);
            this.text = text;
            this.set = set;
            updateMessage();
        }

        @Override protected void updateMessage() { setMessage(text.apply(value)); }
        @Override public void renderWidget(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float partial) { io.github.iixtapout.rebuildrome.client.RomanButton.slider(g, getX(), getY(), getWidth(), getHeight(), value, getMessage(), isHoveredOrFocused(), active); }

        @Override protected void applyValue() { set.accept(value); }
    }

    private static Component state(String key, ModConfigSpec.BooleanValue v) { return Component.translatable("rebuildrome.music." + key).append(": ").append(Component.translatable(v.get() ? "options.on" : "options.off")); }

    private Button toggle(String key, ModConfigSpec.BooleanValue v, int x, int y, int w) {
        Button b = io.github.iixtapout.rebuildrome.client.RomanButton.builder(state(key, v), q -> { v.set(!v.get()); q.setMessage(state(key, v)); }).bounds(x, y, w, 17).build();
        b.setTooltip(Tooltip.create(Component.translatable("rebuildrome.music." + key + ".hint")));
        return b;
    }

    /** 0 … 10 minutes in steps that grow. */
    private static final int[] PAUSES = {0, 15, 30, 60, 90, 120, 180, 300, 600};

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(4, (height - H) / 2);
        pieces.clear();
        int half = (W - 20) / 2;
        addRenderableWidget(toggle("enabled", RRClientConfig.MUSIC, left + 8, top + 24, half));
        addRenderableWidget(toggle("titles", RRClientConfig.MUSIC_TITLES, left + 12 + half, top + 24, half));
        Slider loud = new Slider(left + 8, top + 43, half, RRClientConfig.MUSIC_VOLUME.get(), v -> Component.translatable("rebuildrome.music.volume", Math.round(v * 100)), v -> RRClientConfig.MUSIC_VOLUME.set(Math.round(v * 100) / 100.0));
        loud.setTooltip(Tooltip.create(Component.translatable("rebuildrome.music.volume.hint")));
        addRenderableWidget(loud);
        int at = 0;
        for (int i = 1; i < PAUSES.length; i++) if (Math.abs(PAUSES[i] - RRClientConfig.MUSIC_PAUSE.get()) < Math.abs(PAUSES[at] - RRClientConfig.MUSIC_PAUSE.get())) at = i;
        Slider pause = new Slider(left + 12 + half, top + 43, half, at / (double) (PAUSES.length - 1), v -> {
            int s = PAUSES[(int) Math.round(v * (PAUSES.length - 1))];
            return s == 0 ? Component.translatable("rebuildrome.music.pause.none") : s < 120 ? Component.translatable("rebuildrome.music.pause.seconds", s) : Component.translatable("rebuildrome.music.pause.minutes", s / 60);
        }, v -> RRClientConfig.MUSIC_PAUSE.set(PAUSES[(int) Math.round(v * (PAUSES.length - 1))]));
        pause.setTooltip(Tooltip.create(Component.translatable("rebuildrome.music.pause.hint")));
        addRenderableWidget(pause);
        int row = 0;
        for (String p : peoples) {
            List<Tunes.Tune> own = Tunes.ALL.stream().filter(t -> t.people().equals(p)).toList();
            int w = (W - 12 - NAMES) / own.size();
            for (int i = 0; i < own.size(); i++) {
                Tunes.Tune t = own.get(i);
                Button b = io.github.iixtapout.rebuildrome.client.RomanButton.builder(TownMusic.title(t), q -> TownMusic.wish(t)).bounds(left + 4 + NAMES + i * w, top + LIST + row * ROW, w - 3, ROW - 2).build();
                b.setTooltip(Tooltip.create(Component.translatable("rebuildrome.music.listen")));
                pieces.add(addRenderableWidget(b));
            }
            row++;
        }
        addRenderableWidget(io.github.iixtapout.rebuildrome.client.RomanButton.builder(Component.translatable("gui.done"), q -> onClose()).bounds(left + W - 8 - 130, top + H - 13, 130, 18).build());
    }

    @Override
    public void tick() {
        Tunes.Tune now = TownMusic.now();
        for (int i = 0; i < pieces.size(); i++) {
            Tunes.Tune t = Tunes.ALL.get(i);
            pieces.get(i).setMessage(t == now ? Component.literal("♪ ").append(TownMusic.title(t)).withColor(0xFFE8A0) : TownMusic.title(t));
        }
    }

    @Override
    public void onClose() {
        RRClientConfig.SPEC.save();
        minecraft.setScreen(before);
    }

    @Override public boolean isPauseScreen() { return false; }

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
        for (int k = 0; k < peoples.size(); k += 2) g.fill(left + 4, top + LIST - 1 + k * ROW, left + W - 4, top + LIST - 1 + (k + 1) * ROW, DARK);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        g.drawCenteredString(font, title, left + W / 2, top + 6, 0xFFE8C766);
        g.drawString(font, Component.translatable("rebuildrome.music.pieces"), left + 10, top + 64, MUTED, false);
        int row = 0;
        for (String p : peoples) g.drawString(font, Component.translatable("rebuildrome.music.people." + p), left + 10, top + LIST + 4 + row++ * ROW, INK, false);
    }
}
