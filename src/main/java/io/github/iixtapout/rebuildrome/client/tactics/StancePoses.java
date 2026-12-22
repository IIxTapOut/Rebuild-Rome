package io.github.iixtapout.rebuildrome.client.tactics;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.military.tactics.Stance;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Draws the {@link Stance} of soldiers in a formation: arm angles, and shield and spear placed relative to the body so
 * that neighbouring shields really close up. Changes are blended over half a second.
 *
 * Model space: x = the man's left, y = down, z = back; the shoulders are at y 2/16, the top of the head at −8/16.
 */
public final class StancePoses {
    private StancePoses() {}

    private static final float BLEND_TICKS = 9;

    private static final class Blend {
        Stance from = Stance.NONE, to = Stance.NONE;
        float since;
    }

    private static final Map<LivingEntity, Blend> BLENDS = new WeakHashMap<>();

    /** Dev: values from a file replace the built-in ones ({@code shield.SHIELD_ROOF=0,-0.7,…}), for tuning by picture. */
    private static final Map<String, float[]> OVERRIDES = new java.util.HashMap<>();

    public static void loadOverrides(java.nio.file.Path file) {
        OVERRIDES.clear();
        try {
            for (String l : java.nio.file.Files.readAllLines(file)) {
                String[] kv = l.split("=", 2);
                if (kv.length < 2 || l.startsWith("#")) continue;
                String[] v = kv[1].split(",");
                float[] f = new float[v.length];
                for (int i = 0; i < f.length; i++) f[i] = Float.parseFloat(v[i].trim());
                OVERRIDES.put(kv[0].trim(), f);
            }
        } catch (java.io.IOException | NumberFormatException ex) {
            io.github.iixtapout.rebuildrome.RebuildRome.LOGGER.warn("stances: {}", ex.toString());
        }
    }

    private static float[] tuned(String key, float[] v) {
        return OVERRIDES.isEmpty() ? v : OVERRIDES.getOrDefault(key, v);
    }

    /** Arm angles (radians) {rx, ry, rz, lx, ly, lz} for a stance; null = leave the arms alone. */
    private static float[] arms(Stance s, boolean shield, boolean pike) {
        return switch (s) {
            case SHIELD_FRONT -> new float[]{-0.75f, -0.15f, 0.1f, -1.05f, 0.55f, 0};
            case SHIELD_HIGH -> new float[]{-0.5f, -0.1f, 0.05f, -2.35f, 0.35f, 0};
            case SHIELD_LEFT -> new float[]{0.3f, 0.2f, 0, -0.5f, -0.15f, -0.3f};
            case SHIELD_RIGHT -> new float[]{0.35f, 0.35f, 0, -1.25f, 0.95f, 0};
            case SHIELD_ROOF -> new float[]{0.3f, 0.1f, 0, -3.0f, 0.1f, 0};
            case SPEAR_LOW, SPEAR_MID, SPEAR_HIGH -> pike
                    ? new float[]{-0.95f, -0.35f, 0, -1.45f, 0.45f, 0}
                    : new float[]{-1.35f, -0.1f, 0, shield ? -1.05f : -1.45f, 0.55f, 0};
            case SPEAR_UP -> new float[]{-1.15f, -0.25f, 0, shield ? -0.9f : -1.5f, 0.45f, 0};
            case LANCE -> new float[]{-1.0f, -0.15f, 0.15f, -0.95f, 0.35f, 0};
            case LANCE_UP -> new float[]{-0.75f, -0.2f, 0.1f, -0.85f, 0.35f, 0};
            case BLADE_HIGH -> new float[]{-2.7f, 0.1f, 0.25f, -0.95f, 0.35f, 0};
            default -> null;
        };
    }

