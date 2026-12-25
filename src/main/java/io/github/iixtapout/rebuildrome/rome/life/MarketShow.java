package io.github.iixtapout.rebuildrome.rome.life;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.core.RRRegistries;
import io.github.iixtapout.rebuildrome.core.RRSounds;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.life.Townsman.Pose;
import io.github.iixtapout.rebuildrome.life.Townsman.Wardrobe;
import io.github.iixtapout.rebuildrome.people.People;
import io.github.iixtapout.rebuildrome.rome.life.Calendar.Event;
import io.github.iixtapout.rebuildrome.rome.stage.Troupe;
import io.github.iixtapout.rebuildrome.rome.stage.Troupe.Actor;
import io.github.iixtapout.rebuildrome.trade.SettlementMarket;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Market day on the cattle market: merchants of four peoples with what one gets only from them, whether Rome is at war with their home or
 * not. They buy as well, for more than a village pays. Beasts stand in the pens, people go from stall to stall.
 */
final class MarketShow extends Show {
    private static final String[] PEOPLES = {"greek", "egyptian", "carthaginian", "gallic", "germanic", "thracian", "scythian", "illyrian"};
    /** Where they stand, looking south: behind the two stalls and between them (tools/roma/aeterna_campus.py). */
    private static final double[][] STANDS = {{15.5, 35.4}, {31.5, 35.4}, {7.5, 36.6}, {39.5, 36.6}};
    /** Better than in a village: what they sell costs less, what they buy brings more. */
    private static final double FACTOR = 0.82;

    /** What has been bought today stays bought, even if the player goes away in between. */
    private static final Map<Integer, MerchantOffers> STOCK = new HashMap<>();
    private static long stocked = Long.MIN_VALUE;

    private final Troupe troupe = new Troupe(level, (a, p) -> a.body.say(io.github.iixtapout.rebuildrome.life.Crowd.line("city", 10), 90));
    private final List<Mob> all = new ArrayList<>();
    private final List<WanderingTrader> merchants = new ArrayList<>();
    private final List<Actor> buyers = new ArrayList<>();
    private final Map<Actor, Integer> at = new HashMap<>();
    private final Random rnd = new Random();

    MarketShow(ServerLevel level, Venue v) { super(level, v, Event.MARKET, v.at(23.5, 1, 32), 70); }

    @Override String report() { return "merchants " + merchants.size() + " goods " + merchants.stream().mapToInt(m -> m.getOffers().size()).sum() + " buyers " + buyers.size() + " beasts " + (all.size() - merchants.size()); }

    /** The four of this market day. */
    static List<String> today(long day) {
        List<String> l = new ArrayList<>(List.of(PEOPLES));
        Collections.shuffle(l, new Random(Math.floorDiv(day, (long) Calendar.DAYS) * 7919 + 13));
        return l.subList(0, STANDS.length);
    }

    @Override
    boolean step() {
        long t = Math.floorMod(level.getDayTime(), (long) Calendar.DAY), day = RomeDays.day(level);
        if (age == 1) open(day);
        if (t >= event.to || t < event.from - RomeDays.EARLY) return false;
        if (age % 130 == 20) level.playSound(null, middle.x, middle.y + 2, middle.z, RRSounds.MURMUR.get(), SoundSource.AMBIENT, 0.3f, 1.05f);
        if (age % 20 == 0) for (Actor a : buyers) if (!a.busy()) errand(a);
        if (age % 150 == 60) {                                           // one of them praises his goods
            var m = merchants.get(rnd.nextInt(merchants.size()));
            var p = RomeDays.players(level).stream().filter(x -> x.distanceToSqr(m) < 14 * 14).findFirst().orElse(null);
            if (p != null && !p.hasContainerOpen())
                p.displayClientMessage(Component.empty().append(m.getCustomName()).append(": ").append(io.github.iixtapout.rebuildrome.life.Crowd.line("sell", 10)), true);
        }
        return true;
    }

    private void open(long day) {
        if (stocked != day) { STOCK.clear(); stocked = day; }
        List<String> who = today(day);
        for (int k = 0; k < STANDS.length; k++) {
            WanderingTrader m = EntityType.WANDERING_TRADER.create(level);
            if (m == null) continue;
            Vec3 q = venue.at(STANDS[k][0], 1, STANDS[k][1]);
            float yaw = venue.yaw(0);
            put(m, q, yaw);
            m.setDespawnDelay(0);
            m.setCustomName(Component.translatable("rebuildrome.rome.market.merchant." + who.get(k)));
            m.setCustomNameVisible(true);
            People.set(m, who.get(k) + "#" + Math.floorMod(day + k, (long) People.VARIANTS));
            m.getPersistentData().putString(People.KEY, who.get(k) + "#" + Math.floorMod(day + k, (long) People.VARIANTS));
            m.getOffers().clear();
            int slot = k;
            m.getOffers().addAll(STOCK.computeIfAbsent(k, i -> offers(who.get(slot))));
            merchants.add(m);
            if (k >= 2) put(EntityType.DONKEY.create(level), venue.at(STANDS[k][0] + (k == 2 ? -2.6 : 2.6), 1, STANDS[k][1] - 0.6), venue.yaw(k == 2 ? 40 : -40));
        }
        var beasts = List.of(EntityType.COW, EntityType.SHEEP, EntityType.PIG, EntityType.COW, EntityType.GOAT, EntityType.SHEEP);
        for (int k = 0; k < 6; k++) {
            Mob b = beasts.get(k).create(level);
            if (b == null) continue;
            Vec3 q = venue.at((k < 3 ? 5.5 : 37.5) + k % 3 * 2.2, 1, 31.4 + (k % 2) * 1.2);
            if (!level.getBlockState(net.minecraft.core.BlockPos.containing(q)).getCollisionShape(level, net.minecraft.core.BlockPos.containing(q)).isEmpty()) continue;
            put(b, q, rnd.nextInt(360));
            b.setNoAi(false);
        }
        for (int k = 0; k < 11; k++) {
            Wardrobe w = new Wardrobe[]{Wardrobe.WOMAN, Wardrobe.MAN, Wardrobe.WOMAN, Wardrobe.TOGA, Wardrobe.ELDER}[k % 5];
            int stand = k % STANDS.length;
            Actor a = troupe.enter(w, rnd.nextInt(16), front(stand), venue.yaw(180), false);
            a.pace = 0.055 + rnd.nextDouble() * 0.02;
            if (k % 3 == 0) a.body.carry(null, new ItemStack(RRRegistries.BUNDLE.get()));
            at.put(a, stand);
            buyers.add(a);
            a.stay(rnd.nextInt(300), Pose.TRADE);
        }
    }

