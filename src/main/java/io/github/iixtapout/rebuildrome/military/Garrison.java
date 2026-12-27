package io.github.iixtapout.rebuildrome.military;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.capital.CapitalRules;
import io.github.iixtapout.rebuildrome.culture.CultureDefinition;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * A settlement's soldiers: culture unit roles (min tier), equipped with the role's loadout
 * (Epic Knights / Antique Legacy items), assigned to the settlement's faction.
 */
public final class Garrison {
    private Garrison() {}

    /** A spawned soldier and the duty it got (for tests and messages). */
    public record Soldier(Mob mob, String role, String duty) {}

    /** Number of foot soldiers for a settlement tier. */
    public static int footSoldiers(int tier) {
        return tier > 5 ? CapitalRules.FOOT : 4 + 2 * tier;
    }

    /** Number of riders for a settlement tier (only if the culture has cavalry at that tier). */
    public static int riders(int tier) {
        return tier > 5 ? CapitalRules.RIDERS : Math.max(0, tier - 1);
    }

    /** Full strength of a town now: {foot soldiers, riders}. A capital is weaker for every town its king has lost. */
    public static int[] strength(ServerLevel level, io.github.iixtapout.rebuildrome.settlement.sim.SettlementState s) {
        double more = io.github.iixtapout.rebuildrome.diplomacy.province.ProvinceService.men(level, s);      // Roman soldiers in a province
        if (!s.capital()) return new int[]{(int) Math.round(footSoldiers(s.tier()) * more), (int) Math.round(riders(s.tier()) * more)};
        if (io.github.iixtapout.rebuildrome.senate.SenateService.isRome(s)) return new int[]{CapitalRules.ROME_FOOT, CapitalRules.ROME_RIDERS};
        int lost = io.github.iixtapout.rebuildrome.capital.CapitalService.lost(level, s);
        return new int[]{CapitalRules.foot(lost), CapitalRules.riders(lost)};
    }

    /**
     * Spawns the garrison directly at its duties: infantry guards the street entrances (in pairs), archers stand at the
     * plaza corners, skirmishers walk around the plaza, riders patrol the main streets on horseback.
     *
     * @param origin world position of plan cell (0, 0)
     */
    public static List<Soldier> deploy(ServerLevel level, BlockPos origin, GuardPlan guards, CultureDefinition culture,
                                       int tier, String factionId, long seed) {
        return deploy(level, origin, guards, culture, tier, factionId, seed, null, 0, 0);
    }

    /** Marks garrison soldiers with their settlement (for counting and reinforcement). */
    public static final String GARRISON_KEY = "rebuildrome_garrison";

    /** Living garrison of a settlement: {foot soldiers, riders}. */
    public static int[] count(ServerLevel level, BlockPos center, java.util.UUID settlement) {
        int[] n = new int[2];
        for (Mob m : men(level, center, settlement)) {
            var t = m.getPersistentData().getCompound(GARRISON_KEY);
            if (t.getString("role").equals("elephant")) continue;
            n[t.getString("role").equals("cavalry") || t.getString("role").equals("horse_archer") ? 1 : 0]++;
        }
        return n;
    }

    /** Every living soldier of its garrison that is loaded. */
    public static List<Mob> men(ServerLevel level, BlockPos center, java.util.UUID settlement) {
        var town = io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager.get(level).get(settlement);
        double far = town.isPresent() && town.get().town() ? 130 : town.isPresent() && town.get().capital() ? io.github.iixtapout.rebuildrome.senate.SenateService.isRome(town.get()) ? 230 : 170 : 100;
        var box = new net.minecraft.world.phys.AABB(center).inflate(far, 64, far);
        return level.getEntitiesOfClass(Mob.class, box, m -> m.isAlive() && m.getPersistentData().contains(GARRISON_KEY) && m.getPersistentData().getCompound(GARRISON_KEY).getString("s").equals(settlement.toString()));
    }