    /** Centre {x, y, z} in blocks, rotation {x, y, z} in degrees and scale of the shield. */
    private static float[] shield(Stance s) {
        return switch (s) {
            case SHIELD_FRONT -> new float[]{0.03f, 0.42f, -0.48f, 4, 0, 0, 1.2f};
            case SPEAR_LOW -> new float[]{0.03f, 0.5f, -0.46f, 4, 0, 0, 1.12f};
            case SHIELD_HIGH -> new float[]{0.03f, -0.78f, -0.68f, -55, 0, 0, 1.18f};
            case SHIELD_LEFT -> new float[]{0.46f, 0.38f, -0.05f, 0, -90, 0, 1.2f};
            case SHIELD_RIGHT -> new float[]{-0.46f, 0.38f, -0.05f, 0, 90, 0, 1.2f};
            case SHIELD_ROOF -> new float[]{0.0f, -1.0f, -0.6f, -80, 0, 0, 1.25f};
            case SPEAR_MID, SPEAR_HIGH, SPEAR_UP -> new float[]{0.28f, 0.6f, -0.4f, 4, -20, 0, 1.0f};
            case LANCE, LANCE_UP, BLADE_HIGH -> new float[]{0.36f, 0.42f, -0.36f, 4, -38, 0, 1.0f};
            default -> null;
        };
    }

    /** Grip {x, y, z}, pitch above the horizontal in degrees, share of the shaft behind the grip. */
    private static float[] spear(Stance s, boolean pike) {
        return switch (s) {
            case SPEAR_LOW -> pike ? new float[]{-0.3f, 0.42f, -0.3f, 1, 0.2f} : new float[]{-0.36f, 0.12f, -0.35f, 0, 0.42f};
            case SPEAR_MID -> pike ? new float[]{-0.33f, 0.3f, -0.3f, 5, 0.2f} : new float[]{-0.36f, 0.02f, -0.3f, 8, 0.42f};
            case SPEAR_HIGH -> pike ? new float[]{-0.33f, 0.28f, -0.3f, 16, 0.22f} : new float[]{-0.36f, 0.05f, -0.25f, 32, 0.4f};
            case SPEAR_UP -> pike ? new float[]{-0.36f, 0.45f, -0.35f, 76, 0.28f} : new float[]{-0.38f, 0.35f, -0.3f, 80, 0.42f};
            case LANCE -> new float[]{-0.42f, 0.42f, -0.3f, -4, 0.3f};
            case LANCE_UP -> new float[]{-0.42f, 0.4f, -0.3f, 68, 0.35f};
            default -> null;
        };
    }

    static Stance stance(LivingEntity e) {
        return Stance.of(e.getExistingData(RRRegistries.STANCE.get()).orElse(0));
    }

    private static Blend blend(LivingEntity e, float age) {
        Stance now = stance(e);
        Blend b = BLENDS.get(e);
        if (b == null) {
            if (now == Stance.NONE) return null;
            BLENDS.put(e, b = new Blend());
        }
        if (b.to != now) {
            b.from = b.to;
            b.to = now;
            b.since = age;
        }
        if (now == Stance.NONE && age - b.since > BLEND_TICKS) { BLENDS.remove(e); return null; }
        return b;
    }

    private static float progress(Blend b, float age) {
        float p = Mth.clamp((age - b.since) / BLEND_TICKS, 0, 1);
        return p * p * (3 - 2 * p);
    }

    private static boolean isPike(ItemStack s) {
        String path = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        return path.contains("sarissa") || path.contains("pike");
    }

    private static boolean isSpear(ItemStack s) {
        String path = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        return path.contains("spear") || path.contains("doru") || path.contains("sarissa") || path.contains("pike") || path.contains("lance");
    }

    /** Called after the normal posing of every humanoid. */
    public static void pose(HumanoidModel<?> m, LivingEntity e, float limbSwingAmount, float age) {
        if (stance(e) == Stance.NONE && !BLENDS.containsKey(e)) return;
        Blend b = blend(e, age);
        if (b == null) return;
        boolean shield = e.getOffhandItem().getItem() instanceof ShieldItem, pike = isPike(e.getMainHandItem());
        float p = progress(b, age);
        float[] a = tuned("arms." + b.from, arms(b.from, shield, pike)), z = tuned("arms." + b.to, arms(b.to, shield, pike));
        turn(m.rightArm, a, z, 0, p);
        turn(m.leftArm, a, z, 3, p);
        if (b.to != Stance.NONE && b.to != Stance.CARRIED) {
            float thrust = Mth.sin(m.attackTime * Mth.PI);
            if (!isSpear(e.getMainHandItem())) {                       // short stab past the shield
                m.rightArm.xRot -= thrust * 0.9f;
                m.rightArm.yRot -= thrust * 0.25f;
            } else m.rightArm.xRot -= thrust * 0.2f;
            if (e.isPassenger()) return;
            float brace = p * (1 - Mth.clamp(limbSwingAmount * 4, 0, 1));   // feet apart while standing
            m.leftLeg.xRot -= 0.28f * brace;
            m.rightLeg.xRot += 0.28f * brace;
        }
    }

