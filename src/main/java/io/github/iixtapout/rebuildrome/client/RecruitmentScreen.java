package io.github.iixtapout.rebuildrome.client;

import io.github.iixtapout.rebuildrome.military.recruit.RecruitmentNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Recruitment menu ("Tabula conscriptionis"): parchment panel with one row per unit role. */
public final class RecruitmentScreen extends Screen {
    private static final int W = 372, ROW = 30, HEADER = 62, INFO = 30, LEGION_ROW = 18, LEGION_TOP = 85, TAB_W = 68, TAB_H = 16, REALM_ROW = 15;
    private static final int BORDER = 0xFF3B2414, GOLD = 0xFFC9A43A, PARCHMENT = 0xFFEFE2C0, PARCHMENT_DARK = 0xFFE2D1A6,
            CRIMSON = 0xFF7A1712, INK = 0x3B2414, MUTED = 0x7A6446, RED = 0xA01E14, GREEN = 0x2E6B1F;

    private CompoundTag data;
    private int left, top, height;
    /** 0 = recruit, 1 = legion, 2 = realms, 3 = works, 4 = auxiliaries; remembered while the game runs. */
    private static int tab = 0;
    private static int selectedRealm = 0, selectedPeople = 0;
    /** The tabs from left to right. */
    private static final int[] ORDER = {0, 4, 1, 2, 3}, BY_LETTER = {2, 3};
    private static final String[] TABS = {"recruit", "legion", "realms", "works", "auxilia"};
    private static final String[] ACTIONS = {"GIFT", "TRADE_AGREEMENT", "ALLIANCE", "DECLARE_WAR", "OFFER_PEACE", "BUY_PEACE"};

    private RecruitmentScreen(CompoundTag data) {
        super(Component.translatable("rebuildrome.recruit.title"));
        this.data = data;
    }

    /** Dev/autotest: switch tab (0 recruit, 1 legion). */
    public static void selectTab(int t) {
        tab = t;
        if (Minecraft.getInstance().screen instanceof RecruitmentScreen open) open.rebuildWidgets();
    }

    /** Dev/autotest: choose an entry of the auxiliaries page. */
    public static void selectEntry(int i) {
        selectedPeople = i;
        if (Minecraft.getInstance().screen instanceof RecruitmentScreen open) open.rebuildWidgets();
    }

