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
 */
public final class RRCommands {
    private RRCommands() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("rebuildrome").requires(s -> s.hasPermission(2))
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
                .then(Commands.literal("monuments").executes(RRCommands::monuments))
                .then(Commands.literal("raid").executes(RRCommands::raid))
                .then(Commands.literal("bandits")
                        .then(Commands.literal("spawn").executes(RRCommands::banditsSpawn))
                        .then(Commands.literal("list").executes(RRCommands::banditsList))));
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