    private static void turn(ModelPart arm, float[] from, float[] to, int i, float p) {
        float x0 = from == null ? arm.xRot : from[i], y0 = from == null ? arm.yRot : from[i + 1], z0 = from == null ? arm.zRot : from[i + 2];
        float x1 = to == null ? arm.xRot : to[i], y1 = to == null ? arm.yRot : to[i + 1], z1 = to == null ? arm.zRot : to[i + 2];
        arm.xRot = Mth.lerp(p, x0, x1);
        arm.yRot = Mth.lerp(p, y0, y1);
        arm.zRot = Mth.lerp(p, z0, z1);
    }

    /** Draws shield or spear of a man in formation; false = not ours, draw it the normal way. */
    public static boolean renderItem(LivingEntity e, ItemStack stack, HumanoidArm arm, PoseStack pose, MultiBufferSource buffers, int light) {
        if (stack.isEmpty()) return false;
        Blend b = BLENDS.get(e);
        if (b == null || b.to == Stance.NONE || b.to == Stance.CARRIED) return false;
        float age = e.tickCount + Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        float p = progress(b, age);
        if (stack.getItem() instanceof ShieldItem) {
            float[] to = tuned("shield." + b.to, shield(b.to)), from = tuned("shield." + b.from, shield(b.from));
            if (to == null) return false;
            if (from == null) from = shield(b.to == Stance.SHIELD_ROOF || b.to == Stance.SHIELD_HIGH ? Stance.SHIELD_FRONT : Stance.SPEAR_UP);
            pose.pushPose();
            pose.translate(Mth.lerp(p, from[0], to[0]), Mth.lerp(p, from[1], to[1]), Mth.lerp(p, from[2], to[2]));
            pose.mulPose(Axis.YP.rotationDegrees(Mth.lerp(p, from[4], to[4])));
            pose.mulPose(Axis.XP.rotationDegrees(Mth.lerp(p, from[3], to[3])));
            pose.mulPose(Axis.XP.rotationDegrees(180));                // item space: y up, decorated side +z
            float s = Mth.lerp(p, from[6], to[6]);
            pose.scale(s, s, s);
            pose.translate(0.5, 0.5, 0.5);
            draw(e, stack, pose, buffers, light);
            pose.popPose();
            return true;
        }
        if (isSpear(stack) && b.to.spear()) {
            boolean pike = isPike(stack);
            float[] to = tuned((pike ? "pike." : "spear.") + b.to, spear(b.to, pike)), from = b.from.spear() ? spear(b.from, pike) : spear(Stance.SPEAR_UP, pike);
            float pitch = Mth.lerp(p, from[3], to[3]), back = Mth.lerp(p, from[4], to[4]);
            float scale = pike ? 3.75f : 2.85f, length = scale * 1.414f;
            float swing = e.getAttackAnim(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
            float thrust = Mth.sin(swing * Mth.PI) * 0.7f;
            pose.pushPose();
            pose.translate(Mth.lerp(p, from[0], to[0]), Mth.lerp(p, from[1], to[1]), Mth.lerp(p, from[2], to[2]));
            pose.mulPose(Axis.XP.rotationDegrees(-(90 + pitch)));      // y axis = along the shaft, towards the point
            pose.translate(0, (0.5 - back) * length + thrust, 0);
            pose.mulPose(Axis.YP.rotationDegrees(90));                 // blade upright
            pose.mulPose(Axis.ZP.rotationDegrees(45));                 // the sprite is diagonal
            pose.scale(scale, scale, 1.6f);
            draw(e, stack, pose, buffers, light);
            pose.popPose();
            return true;
        }
        return false;
    }

    private static void draw(LivingEntity e, ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light) {
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buffers, e.level(), e.getId());
    }
}
