package com.thechesspeadoor.registry;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.item.BishopSwordItem;
import com.thechesspeadoor.item.LabDocumentItem;
import com.thechesspeadoor.item.LabDocuments;
import com.thechesspeadoor.item.QueenTribowItem;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.equipment.ArmorMaterial;
import net.minecraft.world.item.equipment.ArmorType;
import net.minecraft.world.item.equipment.EquipmentAsset;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.level.block.Block;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

public final class ModItems {
    public static final Item CHESS_MONSTER_SPAWN_EGG = registerEgg("chess_monster_spawn_egg", ModEntities.CHESS_MONSTER);
    public static final Item PAWN_SPAWN_EGG = registerEgg("pawn_spawn_egg", ModEntities.PAWN);
    public static final Item KNIGHT_SPAWN_EGG = registerEgg("knight_spawn_egg", ModEntities.KNIGHT);
    public static final Item ROOK_SPAWN_EGG = registerEgg("rook_spawn_egg", ModEntities.ROOK);
    public static final Item BISHOP_SPAWN_EGG = registerEgg("bishop_spawn_egg", ModEntities.BISHOP);
    public static final Item QUEEN_SPAWN_EGG = registerEgg("queen_spawn_egg", ModEntities.QUEEN);
    public static final Item KING_SPAWN_EGG = registerEgg("king_spawn_egg", ModEntities.KING);

    // ---------------------------------------------------------------- v2 gear (ARCHITECTURE.md section 14)

    /** Equipment asset (texture layers) of the knight armour: {@code thechesspeadoor:knight}. */
    public static final ResourceKey<EquipmentAsset> KNIGHT_EQUIPMENT_ASSET =
            ResourceKey.create(EquipmentAssets.ROOT_ID, TheChessPeaDoor.id("knight"));

    /** Between iron and diamond: 3/6/7/3 armour, toughness 1.5, durability factor 28. */
    public static final ArmorMaterial KNIGHT_ARMOR_MATERIAL = new ArmorMaterial(28, defense(3, 6, 7, 3, 11), 14,
            SoundEvents.ARMOR_EQUIP_IRON, 1.5F, 0.0F, ItemTags.REPAIRS_IRON_ARMOR, KNIGHT_EQUIPMENT_ASSET);

    public static final Item KNIGHT_HELMET = register("knight_helmet", Item::new,
            new Item.Properties().humanoidArmor(KNIGHT_ARMOR_MATERIAL, ArmorType.HELMET).rarity(Rarity.RARE));
    public static final Item KNIGHT_CHESTPLATE = register("knight_chestplate", Item::new,
            new Item.Properties().humanoidArmor(KNIGHT_ARMOR_MATERIAL, ArmorType.CHESTPLATE).rarity(Rarity.RARE));
    public static final Item KNIGHT_LEGGINGS = register("knight_leggings", Item::new,
            new Item.Properties().humanoidArmor(KNIGHT_ARMOR_MATERIAL, ArmorType.LEGGINGS).rarity(Rarity.RARE));
    public static final Item KNIGHT_BOOTS = register("knight_boots", Item::new,
            new Item.Properties().humanoidArmor(KNIGHT_ARMOR_MATERIAL, ArmorType.BOOTS).rarity(Rarity.RARE));

