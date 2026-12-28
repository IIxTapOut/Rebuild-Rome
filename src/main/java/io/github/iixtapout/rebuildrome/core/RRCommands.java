package io.github.iixtapout.rebuildrome.core;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import io.github.iixtapout.rebuildrome.culture.CultureRegistry;
import io.github.iixtapout.rebuildrome.settlement.SettlementService;
import io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * /rebuildrome settlement found <culture> [tier]   – founds a settlement ~90 blocks in front of you
 * /rebuildrome settlement list                     – lists known settlements
 * /rebuildrome capital list | found <culture>      – capitals of the foreign peoples
 */
public final class RRCommands {
    private RRCommands() {}

    private static int rome(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> c, String what) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        return io.github.iixtapout.rebuildrome.rome.life.RomeNetwork.act(c.getSource().getPlayerOrException(), what) ? 1 : 0;
    }

    public static void register(RegisterCommandsEvent event) {
        // for every player (the march list in chat clicks these): /castra list, /castra travel <n>
        event.getDispatcher().register(Commands.literal("castra")
                .then(Commands.literal("list").executes(c -> { io.github.iixtapout.rebuildrome.military.field.CastraService.showDestinations(c.getSource().getPlayerOrException()); return 1; }))
                .then(Commands.literal("travel").then(Commands.argument("index", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0))
                        .executes(c -> io.github.iixtapout.rebuildrome.military.field.CastraService.travel(c.getSource().getPlayerOrException(),
                                com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "index")) ? 1 : 0))));
        // the senate's menu, also for every player (button in the chat)
        event.getDispatcher().register(Commands.literal("senat").executes(c -> io.github.iixtapout.rebuildrome.senate.SenateService.open(c.getSource().getPlayerOrException()) ? 1 : 0));
        // the calendar of Rome, bets and good seats, also for every player
        event.getDispatcher().register(Commands.literal("rom")
                .executes(c -> rome(c, "calendar"))
                .then(Commands.literal("fahren").executes(c -> rome(c, "drive")))
                .then(Commands.literal("leute").executes(c -> rome(c, "people")))
                .then(Commands.literal("ereignis").executes(c -> rome(c, "affair")))
                .then(Commands.literal("schreibstube").executes(c -> rome(c, "desk")))
                .then(Commands.literal("handel").executes(c -> rome(c, "trade")))
                .then(Commands.literal("denkmal").executes(c -> rome(c, "trace")))
                .then(Commands.literal("ludus").executes(c -> rome(c, "ludus")))
                .then(Commands.literal("gladiatoren").executes(c -> rome(c, "ludus")))
                .then(Commands.literal("feldherren").executes(c -> rome(c, "civil")))
                .then(Commands.literal("reich").executes(c -> rome(c, "civil")))
                .then(Commands.literal("provinzen").executes(c -> rome(c, "province")))
                .then(Commands.literal("orte").executes(c -> rome(c, "place")))
                .then(Commands.literal("schenke").executes(c -> rome(c, "place tavern")))
                .then(Commands.literal("thermen").executes(c -> rome(c, "place baths")))
                .then(Commands.literal("tempel").executes(c -> rome(c, "place temple")))
                .then(Commands.literal("bibliothek").executes(c -> rome(c, "place library")))
                .then(Commands.literal("fachleute").executes(c -> rome(c, "expert")))
                .then(Commands.literal("rat").executes(c -> rome(c, "rat")))
                .then(Commands.literal("triumph").executes(c -> rome(c, "triumph")))
                .then(Commands.literal("wetten").executes(c -> rome(c, "bets")))
                .then(Commands.literal("platz").then(Commands.argument("wo", StringArgumentType.word()).executes(c -> rome(c, "seat " + StringArgumentType.getString(c, "wo"))))));
        // town houses, also for every player (button in the chat)
        event.getDispatcher().register(Commands.literal("domus")
                .executes(c -> io.github.iixtapout.rebuildrome.monument.HouseService.list(c.getSource().getPlayerOrException()))
                .then(Commands.literal("rom").executes(c -> io.github.iixtapout.rebuildrome.domus.DomusService.open(c.getSource().getPlayerOrException()) ? 1 : 0))
                .then(Commands.literal("upgrade").executes(c -> io.github.iixtapout.rebuildrome.monument.HouseService.upgrade(c.getSource().getPlayerOrException()))));
        event.getDispatcher().register(Commands.literal("rebuildrome").requires(s -> s.hasPermission(2))
                .then(Commands.literal("glory").then(Commands.argument("amount", IntegerArgumentType.integer(0)).executes(c -> {
                    io.github.iixtapout.rebuildrome.skill.SkillService.setGlory(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "amount"));
                    return 1;
                })))
                .then(Commands.literal("retinue").then(Commands.argument("amount", IntegerArgumentType.integer(0)).executes(c -> {
                    var p = c.getSource().getPlayerOrException();                          // experience for bodyguards and horse
                    for (var o : io.github.iixtapout.rebuildrome.retinue.RetinueState.get(c.getSource().getServer()).of(p.getUUID()))
                        io.github.iixtapout.rebuildrome.retinue.RetinueService.gain(c.getSource().getServer(), o, IntegerArgumentType.getInteger(c, "amount"));
                    return 1;
                })))
                .then(Commands.literal("settlement")
                        .then(Commands.literal("found")
                                .then(Commands.argument("culture", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(
                                                CultureRegistry.INSTANCE.all().keySet().stream().map(k -> k.getPath()), b))
                                        .executes(c -> found(c, 1))
                                        .then(Commands.argument("tier", IntegerArgumentType.integer(1, 5))
                                                .executes(c -> found(c, IntegerArgumentType.getInteger(c, "tier"))))))
                        .then(Commands.literal("list").executes(RRCommands::list))
                        .then(Commands.literal("grow").executes(RRCommands::grow)))
                .then(Commands.literal("capital")
                        .then(Commands.literal("list").executes(RRCommands::capitals))
                        .then(Commands.literal("found").then(Commands.argument("culture", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(io.github.iixtapout.rebuildrome.capital.CapitalDefinition.Registry.INSTANCE.all().stream().map(d -> d.culture()), b))
                                .executes(RRCommands::capitalFound))))
                .then(Commands.literal("monuments").executes(RRCommands::monuments))
                .then(Commands.literal("raid").executes(RRCommands::raid))
                .then(Commands.literal("campaign").executes(RRCommands::campaign))
                .then(Commands.literal("tomb").then(Commands.argument("kind", com.mojang.brigadier.arguments.StringArgumentType.word())
                        .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(io.github.iixtapout.rebuildrome.tomb.TombType.Registry.INSTANCE.all().keySet(), b)).executes(RRCommands::tombSpawn)))
                .then(Commands.literal("wild").then(Commands.argument("kind", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(io.github.iixtapout.rebuildrome.wild.WildType.Registry.INSTANCE.all().keySet(), b)).executes(RRCommands::wildSpawn)))
                .then(Commands.literal("bandits")
                        .then(Commands.literal("spawn").executes(RRCommands::banditsSpawn))
                        .then(Commands.literal("list").executes(RRCommands::banditsList)))
                .then(Commands.literal("triumph").executes(c -> {
                    var p = c.getSource().getPlayerOrException();
                    io.github.iixtapout.rebuildrome.military.field.TriumphService.earn(p.serverLevel(), p, "Testsieg");
                    return 1;
                }))
                .then(Commands.literal("roads")
                        .then(Commands.literal("list").executes(RRCommands::roadsList))
                        .then(Commands.literal("net").executes(RRCommands::roadsNet))
                        .then(Commands.literal("here").executes(RRCommands::roadsHere))
                        .then(Commands.literal("finish").executes(RRCommands::roadsFinish))));
    }

    private static int found(CommandContext<CommandSourceStack> ctx, int tier) {
        CommandSourceStack src = ctx.getSource();
        ServerLevel level = src.getLevel();
        String culture = StringArgumentType.getString(ctx, "culture");
        Vec3 look = src.getRotation() != null ? Vec3.directionFromRotation(0, src.getRotation().y) : new Vec3(1, 0, 0);
        BlockPos here = BlockPos.containing(src.getPosition().add(look.scale(90)));
        BlockPos center = new BlockPos(here.getX(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, here.getX(), here.getZ()), here.getZ());
        var founded = SettlementService.found(level, center, culture, tier, level.getRandom().nextLong(), 0);
        if (founded.isEmpty()) {
            src.sendFailure(Component.translatable("rebuildrome.command.found_failed", culture));
            return 0;
        }
        src.sendSuccess(() -> Component.translatable("rebuildrome.command.found_started", founded.get().state().name(),
                center.getX(), center.getY(), center.getZ()), true);
        return 1;
    }

    /** Where the capitals lie or will lie, with their wonders. */
    private static int capitals(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getServer().overworld();
        var all = io.github.iixtapout.rebuildrome.capital.CapitalState.get(level).all();
        for (var c : all) {
            if (c.definition() == null) continue;
            String where = c.site == null ? "-" : c.site.getX() + " " + c.site.getZ();
            ctx.getSource().sendSuccess(() -> Component.literal(" - " + c.definition().name() + " (" + c.culture + ", " + c.phase.name().toLowerCase(java.util.Locale.ROOT) + ") @ " + where
                    + (c.wonder == null ? "" : ", wonder @ " + c.wonder.getX() + " " + c.wonder.getZ()))
                    .withStyle(st -> c.site == null ? st : st.withClickEvent(new net.minecraft.network.chat.ClickEvent(net.minecraft.network.chat.ClickEvent.Action.SUGGEST_COMMAND, "/tp @s " + c.site.getX() + " 120 " + c.site.getZ()))), false);
        }
        return all.size();
    }

    /** Founds the capital of a people 260 blocks in front of the player (for the playtest). */
    private static int capitalFound(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack src = ctx.getSource();
        ServerLevel level = src.getServer().overworld();
        String culture = StringArgumentType.getString(ctx, "culture");
        BlockPos at = BlockPos.containing(src.getPosition().add(Vec3.directionFromRotation(0, src.getRotation().y).scale(260)));
        var c = io.github.iixtapout.rebuildrome.capital.CapitalService.found(level, culture, at);
        if (c == null) {
            src.sendFailure(Component.translatable("rebuildrome.command.found_failed", culture));
            return 0;
        }
        src.sendSuccess(() -> Component.translatable("rebuildrome.command.found_started", c.definition().name(), at.getX(), at.getY(), at.getZ()), true);
        return 1;
    }

    private static int list(CommandContext<CommandSourceStack> ctx) {
        var all = SettlementManager.get(ctx.getSource().getLevel()).all();
        ctx.getSource().sendSuccess(() -> Component.literal(all.size() + " settlements"), false);
        for (var s : all) {
            ctx.getSource().sendSuccess(() -> Component.literal(" - " + s.name() + " (" + s.culture() + ", tier " + s.tier() + ") @ "
                    + s.center().toShortString()), false);
        }
        return all.size();
    }

    /** Lets the nearest settlement (within 300 blocks) grow one tier right now – for testing and the playtest. */
    private static int grow(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx) {
        var level = ctx.getSource().getLevel();
        var pos = net.minecraft.core.BlockPos.containing(ctx.getSource().getPosition());
        var manager = io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager.get(level);
        var s = manager.nearest(pos, 300);
        if (s.isEmpty()) {
            ctx.getSource().sendFailure(Component.translatable("rebuildrome.command.grow_none"));
            return 0;
        }
        if (s.get().tier() >= io.github.iixtapout.rebuildrome.settlement.sim.SettlementGrowth.MAX_TIER) {
            ctx.getSource().sendFailure(Component.translatable("rebuildrome.command.grow_max", s.get().name()));
            return 0;
        }
        var exp = io.github.iixtapout.rebuildrome.settlement.SettlementGrowthService.growNow(level, s.get());
        int n = exp.map(e -> e.plots().size()).orElse(0);
        ctx.getSource().sendSuccess(() -> Component.translatable("rebuildrome.command.grow_started", s.get().name(), s.get().tier(), n), true);
        return 1;
    }

    /** Lists the prestige buildings and bonuses of the colony the player stands in (checks pending orders first). */
    private static int monuments(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx) {
        var level = ctx.getSource().getLevel();
        io.github.iixtapout.rebuildrome.monument.MonumentService.update(level);
        var col = io.github.iixtapout.rebuildrome.integration.Integrations.colonies().colonyAt(level, net.minecraft.core.BlockPos.containing(ctx.getSource().getPosition()));
        if (col.isEmpty()) {
            ctx.getSource().sendFailure(Component.translatable("rebuildrome.monument.no_colony"));
            return 0;
        }
        var st = io.github.iixtapout.rebuildrome.monument.MonumentState.get(level);
        var built = st.built(col.get().id());
        ctx.getSource().sendSuccess(() -> Component.translatable("rebuildrome.monument.list", col.get().name(), built.size(),
                io.github.iixtapout.rebuildrome.monument.MonumentService.describe(io.github.iixtapout.rebuildrome.monument.MonumentService.bonuses(level, col.get().id()))), false);
        for (var s : built)
            ctx.getSource().sendSuccess(() -> Component.literal(" - " + s.path() + " @ " + s.pos().toShortString()), false);
        for (var s : st.pending(col.get().id()))
            ctx.getSource().sendSuccess(() -> Component.translatable("rebuildrome.monument.pending", s.path(), s.pos().toShortString()), false);
        return built.size();
    }

    /** Debug: builds a tomb of this kind 45 blocks in front of the player. */
    private static int tombSpawn(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx) {
        double yaw = Math.toRadians(ctx.getSource().getRotation().y);
        var pos = ctx.getSource().getPosition();
        BlockPos at = BlockPos.containing(pos.x - Math.sin(yaw) * 45, 0, pos.z + Math.cos(yaw) * 45);
        var tomb = io.github.iixtapout.rebuildrome.tomb.TombService.found(ctx.getSource().getLevel(), at, new java.util.Random(), com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "kind"), 20);
        if (tomb.isEmpty()) { ctx.getSource().sendFailure(Component.translatable("rebuildrome.bandits.unsuitable")); return 0; }
        ctx.getSource().sendSuccess(() -> Component.literal("Tomb at " + tomb.get().center.toShortString()), true);
        return 1;
    }

    /** Debug: builds a small place 30 blocks in front of whoever asks. */
    private static int wildSpawn(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx) {
        double yaw = Math.toRadians(ctx.getSource().getRotation().y);
        var pos = ctx.getSource().getPosition();
        var place = io.github.iixtapout.rebuildrome.wild.WildService.found(ctx.getSource().getLevel(), BlockPos.containing(pos.x - Math.sin(yaw) * 30, 0, pos.z + Math.cos(yaw) * 30), new java.util.Random(),
                StringArgumentType.getString(ctx, "kind"));
        if (place.isEmpty()) { ctx.getSource().sendFailure(Component.translatable("rebuildrome.bandits.unsuitable")); return 0; }
        ctx.getSource().sendSuccess(() -> Component.literal(place.get().type() + " at " + place.get().at().toShortString()), true);
        return 1;
    }

    /** Debug: builds a bandit camp 40 blocks in front of the player. */
    private static int banditsSpawn(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx) {
        var level = ctx.getSource().getLevel();
        var look = ctx.getSource().getRotation();
        double yaw = Math.toRadians(look.y);
        var pos = ctx.getSource().getPosition();
        BlockPos at = BlockPos.containing(pos.x - Math.sin(yaw) * 40, 0, pos.z + Math.cos(yaw) * 40);
        var camp = io.github.iixtapout.rebuildrome.bandits.BanditService.found(level, at, new java.util.Random());
        if (camp.isEmpty()) {
            ctx.getSource().sendFailure(Component.translatable("rebuildrome.bandits.unsuitable"));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("Bandit camp at " + camp.get().center.toShortString()), true);
        return 1;
    }

    private static int banditsList(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx) {
        var level = ctx.getSource().getLevel();
        var camps = io.github.iixtapout.rebuildrome.bandits.BanditState.get(level).camps();
        ctx.getSource().sendSuccess(() -> Component.literal(camps.size() + " bandit camps"), false);
        for (var c : camps)
            ctx.getSource().sendSuccess(() -> Component.literal(" - " + c.center.toShortString() + (c.cleared ? " (cleared)" : c.discovered ? " (discovered)" : "")
                    + " bandits: " + io.github.iixtapout.rebuildrome.bandits.BanditService.alive(level, c)), false);
        return camps.size();
    }

    private static int roadsList(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx) {
        var level = ctx.getSource().getLevel();
        var roads = io.github.iixtapout.rebuildrome.road.RoadState.get(level).roads();
        ctx.getSource().sendSuccess(() -> Component.literal(roads.size() + " roads"), false);
        for (var r : roads)
            ctx.getSource().sendSuccess(() -> Component.literal(" - ").append(io.github.iixtapout.rebuildrome.road.RoadService.describe(level, r)), false);
        return roads.size();
    }

    /** How many places hang together by roads. */
    private static int roadsNet(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx) {
        int[] n = io.github.iixtapout.rebuildrome.road.RoadNet.survey(ctx.getSource().getLevel());
        ctx.getSource().sendSuccess(() -> Component.translatable("rebuildrome.command.roads.net", n[1], n[0], n[2], n[3]), false);
        return n[1];
    }

    /** Debug: plans (synchronously) a road from the nearest settlement to the player's position. */
    private static int roadsHere(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx) {
        var level = ctx.getSource().getLevel();
        BlockPos here = BlockPos.containing(ctx.getSource().getPosition());
        var s = io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager.get(level).all().stream()
                .min(java.util.Comparator.comparingDouble(x -> x.center().distSqr(here)));
        if (s.isEmpty()) { ctx.getSource().sendFailure(Component.literal("No settlement")); return 0; }
        var from = io.github.iixtapout.rebuildrome.road.RoadService.node(level, io.github.iixtapout.rebuildrome.road.RoadState.settlementNode(s.get().id())).orElseThrow();
        var to = io.github.iixtapout.rebuildrome.road.RoadService.pointNode(here, from.culture());
        var road = io.github.iixtapout.rebuildrome.road.RoadService.planNow(level, from, to, false);
        if (road.isEmpty()) { ctx.getSource().sendFailure(Component.literal("No route")); return 0; }
        ctx.getSource().sendSuccess(() -> Component.literal("Road planned: " + road.get().points() + " blocks"), true);
        return 1;
    }

    private static int roadsFinish(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx) {
        var level = ctx.getSource().getLevel();
        var st = io.github.iixtapout.rebuildrome.road.RoadState.get(level);
        for (var r : st.roads()) r.progress = r.points();
        io.github.iixtapout.rebuildrome.road.RoadService.finishAll(level);
        ctx.getSource().sendSuccess(() -> Component.literal("All roads finished"), true);
        return 1;
    }

    /** Debug: the nearest settlement sends an army against the colony the player stands in, else against the next settlement. */
    private static int campaign(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx) {
        var level = ctx.getSource().getLevel();
        BlockPos here = BlockPos.containing(ctx.getSource().getPosition());
        var col = io.github.iixtapout.rebuildrome.integration.Integrations.colonies().colonyAt(level, here);
        var near = SettlementManager.get(level).all().stream().filter(s -> s.factionId() != null)
                .sorted(java.util.Comparator.comparingDouble(s -> s.center().distSqr(here))).limit(2).toList();
        if (near.isEmpty() || col.isEmpty() && near.size() < 2) {
            ctx.getSource().sendFailure(Component.translatable("rebuildrome.raid.no_target"));
            return 0;
        }
        String enemy = col.isPresent() ? io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState.get(level).playerFactionIds().stream().findFirst().orElse(null) : near.get(1).factionId();
        if (enemy != null) io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.set(level, near.get(0).factionId(), enemy,
                io.github.iixtapout.rebuildrome.diplomacy.DiplomacyState.get(level).relation(near.get(0).factionId(), enemy).withFlags(true, false, false));
        var c = col.isPresent() ? io.github.iixtapout.rebuildrome.military.campaign.CampaignService.launch(level, near.get(0), col.get())
                : io.github.iixtapout.rebuildrome.military.campaign.CampaignService.launch(level, near.get(0), near.get(1));
        if (c.isEmpty()) { ctx.getSource().sendFailure(Component.literal("No army left")); return 0; }
        ctx.getSource().sendSuccess(() -> Component.literal(c.get().men + " men of " + near.get(0).name() + " → " + c.get().targetName + ", " + (int) c.get().length + " blocks"), true);
        return 1;
    }

    /** Debug: the nearest foreign settlement sends a raid party against the colony the player stands in. */
    private static int raid(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx) {
        var level = ctx.getSource().getLevel();
        BlockPos here = BlockPos.containing(ctx.getSource().getPosition());
        var col = io.github.iixtapout.rebuildrome.integration.Integrations.colonies().colonyAt(level, here);
        var attacker = io.github.iixtapout.rebuildrome.settlement.sim.SettlementManager.get(level).all().stream()
                .filter(s -> s.factionId() != null).min(java.util.Comparator.comparingDouble(s -> s.center().distSqr(here)));
        if (col.isEmpty() || attacker.isEmpty()) {
            ctx.getSource().sendFailure(Component.translatable("rebuildrome.raid.no_target"));
            return 0;
        }
        var r = io.github.iixtapout.rebuildrome.military.raid.RaidService.announce(level, col.get().id(), attacker.get(),
                io.github.iixtapout.rebuildrome.diplomacy.DiplomacyService.day(level));
        io.github.iixtapout.rebuildrome.military.raid.RaidService.update(level);
        ctx.getSource().sendSuccess(() -> Component.literal("Raid " + r.id + " by " + attacker.get().name()), true);
        return 1;
    }
}
