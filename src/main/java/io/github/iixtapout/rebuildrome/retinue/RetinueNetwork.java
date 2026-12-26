package io.github.iixtapout.rebuildrome.retinue;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.retinue.RetinueState.Companion;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.HashMap;
import java.util.Map;

/** Packets of the retinue: orders from keys and menu, and the menu's content. */
public final class RetinueNetwork {
    private RetinueNetwork() {}

    /**
     * Client → server: "whistle", "guards" (keys), "menu", "hire id", "call id", "rest id", "learn id trait", "unlearn id trait",
     * "name id text", "color id dye", "coat id", "marks id".
     */
    public record Order(String command) implements CustomPacketPayload {
        public static final Type<Order> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "retinue_order"));
        public static final StreamCodec<ByteBuf, Order> CODEC = ByteBufCodecs.stringUtf8(256).map(Order::new, Order::command);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server → client: everybody in the retinue and the places still free. */
    public record Menu(CompoundTag data) implements CustomPacketPayload {
        public static final Type<Menu> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "retinue_menu"));
        public static final StreamCodec<ByteBuf, Menu> CODEC = ByteBufCodecs.TRUSTED_COMPOUND_TAG.map(Menu::new, Menu::data);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server → client: all breeds with price and strength, and what the player has of them. */
    public record StableMenu(CompoundTag data) implements CustomPacketPayload {
        public static final Type<StableMenu> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "stable_menu"));
        public static final StreamCodec<ByteBuf, StableMenu> CODEC = ByteBufCodecs.TRUSTED_COMPOUND_TAG.map(StableMenu::new, StableMenu::data);
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        r.playToServer(Order.TYPE, Order.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) run(p, payload.command());
        }));
        // the handler only touches client classes when a packet arrives on the client
        r.playToClient(Menu.TYPE, Menu.CODEC, (payload, ctx) -> ctx.enqueueWork(
                () -> io.github.iixtapout.rebuildrome.client.RetinueScreen.show(payload.data())));
        r.playToClient(StableMenu.TYPE, StableMenu.CODEC, (payload, ctx) -> ctx.enqueueWork(
                () -> io.github.iixtapout.rebuildrome.client.StableScreen.show(payload.data())));
    }

    public static void run(ServerPlayer p, String command) {
        String[] a = command.split(" ", 3);
        switch (a[0]) {
            case "whistle" -> { RetinueService.whistle(p); return; }
            case "guards" -> { RetinueService.guards(p); return; }
            case "stable", "buy", "saddle" -> {                          // stable; buy <breed>; saddle <place> [breed]
                if (a[0].equals("buy") && a.length > 1) {
                    Stable.Status s = Stable.buy(p, a[1]);
                    if (s != Stable.Status.OK) p.displayClientMessage(net.minecraft.network.chat.Component.translatable("rebuildrome.stable.status." + s.name().toLowerCase(java.util.Locale.ROOT)), true);
                }
                Companion c = a[0].equals("saddle") && a.length > 1 ? RetinueState.get(p.getServer()).of(p.getUUID(), a[1]) : null;
                if (c != null && c.owns(a.length > 2 ? a[2] : "")) Stable.saddle(p.getServer(), c, a.length > 2 ? a[2] : "");
                PacketDistributor.sendToPlayer(p, new StableMenu(stable(p)));
                return;
            }
            case "hire" -> {
                if (a.length < 2) return;
                if (io.github.iixtapout.rebuildrome.rome.figures.Oaths.inRome(p.server.overworld(), a[1])) { io.github.iixtapout.rebuildrome.rome.figures.Oaths.find(p, a[1]); return; }
                RetinueService.hire(p, a[1]);
            }
            default -> {
                Companion c = a.length > 1 ? RetinueState.get(p.getServer()).of(p.getUUID(), a[1]) : null;
                if (c != null) order(p, c, a[0], a.length > 2 ? a[2] : "");
            }
        }
        PacketDistributor.sendToPlayer(p, new Menu(menu(p)));
    }

    private static void order(ServerPlayer p, Companion c, String what, String arg) {
        var server = p.getServer();
        switch (what) {
            case "call" -> RetinueService.call(p, c);
            case "rest" -> RetinueService.dismiss(p, c);
            case "learn" -> RetinueService.learn(server, c, arg);
            case "unlearn" -> RetinueService.unlearn(server, c, arg);
            case "name" -> RetinueService.rename(server, c, arg);
            case "color" -> RetinueService.recolor(server, c, arg);
            case "coat" -> RetinueService.coat(server, c, false);
            case "marks" -> RetinueService.coat(server, c, true);
            default -> { }
        }
    }

    private static final Map<String, CompoundTag> SAMPLES = new HashMap<>();

    /** Picture of somebody who is not hired yet. */
    private static CompoundTag sample(ServerPlayer p, RetinueDefinition d) {
        return SAMPLES.computeIfAbsent(d.id() + p.getUUID(), k -> {
            if (d.horse()) {
                var last = MountBreed.Registry.INSTANCE.all().stream().filter(b -> b.mount().equals(d.id())).reduce((x, y) -> y);
                return last.map(b -> picture(p, b, "purple")).orElseGet(CompoundTag::new);
            }
            var e = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(d.entity())).create(p.serverLevel());
            if (!(e instanceof Mob m)) return new CompoundTag();
            RetinueService.body(new Companion(p.getUUID(), d.id()), m);
            m.setCustomNameVisible(false);
            CompoundTag t = new CompoundTag();
            m.saveAsPassenger(t);
            return slim(t, RetinueService.look(new Companion(p.getUUID(), d.id())));
        });
    }

    private static CompoundTag picture(ServerPlayer p, MountBreed b, String color) {
        CompoundTag t = new CompoundTag();
        if (Stable.sample(p, b, color) instanceof Mob m) m.saveAsPassenger(t);
        return t.isEmpty() ? t : slim(t, b.mount().equals("equus") ? "" : Stable.gear(color, b.coat()));
    }

    /** Everything for the stable screen. */
    public static CompoundTag stable(ServerPlayer p) {
        ListTag list = new ListTag();
        for (MountBreed b : MountBreed.Registry.INSTANCE.all()) {
            Companion c = RetinueState.get(p.getServer()).of(p.getUUID(), b.mount());
            CompoundTag t = new CompoundTag();
            t.putString("id", b.id());
            t.putString("mount", b.mount());
            t.putString("status", Stable.status(p, b).name());
            t.putBoolean("saddled", c != null && c.breed.equals(b.id()));
            t.putInt("price", Stable.cost(p, b));
            t.putInt("list", b.cost(io.github.iixtapout.rebuildrome.core.RRConfig.PRICE_FACTOR.get()));
            t.putString("needTier", io.github.iixtapout.rebuildrome.empire.CityTierRegistry.INSTANCE.byOrder(b.cityTier()).map(x -> x.translationKey()).orElse(""));
            t.putString("after", b.after());
            ListTag peoples = new ListTag();
            b.peoples().forEach(x -> peoples.add(net.minecraft.nbt.StringTag.valueOf(x)));
            t.put("peoples", peoples);
            t.putDouble("health", b.health());
            t.putDouble("speed", b.attribute("movement_speed"));
            t.putDouble("jump", b.attribute("jump_strength"));
            t.putDouble("armor", b.attribute("armor"));
            CompoundTag bonus = new CompoundTag();
            b.bonus().forEach(bonus::putDouble);
            t.put("bonus", bonus);
            t.put("body", picture(p, b, c == null ? "purple" : c.color));
            list.add(t);
        }
        CompoundTag out = new CompoundTag();
        out.put("breeds", list);
        out.putInt("denarii", Stable.denarii(p));
        CompoundTag own = new CompoundTag();                              // the animals he tamed himself
        for (RetinueDefinition d : RetinueRegistry.INSTANCE.mounts()) {
            Companion c = RetinueState.get(p.getServer()).of(p.getUUID(), d.id());
            if (c == null || !c.owns("") && !c.breed.isEmpty()) continue;
            CompoundTag t = c.owns("") ? c.stable.getCompound(Stable.OWN).copy() : new CompoundTag();
            t.putBoolean("saddled", c.breed.isEmpty());
            t.putString("name", c.name);
            own.put(d.id(), t);
        }
        out.put("own", own);
        return out;
    }

    /** Only what is needed to draw him. */
    public static CompoundTag slim(CompoundTag body, String look) {
        CompoundTag t = body.copy();
        for (String k : java.util.List.of("Items", "Inventory", "NeoForgeData", "neoforge:attachments", "Brain", "active_effects", "UUID", "Pos", "Motion", "Passengers", "leash", "attributes")) t.remove(k);
        if (!look.isEmpty()) {                                               // his face
            CompoundTag own = new CompoundTag();
            own.putString(io.github.iixtapout.rebuildrome.people.People.KEY, look);
            t.put("NeoForgeData", own);
        }
        return t;
    }

    public static CompoundTag menu(ServerPlayer p) {
        var server = p.getServer();
        long now = server.overworld().getGameTime();
        ListTag list = new ListTag();
        for (RetinueDefinition d : RetinueRegistry.INSTANCE.all()) {
            if (d.freed() && RetinueState.get(server).of(p.getUUID(), d.id()) == null) continue;
            CompoundTag t = new CompoundTag();
            t.putString("id", d.id());
            t.putBoolean("horse", d.horse());
            t.putString("icon", d.icon());
            Companion c = RetinueState.get(server).of(p.getUUID(), d.id());
            t.putBoolean("owned", c != null);
            t.putString("status", RetinueService.status(p, d).name());
            Legend who = c == null ? Legend.in(d.id(), "") : Legend.of(c.legend);
            if (who != null && (c != null || !who.gladiator())) {
                t.putString("legend", who.id());
                t.putString("past", c == null ? "" : c.past.isEmpty() && who.gladiator() ? c.name : c.past);
            }
            if (c == null) {
                if (io.github.iixtapout.rebuildrome.rome.figures.Oaths.inRome(server.overworld(), d.id())) {
                    t.putString("status", "ROME");
                    t.putString("oath", net.minecraft.network.chat.Component.Serializer.toJson(io.github.iixtapout.rebuildrome.rome.figures.Oaths.card(p, d.id()), server.registryAccess()));
                }
                t.put("body", sample(p, d));
                t.putString("needTier", RetinueService.tierKey(d));
                ListTag price = new ListTag();
                RetinueService.priceTag(p, d).forEach((item, n) -> {
                    CompoundTag x = new CompoundTag();
                    x.putString("id", BuiltInRegistries.ITEM.getKey(item).toString());
                    x.putInt("need", n[0]);
                    x.putInt("have", n[1]);
                    price.add(x);
                });
                t.put("price", price);
            } else {
                LivingEntity e = RetinueService.live(server, c);
                if (e != null && !c.wounded()) RetinueService.snapshot(c, e);
                t.put("body", slim(c.body, c.def() == null ? "" : !c.def().horse() ? RetinueService.look(c) : c.def().id().equals("equus") ? "" : Stable.gear(c)));
                if (c.def() != null && c.def().horse()) t.putString("breed", c.breed.isEmpty() ? "own" : c.breed);
                t.putString("name", c.name);
                t.putString("color", c.color);
                t.putFloat("health", e != null ? e.getHealth() : c.wounded() ? (float) (100 * RetinueRules.health(c.woundedAt, c.healedAt, now)) : c.body.getFloat("Health"));
                t.putFloat("maxHealth", e != null ? e.getMaxHealth() : c.wounded() ? 100 : (float) ((c.breed() == null ? d.health() : c.breed().health()) + d.growth() * (c.level() - 1) + c.trait(d.horse() ? "cor" : "robur")));
                t.putInt("level", c.level());
                t.putInt("xp", (int) c.xp);
                t.putInt("from", RetinueRules.experience(c.level()));
                t.putInt("to", c.level() >= RetinueRules.MAX_LEVEL ? 0 : RetinueRules.experience(c.level() + 1));
                t.putInt("free", RetinueRules.free(c.level(), c.ranks));
                t.putInt("left", c.wounded() ? (int) Math.max(0, c.healedAt - now) : 0);
                t.putString("place", c.placeName);
                t.putBoolean("here", e != null && e.level() == p.level());
                t.putInt("dist", e != null && e.level() == p.level() ? (int) e.distanceTo(p) : -1);
                t.putBoolean("follow", c.follow);
            }
            ListTag traits = new ListTag();
            for (RetinueDefinition.Trait x : d.traits()) {
                CompoundTag s = new CompoundTag();
                s.putString("id", x.id());
                s.putString("icon", x.icon());
                s.putInt("ranks", x.ranks());
                s.putDouble("amount", x.amount());
                s.putString("unit", x.unit());
                s.putInt("level", x.level());
                s.putInt("rank", c == null ? 0 : c.ranks.getOrDefault(x.id(), 0));
                s.putString("answer", c == null ? "NONE" : RetinueService.answer(c, x).name());
                traits.add(s);
            }
            t.put("traits", traits);
            list.add(t);
        }
        CompoundTag out = new CompoundTag();
        out.put("places", list);
        return out;
    }
}
