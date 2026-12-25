package io.github.iixtapout.rebuildrome.domus;

import io.github.iixtapout.rebuildrome.capital.CapitalService;
import io.github.iixtapout.rebuildrome.capital.CapitalState.Capital;
import io.github.iixtapout.rebuildrome.city.CityCatalog;
import io.github.iixtapout.rebuildrome.city.CityService;
import io.github.iixtapout.rebuildrome.city.CityState;
import io.github.iixtapout.rebuildrome.core.Pace;
import io.github.iixtapout.rebuildrome.core.RRConfig;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService;
import io.github.iixtapout.rebuildrome.domus.DomusRules.Piece;
import io.github.iixtapout.rebuildrome.domus.DomusRules.Slot;
import io.github.iixtapout.rebuildrome.integration.Integrations;
import io.github.iixtapout.rebuildrome.military.gear.GearSpec;
import io.github.iixtapout.rebuildrome.military.gear.UnitOutfitter;
import io.github.iixtapout.rebuildrome.military.recruit.RecruitmentService;
import io.github.iixtapout.rebuildrome.people.People;
import io.github.iixtapout.rebuildrome.senate.SenateService;
import io.github.iixtapout.rebuildrome.settlement.build.Blueprint;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintLocator;
import io.github.iixtapout.rebuildrome.settlement.build.BlueprintPlacer;
import io.github.iixtapout.rebuildrome.settlement.build.PlacementQueue;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The player's own house in Rome: he chooses its parts from a plan, they are set up in a moment and fit together, and every room is of use
 * (docs/systeme/haus-in-rom.md). Rooms and doors: {@code tools/roma/aeterna_domus.py}.
 */
public final class DomusService {
    private DomusService() {}

    private static final String PATH = "rebuildrome/rome/domus/";
    /** Highest block a part of the house can have above the ground. */
    private static final int HIGH = 44;
    private static final String STEWARD = "rebuildrome_steward";

    /** The ground in the world: its anchor (middle of the front edge, one above the ground) and the quarter turns of the lot. */
    public record Site(BlockPos anchor, int turns) {
        /** A point of the ground, y = 0 is the ground itself. */
        public BlockPos at(int px, int y, int pz) {
            int x = px - DomusRules.WIDTH / 2, z = pz - (DomusRules.DEPTH - 1);
            for (int k = 0; k < turns; k++) { int n = -z; z = x; x = n; }
            return anchor.offset(x, y - 1, z);
        }

        AABB box() { return AABB.encapsulatingFullBlocks(at(0, 0, 0), at(DomusRules.WIDTH - 1, HIGH, DomusRules.DEPTH - 1)); }
    }

    /** Null without Rome, or as long as it is being built. */
    public static Site site(ServerLevel level) {
        Capital rome = CapitalService.rome(level);
        if (rome == null || rome.settlement == null || !RRConfig.DOMUS.get()) return null;
        CityState.City city = CityState.get(level).of(rome.settlement);
        if (city == null || !CityCatalog.INSTANCE.buildings().isDone()) return null;
        var b = CityCatalog.INSTANCE.buildings().join().get(DomusRules.GROUND);
        for (int i = 0; b != null && i < city.plan.lots.size(); i++)
            if (city.plan.lots.get(i).wish().id().equals(DomusRules.GROUND)) return new Site(CityService.anchor(city, i, b), city.plan.lots.get(i).turns() & 3);
        return null;
    }

    /** Is this block in that part of the house? */
    public static boolean within(ServerLevel level, BlockPos pos, Piece piece) {
        Site site = site(level);
        if (site == null) return false;
        for (var e : DomusState.get(level).stands.entrySet()) if (e.getValue() == piece) {
            Slot s = e.getKey();
            return AABB.encapsulatingFullBlocks(site.at(s.x, 0, s.z), site.at(s.x + 19, HIGH, s.z + 20)).contains(Vec3.atCenterOf(pos));
        }
        return false;
    }

    /** Whoever owns it, and those who share a city with him. */
    public static boolean home(ServerPlayer p) {
        DomusState st = DomusState.get(p.serverLevel());
        if (st.owner == null) return false;
        if (st.owner.equals(p.getUUID())) return true;
        ServerPlayer owner = p.server.getPlayerList().getPlayer(st.owner);
        ServerLevel level = p.server.overworld();
        return owner != null && Integrations.colonies().colonies(level).stream().anyMatch(c -> Integrations.colonies().isMember(level, c.id(), p) && Integrations.colonies().isMember(level, c.id(), owner));
    }