    /** Rook's shield: blocks like a shield, 720 durability, +0.5 knockback resistance while held. */
    public static final Item ROOK_SHIELD = register("rook_shield", ShieldItem::new, new Item.Properties()
            .durability(720)
            .repairable(ItemTags.IRON_TOOL_MATERIALS)
            .equippableUnswappable(EquipmentSlot.OFFHAND)
            .rarity(Rarity.RARE)
            .component(DataComponents.BLOCKS_ATTACKS, new BlocksAttacks(0.25F, 1.0F,
                    List.of(new BlocksAttacks.DamageReduction(90.0F, Optional.empty(), 0.0F, 1.0F)),
                    new BlocksAttacks.ItemDamageFunction(3.0F, 1.0F, 1.0F),
                    Optional.of(DamageTypeTags.BYPASSES_SHIELD),
                    Optional.of(SoundEvents.SHIELD_BLOCK),
                    Optional.of(SoundEvents.SHIELD_BREAK)))
            .component(DataComponents.BREAK_SOUND, SoundEvents.SHIELD_BREAK)
            .attributes(ItemAttributeModifiers.builder()
                    .add(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(TheChessPeaDoor.id("rook_shield"), 0.5,
                            AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.HAND)
                    .build()));

    /** Bishop's sword: 8 attack damage (netherite tier + 3), right-click diagonal dash. */
    public static final Item BISHOP_SWORD = register("bishop_sword", BishopSwordItem::new,
            new Item.Properties().sword(ToolMaterial.NETHERITE, 3.0F, -2.4F).rarity(Rarity.EPIC));

    /** King's pickaxe: netherite speed/tier, 3x3 while sneaking ({@code GearEvents}). */
    public static final Item KING_PICKAXE = register("king_pickaxe", Item::new,
            new Item.Properties().pickaxe(ToolMaterial.NETHERITE, 1.0F, -2.8F).fireResistant().rarity(Rarity.EPIC));

    /** Queen's tribow: three arrows in a spread for one. */
    public static final Item QUEEN_TRIBOW = register("queen_tribow", QueenTribowItem::new,
            new Item.Properties().durability(576).enchantable(1).rarity(Rarity.EPIC));

    /** Readable lab document (variants via {@code thechesspeadoor:lab_document}, see {@link LabDocuments}). */
    public static final Item LAB_DOCUMENT = register("lab_document", LabDocumentItem::new,
            new Item.Properties().stacksTo(1));

    // ---------------------------------------------------------------- v3
    public static final Item DIAMOND_ROOK_MINER_SPAWN_EGG = registerEgg("diamond_rook_miner_spawn_egg", ModEntities.DIAMOND_ROOK_MINER);
    public static final Item GOLDEN_KNIGHT_MINER_SPAWN_EGG = registerEgg("golden_knight_miner_spawn_egg", ModEntities.GOLDEN_KNIGHT_MINER);
    public static final Item COPPER_BISHOP_MINER_SPAWN_EGG = registerEgg("copper_bishop_miner_spawn_egg", ModEntities.COPPER_BISHOP_MINER);
    public static final Item DIAMOND_BIRD_SPAWN_EGG = registerEgg("diamond_bird_spawn_egg", ModEntities.DIAMOND_BIRD);
    public static final Item CHESS_SPIDER_SPAWN_EGG = registerEgg("chess_spider_spawn_egg", ModEntities.CHESS_SPIDER);

    // ---------------------------------------------------------------- v4
    public static final Item PAWN_MINER_SPAWN_EGG = registerEgg("pawn_miner_spawn_egg", ModEntities.PAWN_MINER);
    public static final Item GOLDEN_ROOK_SPAWN_EGG = registerEgg("golden_rook_spawn_egg", ModEntities.GOLDEN_ROOK);

    // ---------------------------------------------------------------- v4 Rookite (ARCHITECTURE.md section 30)

    public static final net.minecraft.tags.TagKey<Block> INCORRECT_FOR_ROOKITE_TOOL =
            net.minecraft.tags.TagKey.create(Registries.BLOCK, TheChessPeaDoor.id("incorrect_for_rookite_tool"));
    public static final net.minecraft.tags.TagKey<Item> ROOKITE_TOOL_MATERIALS =
            net.minecraft.tags.TagKey.create(Registries.ITEM, TheChessPeaDoor.id("rookite_tool_materials"));
    public static final net.minecraft.tags.TagKey<Item> REPAIRS_ROOKITE_ARMOR =
            net.minecraft.tags.TagKey.create(Registries.ITEM, TheChessPeaDoor.id("repairs_rookite_armor"));

    /** Better than netherite (2031 / 9 / +4 / 15): durability 2600, speed 10, +5 attack bonus, enchantability 18. */
    public static final ToolMaterial ROOKITE_TOOL_MATERIAL = new ToolMaterial(INCORRECT_FOR_ROOKITE_TOOL, 2600, 10.0F, 5.0F, 18,
            ROOKITE_TOOL_MATERIALS);

    public static final ResourceKey<EquipmentAsset> ROOKITE_EQUIPMENT_ASSET =
            ResourceKey.create(EquipmentAssets.ROOT_ID, TheChessPeaDoor.id("rookite"));

    /** Netherite is 3/6/8/3 (boots/leggings/chest/helmet), toughness 3, knockback resistance 0.1, factor 37. */
    public static final ArmorMaterial ROOKITE_ARMOR_MATERIAL = new ArmorMaterial(42, defense(4, 7, 9, 4, 20), 18,
            SoundEvents.ARMOR_EQUIP_NETHERITE, 4.0F, 0.15F, REPAIRS_ROOKITE_ARMOR, ROOKITE_EQUIPMENT_ASSET);

    public static final Item RAW_ROOKITE = register("raw_rookite", Item::new, new Item.Properties().fireResistant());
    public static final Item ROOKITE_INGOT = register("rookite_ingot", Item::new, new Item.Properties().fireResistant().rarity(Rarity.RARE));
    public static final Item ROOKITE_NUGGET = register("rookite_nugget", Item::new, new Item.Properties().fireResistant());

    /** 9 attack damage (1 + 5 + 3), netherite sword: 8. */
    public static final Item ROOKITE_SWORD = register("rookite_sword", Item::new,
            new Item.Properties().sword(ROOKITE_TOOL_MATERIAL, 3.0F, -2.4F).fireResistant().rarity(Rarity.RARE));
    public static final Item ROOKITE_PICKAXE = register("rookite_pickaxe", Item::new,
            new Item.Properties().pickaxe(ROOKITE_TOOL_MATERIAL, 1.0F, -2.8F).fireResistant().rarity(Rarity.RARE));
    public static final Item ROOKITE_AXE = register("rookite_axe",
            p -> new net.minecraft.world.item.AxeItem(ROOKITE_TOOL_MATERIAL, 5.0F, -3.0F, p),
            new Item.Properties().fireResistant().rarity(Rarity.RARE));
    public static final Item ROOKITE_SHOVEL = register("rookite_shovel",
            p -> new net.minecraft.world.item.ShovelItem(ROOKITE_TOOL_MATERIAL, 1.5F, -3.0F, p),
            new Item.Properties().fireResistant().rarity(Rarity.RARE));
    public static final Item ROOKITE_HOE = register("rookite_hoe",
            p -> new net.minecraft.world.item.HoeItem(ROOKITE_TOOL_MATERIAL, -5.0F, 0.0F, p),
            new Item.Properties().fireResistant().rarity(Rarity.RARE));

    public static final Item ROOKITE_HELMET = register("rookite_helmet", Item::new,
            new Item.Properties().humanoidArmor(ROOKITE_ARMOR_MATERIAL, ArmorType.HELMET).fireResistant().rarity(Rarity.RARE));
    public static final Item ROOKITE_CHESTPLATE = register("rookite_chestplate", Item::new,
            new Item.Properties().humanoidArmor(ROOKITE_ARMOR_MATERIAL, ArmorType.CHESTPLATE).fireResistant().rarity(Rarity.RARE));
    public static final Item ROOKITE_LEGGINGS = register("rookite_leggings", Item::new,
            new Item.Properties().humanoidArmor(ROOKITE_ARMOR_MATERIAL, ArmorType.LEGGINGS).fireResistant().rarity(Rarity.RARE));
    public static final Item ROOKITE_BOOTS = register("rookite_boots", Item::new,
            new Item.Properties().humanoidArmor(ROOKITE_ARMOR_MATERIAL, ArmorType.BOOTS).fireResistant().rarity(Rarity.RARE));

    /** Rookite shield: like the rook shield but 1200 durability, stronger block, fire-resistant. */
    public static final Item ROOKITE_SHIELD = register("rookite_shield", ShieldItem::new, new Item.Properties()
            .durability(1200)
            .repairable(ROOKITE_TOOL_MATERIALS)
            .equippableUnswappable(EquipmentSlot.OFFHAND)
            .fireResistant()
            .rarity(Rarity.RARE)
            .component(DataComponents.BLOCKS_ATTACKS, new BlocksAttacks(0.2F, 0.8F,
                    List.of(new BlocksAttacks.DamageReduction(90.0F, Optional.empty(), 0.0F, 1.0F)),
                    new BlocksAttacks.ItemDamageFunction(3.0F, 1.0F, 1.0F),
                    Optional.of(DamageTypeTags.BYPASSES_SHIELD),
                    Optional.of(SoundEvents.SHIELD_BLOCK),
                    Optional.of(SoundEvents.SHIELD_BREAK)))
            .component(DataComponents.BREAK_SOUND, SoundEvents.SHIELD_BREAK)
            .attributes(ItemAttributeModifiers.builder()
                    .add(Attributes.KNOCKBACK_RESISTANCE, new AttributeModifier(TheChessPeaDoor.id("rookite_shield"), 0.5,
                            AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.HAND)
                    .build()));

    /** The Chess Cannon: fires a cleansing light shot (ARCHITECTURE.md section 24). */
    public static final Item CHESS_CANNON = register("chess_cannon", com.thechesspeadoor.item.ChessCannonItem::new,
            new Item.Properties().durability(256).repairable(ItemTags.IRON_TOOL_MATERIALS).enchantable(1).rarity(Rarity.RARE));

    // ---------------------------------------------------------------- v5
    public static final Item GIANT_CHESS_MONSTER_SPAWN_EGG = registerEgg("giant_chess_monster_spawn_egg", ModEntities.GIANT_CHESS_MONSTER);
    /** Extreme Mode: 2 flint -> knife; scrapes wood chips off logs (12 durability). */
    public static final Item FLINT_KNIFE = register("flint_knife", com.thechesspeadoor.item.FlintKnifeItem::new,
            new Item.Properties().durability(12).repairable(net.minecraft.world.item.Items.FLINT));
    /** Extreme Mode: 4 chips -> 1 oak planks. */
    public static final Item WOOD_CHIPS = register("wood_chips", Item::new, new Item.Properties());

    // ---------------------------------------------------------------- v7 (ARCHITECTURE.md sections 42-47)
    /** Food 2; plants a {@code chess_berry_bush}. */
    public static final Item CHESS_BERRIES = register("chess_berries",
            p -> new net.minecraft.world.item.BlockItem(ModBlocks.CHESS_BERRY_BUSH, p),
            new Item.Properties().food(food(2, 0.1F)).useItemDescriptionPrefix());
    public static final Item RAW_CHECKER_PORK = register("raw_checker_pork", Item::new, new Item.Properties().food(food(3, 0.3F)));
    public static final Item COOKED_CHECKER_PORK = register("cooked_checker_pork", Item::new, new Item.Properties().food(food(8, 0.8F)));
    public static final Item CHECKER_HIDE = register("checker_hide", Item::new, new Item.Properties());
    public static final Item RAW_EBONY_CHICKEN = register("raw_ebony_chicken", Item::new,
            new Item.Properties().food(food(2, 0.3F), net.minecraft.world.item.component.Consumables.CHICKEN));
    public static final Item COOKED_EBONY_CHICKEN = register("cooked_ebony_chicken", Item::new, new Item.Properties().food(food(6, 0.6F)));
    public static final Item EBONY_EGG = register("ebony_egg", Item::new, new Item.Properties().stacksTo(16));
    public static final Item EBONY_OMELETTE = register("ebony_omelette", Item::new,
            new Item.Properties().stacksTo(1).food(food(7, 0.6F)).usingConvertsTo(net.minecraft.world.item.Items.BOWL));
    public static final Item CHESS_BERRY_PIE = register("chess_berry_pie", Item::new, new Item.Properties().food(food(8, 0.3F)));
    public static final Item TRIAN_SHARD = register("trian_shard", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
    /** Drink: Night Vision 2 min + Speed I 1 min, leaves a glass bottle. */
    public static final Item TRIAN_TONIC = register("trian_tonic", Item::new, new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON)
            .component(DataComponents.CONSUMABLE, net.minecraft.world.item.component.Consumables.defaultDrink()
                    .onConsume(new net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect(List.of(
                            new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.NIGHT_VISION, 2400, 0),
                            new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SPEED, 1200, 0))))
                    .build())
            .usingConvertsTo(net.minecraft.world.item.Items.GLASS_BOTTLE));
    /** Points (via the vanilla {@code lodestone_tracker} component) to the nearest chess city / black castle; use toggles. */
    public static final Item TRIAN_COMPASS = register("trian_compass", com.thechesspeadoor.item.TrianCompassItem::new,
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    /** Trophy of a castle raid (the black King's crown). */
    public static final Item BLACK_CROWN = register("black_crown", com.thechesspeadoor.item.BlackCrownItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)
            .fireResistant());

