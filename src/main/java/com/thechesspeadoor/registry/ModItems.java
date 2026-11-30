package com.thechesspeadoor.registry;

import com.thechesspeadoor.TheChessPeaDoor;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;

public final class ModItems {
    public static final Item CHESS_MONSTER_SPAWN_EGG = registerEgg("chess_monster_spawn_egg", ModEntities.CHESS_MONSTER);
    public static final Item PAWN_SPAWN_EGG = registerEgg("pawn_spawn_egg", ModEntities.PAWN);
    public static final Item KNIGHT_SPAWN_EGG = registerEgg("knight_spawn_egg", ModEntities.KNIGHT);
    public static final Item ROOK_SPAWN_EGG = registerEgg("rook_spawn_egg", ModEntities.ROOK);
    public static final Item BISHOP_SPAWN_EGG = registerEgg("bishop_spawn_egg", ModEntities.BISHOP);
    public static final Item QUEEN_SPAWN_EGG = registerEgg("queen_spawn_egg", ModEntities.QUEEN);
    public static final Item KING_SPAWN_EGG = registerEgg("king_spawn_egg", ModEntities.KING);

    public static final ResourceKey<CreativeModeTab> TAB_KEY =
            ResourceKey.create(Registries.CREATIVE_MODE_TAB, TheChessPeaDoor.id("main"));

    private ModItems() {}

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
                })
                .build());
    }
}