    /** A place before a stand. */
    private Vec3 front(int stand) { return venue.at(STANDS[stand][0] - 1.6 + rnd.nextInt(4) * 1.1, 1, (stand < 2 ? 38.6 : 38.9) + rnd.nextDouble() * 0.7); }

    private void errand(Actor a) {
        int to = rnd.nextInt(3) == 0 ? -1 : rnd.nextInt(STANDS.length);
        if (to < 0) { a.go(venue.at(18.5 + rnd.nextInt(10), 1, 37.4 + rnd.nextDouble() * 2)).stay(120 + rnd.nextInt(200), rnd.nextBoolean() ? Pose.LISTEN : Pose.TALK); at.put(a, -1); return; }
        at.put(a, to);
        a.go(front(to)).face(venue.yaw(180)).stay(160 + rnd.nextInt(320), Pose.TRADE);
    }

    private void put(Mob m, Vec3 q, float yaw) {
        if (m == null) return;
        m.moveTo(q.x, q.y, q.z, yaw, 0);
        m.setYBodyRot(yaw);
        m.setYHeadRot(yaw);
        m.setNoAi(true);
        m.setInvulnerable(true);
        m.addTag(TAG);
        level.addFreshEntity(m);
        all.add(m);
    }

    // ------------------------------------------------------------------ goods

    /** Everything their villages have as well, only cheaper and more of it, and two things of their own that come once a market day. */
    private MerchantOffers offers(String people) {
        MerchantOffers o = new MerchantOffers();
        for (var r : rare(people)) o.add(new MerchantOffer(new ItemCost(RRRegistries.DENARIUS.get(), r.price), r.what, 1, 0, 0f));
        CultureRegistry.INSTANCE.get(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, people)).ifPresent(c -> {
            for (MerchantOffer x : SettlementMarket.offers(c, FACTOR, 5)) o.add(x);
        });
        return o;
    }

    private record Rare(ItemStack what, int price) {}

    private ItemStack named(String people, int k, Item item, int count) {
        ItemStack s = new ItemStack(item, count);
        s.set(DataComponents.CUSTOM_NAME, Component.translatable("rebuildrome.rome.market.rare." + people + "." + k).withStyle(st -> st.withItalic(false).withColor(net.minecraft.ChatFormatting.GOLD)));
        return s;
    }

    private ItemStack with(ItemStack s, ResourceKey<Enchantment> e, int n) {
        level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(e).ifPresent(h -> s.enchant(h, n));
        return s;
    }

    private List<Rare> rare(String p) {
        return switch (p) {
            case "greek" -> List.of(new Rare(named(p, 0, Items.GOLDEN_APPLE, 2), 64), new Rare(named(p, 1, Items.SPYGLASS, 1), 22));
            case "egyptian" -> List.of(new Rare(named(p, 0, Items.GOLDEN_CARROT, 12), 30), new Rare(named(p, 1, Items.EXPERIENCE_BOTTLE, 12), 60));
            case "carthaginian" -> List.of(new Rare(named(p, 0, Items.ENDER_PEARL, 8), 55), new Rare(named(p, 1, Items.PURPLE_DYE, 32), 20));
            case "gallic" -> List.of(new Rare(with(named(p, 0, Items.IRON_AXE, 1), Enchantments.EFFICIENCY, 4), 48), new Rare(named(p, 1, Items.HONEY_BOTTLE, 8), 14));
            case "germanic" -> List.of(new Rare(with(named(p, 0, Items.LEATHER_BOOTS, 1), Enchantments.FROST_WALKER, 2), 42), new Rare(named(p, 1, Items.HONEYCOMB, 24), 18));
            case "thracian" -> List.of(new Rare(named(p, 0, Items.DIAMOND_HORSE_ARMOR, 1), 95), new Rare(named(p, 1, Items.SADDLE, 1), 12));
            case "scythian" -> List.of(new Rare(with(with(named(p, 0, Items.BOW, 1), Enchantments.POWER, 3), Enchantments.UNBREAKING, 2), 70), new Rare(named(p, 1, Items.NAME_TAG, 1), 24));
            default -> List.of(new Rare(with(named(p, 0, Items.FISHING_ROD, 1), Enchantments.LUCK_OF_THE_SEA, 3), 44), new Rare(named(p, 1, Items.NAUTILUS_SHELL, 2), 36));
        };
    }

    @Override
    void end() {
        for (int k = 0; k < merchants.size(); k++) {
            MerchantOffers o = new MerchantOffers();
            o.addAll(merchants.get(k).getOffers());
            STOCK.put(k, o);
        }
        all.forEach(net.minecraft.world.entity.Entity::discard);
        troupe.clear();
        super.end();
    }
}