    public static final Item BLACK_SENTINEL_SPAWN_EGG = registerEgg("black_sentinel_spawn_egg", ModEntities.BLACK_SENTINEL);
    public static final Item CHECKER_WRAITH_SPAWN_EGG = registerEgg("checker_wraith_spawn_egg", ModEntities.CHECKER_WRAITH);
    public static final Item TRIAN_HUNTER_SPAWN_EGG = registerEgg("trian_hunter_spawn_egg", ModEntities.TRIAN_HUNTER);
    public static final Item TRIGON_SPAWN_EGG = registerEgg("trigon_spawn_egg", ModEntities.TRIGON);
    public static final Item CHECKER_BOAR_SPAWN_EGG = registerEgg("checker_boar_spawn_egg", ModEntities.CHECKER_BOAR);
    public static final Item EBONY_HEN_SPAWN_EGG = registerEgg("ebony_hen_spawn_egg", ModEntities.EBONY_HEN);
    public static final Item CHESS_CITIZEN_SPAWN_EGG = registerEgg("chess_citizen_spawn_egg", ModEntities.CHESS_CITIZEN);
    public static final Item ROOK_GUARD_SPAWN_EGG = registerEgg("rook_guard_spawn_egg", ModEntities.ROOK_GUARD);
    public static final Item WHITE_PAWN_SPAWN_EGG = registerEgg("white_pawn_spawn_egg", ModEntities.WHITE_PAWN);
    public static final Item WHITE_KNIGHT_SPAWN_EGG = registerEgg("white_knight_spawn_egg", ModEntities.WHITE_KNIGHT);
    public static final Item WHITE_BISHOP_SPAWN_EGG = registerEgg("white_bishop_spawn_egg", ModEntities.WHITE_BISHOP);
    public static final Item WHITE_ROOK_SPAWN_EGG = registerEgg("white_rook_spawn_egg", ModEntities.WHITE_ROOK);
    public static final Item WHITE_QUEEN_SPAWN_EGG = registerEgg("white_queen_spawn_egg", ModEntities.WHITE_QUEEN);
    public static final Item WHITE_KING_SPAWN_EGG = registerEgg("white_king_spawn_egg", ModEntities.WHITE_KING);