    /** Level of a room of the player's house, 0 = he has none. */
    public static int room(ServerPlayer p, Piece piece) { return RRConfig.DOMUS.get() && home(p) ? DomusState.get(p.serverLevel()).level(piece) : 0; }

    /** Rank that counts here: the office, or without a senate the stage of the city. */
    static int office(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        if (RRConfig.DOMUS_FREE.get()) return 4;
        return SenateService.on(level) ? SenateService.member(p).office : SenateService.tier(p);
    }

    /** The same for somebody whom the master builder likes. */
    private static int price(ServerPlayer p, Piece piece, int level) { return (int) Math.round(price(piece, level) * io.github.iixtapout.rebuildrome.rome.figures.FigureService.builder(p)); }

    static int price(Piece p, int level) { return (int) Math.round(p.price(level) * RRConfig.DOMUS_COST.get()); }

    // ------------------------------------------------------------------ building

    /** {@code build <slot> <piece>} (also for the next level), {@code raze <slot>} */
    public static void act(ServerPlayer p, String command) {
        ServerLevel level = p.serverLevel();
        Site site = level == p.server.overworld() ? site(level) : null;
        if (site == null) return;
        if (!SenateService.inRome(p)) { say(p, "come"); return; }
        DomusState st = DomusState.get(level);
        if (st.owner != null && !home(p)) { say(p, "not_yours"); return; }
        String[] a = command.split(" ");
        try {
            Slot s = Slot.valueOf(a[1]);
            if (a[0].equals("build")) {
                Piece piece = Piece.valueOf(a[2]);
                int next = st.stands.get(s) == piece ? st.levels.getOrDefault(s, 1) + 1 : 1, price = price(p, piece, next);
                int purse = p.getAbilities().instabuild ? Integer.MAX_VALUE : p.getInventory().countItem(RRRegistries.DENARIUS.get());
                String why = DomusRules.blocked(office(p), st.stands, st.levels, s, piece, purse, price);
                if (!why.isEmpty()) { say(p, "blocked." + why); return; }
                if (!p.getAbilities().instabuild) p.getInventory().clearOrCountMatchingItems(i -> i.is(RRRegistries.DENARIUS.get()), price, p.inventoryMenu.getCraftSlots());
                if (st.owner == null) {
                    st.owner = p.getUUID();
                    st.ownerName = p.getGameProfile().getName();
                }
                st.put(s, piece, next);
                build(level, site, s, piece, next, p);
                p.sendSystemMessage(Component.translatable("rebuildrome.domus.built", name(piece, next)).withStyle(ChatFormatting.GOLD));
            } else if (a[0].equals("raze") && s.wing() && st.stands.containsKey(s)) {
                Piece old = st.stands.get(s);
                int back = 0;
                for (int l = 1; l <= st.levels.getOrDefault(s, 1); l++) back += (int) (price(old, l) * DomusRules.BACK);
                st.put(s, null, 0);
                build(level, site, s, null, 1, p);
                if (back > 0) p.getInventory().placeItemBackInInventory(new ItemStack(RRRegistries.DENARIUS.get(), back));
                p.sendSystemMessage(Component.translatable("rebuildrome.domus.razed", name(old, 1), back).withStyle(ChatFormatting.GOLD));
            }
        } catch (IllegalArgumentException | IndexOutOfBoundsException e) {
            return;
        }
        PacketDistributor.sendToPlayer(p, new DomusNetwork.Plan(tag(p)));
    }

    private static void say(ServerPlayer p, String key) { p.displayClientMessage(Component.translatable("rebuildrome.domus." + key).withStyle(ChatFormatting.RED), true); }

    static Component name(Piece p, int level) {
        Component c = Component.translatable("rebuildrome.domus.piece." + p.path());
        return level > 1 ? Component.translatable("rebuildrome.domus.gilded", c) : c;
    }