    /** Opens the menu, or refreshes it in place if it is already open. */
    public static void show(CompoundTag data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof RecruitmentScreen open) {
            open.data = data;
            open.rebuildWidgets();
        } else {
            mc.setScreen(new RecruitmentScreen(data));
        }
    }

    /** From his office in Rome he deals with treaties and stores only. */
    private int[] order() { return data.getBoolean("remote") ? BY_LETTER : ORDER; }

    private ListTag realms() {
        return data.getList("realms", Tag.TAG_COMPOUND);
    }

    private int realmRows() {
        return Math.min(realms().size(), 7);
    }

    private int realmListTop() {
        return top + HEADER + 16;
    }

    private int actionTop() {
        return realmListTop() + 7 * REALM_ROW + 4;
    }

    private void initRealms(BlockPos board) {
        if (data.getInt("tribute") > 0) {
            addRenderableWidget(Button.builder(Component.translatable("rebuildrome.realms.collect"),
                            b -> PacketDistributor.sendToServer(new RecruitmentNetwork.Diplomacy(board, java.util.UUID.randomUUID(), "COLLECT_TRIBUTE")))
                    .bounds(left + W - 90, top + HEADER - 1, 82, 14).build());
        }
        if (realms().isEmpty()) return;
        selectedRealm = Math.max(0, Math.min(selectedRealm, realmRows() - 1));
        CompoundTag r = realms().getCompound(selectedRealm);
        java.util.UUID id = r.getUUID("id");
        CompoundTag blocked = r.getCompound("blocked");
        int bw = (W - 24) / 3;
        String noScout = r.getString("noScout");
        if (!noScout.equals("own")) {
            Button scout = Button.builder(Component.translatable("rebuildrome.scout.send", r.getInt("scoutPrice")), btn -> PacketDistributor.sendToServer(new RecruitmentNetwork.Diplomacy(board, id, "SCOUT")))
                    .bounds(left + W - 98, actionTop() + 43, 90, 14).build();
            scout.active = noScout.isEmpty();
            scout.setTooltip(Tooltip.create(Component.translatable(noScout.isEmpty() ? "rebuildrome.scout.hint" : "rebuildrome.scout.blocked." + noScout)));
            addRenderableWidget(scout);
        }
        for (int i = 0; i < ACTIONS.length; i++) {
            String a = ACTIONS[i];
            Component label = a.equals("GIFT") ? Component.translatable("rebuildrome.realms.action.gift", 10)
                    : a.equals("BUY_PEACE") ? Component.translatable("rebuildrome.realms.action.buy_peace", r.getInt("peacePrice"))
                    : Component.translatable("rebuildrome.realms.action." + a.toLowerCase());
            Button b = Button.builder(label, btn -> PacketDistributor.sendToServer(new RecruitmentNetwork.Diplomacy(board, id, a)))
                    .bounds(left + 8 + (i % 3) * (bw + 4), actionTop() + (i / 3) * 22, bw, 20).build();
            String why = blocked.getString(a);
            b.active = why.isEmpty();
            b.setTooltip(Tooltip.create(why.isEmpty() ? Component.translatable("rebuildrome.realms.tooltip." + a.toLowerCase())
                    : Component.translatable("rebuildrome.diplomacy.blocked." + why)));
            addRenderableWidget(b);
        }
    }

    private void renderRealms(GuiGraphics g, int mouseX, int mouseY) {
        int iy = top + HEADER;
        g.drawString(font, Component.translatable("rebuildrome.realms.tribute", data.getInt("tribute")), left + 8, iy + 2, INK, false);
        if (realms().isEmpty()) {
            g.drawCenteredString(font, Component.translatable("rebuildrome.realms.empty"), left + W / 2, iy + 60, MUTED);
            return;
        }
        int y0 = realmListTop();
        for (int i = 0; i < realmRows(); i++) {
            CompoundTag r = realms().getCompound(i);
            int y = y0 + i * REALM_ROW;
            if (i == selectedRealm) g.fill(left + 4, y - 1, left + W - 4, y + REALM_ROW - 1, 0xFFD9C48F);
            else if (i % 2 == 0) g.fill(left + 4, y - 1, left + W - 4, y + REALM_ROW - 1, PARCHMENT_DARK);
            int cultureColor = color(r.getString("culture"));
            g.drawString(font, r.getString("name"), left + 8, y + 3, cultureColor, false);
            g.drawString(font, Component.translatable("rebuildrome.settlement_tier." + r.getInt("tier")), left + 96, y + 3, MUTED, false);
            g.drawString(font, r.getInt("dist") + " m " + r.getString("dir"), left + 172, y + 3, MUTED, false);
            // reputation bar −100…+100 with centre mark
            int bx = left + 230, bw = 60, mid = bx + bw / 2;
            int rep = r.getInt("rep");
            g.fill(bx - 1, y + 3, bx + bw + 1, y + 10, BORDER);
            g.fill(bx, y + 4, bx + bw, y + 9, 0xFFBFAF8A);
            int len = (int) (bw / 2.0 * Math.abs(rep) / 100.0);
            if (rep >= 0) g.fill(mid, y + 4, mid + len, y + 9, 0xFF4F8F2F);
            else g.fill(mid - len, y + 4, mid, y + 9, 0xFFA01E14);
            g.fill(mid, y + 3, mid + 1, y + 10, BORDER);
            String st = r.getString("status");
            int stColor = switch (st) {
                case "WAR" -> RED; case "HOSTILE" -> 0xB0501E; case "TRADE" -> 0x1F5FA0; case "ALLIANCE", "PROVINCE" -> GREEN; default -> MUTED;
            };
            g.drawString(font, Component.translatable("rebuildrome.realms.status." + st.toLowerCase()), left + 296, y + 3, stColor, false);
        }
        CompoundTag report = realms().getCompound(selectedRealm).getCompound("report");
        if (!report.isEmpty()) {                                                      // what the scout has seen takes the place of the chronicle
            int ry = actionTop() + 46;
            g.drawString(font, Component.translatable("rebuildrome.scout.title", report.getLong("day") + 1).withStyle(ChatFormatting.BOLD), left + 8, ry, INK, false);
            int n = 0;
            for (Component line : io.github.iixtapout.rebuildrome.scout.ScoutService.lines(report)) g.drawString(font, line, left + 8, ry + 11 + n++ * 10, MUTED, false);
            return;
        }
        // chronicle: the newest lines under the action buttons
        ListTag ch = data.getList("chronicle", Tag.TAG_COMPOUND);
        int cy = actionTop() + 46;
        g.drawString(font, Component.translatable("rebuildrome.realms.chronicle").withStyle(ChatFormatting.BOLD), left + 8, cy, INK, false);
        int shown = 0;
        for (int i = ch.size() - 1; i >= 0 && shown < 3; i--, shown++) {
            CompoundTag c = ch.getCompound(i);
            var args = c.getList("args", Tag.TAG_STRING).stream().map(Tag::getAsString).toList();
            Component line = Component.translatable("rebuildrome.realms.day", c.getLong("day") + 1).append(" ")
                    .append(io.github.iixtapout.rebuildrome.chronicle.ChronicleText.line(c.getString("key"), args));
            g.drawString(font, font.plainSubstrByWidth(line.getString(), W - 16), left + 8, cy + 11 + shown * 10, MUTED, false);
        }
    }

    private static int color(String culture) {
        return switch (culture) {
            case "greek" -> 0x1F5FA0; case "gallic", "germanic" -> 0x2E6B1F;
            case "thracian" -> 0x5B2C6F; case "scythian" -> 0x9A6A12; case "illyrian" -> 0x16606A;
            case "carthaginian" -> 0x6B2A7A; case "egyptian" -> 0x9A7A10; default -> 0x7A1712;
        };
    }

    // ------------------------------------------------------------------ auxiliaries

    private static final int PEOPLE_W = 112, PEOPLE_ROW = 28;

    private ListTag peoples() { return data.getList("peoples", Tag.TAG_COMPOUND); }

    private ListTag captives() { return data.getList("captives", Tag.TAG_COMPOUND); }

    /** Peoples, and the captives as the last entry of the list. */
    private int entries() { return peoples().size() + (captives().isEmpty() ? 0 : 1); }

    private boolean captivesOpen() {
        selectedPeople = Math.max(0, Math.min(selectedPeople, entries() - 1));
        return !captives().isEmpty() && selectedPeople == peoples().size();
    }

    private void initCaptives(BlockPos board) {
        String[] what = {"ransom", "serve", "arena", "free"};
        int[] w = {46, 40, 40, 34};
        for (int i = 0; i < Math.min(CAPTIVES, captives().size()); i++) {
            CompoundTag c = captives().getCompound(i);
            int x = left + W - 8;
            for (int k = 3; k >= 0; k--) {
                String order = "captive:" + c.getString("id") + ":" + what[k];
                Component label = k == 0 ? Component.literal(c.getInt("ransom") + " D") : Component.translatable("rebuildrome.captive." + what[k]);
                Button b = Button.builder(label, btn -> PacketDistributor.sendToServer(new RecruitmentNetwork.ArmyCommand(board, order))).bounds(x -= w[k], top + HEADER + INFO + i * CAPTIVE_ROW + 3, w[k] - 2, 18).build();
                b.active = k != 2 || !c.getBoolean("rests");
                b.setTooltip(Tooltip.create(Component.translatable(b.active ? "rebuildrome.captive." + what[k] + ".hint" : "rebuildrome.captive.rests")));
                addRenderableWidget(b);
            }
        }
    }

    private static final int CAPTIVES = 10, CAPTIVE_ROW = 24;

    private void renderCaptives(GuiGraphics g) {
        for (int i = 0; i < Math.min(CAPTIVES, captives().size()); i++) {
            CompoundTag c = captives().getCompound(i);
            int y = top + HEADER + INFO + i * CAPTIVE_ROW, x = left + PEOPLE_W + 6, room = left + W - 172 - x - 20;
            g.renderItem(stack(c.getString("icon")), x, y + 4);
            Component unit = Component.translatable("rebuildrome.unit." + c.getString("unit"));
            boolean named = !c.getString("name").isEmpty();
            g.drawString(font, fitted(named ? Component.literal(c.getString("name")) : unit, room), x + 20, y + 3, INK, false);
            g.drawString(font, fitted(named ? unit : Component.translatable("rebuildrome.culture." + c.getString("culture")), room, false), x + 20, y + 13, color(c.getString("culture")), false);
        }
    }

    private CompoundTag people() {
        selectedPeople = Math.max(0, Math.min(selectedPeople, peoples().size() - 1));
        return peoples().getCompound(selectedPeople);
    }

    private void initAuxilia(BlockPos board) {
        if (captivesOpen()) { initCaptives(board); return; }
        if (peoples().isEmpty()) return;
        ListTag units = people().getList("units", Tag.TAG_COMPOUND);
        for (int i = 0; i < units.size(); i++) {
            CompoundTag u = units.getCompound(i);
            String status = u.getString("status"), id = people().getString("culture") + "/" + u.getString("id");
            Component label = switch (status) {
                case "TOWN_TIER" -> Component.translatable("rebuildrome.auxilia.short_tier", Component.translatable("rebuildrome.settlement_tier." + u.getInt("needTier")));
                case "NOBODY" -> Component.translatable("rebuildrome.auxilia.short_nobody");
                case "LIMIT" -> Component.translatable("rebuildrome.recruit.short_army");
                default -> Component.translatable("rebuildrome.recruit.button");
            };
            Button b = Button.builder(label, btn -> PacketDistributor.sendToServer(new RecruitmentNetwork.Recruit(board, id))).bounds(left + W - 84, top + HEADER + INFO + i * ROW + 5, 76, 20).build();
            b.active = status.equals("OK");
            if (!b.active) b.setTooltip(Tooltip.create(Component.translatable("rebuildrome.auxilia.status." + status.toLowerCase(java.util.Locale.ROOT))));
            addRenderableWidget(b);
        }
    }

    private void renderAuxilia(GuiGraphics g, int mouseX, int mouseY) {
        int iy = top + HEADER;
        Component men = Component.translatable("rebuildrome.auxilia.army", data.getInt("auxilia"), data.getInt("auxiliaLimit"));
        g.drawString(font, men, left + 8, iy, INK, false);
        g.drawString(font, Component.translatable("rebuildrome.recruit.denarii", data.getInt("denarii")), left + 22 + font.width(men), iy, INK, false);
        if (entries() == 0) {
            int y = iy + 50;
            for (var line : font.split(Component.translatable("rebuildrome.auxilia.none"), W - 60)) { g.drawString(font, line, left + (W - font.width(line)) / 2, y, MUTED, false); y += 12; }
            return;
        }
        g.drawString(font, Component.translatable(captivesOpen() ? "rebuildrome.captive.hint" : "rebuildrome.auxilia.hint"), left + 8, iy + 12, MUTED, false);
        if (!captives().isEmpty()) {
            int y = iy + INFO + peoples().size() * PEOPLE_ROW;
            g.fill(left + 4, y, left + PEOPLE_W, y + PEOPLE_ROW - 2, captivesOpen() ? 0xFFD9C48F : PARCHMENT_DARK);
            g.drawString(font, Component.translatable("rebuildrome.captive.title").withStyle(ChatFormatting.BOLD), left + 8, y + 4, 0x7A1712, false);
            g.drawString(font, Component.translatable("rebuildrome.captive.count", captives().size(), CAPTIVES), left + 8, y + 15, MUTED, false);
        }
        for (int i = 0; i < peoples().size(); i++) {
            CompoundTag p = peoples().getCompound(i);
            int y = iy + INFO + i * PEOPLE_ROW;
            g.fill(left + 4, y, left + PEOPLE_W, y + PEOPLE_ROW - 2, i == selectedPeople ? 0xFFD9C48F : PARCHMENT_DARK);
            g.drawString(font, fitted(Component.translatable("rebuildrome.culture." + p.getString("culture")), PEOPLE_W - 12), left + 8, y + 4, color(p.getString("culture")), false);
            g.drawString(font, Component.translatable("rebuildrome.auxilia.ready", p.getInt("ready"), p.getInt("size")), left + 8, y + 15, p.getInt("ready") > 0 ? GREEN : MUTED, false);
            if (mouseX >= left + 4 && mouseX < left + PEOPLE_W && mouseY >= y && mouseY < y + PEOPLE_ROW - 2)
                g.renderComponentTooltip(font, java.util.List.of(Component.translatable("rebuildrome.auxilia.towns", p.getInt("provinces"), p.getInt("allies")),
                        Component.translatable("rebuildrome.auxilia.towns.hint").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
        }
        if (captivesOpen()) { renderCaptives(g); return; }
        ListTag units = people().getList("units", Tag.TAG_COMPOUND);
        for (int i = 0; i < units.size(); i++) {
            CompoundTag u = units.getCompound(i);
            int y = iy + INFO + i * ROW, x = left + PEOPLE_W + 6;
            boolean ok = u.getString("status").equals("OK");
            g.renderItem(stack(u.getString("icon")), x, y + 7);
            if (!u.getString("weapon").isEmpty()) g.renderItem(stack(u.getString("weapon")), x + 17, y + 7);
            boolean elite = u.getBoolean("elite");
            Component name = fitted(Component.translatable("rebuildrome.unit." + u.getString("id")), left + W - 126 - x - 37 - (elite ? 9 : 0));
            g.drawString(font, name, x + 37, y + 5, ok ? INK : MUTED, false);
            if (elite) g.drawString(font, "★", x + 39 + font.width(name), y + 5, 0xB07A10, false);
            g.drawString(font, fitted(Component.translatable("rebuildrome.role." + u.getString("role")), left + W - 126 - x - 37, false), x + 37, y + 17, MUTED, false);
            cost(g, "rebuildrome:denarius", u.getInt("denarii"), data.getInt("denarii"), left + W - 122, y + 7, mouseX, mouseY);
        }
    }

    private Component fitted(Component text, int width) { return fitted(text, width, true); }

    /** The text shortened until it fits: first without its explanation in brackets, then cut off. */
    private Component fitted(Component text, int width, boolean bold) {
        String s = text.getString();
        java.util.function.Function<String, Component> as = q -> bold ? Component.literal(q).withStyle(ChatFormatting.BOLD) : Component.literal(q);
        if (font.width(as.apply(s)) > width && s.indexOf(" (") > 0) s = s.substring(0, s.indexOf(" ("));
        if (font.width(as.apply(s)) > width) {
            while (s.length() > 1 && font.width(as.apply(s + "…")) > width) s = s.substring(0, s.length() - 1).stripTrailing();
            s += "…";
        }
        return as.apply(s);
    }

    private ListTag legion() {
        return data.getList("legion", Tag.TAG_COMPOUND);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (int k = 0; k < order().length; k++) {
            int t = order()[k], tx = left + 8 + k * (TAB_W + 4), ty = top + HEADER - TAB_H - 4;
            if (mx >= tx && mx < tx + TAB_W && my >= ty && my < ty + TAB_H + 4 && tab != t) {
                tab = t;
                rebuildWidgets();
                net.minecraft.client.Minecraft.getInstance().getSoundManager().play(
                        net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN, 1f));
                return true;
            }
        }
        if (tab == 2) {
            int y0 = realmListTop();
            for (int i = 0; i < realmRows(); i++) {
                int y = y0 + i * REALM_ROW;
                if (mx >= left + 4 && mx < left + W - 4 && my >= y - 1 && my < y + REALM_ROW - 1 && i != selectedRealm) {
                    selectedRealm = i;
                    rebuildWidgets();
                    return true;
                }
            }
        }
        if (tab == 4 && mx >= left + 4 && mx < left + PEOPLE_W) {
            int i = (int) Math.floor((my - top - HEADER - INFO) / PEOPLE_ROW);
            if (i >= 0 && i < entries() && i != selectedPeople) {
                selectedPeople = i;
                rebuildWidgets();
                return true;
            }
        }
        if (tab == 3) {
            CompoundTag g = goodAt(mx, my);
            if (g != null && g.getInt("stock") > 0) {
                PacketDistributor.sendToServer(new RecruitmentNetwork.ArmyCommand(BlockPos.of(data.getLong("board")), "take:" + (hasShiftDown() ? 320 : 64) + ":" + g.getString("id")));
                net.minecraft.client.Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.ITEM_PICKUP, 1f));
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    // ------------------------------------------------------------------ works: resource buildings and storehouse

    private static final int WORK_ROW = 33, GOOD_W = 50;

    private int worksTop() { return top + HEADER + 24; }

    /** The good under the pointer. */
    private CompoundTag goodAt(double mx, double my) {
        ListTag works = data.getList("works", Tag.TAG_COMPOUND);
        for (int i = 0; i < works.size(); i++) {
            ListTag goods = works.getCompound(i).getList("goods", Tag.TAG_COMPOUND);
            int y = worksTop() + i * WORK_ROW;
            for (int k = 0; k < goods.size(); k++) {
                int x = left + 112 + k * GOOD_W;
                if (mx >= x && mx < x + GOOD_W - 2 && my >= y + 1 && my < y + WORK_ROW - 2) return goods.getCompound(k);
            }
        }
        return null;
    }

    private static String brief(int n) { return n < 10000 ? Integer.toString(n) : n / 1000 + "k"; }

    private void renderWorks(GuiGraphics g, int mouseX, int mouseY) {
        int iy = top + HEADER, stores = data.getInt("storehouses");
        g.drawString(font, Component.translatable(stores > 0 ? "rebuildrome.industry.store" : "rebuildrome.industry.no_store", data.getInt("capacity"), stores), left + 8, iy + 2, stores > 0 ? INK : RED, false);
        g.drawString(font, Component.translatable("rebuildrome.industry.keep", data.getInt("keep")), left + 8, iy + 13, MUTED, false);
        ListTag works = data.getList("works", Tag.TAG_COMPOUND);
        CompoundTag hover = goodAt(mouseX, mouseY);
        for (int i = 0; i < works.size(); i++) {
            CompoundTag w = works.getCompound(i);
            int y = worksTop() + i * WORK_ROW, n = w.getInt("count");
            g.fill(left + 4, y, left + W - 4, y + WORK_ROW - 1, i % 2 == 0 ? PARCHMENT_DARK : PARCHMENT);
            g.renderItem(stack(w.getString("icon")), left + 7, y + 7);
            g.drawString(font, Component.translatable("rebuildrome.monument." + w.getString("id")), left + 26, y + 6, n > 0 ? INK : MUTED, false);
            g.drawString(font, n > 0 ? Component.literal("× " + n) : Component.translatable("rebuildrome.industry.missing"), left + 26, y + 17, n > 0 ? GREEN : MUTED, false);
            ListTag goods = w.getList("goods", Tag.TAG_COMPOUND);
            for (int k = 0; k < goods.size(); k++) {
                CompoundTag o = goods.getCompound(k);
                int x = left + 112 + k * GOOD_W;
                if (o == hover) g.fill(x - 1, y + 1, x + GOOD_W - 3, y + WORK_ROW - 2, 0xFFD9C48F);
                g.renderItem(stack(o.getString("id")), x, y + 2);
                g.drawString(font, brief(o.getInt("stock")), x + 18, y + 7, o.getInt("stock") > 0 ? INK : MUTED, false);
                g.pose().pushPose();
                g.pose().translate(x + 1, y + 21, 0);
                g.pose().scale(0.75f, 0.75f, 1);
                g.drawString(font, Component.translatable("rebuildrome.industry.per_day", o.getInt("day")), 0, 0, n > 0 ? GREEN : MUTED, false);
                g.pose().popPose();
            }
        }
        if (hover != null) g.renderComponentTooltip(font, java.util.List.of(stack(hover.getString("id")).getHoverName(), Component.translatable("rebuildrome.industry.take").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
    }

    private ListTag units() {
        return data.getList("units", Tag.TAG_COMPOUND);
    }

    @Override
    protected void init() {
        if (data.getBoolean("remote") && tab != 3) tab = 2;
        height = HEADER + INFO + Math.max(6, units().size()) * ROW + 12;
        left = (width - W) / 2;
        top = Math.max(4, (super.height - height) / 2);
        BlockPos board = BlockPos.of(data.getLong("board"));
        if (tab == 2) {
            initRealms(board);
            return;
        }
        if (tab == 4) {
            initAuxilia(board);
            return;
        }
        if (tab == 3) {
            if (data.getBoolean("market")) addRenderableWidget(Button.builder(Component.translatable("rebuildrome.market.button"),
                    b -> PacketDistributor.sendToServer(new io.github.iixtapout.rebuildrome.trade.market.MarketNetwork.Order(data.getInt("colony"), "open"))).bounds(left + W - 92, top + HEADER - 1, 86, 14).build());
            return;
        }
        if (tab == 1) {
            String[] cmds = {"rally", "follow", "hold"};
            int bw = (W - 24) / 3;
            for (int i = 0; i < cmds.length; i++) {
                String cmd = cmds[i];
                Button b = Button.builder(Component.translatable("rebuildrome.legion.button." + cmd),
                                btn -> PacketDistributor.sendToServer(new RecruitmentNetwork.ArmyCommand(board, cmd)))
                        .bounds(left + 8 + i * (bw + 4), top + HEADER + 14, bw, 20).build();
                b.setTooltip(Tooltip.create(Component.translatable("rebuildrome.legion.tooltip." + cmd)));
                b.active = !legion().isEmpty();
                addRenderableWidget(b);
            }
            // second row: tactics the player's people knows, and falling out
            ListTag tactics = data.getList("tactics", Tag.TAG_COMPOUND);
            int tw = (W - 16 - tactics.size() * 4) / (tactics.size() + 1);
            for (int i = 0; i <= tactics.size(); i++) {
                boolean loose = i == tactics.size();
                CompoundTag t = loose ? null : tactics.getCompound(i);
                String id = loose ? "loose" : t.getString("id");
                Button b = Button.builder(Component.translatable(loose ? "rebuildrome.tactics.order.loose" : "rebuildrome.tactic." + id),
                                btn -> PacketDistributor.sendToServer(new RecruitmentNetwork.ArmyCommand(board, id)))
                        .bounds(left + 8 + i * (tw + 4), top + HEADER + 37, tw, 20).build();
                b.active = loose ? !legion().isEmpty() : t.getInt("men") >= t.getInt("min");
                b.setTooltip(Tooltip.create(Component.translatable("rebuildrome.tactics.help." + id).append(loose ? Component.empty()
                        : Component.literal("\n").append(Component.translatable("rebuildrome.tactics.men", t.getInt("men"), t.getInt("min")).withStyle(ChatFormatting.GOLD)))));
                addRenderableWidget(b);
            }
            // third row: drill on the training ground
            String[] drills = {"shield", "throw", "march", "blade"};
            int dw = (W - 16 - 58 - drills.length * 4) / drills.length;
            for (int i = 0; i < drills.length; i++) {
                String id = drills[i];
                Button b = Button.builder(Component.translatable("rebuildrome.drill." + id), btn -> PacketDistributor.sendToServer(new RecruitmentNetwork.ArmyCommand(board, "drill:" + id)))
                        .bounds(left + 8 + 58 + 4 + i * (dw + 4), top + HEADER + 60, dw, 20).build();
                b.active = data.getBoolean("campus") && !legion().isEmpty();
                b.setTooltip(Tooltip.create(Component.translatable("rebuildrome.drill." + id + ".hint").append(data.getBoolean("campus") ? Component.empty()
                        : Component.literal("\n").append(Component.translatable("rebuildrome.drill.no_campus").withStyle(ChatFormatting.RED)))));
                addRenderableWidget(b);
            }
            return;
        }
        for (int i = 0; i < units().size(); i++) {
            CompoundTag u = units().getCompound(i);
            String status = u.getString("status");
            int y = top + HEADER + INFO + i * ROW;
            Button b = Button.builder(status.equals("OK") || status.equals("COST") ? Component.translatable("rebuildrome.recruit.button") : shortReason(u),
                            btn -> PacketDistributor.sendToServer(new RecruitmentNetwork.Recruit(board, u.getString("id"))))
                    .bounds(left + W - 92, y + 5, 84, 20).build();
            b.active = status.equals("OK");
            if (!b.active) b.setTooltip(Tooltip.create(reason(u)));
            addRenderableWidget(b);
        }
    }

    /** Label of a locked button: what is missing, in two or three words. */
    private Component shortReason(CompoundTag u) {
        return switch (u.getString("status")) {
            case "CITY_TIER" -> Component.translatable("rebuildrome.recruit.short_tier", Component.translatable(u.getString("needTier") + ".short"));
            case "BARRACKS" -> Component.translatable("rebuildrome.recruit.short_barracks", u.getInt("needBarracks"));
            case "ARMY_LIMIT" -> Component.translatable("rebuildrome.recruit.short_army");
            default -> Component.translatable("rebuildrome.recruit.button");
        };
    }

    private Component reason(CompoundTag u) {
        return switch (u.getString("status")) {
            case "CITY_TIER" -> Component.translatable("rebuildrome.recruit.need_tier", Component.translatable(u.getString("needTier")));
            case "BARRACKS" -> Component.translatable("rebuildrome.recruit.need_barracks", u.getInt("needBarracks"));
            case "ARMY_LIMIT" -> Component.translatable("rebuildrome.recruit.status.army_limit");
            case "COST" -> Component.translatable("rebuildrome.recruit.status.cost");
            default -> Component.empty();
        };
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(g, mouseX, mouseY, partialTick);
        // frame: dark wood, gold inlay, parchment
        g.fill(left - 4, top - 4, left + W + 4, top + height + 4, BORDER);
        g.fill(left - 2, top - 2, left + W + 2, top + height + 2, GOLD);
        g.fill(left, top, left + W, top + height, PARCHMENT);
        // header band with two tabs cut into its lower edge
        g.fill(left, top, left + W, top + HEADER - 4, CRIMSON);
        g.fill(left, top + HEADER - 5, left + W, top + HEADER - 4, GOLD);
        for (int k = 0; k < order().length; k++) {
            int t = order()[k], tx = left + 8 + k * (TAB_W + 4), ty = top + HEADER - TAB_H - 4;
            boolean active = tab == t;
            g.fill(tx - 1, ty - 1, tx + TAB_W + 1, top + HEADER - 4, GOLD);
            g.fill(tx, ty, tx + TAB_W, top + HEADER - (active ? 3 : 5), active ? PARCHMENT : 0xFF5A120E);
        }
        if (tab == 4 && captivesOpen()) {
            for (int i = 0; i < Math.min(CAPTIVES, captives().size()); i += 2) g.fill(left + PEOPLE_W + 4, top + HEADER + INFO + i * CAPTIVE_ROW, left + W - 4, top + HEADER + INFO + (i + 1) * CAPTIVE_ROW, PARCHMENT_DARK);
        } else if (tab == 4 && !peoples().isEmpty()) {
            int n = people().getList("units", Tag.TAG_COMPOUND).size(), x = left + PEOPLE_W + 4;
            for (int i = 0; i < n; i += 2) g.fill(x, top + HEADER + INFO + i * ROW, left + W - 4, top + HEADER + INFO + (i + 1) * ROW, PARCHMENT_DARK);
        } else if (tab >= 2) {
            // nothing extra: rows are drawn with the text
        } else if (tab == 0) {
            for (int i = 0; i < units().size(); i++) {
                int y = top + HEADER + INFO + i * ROW;
                if (i % 2 == 0) g.fill(left + 4, y, left + W - 4, y + ROW, PARCHMENT_DARK);
            }
        } else {
            int y0 = top + HEADER + LEGION_TOP;
            for (int i = 0; i < visibleLegion(); i++)
                if (i % 2 == 0) g.fill(left + 4, y0 + i * LEGION_ROW, left + W - 4, y0 + (i + 1) * LEGION_ROW, PARCHMENT_DARK);
        }
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        var font = this.font;
        g.drawCenteredString(font, Component.translatable("rebuildrome.recruit.title").withStyle(ChatFormatting.BOLD), left + W / 2, top + 7, 0xFFE8C766);
        g.drawCenteredString(font, Component.literal(data.getString("colony")).append(" · ").append(Component.translatable(data.getString("tier")))
                        .append(data.getInt("prestige") > 0 ? Component.translatable("rebuildrome.recruit.prestige", data.getInt("prestige"), data.getInt("monuments")) : Component.empty()),
                left + W / 2, top + 21, 0xFFF3E6C4);
        for (int k = 0; k < order().length; k++) {
            int t = order()[k], tx = left + 8 + k * (TAB_W + 4), ty = top + HEADER - TAB_H - 4;
            Component label = Component.translatable("rebuildrome.recruit.tab." + TABS[t]);
            if (t == 1) label = Component.translatable("rebuildrome.recruit.tab." + TABS[t]).append(" (" + legion().size() + ")");
            // dark ink on the active (parchment) tab without shadow, gold with shadow on the crimson ones
            g.drawString(font, label, tx + (TAB_W - font.width(label)) / 2, ty + 4, tab == t ? 0xFF3B2414 : 0xFFE8C766, tab != t);
        }
        if (tab == 1) { renderLegion(g); return; }
        if (tab == 2) { renderRealms(g, mouseX, mouseY); return; }
        if (tab == 3) { renderWorks(g, mouseX, mouseY); return; }
        if (tab == 4) { renderAuxilia(g, mouseX, mouseY); return; }

        int iy = top + HEADER;
        Component army = Component.translatable("rebuildrome.recruit.army", data.getInt("army"), data.getInt("armyLimit"));
        Component money = Component.translatable("rebuildrome.recruit.denarii", data.getInt("denarii"));
        Component barracks = Component.translatable("rebuildrome.recruit.barracks", data.getInt("barracks"));
        g.drawString(font, army, left + 8, iy, INK, false);
        g.drawString(font, money, left + 8 + font.width(army) + 14, iy, INK, false);
        g.drawString(font, barracks, left + W - 8 - font.width(barracks), iy, INK, false);
        if (!data.getString("next").isEmpty()) {
            Component next = Component.translatable("rebuildrome.recruit.next", Component.translatable(data.getString("next")),
                    data.getInt("nextCitizens"), data.getInt("nextTownHall"), data.getInt("citizens"));
            if (data.getInt("nextPrestige") > 0)
                next = next.copy().append(Component.translatable("rebuildrome.recruit.next_prestige", data.getInt("nextPrestige"), data.getInt("prestige")));
            g.drawString(font, next, left + 8, iy + 12, MUTED, false);
        }

        for (int i = 0; i < units().size(); i++) {
            CompoundTag u = units().getCompound(i);
            int y = top + HEADER + INFO + i * ROW;
            boolean ok = u.getString("status").equals("OK");
            g.renderItem(stack(u.getString("icon")), left + 8, y + 7);
            if (!u.getString("weapon").isEmpty()) g.renderItem(stack(u.getString("weapon")), left + 26, y + 7);
            g.drawString(font, Component.translatable("rebuildrome.unit." + u.getString("id")).withStyle(ChatFormatting.BOLD),
                    left + 46, y + 5, ok ? INK : MUTED, false);
            g.drawString(font, Component.translatable("rebuildrome.role." + u.getString("role")), left + 46, y + 17, MUTED, false);
            // costs: denarius + goods; red when the colony and you together have too little
            int x = left + 146;
            x = cost(g, "rebuildrome:denarius", u.getInt("denarii"), data.getInt("denarii"), x, y + 7, mouseX, mouseY);
            for (Tag t : u.getList("items", Tag.TAG_COMPOUND)) {
                CompoundTag it = (CompoundTag) t;
                x = cost(g, it.getString("id"), it.getInt("count"), it.getInt("have"), x, y + 7, mouseX, mouseY);
            }
        }
    }

    private int visibleLegion() {
        int rows = (height - HEADER - LEGION_TOP - 8) / LEGION_ROW;
        return Math.min(legion().size(), rows);
    }

    private void renderLegion(GuiGraphics g) {
        int iy = top + HEADER;
        Component army = Component.translatable("rebuildrome.recruit.army", data.getInt("army"), data.getInt("armyLimit"));
        Component food = Component.translatable("rebuildrome.legion.warehouse_food", data.getInt("warehouseFood"));
        g.drawString(font, army, left + 8, iy + 2, INK, false);
        if (data.getInt("pay") > 0) {                                                       // in the middle: what they get a day
            Component pay = Component.translatable("rebuildrome.legion.pay", data.getInt("pay"));
            int a = left + 8 + font.width(army), b = left + W - 8 - font.width(food);
            g.drawString(font, pay, (a + b - font.width(pay)) / 2, iy + 2, data.getInt("unpaid") > 0 ? RED : INK, false);
        }
        g.drawString(font, food, left + W - 8 - font.width(food), iy + 2, data.getInt("warehouseFood") > 0 ? INK : RED, false);
        g.drawString(font, Component.translatable("rebuildrome.drill.title"), left + 10, iy + 66, data.getBoolean("campus") ? INK : MUTED, false);
        if (legion().isEmpty()) {
            g.drawCenteredString(font, Component.translatable("rebuildrome.legion.empty"), left + W / 2, iy + 96, MUTED);
            return;
        }
        java.util.Map<String, String> icons = new java.util.HashMap<>();
        for (Tag t : units()) icons.put(((CompoundTag) t).getString("id"), ((CompoundTag) t).getString("icon"));
        int y0 = iy + LEGION_TOP, shown = visibleLegion();
        for (int i = 0; i < shown; i++) {
            CompoundTag s = legion().getCompound(i);
            int y = y0 + i * LEGION_ROW;
            if (!s.getBoolean("loaded")) {
                g.drawString(font, Component.translatable("rebuildrome.legion.far"), left + 30, y + 5, MUTED, false);
                continue;
            }
            String role = s.getString("role");
            g.renderItem(stack(s.contains("icon") ? s.getString("icon") : icons.getOrDefault(role, "minecraft:iron_helmet")), left + 8, y + 1);
            int rank = s.getInt("rank");
            if (rank > 0) g.drawString(font, "★".repeat(rank), left + 30, y + 1, 0xB07A10, false);
            g.drawString(font, s.getString("name").isEmpty() ? Component.translatable("rebuildrome.unit." + role)
                    : Component.translatable("rebuildrome.veteran.name", s.getString("name"), Component.translatable("rebuildrome.unit." + role)), left + 30 + (rank > 0 ? rank * 8 + 3 : 0), y + (rank > 0 ? 1 : 3), s.contains("culture") ? color(s.getString("culture")) : INK, false);
            g.fill(left + 30, y + 13, left + 130, y + 15, 0xFFBFAF8A);                                                   // way to the next rank
            g.fill(left + 30, y + 13, left + 30 + (int) (100 * s.getDouble("progress")), y + 15, GOLD);
            // health bar
            int bx = left + 156, bw = 68;
            float hp = s.getFloat("health") / Math.max(1f, s.getFloat("maxHealth"));
            g.fill(bx - 1, y + 5, bx + bw + 1, y + 12, BORDER);
            g.fill(bx, y + 6, bx + (int) (bw * hp), y + 11, hp > 0.5f ? 0xFF4F8F2F : hp > 0.25f ? 0xFFC9A43A : 0xFFA01E14);
            g.drawString(font, Component.translatable("rebuildrome.legion.distance", s.getInt("dist")), left + 230, y + 5, MUTED, false);
            if (!s.getString("focus").isEmpty()) {                                                                        // what he drills, and how far he is
                g.renderItem(stack(switch (s.getString("focus")) { case "shield" -> "minecraft:shield"; case "throw" -> "rebuildrome:pilum"; case "march" -> "minecraft:leather_boots"; default -> "minecraft:iron_sword"; }), left + 266, y + 1);
                g.drawString(font, s.getInt("mastery") + " %", left + 284, y + 5, s.getBoolean("drilling") ? 0xB07A10 : MUTED, false);
            }
            g.renderItem(stack("minecraft:bread"), left + W - 40, y + 1);
            g.drawString(font, String.valueOf(s.getInt("food")), left + W - 22, y + 5, s.getInt("food") > 0 ? GREEN : RED, false);
        }
        if (legion().size() > shown) {
            g.drawString(font, Component.translatable("rebuildrome.legion.more", legion().size() - shown), left + 8,
                    y0 + shown * LEGION_ROW + 2, MUTED, false);
        }
    }

    private int cost(GuiGraphics g, String id, int need, int have, int x, int y, int mouseX, int mouseY) {
        if (need <= 0) return x;
        ItemStack st = stack(id);
        g.renderItem(st, x, y);
        String n = String.valueOf(need);
        g.drawString(font, n, x + 17, y + 5, have >= need ? GREEN : RED, false);
        int w = 17 + font.width(n) + 6;
        if (mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16) {
            g.renderTooltip(font, Component.translatable("rebuildrome.recruit.cost_tooltip", st.getHoverName(), need, have), mouseX, mouseY);
        }
        return x + w;
    }

    private static ItemStack stack(String id) {
        return BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(id)).map(i -> i.getDefaultInstance()).orElse(ItemStack.EMPTY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
