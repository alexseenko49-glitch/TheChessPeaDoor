package com.thechesspeadoor.extreme;

import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.entity.ChessMonsterEntity;
import com.thechesspeadoor.entity.boss.GiantChessMonsterEntity;
import com.thechesspeadoor.item.FlintKnifeItem;
import com.thechesspeadoor.network.ModPayloads;
import com.thechesspeadoor.registry.ModBlocks;
import com.thechesspeadoor.registry.ModItems;
import com.thechesspeadoor.story.NightDirector;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;


/**
 * v5 Extreme Mode mechanics that need no mixin (ARCHITECTURE.md section 37): log/gravel/ore drops (loot event), flint
 * knife breaking, hostile mob buffs (spawn/load hook), the Chess Monster's speed, player max health 14, daytime
 * sightings, the no-skip sleep message and the join title. Mixins: durability ×0.33 ({@code ItemStackMixin}), break
 * speed ×0.6 + hunger ×2 ({@code PlayerMixin}), no slow regeneration ({@code FoodDataMixin}), no night skip
 * ({@code SleepStatusMixin}).
 */
public final class ExtremeEvents {
    public static final TagKey<Block> CRUMBLING_ORES = TagKey.create(Registries.BLOCK, TheChessPeaDoor.id("extreme_crumbling_ores"));
    private static final Identifier HEALTH_ID = TheChessPeaDoor.id("extreme_max_health");
    private static final Identifier MOB_HEALTH_ID = TheChessPeaDoor.id("extreme_mob_health");
    private static final Identifier MOB_DAMAGE_ID = TheChessPeaDoor.id("extreme_mob_damage");
    private static final Identifier MONSTER_SPEED_ID = TheChessPeaDoor.id("extreme_monster_speed");

    private ExtremeEvents() {}

    public static void init() {
        LootTableEvents.MODIFY_DROPS.register((table, ctx, drops) -> {
            BlockState state = ctx.getOptionalParameter(LootContextParams.BLOCK_STATE);
            if (state == null) return;
            ItemStack tool = ctx.getOptionalParameter(LootContextParams.TOOL);
            if (tool == null) tool = ItemStack.EMPTY;
            ServerLevel level = ctx.getLevel();
            boolean extreme = ExtremeMode.isOn(level);
            if (state.is(BlockTags.LOGS)) {
                if (tool.is(ModItems.FLINT_KNIFE)) {
                    drops.clear();
                    ItemStack chips = FlintKnifeItem.rollChips(level.getRandom());
                    if (!chips.isEmpty()) drops.add(chips);
                } else if (extreme && !tool.is(ItemTags.AXES)) {
                    drops.clear(); // no wood by hand
                }
                return;
            }
            if (!extreme) return;
            boolean silk = hasSilkTouch(tool);
            if ((state.is(Blocks.GRAVEL) || state.is(ModBlocks.ROOK_GRAVEL)) && !silk) {
                drops.clear();
                drops.add(new ItemStack(Items.FLINT));
                return;
            }
            if (state.is(CRUMBLING_ORES) && !silk && ctx.getOptionalParameter(LootContextParams.THIS_ENTITY) instanceof ServerPlayer p
                    && level.getRandom().nextFloat() < ExtremeMode.ORE_CRUMBLE_CHANCE) {
                drops.clear();
                Vec3 o = ctx.getOptionalParameter(LootContextParams.ORIGIN);
                if (o != null) level.sendParticles(ParticleTypes.ASH, o.x, o.y, o.z, 20, 0.3, 0.3, 0.3, 0.02);
                p.displayClientMessage(Component.translatable("message.thechesspeadoor.extreme.crumble").withStyle(ChatFormatting.GRAY), true);
            }
        });
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, be) -> {
            if (!(level instanceof ServerLevel) || !state.is(BlockTags.LOGS)) return;
            ItemStack main = player.getMainHandItem();
            if (main.is(ModItems.FLINT_KNIFE)) main.hurtAndBreak(1, player, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        });
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (!ExtremeMode.isOn(level)) return;
            if (entity instanceof ChessMonsterEntity m) {
                buffMonster(m);
            } else if (entity instanceof Mob mob && entity instanceof Enemy && !(entity instanceof GiantChessMonsterEntity)) {
                buffMob(mob);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(ExtremeEvents::tick);
        ServerPlayConnectionEvents.JOIN.register((handler, sender, srv) -> {
            boolean on = ExtremeMode.isOn(srv);
            ServerPlayNetworking.send(handler.player, new ModPayloads.ExtremeTitle(on));
            updateHealth(handler.player, on);
        });
        GameRuleEvents.changeCallback(ExtremeMode.RULE).register((value, srv) -> {
            for (ServerPlayer p : srv.getPlayerList().getPlayers()) {
                ServerPlayNetworking.send(p, new ModPayloads.ExtremeTitle(value));
                updateHealth(p, value);
            }
        });
        EntitySleepEvents.START_SLEEPING.register((entity, pos) -> {
            if (entity instanceof ServerPlayer p && ExtremeMode.isOn(p.level())) {
                p.displayClientMessage(Component.translatable("message.thechesspeadoor.extreme.no_sleep")
                        .withStyle(ChatFormatting.DARK_RED), true);
            }
        });
    }

