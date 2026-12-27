package io.github.iixtapout.rebuildrome.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.city.CityNetwork;
import io.github.iixtapout.rebuildrome.settlement.build.Blueprint;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Putting a building where one likes: it stands in the world as a ghost, follows the crosshair, R turns it, the wheel lifts it, a right click has it
 * built. Pieces of the same kind (an aqueduct, a bridge, a quay) snap to one another.
 */
public final class FreePlacer {
    private FreePlacer() {}

    private static final int REACH = 90;

    private static CompoundTag piece;
    private static Blueprint blueprint;
    private static long groma;
    private static int turns, lift;
    private static BlockPos corner;
    /** Ground of the pieces of the same kind that stand already: x, z, X, Z. */
    private static final List<int[]> SAME = new ArrayList<>();
    private static VertexBuffer ghost;
    /** The town's data when it was begun; what is in the way where the ghost stands now, null = nothing. */
    private static CompoundTag land;
    private static String blocked;

    static boolean active() { return piece != null; }

    /** Closes the map and begins. */
    static void start(CompoundTag p, CompoundTag town) {
        Minecraft mc = Minecraft.getInstance();
        Blueprint b = BlueprintLocator.load(p.getString("blueprint") + ".blueprint").orElse(null);
        if (b == null || mc.player == null) return;
        stop();
        piece = p;
        blueprint = b;
        groma = town.getLong("groma");
        land = town;
        last = null;
        lift = 0;
        turns = switch (mc.player.getDirection()) { case NORTH -> 0; case EAST -> 1; case SOUTH -> 2; default -> 3; };          // its front towards the player
        SAME.clear();
        for (Tag t : town.getList("extra", Tag.TAG_COMPOUND)) if (((CompoundTag) t).getString("name").equals(p.getString("name"))) SAME.add(((CompoundTag) t).getIntArray("rect"));
        mc.setScreen(null);
    }

    public static void stop() {
        piece = null;
        corner = null;
        if (ghost != null) { ghost.close(); ghost = null; }
    }

    /** Dev/autotest: puts it here now. */
    public static void devPlace() { if (corner != null) place(); }

    private static void place() {
        PacketDistributor.sendToServer(new CityNetwork.Order(BlockPos.of(groma), "free " + piece.getString("path") + " " + corner.getX() + " " + corner.getY() + " " + corner.getZ() + " " + turns));
        int[] r = {corner.getX(), corner.getZ(), corner.getX() + sizeX() - 1, corner.getZ() + sizeZ() - 1};
        if (piece.getBoolean("raw")) SAME.add(r);                              // the next piece of the row follows
        else stop();
    }

    /** What the player can see for himself; the rest is said by the server when he orders. */
    private static String inTheWay() {
        boolean raw = piece.getBoolean("raw");
        int[] r = {corner.getX(), corner.getZ(), corner.getX() + sizeX() - 1, corner.getZ() + sizeZ() - 1};
        for (int[] o : SAME) if (over(r, o)) return "rebuildrome.town.free.taken";
        CitySheet s = CitySheet.current;
        if (raw || s == null || s.groma.asLong() != groma) return null;
        for (Tag t : land.getList("extra", Tag.TAG_COMPOUND)) if (over(r, ((CompoundTag) t).getIntArray("rect"))) return "rebuildrome.town.free.taken";
        int[] lots = land.getIntArray("lots");
        for (int i = 0; i < s.plan.lots.size() && i < lots.length; i++) {
            var l = s.plan.lots.get(i).rect();
            if ((lots[i] == 1 || lots[i] == 2) && over(r, new int[]{s.x0 + l.minX(), s.z0 + l.minZ(), s.x0 + l.maxX(), s.z0 + l.maxZ()})) return "rebuildrome.town.free.taken";
        }
        return io.github.iixtapout.rebuildrome.city.FreeBuild.onStreet(s.plan, s.x0, s.z0, land.getInt("opened"), land.getBoolean("wall"), r[0], r[1], r[2], r[3]) ? "rebuildrome.town.free.street" : null;
    }

    private static boolean over(int[] a, int[] b) { return a[0] <= b[2] && a[2] >= b[0] && a[1] <= b[3] && a[3] >= b[1]; }

    private static int sizeX() { return turns % 2 == 0 ? blueprint.sizeX() : blueprint.sizeZ(); }
    private static int sizeZ() { return turns % 2 == 0 ? blueprint.sizeZ() : blueprint.sizeX(); }

    // ------------------------------------------------------------------ input

