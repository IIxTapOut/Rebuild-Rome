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

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1");
        r.playToServer(Order.TYPE, Order.CODEC, (payload, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer p) run(p, payload.command());
        }));
        // the handler only touches client classes when a packet arrives on the client
        r.playToClient(Menu.TYPE, Menu.CODEC, (payload, ctx) -> ctx.enqueueWork(
                () -> io.github.iixtapout.rebuildrome.client.RetinueScreen.show(payload.data())));
    }

    public static void run(ServerPlayer p, String command) {
        String[] a = command.split(" ", 3);
        switch (a[0]) {
            case "whistle" -> { RetinueService.whistle(p); return; }
            case "guards" -> { RetinueService.guards(p); return; }
            case "hire" -> { if (a.length > 1) RetinueService.hire(p, a[1]); }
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
            var e = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(d.horse() ? "minecraft:horse" : d.entity())).create(p.serverLevel());
            if (!(e instanceof Mob m)) return new CompoundTag();
            if (d.horse()) {
                if (m instanceof net.minecraft.world.entity.animal.horse.Horse h) {
                    h.setVariant(net.minecraft.world.entity.animal.horse.Variant.WHITE);
                    h.setTamed(true);
                    h.equipSaddle(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SADDLE), null);
                }
            } else RetinueService.body(new Companion(p.getUUID(), d.id()), m);
            m.setCustomNameVisible(false);
            CompoundTag t = new CompoundTag();
            m.saveAsPassenger(t);
            return slim(t, d.horse() ? "" : RetinueService.look(new Companion(p.getUUID(), d.id())));
        });
    }

    /** Only what is needed to draw him. */
    private static CompoundTag slim(CompoundTag body, String look) {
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
            CompoundTag t = new CompoundTag();
            t.putString("id", d.id());
            t.putBoolean("horse", d.horse());
            t.putString("icon", d.icon());
            Companion c = RetinueState.get(server).of(p.getUUID(), d.id());
            t.putBoolean("owned", c != null);
            t.putString("status", RetinueService.status(p, d).name());
            if (c == null) {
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
                t.put("body", slim(c.body, c.def() == null || c.def().horse() ? "" : RetinueService.look(c)));
                t.putString("name", c.name);
                t.putString("color", c.color);
                t.putFloat("health", e != null ? e.getHealth() : c.wounded() ? (float) (100 * RetinueRules.health(c.woundedAt, c.healedAt, now)) : c.body.getFloat("Health"));
                t.putFloat("maxHealth", e != null ? e.getMaxHealth() : c.wounded() ? 100 : (float) (d.health() + d.growth() * (c.level() - 1) + c.trait(d.horse() ? "cor" : "robur")));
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
