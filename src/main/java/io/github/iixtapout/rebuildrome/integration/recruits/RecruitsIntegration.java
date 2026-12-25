package io.github.iixtapout.rebuildrome.integration.recruits;

import com.talhanation.recruits.FactionEvents;
import com.talhanation.recruits.world.RecruitsDiplomacyManager.DiplomacyStatus;
import com.talhanation.recruits.world.RecruitsFactionManager;
import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.api.FactionAccess;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Adapter Villager Recruits → {@link FactionAccess}. Only class-loaded when Recruits is present.
 *
 * Recruits factions = vanilla scoreboard team + an entry in RecruitsFactionManager; diplomacy lives in
 * RecruitsDiplomacyManager. Both managers are static fields of FactionEvents, set on server start.
 * AI factions get a deterministic fake leader UUID (no real player). Verified by GameTest
 * {@code recruits_ai_factions}. Recruits is "All Rights Reserved": dependency use only, no copied code.
 */
public final class RecruitsIntegration implements FactionAccess, io.github.iixtapout.rebuildrome.api.UnitAccess {
    private static final String PREFIX = "rr_";

    private RecruitsIntegration() {}

    public static FactionAccess create() {
        return new RecruitsIntegration();
    }

    @Override
    public Optional<String> createAiFaction(String name, String cultureId) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        RecruitsFactionManager factions = FactionEvents.recruitsFactionManager;
        if (server == null || factions == null) return Optional.empty();

