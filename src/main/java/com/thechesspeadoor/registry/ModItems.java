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

    /** The Chess Cannon: fires a cleansing light shot (ARCHITECTURE.md section 24). */
    public static final Item CHESS_CANNON = register("chess_cannon", com.thechesspeadoor.item.ChessCannonItem::new,
            new Item.Properties().durability(256).repairable(ItemTags.IRON_TOOL_MATERIALS).enchantable(1).rarity(Rarity.RARE));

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
                    output.accept(CHESS_CANNON);
                    output.accept(KNIGHT_HELMET);
                    output.accept(KNIGHT_CHESTPLATE);
                    output.accept(KNIGHT_LEGGINGS);
                    output.accept(KNIGHT_BOOTS);
                    output.accept(ROOK_SHIELD);
                    output.accept(BISHOP_SWORD);
                    output.accept(KING_PICKAXE);
                    output.accept(QUEEN_TRIBOW);
                    for (ItemStack doc : LabDocuments.all()) output.accept(doc);
                    for (Block b : ModBlocks.ALL) output.accept(b);
                })
                .build());
    }
}