    /** v9 §59: marks rooms for army pieces (select the piece in the King menu «Комнаты», then click two corners). */
    public static final Item ROOM_DIVIDER = register("room_divider", com.thechesspeadoor.item.RoomDividerItem::new,
            new Item.Properties().stacksTo(1));

    /** v7 items in creative-tab order (blocks come through {@link ModBlocks#ALL}). */
    public static final List<Item> V7_ITEMS = List.of(CHESS_BERRIES, RAW_CHECKER_PORK, COOKED_CHECKER_PORK, CHECKER_HIDE, RAW_EBONY_CHICKEN,
            COOKED_EBONY_CHICKEN, EBONY_EGG, EBONY_OMELETTE, CHESS_BERRY_PIE, TRIAN_SHARD, TRIAN_TONIC, TRIAN_COMPASS, BLACK_CROWN,
            BLACK_SENTINEL_SPAWN_EGG, CHECKER_WRAITH_SPAWN_EGG, TRIAN_HUNTER_SPAWN_EGG, TRIGON_SPAWN_EGG, CHECKER_BOAR_SPAWN_EGG,
            EBONY_HEN_SPAWN_EGG, CHESS_CITIZEN_SPAWN_EGG, ROOK_GUARD_SPAWN_EGG, WHITE_PAWN_SPAWN_EGG, WHITE_KNIGHT_SPAWN_EGG,
            WHITE_BISHOP_SPAWN_EGG, WHITE_ROOK_SPAWN_EGG, WHITE_QUEEN_SPAWN_EGG, WHITE_KING_SPAWN_EGG);