    /** Sets a part up; {@code piece} null = lawn. What the player kept there comes back to him. */
    public static PlacementQueue.Ticket build(ServerLevel level, Site site, Slot s, Piece piece, int lv, ServerPlayer by) {
        String file = piece != null ? piece.path() + lv : s.wing() ? "hortulus1" : "hof1";
        DomusState st = DomusState.get(level);
        st.unfinished.add(s);
        st.raising.add(s);
        st.setDirty();
        List<PlacementQueue.Job> jobs = new ArrayList<>();
        int w = s.wing() ? 20 : 21, d = s == Slot.HOUSE ? 22 : 21, x0 = s.x + (s.wing() && s.turned ? 1 : 0), x1 = s.x + w - 1 - (s.wing() && !s.turned ? 1 : 0);    // the wall of the house stays
        BlockPos a = site.at(x0, 1, s.z), b = site.at(x1, HIGH, s.z + d - 1);
        BlockPos min = new BlockPos(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ())), max = new BlockPos(Math.max(a.getX(), b.getX()), b.getY(), Math.max(a.getZ(), b.getZ()));
        jobs.add(PlacementQueue.once("house: things", l -> empty(l, site, min, max, by)));
        jobs.add(PlacementQueue.clearBox(min, max));
        jobs.add(PlacementQueue.lazy("house: " + file, () -> piece(level, site, s, file, 0)));
        if (s == Slot.HOUSE) {
            if (!st.stands.containsKey(Slot.COURT)) jobs.add(PlacementQueue.lazy("house: yard", () -> piece(level, site, Slot.COURT, "hof1", 0)));
            for (Slot q : Slot.WINGS) if (q.needs() == s && !st.stands.containsKey(q)) jobs.add(PlacementQueue.lazy("house: lawn", () -> piece(level, site, q, "hortulus1", 0)));
        }
        if (s == Slot.COURT) for (Slot q : Slot.WINGS) if (q.needs() == s && !st.stands.containsKey(q)) jobs.add(PlacementQueue.lazy("house: lawn", () -> piece(level, site, q, "hortulus1", 0)));
        for (Slot q : Slot.WINGS) if (q.needs() == s && st.stands.containsKey(q)) jobs.add(PlacementQueue.lazy("house: passage", () -> piece(level, site, q, "gang1", 19)));   // rebuilt walls are opened again
        jobs.add(PlacementQueue.once("house: finish", l -> {
            finish(l, min, max, site.turns + (s.turned ? 2 : 0));
            st.unfinished.remove(s);
            st.raising.remove(s);
            st.setDirty();
            l.getEntitiesOfClass(ItemEntity.class, AABB.encapsulatingFullBlocks(min, max).inflate(3)).forEach(ItemEntity::discard);      // ladders and doors that fell off the old walls
            Vec3 c = Vec3.atCenterOf(new BlockPos((min.getX() + max.getX()) / 2, min.getY() + 4, (min.getZ() + max.getZ()) / 2));
            l.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, c.x, c.y, c.z, 80, 8, 3, 8, 0.02);
            l.playSound(null, BlockPos.containing(c), SoundEvents.UI_STONECUTTER_TAKE_RESULT, SoundSource.BLOCKS, 1.4f, 0.8f);
            l.playSound(null, BlockPos.containing(c), SoundEvents.BELL_BLOCK, SoundSource.BLOCKS, 0.8f, 1.1f);
        }));
        jobs.add(PlacementQueue.once("house: light", l -> PlacementQueue.submit(l, PlacementQueue.light(site.at(30, 1, 22), 48))));
        return PlacementQueue.submitUrgent(level, PlacementQueue.sequence(jobs));
    }

    /** One blueprint in its place; {@code from} = first row across of the wing it covers. */
    private static PlacementQueue.Job piece(ServerLevel level, Site site, Slot s, String file, int from) {
        Optional<Blueprint> bp = BlueprintLocator.load(PATH + file + ".blueprint");
        if (bp.isEmpty()) return PlacementQueue.noop();
        int w = bp.get().sizeX(), d = bp.get().sizeZ(), x0 = s.turned ? s.x + 19 - from - (w - 1) : s.x + from;
        BlockPos a = site.at(x0, 0, s.z), b = site.at(x0 + w - 1, 0, s.z + d - 1);
        BlockPos corner = new BlockPos(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()));
        return PlacementQueue.blueprint(BlueprintPlacer.prepare(level, bp.get(), corner, Rotation.values()[site.turns + (s.turned ? 2 : 0) & 3]));
    }

    /** Chests are emptied and stands undressed before a room goes; whoever is inside finds himself before the door. */
    private static void empty(ServerLevel level, Site site, BlockPos min, BlockPos max, ServerPlayer by) {
        List<ItemStack> things = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(min, max)) {
            if (!(level.getBlockEntity(p) instanceof Container c) || c instanceof RandomizableContainer r && r.getLootTable() != null) continue;
            for (int i = 0; i < c.getContainerSize(); i++) if (!c.getItem(i).isEmpty()) things.add(c.removeItemNoUpdate(i));
        }
        AABB box = AABB.encapsulatingFullBlocks(min, max);
        for (ArmorStand s : level.getEntitiesOfClass(ArmorStand.class, box)) {
            for (EquipmentSlot e : EquipmentSlot.values()) {                         // what came with the room goes with it
                ItemStack i = s.getItemBySlot(e);
                if (!i.isEmpty() && !s.getPersistentData().getString(e.getName()).equals(id(i))) things.add(i.copy());
            }
            s.discard();
        }
        for (ItemEntity i : level.getEntitiesOfClass(ItemEntity.class, box)) {
            things.add(i.getItem().copy());
            i.discard();
        }
        BlockPos door = site.at(30, 1, DomusRules.DEPTH + 1);
        for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, box)) p.teleportTo(door.getX() + 0.5, door.getY(), door.getZ() + 0.5);
        if (things.isEmpty()) return;
        if (by != null && by.isAlive() && by.level() == level) things.forEach(i -> by.getInventory().placeItemBackInInventory(i));
        else things.forEach(i -> net.minecraft.world.Containers.dropItemStack(level, door.getX(), door.getY(), door.getZ(), i));
    }

    private static String id(ItemStack s) { return s.isEmpty() ? "" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).toString(); }

    /** Suits of armour on the places marked for them (a slab of blackstone). */
    private static void finish(ServerLevel level, BlockPos min, BlockPos max, int turns) {
        var culture = RecruitmentService.playerCulture();
        if (culture.isEmpty()) return;
        String[] who = {"centurio", "praetoriani", "triarii", "principes"};
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(min, new BlockPos(max.getX(), min.getY(), max.getZ()))) {
            if (!level.getBlockState(p).is(Blocks.POLISHED_BLACKSTONE_SLAB)) continue;
            ArmorStand s = EntityType.ARMOR_STAND.create(level);
            if (s == null) return;
            CompoundTag t = new CompoundTag();
            s.addAdditionalSaveData(t);
            t.putBoolean("ShowArms", true);
            t.putBoolean("NoBasePlate", true);
            s.readAdditionalSaveData(t);
            s.moveTo(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, -90 + 90 * (turns & 3), 0);
            s.getPersistentData().putBoolean(STEWARD, true);
            String id = who[n++ % who.length];
            boolean main = false;
            for (var role : culture.get().unitRoles()) if (role.id().equals(id)) for (String spec : role.loadout()) {
                ItemStack i = UnitOutfitter.stack(GearSpec.choose(spec, 3));
                if (i.isEmpty()) continue;
                EquipmentSlot slot = s.getEquipmentSlotForItem(i);
                if (slot == EquipmentSlot.MAINHAND) { if (main) slot = EquipmentSlot.OFFHAND; main = true; }
                s.setItemSlot(slot, i);
                s.getPersistentData().putString(slot.getName(), id(i));
            }
            level.addFreshEntity(s);
        }
    }

    // ------------------------------------------------------------------ the steward, and what rooms do

    /** Every five seconds: the steward stands before the house, a bath does one good. */
    public static void tend(ServerLevel level) {
        Site site = site(level);
        if (site == null) return;
        BlockPos door = site.at(32, 1, 44);                              // in the gate of the ground, where one sees him from the street
        if (level.players().stream().noneMatch(p -> p.blockPosition().distSqr(door) < 70 * 70) || !level.isLoaded(door)) return;
        if (level.getEntitiesOfClass(WanderingTrader.class, new AABB(door).inflate(4), e -> e.isAlive() && e.getPersistentData().contains(STEWARD)).isEmpty()) steward(level, door, site.turns);
        DomusState st = DomusState.get(level);
        for (Slot s : List.copyOf(st.unfinished)) if (!st.raising.contains(s)) build(level, site, s, st.stands.get(s), st.levels.getOrDefault(s, 1), null);      // broken off when the world was left
        for (var e : st.stands.entrySet()) {
            if (e.getValue() != Piece.BALNEUM) continue;
            Slot s = e.getKey();
            AABB bath = AABB.encapsulatingFullBlocks(site.at(s.x, 0, s.z), site.at(s.x + 19, 8, s.z + 20));
            for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, bath, q -> q.isInWater() && home(q))) {
                int lv = st.levels.getOrDefault(s, 1);
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, lv - 1, true, false));
                p.addEffect(new MobEffectInstance(MobEffects.HEALTH_BOOST, 20 * 60 * 15, lv - 1, true, false, true));
            }
        }
    }

    private static void steward(ServerLevel level, BlockPos at, int turns) {
        WanderingTrader t = EntityType.WANDERING_TRADER.spawn(level, at, MobSpawnType.STRUCTURE);
        if (t == null) return;
        t.setNoAi(true);
        t.setInvulnerable(true);
        t.setDespawnDelay(0);
        t.setPersistenceRequired();
        t.setSilent(true);
        t.setCustomName(Component.translatable("rebuildrome.domus.steward").withStyle(ChatFormatting.GOLD));
        t.setCustomNameVisible(true);
        t.getPersistentData().putBoolean(STEWARD, true);
        t.getOffers().clear();
        float yaw = 90 * turns;
        t.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, yaw, 0);
        t.setYHeadRot(yaw);
        t.setYBodyRot(yaw);
        People.set(t, "roman#6");
    }

    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof WanderingTrader t) || !(event.getEntity() instanceof ServerPlayer p) || !t.getPersistentData().contains(STEWARD)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        open(p);
    }

    /** Whoever sleeps in the bedchambers wakes up rested: a little glory, once a day. */
    public static void onWake(PlayerWakeUpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || event.wakeImmediately() || p.level() != p.server.overworld()) return;
        int lv = room(p, Piece.CUBICULA);
        Site site = lv == 0 ? null : site(p.serverLevel());
        if (site == null || !site.box().contains(p.position())) return;
        DomusState st = DomusState.get(p.serverLevel());
        long day = DiplomacyService.day(p.serverLevel());
        if (st.slept == day) return;
        st.slept = day;
        st.setDirty();
        io.github.iixtapout.rebuildrome.skill.SkillService.gain(p, 6 * lv);
        p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 20 * 60 * 10, lv - 1, true, false, true));
        p.displayClientMessage(Component.translatable("rebuildrome.domus.rested").withStyle(ChatFormatting.GOLD), true);
    }

    // ------------------------------------------------------------------ the plan

    public static boolean open(ServerPlayer p) {
        if (site(p.server.overworld()) == null) { p.displayClientMessage(Component.translatable("rebuildrome.domus.none").withStyle(ChatFormatting.RED), true); return false; }
        PacketDistributor.sendToPlayer(p, new DomusNetwork.Plan(tag(p)));
        return true;
    }

    public static CompoundTag tag(ServerPlayer p) {
        ServerLevel level = p.server.overworld();
        DomusState st = DomusState.get(level);
        CompoundTag t = new CompoundTag();
        t.putBoolean("here", SenateService.inRome(p));
        t.putBoolean("mine", st.owner == null || home(p));
        t.putBoolean("free", st.owner == null);
        t.putString("owner", st.ownerName);
        t.putInt("office", office(p));
        t.putBoolean("senate", SenateService.on(level));
        t.putInt("denarii", p.getAbilities().instabuild ? 999999 : p.getInventory().countItem(RRRegistries.DENARIUS.get()));
        CompoundTag s = new CompoundTag();
        st.stands.forEach((k, v) -> s.putString(k.name(), v.name() + ":" + st.levels.getOrDefault(k, 1)));
        t.put("stands", s);
        ListTag prices = new ListTag();
        for (Piece q : Piece.values()) {
            CompoundTag c = new CompoundTag();
            c.putInt("1", price(p, q, 1));
            c.putInt("2", price(p, q, 2));
            prices.add(c);
        }
        t.put("prices", prices);
        return t;
    }
}
