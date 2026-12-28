package io.github.iixtapout.rebuildrome.core;

import io.github.iixtapout.rebuildrome.RebuildRome;
import io.github.iixtapout.rebuildrome.military.recruit.RecruitmentBoardBlock;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** All own blocks, items and the creative tab. */
public final class RRRegistries {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RebuildRome.MOD_ID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RebuildRome.MOD_ID);
    public static final DeferredRegister<net.minecraft.world.entity.EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, RebuildRome.MOD_ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, RebuildRome.MOD_ID);

    public static final DeferredRegister<net.neoforged.neoforge.attachment.AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.ATTACHMENT_TYPES, RebuildRome.MOD_ID);

    /** How a soldier in a formation holds shield and spear ({@code military.tactics.Stance} ordinal), synced to clients. */
    public static final DeferredHolder<net.neoforged.neoforge.attachment.AttachmentType<?>, net.neoforged.neoforge.attachment.AttachmentType<Integer>> STANCE =
            ATTACHMENTS.register("stance", () -> net.neoforged.neoforge.attachment.AttachmentType.builder(() -> 0)
                    .sync(net.minecraft.network.codec.ByteBufCodecs.VAR_INT).build());

    /** Which people a soldier or merchant belongs to ({@link io.github.iixtapout.rebuildrome.people.People}), synced to clients. */
    public static final DeferredHolder<net.neoforged.neoforge.attachment.AttachmentType<?>, net.neoforged.neoforge.attachment.AttachmentType<String>> PEOPLE =
            ATTACHMENTS.register("people", () -> net.neoforged.neoforge.attachment.AttachmentType.builder(() -> "")
                    .sync(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8).build());

    /** Glory and learnt skills of a player. */
    public static final DeferredHolder<net.neoforged.neoforge.attachment.AttachmentType<?>, net.neoforged.neoforge.attachment.AttachmentType<io.github.iixtapout.rebuildrome.skill.SkillData>> SKILLS =
            ATTACHMENTS.register("skills", () -> net.neoforged.neoforge.attachment.AttachmentType.builder(() -> io.github.iixtapout.rebuildrome.skill.SkillData.NONE)
                    .serialize(io.github.iixtapout.rebuildrome.skill.SkillData.CODEC).copyOnDeath().build());

    /** The one currency of all systems (recruitment, trade, tribute). */
    public static final DeferredItem<Item> DENARIUS = ITEMS.registerSimpleItem("denarius", new Item.Properties().stacksTo(64));

    /** The self-writing chronicle of the empire (opens as a book). */
    public static final DeferredItem<io.github.iixtapout.rebuildrome.chronicle.ChronicleBook> CHRONICLE = ITEMS.register("chronicle",
            () -> new io.github.iixtapout.rebuildrome.chronicle.ChronicleBook(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)));

    /** The legion's eagle standard (morale aura, lost when the bearer falls, march list). */
    public static final DeferredItem<io.github.iixtapout.rebuildrome.military.field.AquilaItem> AQUILA = ITEMS.register("aquila",
            () -> new io.github.iixtapout.rebuildrome.military.field.AquilaItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    /** The wooden sword of a freed gladiator: the prize for the last bout of the career. A little better than diamond, and it never wears out. */
    public static final DeferredItem<net.minecraft.world.item.SwordItem> RUDIS = ITEMS.register("rudis",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.DIAMOND, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)
                    .component(net.minecraft.core.component.DataComponents.UNBREAKABLE, new net.minecraft.world.item.component.Unbreakable(false))
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.DIAMOND, 4, -2.2f))));

    /** Heads of big animals for the wall ({@code tools/trophies.py}). */
    public static final java.util.List<DeferredItem<BlockItem>> TROPHIES = java.util.stream.Stream.of("lion", "bear", "boar", "deer").map(n -> ITEMS.registerSimpleBlockItem(BLOCKS.register("trophy_" + n,
            () -> new io.github.iixtapout.rebuildrome.hunt.TrophyBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.8f).sound(SoundType.WOOD).noOcclusion())))).toList();

    /** Heavy oak club; the club of Hercules is made of it ({@code legends/clava_herculis.json}). */
    public static final DeferredItem<net.minecraft.world.item.SwordItem> CLAVA = ITEMS.register("clava",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.DIAMOND, new Item.Properties().stacksTo(1)
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.DIAMOND, 8, -3.0f))));

    public static final DeferredRegister<net.minecraft.world.item.ArmorMaterial> ARMOR_MATERIALS = DeferredRegister.create(Registries.ARMOR_MATERIAL, RebuildRome.MOD_ID);
    /** What the armour of the old heroes is made of; what makes it a legend is added by {@code legends/*.json}. */
    private static final DeferredHolder<net.minecraft.world.item.ArmorMaterial, net.minecraft.world.item.ArmorMaterial> HEROIC = ARMOR_MATERIALS.register("heroic",
            () -> new net.minecraft.world.item.ArmorMaterial(java.util.Map.of(net.minecraft.world.item.ArmorItem.Type.HELMET, 2, net.minecraft.world.item.ArmorItem.Type.CHESTPLATE, 5,
                    net.minecraft.world.item.ArmorItem.Type.LEGGINGS, 6, net.minecraft.world.item.ArmorItem.Type.BOOTS, 1, net.minecraft.world.item.ArmorItem.Type.BODY, 7), 15,
                    net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_GOLD, () -> net.minecraft.world.item.crafting.Ingredient.EMPTY,
                    java.util.List.of(new net.minecraft.world.item.ArmorMaterial.Layer(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(RebuildRome.MOD_ID, "heroic"))), 1, 0));

    /** Helm of Pluto, helmet of Ateas, lion's hide of Hercules, sandals of Mercury, by the name of the legend. */
    public static final java.util.Map<String, DeferredItem<io.github.iixtapout.rebuildrome.tomb.LegendArmorItem>> LEGEND_ARMOR = java.util.Map.of(
            "galea_plutonis", legendArmor("galea_plutonis", net.minecraft.world.item.ArmorItem.Type.HELMET), "cassis_ateae", legendArmor("cassis_ateae", net.minecraft.world.item.ArmorItem.Type.HELMET),
            "leonis_pellis", legendArmor("leonis_pellis", net.minecraft.world.item.ArmorItem.Type.CHESTPLATE), "talaria", legendArmor("talaria", net.minecraft.world.item.ArmorItem.Type.BOOTS));

    private static DeferredItem<io.github.iixtapout.rebuildrome.tomb.LegendArmorItem> legendArmor(String id, net.minecraft.world.item.ArmorItem.Type type) {
        return ITEMS.register(id, () -> new io.github.iixtapout.rebuildrome.tomb.LegendArmorItem(id, HEROIC, type, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));
    }

    /** Shows the way to a tomb nobody has found. */
    public static final DeferredItem<io.github.iixtapout.rebuildrome.tomb.OldMapItem> OLD_MAP = ITEMS.register("old_map",
            () -> new io.github.iixtapout.rebuildrome.tomb.OldMapItem(new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)));

    /** Throwing spears: the heavy Roman pilum and the lighter javelin of skirmishers. */
    public static final DeferredItem<io.github.iixtapout.rebuildrome.military.combat.PilumItem> PILUM = ITEMS.register("pilum",
            () -> new io.github.iixtapout.rebuildrome.military.combat.PilumItem(new Item.Properties().stacksTo(8), 4.0));
    public static final DeferredItem<io.github.iixtapout.rebuildrome.military.combat.PilumItem> JAVELIN = ITEMS.register("javelin",
            () -> new io.github.iixtapout.rebuildrome.military.combat.PilumItem(new Item.Properties().stacksTo(16), 2.8));
    public static final DeferredHolder<net.minecraft.world.entity.EntityType<?>, net.minecraft.world.entity.EntityType<io.github.iixtapout.rebuildrome.military.combat.PilumEntity>> PILUM_ENTITY =
            ENTITIES.register("pilum", () -> net.minecraft.world.entity.EntityType.Builder.<io.github.iixtapout.rebuildrome.military.combat.PilumEntity>of(
                    io.github.iixtapout.rebuildrome.military.combat.PilumEntity::new, net.minecraft.world.entity.MobCategory.MISC)
                    .sized(0.5f, 0.5f).clientTrackingRange(4).updateInterval(20).build("pilum"));

    /** The people in the streets (life/): cheap, never saved, only there while somebody is watching. */
    public static final DeferredHolder<net.minecraft.world.entity.EntityType<?>, net.minecraft.world.entity.EntityType<io.github.iixtapout.rebuildrome.life.Townsman>> TOWNSMAN =
            ENTITIES.register("townsman", () -> net.minecraft.world.entity.EntityType.Builder.<io.github.iixtapout.rebuildrome.life.Townsman>of(
                    io.github.iixtapout.rebuildrome.life.Townsman::new, net.minecraft.world.entity.MobCategory.MISC)
                    .sized(0.55f, 1.85f).clientTrackingRange(6).updateInterval(3).noSave().noSummon().build("townsman"));
    /** The people on the seats of a great building, all of them together (rome/stage/). */
    public static final DeferredHolder<net.minecraft.world.entity.EntityType<?>, net.minecraft.world.entity.EntityType<io.github.iixtapout.rebuildrome.rome.stage.Audience>> AUDIENCE =
            ENTITIES.register("audience", () -> net.minecraft.world.entity.EntityType.Builder.<io.github.iixtapout.rebuildrome.rome.stage.Audience>of(
                    io.github.iixtapout.rebuildrome.rome.stage.Audience::new, net.minecraft.world.entity.MobCategory.MISC)
                    .sized(0.5f, 0.5f).clientTrackingRange(16).updateInterval(20).noSave().noSummon().build("audience"));
    /** A chariot with four horses, for races and triumphs (rome/race/). */
    public static final DeferredHolder<net.minecraft.world.entity.EntityType<?>, net.minecraft.world.entity.EntityType<io.github.iixtapout.rebuildrome.rome.race.Chariot>> CHARIOT =
            ENTITIES.register("chariot", () -> net.minecraft.world.entity.EntityType.Builder.<io.github.iixtapout.rebuildrome.rome.race.Chariot>of(
                    io.github.iixtapout.rebuildrome.rome.race.Chariot::new, net.minecraft.world.entity.MobCategory.MISC)
                    .sized(1.4f, 1.5f).clientTrackingRange(14).updateInterval(1).noSave().noSummon().build("chariot"));
    /** The wagon that travels between Rome and the player's cities. */
    public static final DeferredHolder<net.minecraft.world.entity.EntityType<?>, net.minecraft.world.entity.EntityType<io.github.iixtapout.rebuildrome.rome.travel.Carriage>> CARRIAGE =
            ENTITIES.register("carriage", () -> net.minecraft.world.entity.EntityType.Builder.<io.github.iixtapout.rebuildrome.rome.travel.Carriage>of(
                    io.github.iixtapout.rebuildrome.rome.travel.Carriage::new, net.minecraft.world.entity.MobCategory.MISC)
                    .sized(2.4f, 2.3f).clientTrackingRange(10).updateInterval(20).noSave().noSummon().build("carriage"));
    /** Ships and boats of the drawn world (sea/). They move by the clock, so hardly anything is sent about them. */
    public static final DeferredHolder<net.minecraft.world.entity.EntityType<?>, net.minecraft.world.entity.EntityType<io.github.iixtapout.rebuildrome.sea.ShipEntity>> SHIP =
            ENTITIES.register("ship", () -> net.minecraft.world.entity.EntityType.Builder.<io.github.iixtapout.rebuildrome.sea.ShipEntity>of(
                    io.github.iixtapout.rebuildrome.sea.ShipEntity::new, net.minecraft.world.entity.MobCategory.MISC)
                    .sized(1, 1).clientTrackingRange(20).updateInterval(1200).setShouldReceiveVelocityUpdates(false).noSave().noSummon().build("ship"));
    /** What they carry; for decoration as well. */
    public static final DeferredItem<Item> AMPHORA = ITEMS.registerSimpleItem("amphora", new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> BASKET = ITEMS.registerSimpleItem("basket", new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> BUNDLE = ITEMS.registerSimpleItem("travel_bundle", new Item.Properties().stacksTo(16));

    /** Pitches a marching camp (Feldlager). */
    public static final DeferredItem<io.github.iixtapout.rebuildrome.military.field.CastraKitItem> CASTRA_KIT = ITEMS.register("castra_kit",
            () -> new io.github.iixtapout.rebuildrome.military.field.CastraKitItem(new Item.Properties().stacksTo(4).rarity(Rarity.UNCOMMON)));

    public static final DeferredBlock<RecruitmentBoardBlock> RECRUITMENT_BOARD = BLOCKS.register("recruitment_board",
            () -> new RecruitmentBoardBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0f)
                    .sound(SoundType.WOOD).noOcclusion()));
    public static final DeferredItem<BlockItem> RECRUITMENT_BOARD_ITEM = ITEMS.registerSimpleBlockItem(RECRUITMENT_BOARD,
            new Item.Properties().rarity(Rarity.UNCOMMON));

    /** The surveyor's cross: marks the crossing of the main streets and opens the city plan. */
    public static final DeferredBlock<io.github.iixtapout.rebuildrome.city.GromaBlock> GROMA = BLOCKS.register("groma",
            () -> new io.github.iixtapout.rebuildrome.city.GromaBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.8f).sound(SoundType.WOOD).noOcclusion()));
    public static final DeferredItem<BlockItem> GROMA_ITEM = ITEMS.registerSimpleBlockItem(GROMA, new Item.Properties().rarity(Rarity.UNCOMMON));

    /** Gold leaf on stone: the gold of the Roman buildings, at an eighth of an ingot per block. Also a material for ornaments. */
    public static final DeferredBlock<Block> GILDED_STONE = BLOCKS.registerSimpleBlock("gilded_stone",
            BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).strength(1.5f, 6f).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredItem<BlockItem> GILDED_STONE_ITEM = ITEMS.registerSimpleBlockItem(GILDED_STONE);

    // Marble of our own (tools/marble.py): from calcite or diorite in the furnace, or from the mountains; the white of all Roman buildings.
    private static final BlockBehaviour.Properties MARBLE_STONE = BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(1.2f, 6f).sound(SoundType.STONE).requiresCorrectToolForDrops();
    public static final java.util.List<DeferredItem<BlockItem>> MARBLE = new java.util.ArrayList<>();
    static {
        for (String full : new String[]{"marble", "smooth_marble", "marble_bricks"}) {
            DeferredBlock<Block> block = marble(full, () -> new Block(MARBLE_STONE));
            String shape = full.equals("marble_bricks") ? "marble_brick" : full;
            marble(shape + "_stairs", () -> new net.minecraft.world.level.block.StairBlock(block.get().defaultBlockState(), MARBLE_STONE));
            marble(shape + "_slab", () -> new net.minecraft.world.level.block.SlabBlock(MARBLE_STONE));
        }
        marble("marble_brick_wall", () -> new net.minecraft.world.level.block.WallBlock(BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).strength(1.2f, 6f).sound(SoundType.STONE)
                .requiresCorrectToolForDrops().forceSolidOn()));
        marble("marble_pillar", () -> new net.minecraft.world.level.block.RotatedPillarBlock(MARBLE_STONE));
        marble("chiseled_marble", () -> new Block(MARBLE_STONE));
    }

    private static <B extends Block> DeferredBlock<B> marble(String id, java.util.function.Supplier<B> block) {
        DeferredBlock<B> b = BLOCKS.register(id, block);
        MARBLE.add(ITEMS.registerSimpleBlockItem(b));
        return b;
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.rebuildrome"))
            .icon(() -> DENARIUS.get().getDefaultInstance())
            .displayItems((params, out) -> {
                out.accept(DENARIUS.get());
                out.accept(RECRUITMENT_BOARD_ITEM.get());
                out.accept(GROMA_ITEM.get());
                out.accept(CHRONICLE.get());
                out.accept(GILDED_STONE_ITEM.get());
                MARBLE.forEach(i -> out.accept(i.get()));
                out.accept(AQUILA.get());
                out.accept(CASTRA_KIT.get());
                out.accept(RUDIS.get());
                out.accept(OLD_MAP.get());
                TROPHIES.forEach(i -> out.accept(i.get()));
                io.github.iixtapout.rebuildrome.tomb.Legend.Registry.INSTANCE.all().values().forEach(l -> { var s = l.stack(params.holders()); if (!s.isEmpty()) out.accept(s); });
                out.accept(PILUM.get());
                out.accept(JAVELIN.get());
            })
            .build());

    private RRRegistries() {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ARMOR_MATERIALS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        RRSounds.SOUNDS.register(modBus);
        TABS.register(modBus);
        ATTACHMENTS.register(modBus);
    }
}