    private static boolean hasSilkTouch(ItemStack tool) {
        for (Holder<Enchantment> h : tool.getEnchantments().keySet()) {
            if (h.is(Enchantments.SILK_TOUCH)) return true;
        }
        return false;
    }

    private static void tick(MinecraftServer srv) {
        int t = srv.getTickCount();
        if (t % 40 != 3) return;
        boolean on = ExtremeMode.isOn(srv);
        ServerLevel ow = srv.overworld();
        for (ServerPlayer p : srv.getPlayerList().getPlayers()) {
            updateHealth(p, on);
            // the monster also stalks in daytime sometimes: a single sighting (~ every 30 min of daylight per player)
            if (on && !NightDirector.isNight(ow) && p.level() == ow && !p.isCreative() && !p.isSpectator()
                    && NightDirector.getEvent(p.getUUID()) == null && ow.getRandom().nextInt(45) == 0
                    && com.thechesspeadoor.config.ModConfig.get().nightEventsEnabled) {
                NightDirector.startDaySighting(p);
            }
        }
    }

    /** Max health 14 while Extreme Mode is on (transient modifier, re-applied every 2 s). */
    public static void updateHealth(ServerPlayer p, boolean on) {
        AttributeInstance a = p.getAttribute(Attributes.MAX_HEALTH);
        if (a == null) return;
        boolean has = a.getModifier(HEALTH_ID) != null;
        if (on && !has) {
            a.addTransientModifier(new AttributeModifier(HEALTH_ID, ExtremeMode.MAX_HEALTH - 20.0, AttributeModifier.Operation.ADD_VALUE));
            if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        } else if (!on && has) {
            a.removeModifier(HEALTH_ID);
        }
    }

    /** Hostile mobs: +100 % health, +50 % damage (once per mob, saved with it). */
    public static void buffMob(Mob mob) {
        AttributeInstance hp = mob.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null && hp.getModifier(MOB_HEALTH_ID) == null) {
            hp.addPermanentModifier(new AttributeModifier(MOB_HEALTH_ID, 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            mob.setHealth(mob.getMaxHealth());
        }
        AttributeInstance dmg = mob.getAttribute(Attributes.ATTACK_DAMAGE);
        if (dmg != null && dmg.getModifier(MOB_DAMAGE_ID) == null) {
            dmg.addPermanentModifier(new AttributeModifier(MOB_DAMAGE_ID, 0.5, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    /** The Chess Monster is 25 % faster in Extreme Mode. */
    public static void buffMonster(ChessMonsterEntity m) {
        if (!ExtremeMode.isOn(m.level())) return;
        AttributeInstance sp = m.getAttribute(Attributes.MOVEMENT_SPEED);
        if (sp != null && sp.getModifier(MONSTER_SPEED_ID) == null) {
            sp.addPermanentModifier(new AttributeModifier(MONSTER_SPEED_ID, ExtremeMode.MONSTER_SPEED_FACTOR - 1.0,
                    AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }
}