    private static net.minecraft.world.food.FoodProperties food(int nutrition, float saturation) {
        return new net.minecraft.world.food.FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).build();
    }

    public static final ResourceKey<CreativeModeTab> TAB_KEY =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, TheChessPeaDoor.id("main"));

    private ModItems() {}

    private static Map<ArmorType, Integer> defense(int boots, int leggings, int chest, int helmet, int body) {
        Map<ArmorType, Integer> m = new EnumMap<>(ArmorType.class);
        m.put(ArmorType.BOOTS, boots);
        m.put(ArmorType.LEGGINGS, leggings);
        m.put(ArmorType.CHESTPLATE, chest);
        m.put(ArmorType.HELMET, helmet);
        m.put(ArmorType.BODY, body);
        return m;
    }

    private static Item register(String name, Function<Item.Properties, Item> factory, Item.Properties props) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, TheChessPeaDoor.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(props.setId(key)));
    }

    private static Item registerEgg(String name, EntityType<?> type) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, TheChessPeaDoor.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key,
                new SpawnEggItem(new Item.Properties().setId(key).spawnEgg(type)));
    }

    public static void init() {
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, TAB_KEY, FabricItemGroup.builder()
                .title(Component.translatable("itemGroup.thechesspeadoor.main"))
                .icon(() -> new ItemStack(CHESS_MONSTER_SPAWN_EGG))
                .displayItems((params, output) -> {
                    output.accept(CHESS_MONSTER_SPAWN_EGG);
                    output.accept(PAWN_SPAWN_EGG);
                    output.accept(KNIGHT_SPAWN_EGG);
                    output.accept(ROOK_SPAWN_EGG);
                    output.accept(BISHOP_SPAWN_EGG);
                    output.accept(QUEEN_SPAWN_EGG);
                    output.accept(KING_SPAWN_EGG);
                    output.accept(DIAMOND_ROOK_MINER_SPAWN_EGG);
                    output.accept(GOLDEN_KNIGHT_MINER_SPAWN_EGG);
                    output.accept(COPPER_BISHOP_MINER_SPAWN_EGG);
                    output.accept(DIAMOND_BIRD_SPAWN_EGG);
                    output.accept(CHESS_SPIDER_SPAWN_EGG);
                    output.accept(PAWN_MINER_SPAWN_EGG);
                    output.accept(GOLDEN_ROOK_SPAWN_EGG);
                    output.accept(GIANT_CHESS_MONSTER_SPAWN_EGG);
                    output.accept(FLINT_KNIFE);
                    output.accept(WOOD_CHIPS);
                    output.accept(CHESS_CANNON);
                    output.accept(KNIGHT_HELMET);
                    output.accept(KNIGHT_CHESTPLATE);
                    output.accept(KNIGHT_LEGGINGS);
                    output.accept(KNIGHT_BOOTS);
                    output.accept(ROOK_SHIELD);
                    output.accept(BISHOP_SWORD);
                    output.accept(KING_PICKAXE);
                    output.accept(QUEEN_TRIBOW);
                    output.accept(RAW_ROOKITE);
                    output.accept(ROOKITE_INGOT);
                    output.accept(ROOKITE_NUGGET);
                    output.accept(ROOKITE_SWORD);
                    output.accept(ROOKITE_PICKAXE);
                    output.accept(ROOKITE_AXE);
                    output.accept(ROOKITE_SHOVEL);
                    output.accept(ROOKITE_HOE);
                    output.accept(ROOKITE_HELMET);
                    output.accept(ROOKITE_CHESTPLATE);
                    output.accept(ROOKITE_LEGGINGS);
                    output.accept(ROOKITE_BOOTS);
                    output.accept(ROOKITE_SHIELD);
                    for (Item item : V7_ITEMS) output.accept(item);
                    output.accept(ROOM_DIVIDER);
                    for (ItemStack doc : LabDocuments.all()) output.accept(doc);
                    for (Block b : ModBlocks.ALL) output.accept(b);
                })
                .build());
    }
}