    /**
     * Like {@link #deploy(ServerLevel, BlockPos, GuardPlan, CultureDefinition, int, String, long)} but only fills the duty
     * slots beyond the {@code haveFoot}/{@code haveRiders} soldiers still alive (reinforcement after growth or losses).
     */
    public static List<Soldier> deploy(ServerLevel level, BlockPos origin, GuardPlan guards, CultureDefinition culture,
                                       int tier, String factionId, long seed, java.util.UUID settlement,
                                       int haveFoot, int haveRiders) {
        return deploy(level, origin, guards, culture, tier, factionId, seed, settlement, haveFoot, haveRiders, Integer.MAX_VALUE);
    }

    /** The same with at most {@code most} new men. */
    public static List<Soldier> deploy(ServerLevel level, BlockPos origin, GuardPlan guards, CultureDefinition culture,
                                       int tier, String factionId, long seed, java.util.UUID settlement,
                                       int haveFoot, int haveRiders, int most) {
        return deploy(level, origin, guards, culture, tier, factionId, seed, settlement, haveFoot, haveRiders, most, new int[]{footSoldiers(tier), riders(tier)});
    }

    /** The same up to a given strength ({foot soldiers, riders}). */
    public static List<Soldier> deploy(ServerLevel level, BlockPos origin, GuardPlan guards, CultureDefinition culture,
                                       int tier, String factionId, long seed, java.util.UUID settlement,
                                       int haveFoot, int haveRiders, int most, int[] strength) {
        List<CultureDefinition.UnitRole> roles = culture.unitRoles().stream().filter(r -> r.minTier() <= tier).toList();
        List<CultureDefinition.UnitRole> foot = roles.stream().filter(r -> !r.mounted()).toList();
        List<CultureDefinition.UnitRole> cavalry = roles.stream().filter(r -> r.mounted() && !r.elite() && r.officer() == 0).toList();
        List<Soldier> out = new ArrayList<>();
        Random rnd = new Random(seed);
        var city = settlement == null ? null : io.github.iixtapout.rebuildrome.city.CityState.get(level).of(settlement);
        java.util.function.Function<int[], BlockPos> world = p -> city == null || city.plan == null ? Duty.surface(level, origin.getX() + p[0], origin.getZ() + p[1])
                : street(level, city, origin.getX() + p[0], origin.getZ() + p[1]);
        List<BlockPos> plazaRound = guards.plazaRound().stream().map(world).toList();
        List<BlockPos> streetRound = guards.streetRound().stream().map(world).toList();
        int gateSlot = 0, postSlot = 0, roundSlot = 0;

        int palace = 0;
        for (int i = 0; i < strength[0] && !foot.isEmpty(); i++) {
            CultureDefinition.UnitRole role = pick(foot, i);
            if (role == null) break;
            String duty;
            BlockPos at;
            boolean guardsGate = (role.role().equals("infantry") || role.role().equals("heavy_infantry"))
                    && gateSlot < guards.gatePosts().size();
            if (role.elite() && !guards.palacePosts().isEmpty()) {
                at = world.apply(guards.palacePosts().get(palace++ % guards.palacePosts().size()));
                duty = "palace";
            } else if (guardsGate) {
                // fill one post per gate first, then the second post of each gate
                int n = guards.gates().size(), gate = gateSlot % n, which = gateSlot / n;
                at = world.apply(guards.gatePosts().get(gate * 2 + which));
                gateSlot++;
                duty = "gate";
            } else if (role.role().equals("skirmisher") && !plazaRound.isEmpty()) {
                at = plazaRound.get((roundSlot * 3) % plazaRound.size());
                duty = "plaza_round";
            } else {
                at = world.apply(guards.plazaPosts().get(postSlot++ % guards.plazaPosts().size()));
                duty = "plaza_post";
            }
            int round = duty.equals("plaza_round") ? (roundSlot++) * 3 : 0;
            if (i < haveFoot) continue; // slot still manned
            if (out.size() >= most) break;
            Mob mob = spawnUnit(level, role, at, factionId);
            if (mob == null) continue;
            tag(mob, settlement, role);
            if (duty.equals("plaza_round")) Duty.patrol(mob, plazaRound, round);
            else Duty.guard(mob, at);
            out.add(new Soldier(mob, role.id(), duty));
        }
        if (!cavalry.isEmpty() && !streetRound.isEmpty()) {
            for (int i = 0; i < strength[1]; i++) {
                CultureDefinition.UnitRole role = cavalry.get(i % cavalry.size());
                int start = (i * streetRound.size()) / Math.max(1, strength[1]);
                BlockPos at = streetRound.get(start);
                if (i < haveRiders) continue;
                if (out.size() >= most) break;
                Mob mob = spawnUnit(level, role, at, factionId);
                if (mob == null) continue;
                tag(mob, settlement, role);
                provide(level, mob, role, rnd);
                Duty.patrol(mob, streetRound, start);
                out.add(new Soldier(mob, role.id(), "street_patrol"));
            }
        }
        var elephants = roles.stream().filter(CultureDefinition.UnitRole::elephant).findFirst();
        if (elephants.isPresent() && !guards.gates().isEmpty() && out.size() < most) {      // too big for the streets: they stand before the gates
            long there = settlement == null ? 0 : level.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(origin).inflate(160, 64, 160), m -> m.isAlive()
                    && m.getPersistentData().getCompound(GARRISON_KEY).getString("s").equals(settlement.toString()) && m.getPersistentData().getCompound(GARRISON_KEY).getString("role").equals("elephant")).size();
            int cx = (int) guards.plazaPosts().stream().mapToInt(q -> q[0]).average().orElse(0), cz = (int) guards.plazaPosts().stream().mapToInt(q -> q[1]).average().orElse(0);
            for (int i = (int) there; i < io.github.iixtapout.rebuildrome.military.elephant.ElephantRules.garrison(tier); i++) {
                int[] g = guards.gates().get(i % guards.gates().size());
                boolean ew = Math.abs(g[0] - cx) > Math.abs(g[1] - cz);
                BlockPos at = world.apply(new int[]{g[0] + (ew ? 7 * Integer.signum(g[0] - cx) : 5), g[1] + (ew ? 5 : 7 * Integer.signum(g[1] - cz))});
                Mob mob = spawnUnit(level, elephants.get(), at, factionId);
                if (mob == null) continue;
                tag(mob, settlement, elephants.get());
                provide(level, mob, elephants.get(), rnd);
                Duty.guard(mob, at);
                out.add(new Soldier(mob, elephants.get().id(), "gate_elephant"));
            }
        }
        return out;
    }

    /** The nearest place on the ground of a planned city: not on a roof, not in a tree of the square. */
    private static BlockPos street(ServerLevel level, io.github.iixtapout.rebuildrome.city.CityState.City city, int x, int z) {
        for (int r = 0; r <= 6; r++)
            for (int dz = -r; dz <= r; dz++)
                for (int dx = -r; dx <= r; dx++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                    int gx = x + dx - city.x0, gz = z + dz - city.z0;
                    if (gx < 0 || gz < 0 || gx >= city.plan.w || gz >= city.plan.d) continue;
                    int ground = city.plan.level[gz * city.plan.w + gx];
                    BlockPos at = Duty.surface(level, x + dx, z + dz);
                    if (ground != io.github.iixtapout.rebuildrome.city.plan.CityPlan.FREE && Math.abs(at.getY() - ground - 1) <= 2) return at;
                }
        return Duty.surface(level, x, z);
    }

    /**
     * The i-th soldier of a troop: officers at their interval (a centurion per 8 men …), every fifth an elite soldier
     * if the troop has elites, the rest cycles through the regular roles.
     */
    public static CultureDefinition.UnitRole pick(List<CultureDefinition.UnitRole> roles, int i) {
        List<CultureDefinition.UnitRole> regular = roles.stream().filter(r -> !r.elite() && r.officer() == 0).toList();
        List<CultureDefinition.UnitRole> elites = roles.stream().filter(r -> r.elite() && r.officer() == 0).toList();
        for (var o : roles) if (o.officer() > 0 && (i + 1) % o.officer() == 0) return o;
        if (!elites.isEmpty() && i % 5 == 4) return elites.get((i / 5) % elites.size());
        if (regular.isEmpty()) return elites.isEmpty() ? null : elites.get(i % elites.size());
        return regular.get(i % regular.size());
    }

    private static void tag(Mob mob, java.util.UUID settlement, CultureDefinition.UnitRole role) {
        if (settlement == null) return;
        var t = new net.minecraft.nbt.CompoundTag();
        t.putString("s", settlement.toString());
        t.putString("role", role.role());
        mob.getPersistentData().put(GARRISON_KEY, t);
    }

    public static Mob spawnUnit(ServerLevel level, CultureDefinition.UnitRole role, BlockPos at, String factionId) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(role.entity()).orElse(null);
        if (type == null) {
            RebuildRome.LOGGER.warn("Unknown soldier entity {}", role.entity());
            return null;
        }
        Entity e = type.spawn(level, at, MobSpawnType.STRUCTURE);
        if (!(e instanceof Mob mob)) return null;
        io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter.outfit(mob, role, level.getRandom().nextLong());
        mob.setPersistenceRequired();
        mob.setCustomName(net.minecraft.network.chat.Component.translatable("rebuildrome.unit." + role.id()));
        if (factionId != null) Integrations.factions().assignToFaction(mob, factionId);
        return mob;
    }

    /** Tamed, saddled horse next to a rider; Recruits horsemen mount a free saddled horse nearby on their own. */
    public static net.minecraft.world.entity.animal.horse.Horse spawnHorse(ServerLevel level, BlockPos at, Random rnd) {
        return spawnHorse(level, at, rnd, "");
    }

    /** As above, with horse armour (barding, mail; the caparison is painted like a shield – {@code armor} is a gear spec, empty for none). */
    public static net.minecraft.world.entity.animal.horse.Horse spawnHorse(ServerLevel level, BlockPos at, Random rnd, String armor) {
        var horse = EntityType.HORSE.spawn(level, at, MobSpawnType.STRUCTURE);
        if (horse == null) return null;
        if (armor != null && !armor.isBlank())
            horse.setBodyArmorItem(io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter.stack(io.github.iixtapout.rebuildrome.military.gear.GearSpec.choose(armor, rnd.nextInt(60))));
        horse.setTamed(true);
        horse.equipSaddle(new ItemStack(net.minecraft.world.item.Items.SADDLE), null);
        horse.setPersistenceRequired();
        // war horses: sturdier than wild ones, otherwise riders are on foot after the first clash
        var hp = horse.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (hp != null) { hp.setBaseValue(Math.max(hp.getBaseValue(), 36)); horse.setHealth(horse.getMaxHealth()); }
        var spd = horse.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        if (spd != null) spd.setBaseValue(Math.max(spd.getBaseValue(), 0.25));
        var variants = net.minecraft.world.entity.animal.horse.Variant.values();
        horse.setVariant(variants[rnd.nextInt(variants.length)]);
        return horse;
    }

    /** Gives a mounted soldier what he rides, a horse or a war elephant; null for men on foot (and if there are no elephants). */
    public static Mob provide(ServerLevel level, Mob rider, CultureDefinition.UnitRole role, Random rnd) {
        if (rider == null || !role.mounted()) return null;
        if (role.elephant()) return io.github.iixtapout.rebuildrome.military.elephant.WarElephants.mount(level, rider);
        var horse = spawnHorse(level, rider.blockPosition(), rnd, role.horse());
        mount(rider, horse);
        return horse;
    }

    /** Puts the rider straight into the saddle (instead of waiting for him to find the horse). */
    public static void mount(Mob rider, net.minecraft.world.entity.animal.horse.Horse horse) {
        if (rider == null || horse == null) return;
        horse.moveTo(rider.getX(), rider.getY(), rider.getZ(), rider.getYRot(), 0);
        if (rider.startRiding(horse, true)) io.github.iixtapout.rebuildrome.military.cavalry.RiderService.belong(rider, horse);
    }

    /** Armor goes to its slot, everything else to the main hand (second hand item to the off hand in {@link #equip}). */
    public static EquipmentSlot slotOf(ItemStack stack) {
        var equippable = stack.getItem() instanceof net.minecraft.world.item.ArmorItem armor ? armor.getEquipmentSlot() : null;
        if (equippable != null) return equippable;
        if (stack.getItem() instanceof net.minecraft.world.item.ShieldItem) return EquipmentSlot.OFFHAND;
        return EquipmentSlot.MAINHAND;
    }

    /** Equips plain item ids (kept for old callers); see UnitOutfitter for gear specs. */
    public static void equip(Mob mob, List<ResourceLocation> loadout) {
        io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter.equip(mob, loadout.stream().map(ResourceLocation::toString).toList());
    }
}