    public static void onClick(InputEvent.InteractionKeyMappingTriggered e) {
        if (!active()) return;
        e.setCanceled(true);
        e.setSwingHand(false);
        if (e.isAttack()) stop();
        else if (e.isUseItem() && e.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND && corner != null) {
            if (blocked != null) Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(net.minecraft.sounds.SoundEvents.VILLAGER_NO, 1));
            else place();
        }
    }

    public static void onKey(InputEvent.Key e) {
        if (!active() || Minecraft.getInstance().screen != null || e.getAction() != GLFW.GLFW_PRESS) return;
        if (e.getKey() == GLFW.GLFW_KEY_R) turns = turns + 1 & 3;
    }

    public static void onWheel(InputEvent.MouseScrollingEvent e) {
        if (!active() || Minecraft.getInstance().screen != null) return;
        lift = Math.clamp(lift + (int) Math.signum(e.getScrollDeltaY()), -20, 40);
        e.setCanceled(true);
    }

    // ------------------------------------------------------------------ the ghost

    private static void aim(float partial) {
        Minecraft mc = Minecraft.getInstance();
        var eye = mc.player.getEyePosition(partial);
        var hit = mc.level.clip(new ClipContext(eye, eye.add(mc.player.getViewVector(partial).scale(REACH)), ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, mc.player));
        if (hit.getType() == HitResult.Type.MISS) return;
        BlockPos at = hit.getBlockPos();
        while (mc.level.getBlockState(at).canBeReplaced() && mc.level.getFluidState(at).isEmpty() || mc.level.getBlockState(at).is(net.minecraft.tags.BlockTags.LEAVES) || mc.level.getBlockState(at).is(net.minecraft.tags.BlockTags.LOGS))
            at = at.below();
        int x = at.getX() - sizeX() / 2, z = at.getZ() - sizeZ() / 2;
        // the pieces of one row take one another's ends, height and line
        for (int[] r : SAME) {
            int w = r[2] - r[0] + 1, d = r[3] - r[1] + 1;
            if (w != sizeX() || d != sizeZ()) continue;
            for (int[] n : new int[][]{{r[0] + w, r[1]}, {r[0] - w, r[1]}, {r[0], r[1] + d}, {r[0], r[1] - d}})
                if (Math.abs(n[0] - x) <= 7 && Math.abs(n[1] - z) <= 7 && SAME.stream().noneMatch(o -> o[0] == n[0] && o[1] == n[1])) {
                    corner = new BlockPos(n[0], corner == null || last == null ? at.getY() + lift : last, n[1]);
                    return;
                }
        }
        last = at.getY() + lift;
        corner = new BlockPos(x, last, z);
    }

    private static Integer last;

    public static void onRender(RenderLevelStageEvent e) {
        if (!active() || e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) { stop(); return; }
        aim(e.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (corner == null) return;
        blocked = inTheWay();
        if (ghost == null) ghost = draw(blueprint);
        var cam = e.getCamera().getPosition();
        int sx = sizeX(), sz = sizeZ(), ground = blueprint.groundLevel();
        PoseStack pose = new PoseStack();
        pose.mulPose(e.getModelViewMatrix());
        pose.translate(corner.getX() - cam.x, corner.getY() - cam.y, corner.getZ() - cam.z);
        if (ghost != null) {
            pose.pushPose();
            pose.translate(sx / 2.0, -ground, sz / 2.0);
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-90 * turns));
            pose.translate(-blueprint.sizeX() / 2.0, 0, -blueprint.sizeZ() / 2.0);
            RenderType type = RenderType.translucent();
            type.setupRenderState();
            RenderSystem.setShaderColor(1, blocked == null ? 1 : 0.4f, blocked == null ? 1 : 0.35f, 0.62f);
            RenderSystem.enableBlend();
            ghost.bind();
            ghost.drawWithShader(pose.last().pose(), e.getProjectionMatrix(), RenderSystem.getShader());
            VertexBuffer.unbind();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            type.clearRenderState();
            pose.popPose();
        }
        var buffers = mc.renderBuffers().bufferSource();
        var lines = buffers.getBuffer(RenderType.lines());
        pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(corner.getX() - cam.x, corner.getY() - cam.y, corner.getZ() - cam.z);
        LevelRenderer.renderLineBox(pose, lines, 0, 1.02, 0, sx, 1.1, sz, 0.95f, blocked == null ? 0.78f : 0.2f, blocked == null ? 0.3f : 0.15f, 1);
        // the way in: the front of all these buildings is their south side
        double fx = turns % 2 == 0 ? sx / 2.0 : turns == 1 ? 0 : sx, fz = turns % 2 == 1 ? sz / 2.0 : turns == 0 ? sz : 0;
        LevelRenderer.renderLineBox(pose, lines, fx - 1, 1.02, fz - 1, fx + 1, 3, fz + 1, 1, 1, 1, 1);
        buffers.endBatch(RenderType.lines());
        pose.popPose();
    }

    public static void onHud(RenderGuiEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!active() || mc.screen != null || mc.options.hideGui) return;
        GuiGraphics g = e.getGuiGraphics();
        int[] c = piece.getIntArray("cost");
        Component name = Component.translatable(piece.getString("name")).withStyle(net.minecraft.ChatFormatting.BOLD),
                price = Component.translatable("rebuildrome.town.free.price", c[0], c[1], c[2], c[3], piece.getInt("coins"), piece.getInt("seconds") / 60 + ":" + String.format("%02d", piece.getInt("seconds") % 60)),
                keys = Component.translatable("rebuildrome.town.free.keys");
        if (blocked != null) price = Component.translatable(blocked).withStyle(net.minecraft.ChatFormatting.RED);
        int w = Math.max(mc.font.width(name), Math.max(mc.font.width(price), mc.font.width(keys))) + 16, x = (g.guiWidth() - w) / 2, y = g.guiHeight() - 122;
        g.fill(x - 1, y - 1, x + w + 1, y + 41, 0xFFC9A43A);
        g.fill(x, y, x + w, y + 40, 0xE82A1B10);
        g.drawCenteredString(mc.font, name, x + w / 2, y + 5, 0xF6E3A8);
        g.drawCenteredString(mc.font, price, x + w / 2, y + 16, 0xE0D3B0);
        g.drawCenteredString(mc.font, keys, x + w / 2, y + 28, 0xFFFFFF);
    }

    /** The whole building as one mesh, or null if it cannot be drawn: then its outline has to do. */
    private static VertexBuffer draw(Blueprint b) {
        Minecraft mc = Minecraft.getInstance();
        List<BlockState> states = new ArrayList<>();
        for (CompoundTag t : b.palette()) states.add(BlueprintPlacer.classify(t.getString("Name")) == BlueprintPlacer.Kind.NORMAL ? NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(), t) : Blocks.AIR.defaultBlockState());
        BlockAndTintGetter view = new Model(b, states);
        try (ByteBufferBuilder bytes = new ByteBufferBuilder(1 << 21)) {
            BufferBuilder out = new BufferBuilder(bytes, VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
            RandomSource random = RandomSource.create();
            PoseStack pose = new PoseStack();
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            for (int y = 0; y < b.sizeY(); y++) for (int z = 0; z < b.sizeZ(); z++) for (int x = 0; x < b.sizeX(); x++) {
                BlockState s = states.get(b.paletteIndex(x, y, z));
                if (s.isAir() || s.getRenderShape() != RenderShape.MODEL || y < b.groundLevel() && s.isSolidRender(view, BlockPos.ZERO)) continue;
                p.set(x, y, z);
                boolean seen = false;
                for (Direction d : Direction.values()) if (!view.getBlockState(p.relative(d)).canOcclude()) { seen = true; break; }
                if (!seen) continue;
                pose.pushPose();
                pose.translate(x, y, z);
                var model = mc.getBlockRenderer().getBlockModel(s);
                random.setSeed(s.getSeed(p));
                mc.getBlockRenderer().getModelRenderer().tesselateWithoutAO(view, model, s, p, pose, out, true, random, s.getSeed(p), net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
                pose.popPose();
            }
            MeshData mesh = out.build();
            if (mesh == null) return null;
            VertexBuffer v = new VertexBuffer(VertexBuffer.Usage.STATIC);
            v.bind();
            v.upload(mesh);
            VertexBuffer.unbind();
            return v;
        } catch (RuntimeException x) {
            RebuildRome.LOGGER.warn("Preview of {} cannot be drawn", b.name(), x);
            return null;
        }
    }

    /** The building in a world of its own, in full daylight. */
    private record Model(Blueprint b, List<BlockState> states) implements BlockAndTintGetter {
        @Override public BlockState getBlockState(BlockPos p) {
            return p.getX() < 0 || p.getY() < 0 || p.getZ() < 0 || p.getX() >= b.sizeX() || p.getY() >= b.sizeY() || p.getZ() >= b.sizeZ() ? Blocks.AIR.defaultBlockState() : states.get(b.paletteIndex(p.getX(), p.getY(), p.getZ()));
        }
        @Override public FluidState getFluidState(BlockPos p) { return getBlockState(p).getFluidState(); }
        @Override public BlockEntity getBlockEntity(BlockPos p) { return null; }
        @Override public int getHeight() { return b.sizeY(); }
        @Override public int getMinBuildHeight() { return 0; }
        @Override public float getShade(Direction d, boolean shaded) { return Minecraft.getInstance().level.getShade(d, shaded); }
        @Override public LevelLightEngine getLightEngine() { return Minecraft.getInstance().level.getLightEngine(); }
        @Override public int getBlockTint(BlockPos p, ColorResolver r) { return Minecraft.getInstance().level.getBlockTint(Minecraft.getInstance().player.blockPosition(), r); }
        @Override public int getBrightness(LightLayer type, BlockPos p) { return type == LightLayer.SKY ? 15 : 0; }
        @Override public int getRawBrightness(BlockPos p, int minus) { return 15; }
    }
}