        String id = PREFIX + name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
        Scoreboard scoreboard = server.getScoreboard();
        PlayerTeam team = scoreboard.getPlayerTeam(id);
        if (team == null) {
            team = scoreboard.addPlayerTeam(id);
            team.setDisplayName(Component.literal(name));
            team.setColor(colorFor(cultureId));
        }
        // members of one AI faction never fight each other (Recruits' aggressive state attacks "neutral" recruits,
        // and the same team counts as neutral unless friendly fire is off)
        team.setAllowFriendlyFire(false);
        if (factions.getFactionByStringID(id) == null) {
            UUID fakeLeader = UUID.nameUUIDFromBytes(("rebuildrome:" + id).getBytes(StandardCharsets.UTF_8));
            factions.addTeam(id, name, fakeLeader, "AI (" + cultureId + ")", new CompoundTag(), (byte) 0, colorFor(cultureId));
            factions.broadcastFactionsToAll(server.overworld());
            RebuildRome.LOGGER.info("Created AI faction {} ({})", id, cultureId);
        }
        return Optional.of(id);
    }

    @Override
    public boolean factionExists(String factionId) {
        return FactionEvents.recruitsFactionManager != null
                && FactionEvents.recruitsFactionManager.getFactionByStringID(factionId) != null;
    }

    @Override
    public void setRelation(String a, String b, Relation relation) {
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || FactionEvents.recruitsDiplomacyManager == null) return;
        ServerLevel level = server.overworld();
        DiplomacyStatus status = switch (relation) {
            case ALLY -> DiplomacyStatus.ALLY;
            case NEUTRAL -> DiplomacyStatus.NEUTRAL;
            case ENEMY -> DiplomacyStatus.ENEMY;
        };
        FactionEvents.recruitsDiplomacyManager.setRelation(a, b, status, level);
        FactionEvents.recruitsDiplomacyManager.setRelation(b, a, status, level);
    }

    @Override
    public Relation getRelation(String a, String b) {
        if (FactionEvents.recruitsDiplomacyManager == null) return Relation.NEUTRAL;
        DiplomacyStatus s = FactionEvents.recruitsDiplomacyManager.getRelation(a, b);
        if (s == DiplomacyStatus.ALLY) return Relation.ALLY;
        if (s == DiplomacyStatus.ENEMY) return Relation.ENEMY;
        return Relation.NEUTRAL;
    }

    @Override
    public void assignToFaction(Entity entity, String factionId) {
        Scoreboard scoreboard = entity.level().getScoreboard();
        PlayerTeam team = scoreboard.getPlayerTeam(factionId);
        if (team != null) {
            scoreboard.addPlayerToTeam(entity.getScoreboardName(), team);
        }
    }

    /**
     * Uses the player's Recruits faction if they already lead or joined one; otherwise creates "Imperium <name>" with
     * the player as leader (a real leader, unlike AI factions) and puts the player into its scoreboard team.
     */
    @Override
    public Optional<String> ensurePlayerFaction(net.minecraft.server.level.ServerPlayer player) {
        RecruitsFactionManager factions = FactionEvents.recruitsFactionManager;
        MinecraftServer server = player.getServer();
        if (factions == null || server == null) return Optional.empty();
        if (player.getTeam() != null && factions.getFactionByStringID(player.getTeam().getName()) != null) {
            return Optional.of(player.getTeam().getName());
        }
        String id = PREFIX + "imperium_" + player.getGameProfile().getName().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
        Scoreboard scoreboard = server.getScoreboard();
        PlayerTeam team = scoreboard.getPlayerTeam(id);
        if (team == null) {
            team = scoreboard.addPlayerTeam(id);
            team.setDisplayName(Component.literal("Imperium " + player.getGameProfile().getName()));
            team.setColor(ChatFormatting.DARK_RED);
        }
        if (factions.getFactionByStringID(id) == null) {
            factions.addTeam(id, "Imperium " + player.getGameProfile().getName(), player.getUUID(),
                    player.getGameProfile().getName(), new CompoundTag(), (byte) 0, ChatFormatting.DARK_RED);
            factions.broadcastFactionsToAll(server.overworld());
            RebuildRome.LOGGER.info("Created player faction {} for {}", id, player.getGameProfile().getName());
        }
        scoreboard.addPlayerToTeam(player.getScoreboardName(), team);
        return Optional.of(id);
    }

    private static ChatFormatting colorFor(String cultureId) {
        return switch (cultureId) {
            case "greek" -> ChatFormatting.AQUA;
            case "gallic", "germanic" -> ChatFormatting.DARK_GREEN;
            case "thracian" -> ChatFormatting.DARK_PURPLE;
            case "scythian" -> ChatFormatting.GOLD;
            case "illyrian" -> ChatFormatting.DARK_AQUA;
            case "carthaginian" -> ChatFormatting.LIGHT_PURPLE;
            case "egyptian" -> ChatFormatting.YELLOW;
            case "roman" -> ChatFormatting.DARK_RED;
            default -> ChatFormatting.GRAY;
        };
    }

    /**
     * Unowned recruits keep returning to their hold position (verified by GameTest {@code garrison_guards_and_patrols}):
     * follow state 2 = hold position; moving the hold position moves the soldier (also mounted horsemen).
     */
    @Override
    public void holdPosition(net.minecraft.world.entity.Mob soldier, net.minecraft.core.BlockPos pos) {
        if (soldier instanceof com.talhanation.recruits.entities.AbstractRecruitEntity r) {
            r.setFollowState(2);
            r.setHoldPos(net.minecraft.world.phys.Vec3.atBottomCenterOf(pos));
            r.setShouldHoldPos(true);
        } else {
            io.github.iixtapout.rebuildrome.api.UnitAccess.NONE.holdPosition(soldier, pos);
        }
    }

    @Override
    public void stand(net.minecraft.world.entity.Mob soldier) {
        if (soldier instanceof com.talhanation.recruits.entities.AbstractRecruitEntity r && r.getFleeing()) r.setFleeing(false);
        soldier.getNavigation().stop();
    }

    /** Recruits aggro state 1 = aggressive: monsters, enemy teams and non-allied players/recruits; no villagers. */
    @Override
    public void setAggressive(net.minecraft.world.entity.Mob soldier) {
        if (soldier instanceof com.talhanation.recruits.entities.AbstractRecruitEntity r) r.setAggroState(1);
    }

    /** Recruits aggro state 2 = raid: everything not allied. */
    @Override
    public void setRaiding(net.minecraft.world.entity.Mob soldier) {
        if (soldier instanceof com.talhanation.recruits.entities.AbstractRecruitEntity r) r.setAggroState(2);
    }

    /** Uses Recruits' own hiring (owner, unit limit, player team), so recruited soldiers behave like hired ones. */
    @Override
    public boolean hire(net.minecraft.world.entity.Mob soldier, net.minecraft.server.level.ServerPlayer player) {
        if (soldier instanceof com.talhanation.recruits.entities.AbstractRecruitEntity r) return r.hire(player, null, false);
        return true;
    }

    @Override
    public int foodCount(net.minecraft.world.entity.Mob soldier) {
        if (!(soldier instanceof com.talhanation.recruits.entities.AbstractRecruitEntity r)) return 0;
        int n = 0;
        var inv = r.getInventory();
        for (int s = 0; s < inv.getContainerSize(); s++)
            if (inv.getItem(s).has(net.minecraft.core.component.DataComponents.FOOD)) n += inv.getItem(s).getCount();
        return n;
    }

    @Override
    public boolean giveItem(net.minecraft.world.entity.Mob soldier, net.minecraft.world.item.ItemStack stack) {
        if (!(soldier instanceof com.talhanation.recruits.entities.AbstractRecruitEntity r)) return false;
        if (!r.getInventory().canAddItem(stack)) return false;
        r.getInventory().addItem(stack);
        return true;
    }

    /** Follow state 1 = follow the owner (Recruits' own command). */
    @Override
    public boolean isOwnedBy(net.minecraft.world.entity.Mob soldier, java.util.UUID player) {
        return soldier instanceof com.talhanation.recruits.entities.AbstractRecruitEntity r && r.isOwned()
                && player.equals(r.getOwnerUUID());
    }

    @Override
    public java.util.UUID owner(net.minecraft.world.entity.Mob soldier) {
        return soldier instanceof com.talhanation.recruits.entities.AbstractRecruitEntity r && r.isOwned() ? r.getOwnerUUID() : null;
    }

    @Override
    public int attackInterval(net.minecraft.world.entity.Mob soldier) {
        return soldier instanceof com.talhanation.recruits.entities.AbstractRecruitEntity r
                ? Math.max(8, com.talhanation.recruits.util.AttackUtil.getAttackCooldown(r)) : 20;
    }

    @Override
    public net.minecraft.world.phys.Vec3 post(net.minecraft.world.entity.Mob soldier) {
        if (!(soldier instanceof com.talhanation.recruits.entities.AbstractRecruitEntity r)) return null;
        if (r.getShouldFollow() && r.getOwner() != null) return r.getOwner().position();
        return r.getShouldHoldPos() ? r.getHoldPos() : null;
    }

    @Override
    public boolean owned(net.minecraft.world.entity.Mob soldier) {
        return soldier instanceof com.talhanation.recruits.entities.AbstractRecruitEntity r && r.isOwned();
    }

    @Override
    public boolean hostile(net.minecraft.world.entity.Mob soldier, net.minecraft.world.entity.LivingEntity other) {
        if (soldier instanceof com.talhanation.recruits.entities.AbstractRecruitEntity r) return r.canAttack(other) && r.shouldAttack(other);
        return io.github.iixtapout.rebuildrome.api.UnitAccess.NONE.hostile(soldier, other);
    }

    @Override
    public void followOwner(net.minecraft.world.entity.Mob soldier) {
        if (soldier instanceof com.talhanation.recruits.entities.AbstractRecruitEntity r && r.isOwned()) {
            r.setShouldHoldPos(false);
            r.setFollowState(1);
        }
    }

    @Override
    public void dismiss(net.minecraft.world.entity.Mob soldier, net.minecraft.server.level.ServerPlayer player) {
        if (soldier instanceof com.talhanation.recruits.entities.AbstractRecruitEntity r && r.isOwned()) r.disband(player, true, false);
    }

    @Override
    public boolean following(net.minecraft.world.entity.Mob soldier) {
        return soldier instanceof com.talhanation.recruits.entities.AbstractRecruitEntity r && r.getFollowState() == 1;
    }

    @Override
    public void tend(net.minecraft.world.entity.Mob soldier) {
        if (!(soldier instanceof com.talhanation.recruits.entities.AbstractRecruitEntity r)) return;
        if (r.getHunger() < 100) r.setHunger(100);
        if (r.getMorale() < 100) r.setMoral(100);
    }

    @Override
    public void disableShield(net.minecraft.world.entity.Mob soldier) {
        if (soldier instanceof com.talhanation.recruits.entities.AbstractRecruitEntity r) r.disableShield();
        else soldier.stopUsingItem();
    }

    /** Recruits aggro state 0 = neutral (monsters and enemies), 3 = passive. */
    @Override
    public void setPassive(net.minecraft.world.entity.Mob soldier, boolean passive) {
        if (soldier instanceof com.talhanation.recruits.entities.AbstractRecruitEntity r) r.setAggroState(passive ? 3 : 0);
    }
}
