package com.thechesspeadoor.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.thechesspeadoor.TheChessPeaDoor;
import com.thechesspeadoor.client.render.ModModelLayers;
import com.thechesspeadoor.client.render.model.BishopModel;
import com.thechesspeadoor.client.render.model.ChessPieceModel;
import com.thechesspeadoor.client.render.model.GarrisonFlagModel;
import com.thechesspeadoor.client.render.model.PieceArmorModel;
import com.thechesspeadoor.client.render.model.KingModel;
import com.thechesspeadoor.client.render.model.KnightModel;
import com.thechesspeadoor.client.render.model.PawnModel;
import com.thechesspeadoor.client.render.model.PoseBlender;
import com.thechesspeadoor.client.render.model.QueenModel;
import com.thechesspeadoor.client.render.model.RookModel;
import com.thechesspeadoor.client.render.state.BishopRenderState;
import com.thechesspeadoor.client.render.state.ChessPieceRenderState;
import com.thechesspeadoor.client.render.state.KingRenderState;
import com.thechesspeadoor.client.render.state.KnightRenderState;
import com.thechesspeadoor.client.render.state.PawnRenderState;
import com.thechesspeadoor.client.render.state.QueenRenderState;
import com.thechesspeadoor.client.render.state.RookRenderState;
import com.thechesspeadoor.entity.army.ArmyOrder;
import com.thechesspeadoor.entity.army.WhitePieceEntity;
import com.thechesspeadoor.entity.piece.PieceAction;
import com.thechesspeadoor.entity.piece.PieceKind;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.equipment.Equippable;

/**
 * v7 white pieces (ARCHITECTURE.md §46): the black pieces' models and animations with ivory-marble + gold textures
 * ({@code textures/entity/white_piece/white_<kind>{,_tamed,_eyes,_glow}.png}). Tamed pieces switch to the
 * {@code _tamed} texture (gold collar / crest). The main-hand item (pickaxe / sword) floats at the piece's right side
 * as if held by an invisible hand: it follows the body's hop/lean, bobs gently and swings with the melee attack.
 *
 * <p>v8 (§53-§57): the off-hand item floats mirrored at the left side; armour worn in the vanilla slots is drawn as
 * plates fitted to the piece ({@link PieceArmorModel}, one texture per kind and material, leather tinted with its dye,
 * enchanted pieces glint); the work actions EAT / BUILD / CRAFT / THROW animate body and both "hands"
 * ({@link ChessPieceModel} poses); pieces on GARRISON duty carry a small white pennant on their back.
 *
 * <p>One class for all six kinds (they share {@link WhitePieceEntity}); {@link #create} builds each.
 */
public class WhitePieceRenderer<S extends ChessPieceRenderState, M extends ChessPieceModel<S>>
        extends MobRenderer<WhitePieceEntity, S, M> {
    private final Supplier<S> stateFactory;
    private final Identifier texture;
    private final Identifier tamedTexture;
    private final Identifier eyesTexture;
    private final Identifier glowTexture;
    /** v9: closed-eye lids drawn over the eyes while asleep ({@code white_<kind>_sleep.png}). */
    private final Identifier sleepTexture;
    /** Item anchor ("hand") relative to the model's upper pivot, in model px, and the item scale. */
    private final float handX;
    private final float handY;
    private final float handZ;
    private final float itemScale;
    private final String kindName;
    private final PieceArmorModel armor;
    private final GarrisonFlagModel flag;
    /** Garrison staff foot in the piece's {@code upper} part space (px). */
    private final float flagX;
    private final float flagY;
    private final float flagZ;
    private final Map<String, Identifier> armorTextures = new HashMap<>();
    private final EntityTrackers<WhitePieceEntity, Tracker> trackers = new EntityTrackers<>();

    public WhitePieceRenderer(EntityRendererProvider.Context context, M model, Supplier<S> stateFactory, float shadow,
                              String kind, float handX, float handY, float handZ, float itemScale,
                              PieceKind pieceKind, ModelLayerLocation armorLayer, float flagX, float flagY, float flagZ) {
        super(context, model, shadow);
        this.stateFactory = stateFactory;
        String base = "textures/entity/white_piece/white_" + kind;
        this.texture = TheChessPeaDoor.id(base + ".png");
        this.tamedTexture = TheChessPeaDoor.id(base + "_tamed.png");
        this.eyesTexture = TheChessPeaDoor.id(base + "_eyes.png");
        this.glowTexture = TheChessPeaDoor.id(base + "_glow.png");
        this.sleepTexture = TheChessPeaDoor.id(base + "_sleep.png");
        this.handX = handX;
        this.handY = handY;
        this.handZ = handZ;
        this.itemScale = itemScale;
        this.kindName = kind;
        this.armor = new PieceArmorModel(context.bakeLayer(armorLayer), pieceKind);
        this.flag = new GarrisonFlagModel(context.bakeLayer(ModModelLayers.GARRISON_FLAG));
        this.flagX = flagX;
        this.flagY = flagY;
        this.flagZ = flagZ;
        this.addLayer(new LivingEntityEmissiveLayer<>(this, s -> this.glowTexture, (s, age) -> s.inlayGlow, model,
                RenderTypes::eyes, false));
        this.addLayer(new LivingEntityEmissiveLayer<>(this, s -> this.eyesTexture, (s, age) -> s.eyeGlow, model,
                RenderTypes::eyes, false));
        this.addLayer(new SleepEyesLayer());
        this.addLayer(new ArmorLayer());
        this.addLayer(new HeldItemLayer());
        this.addLayer(new GarrisonFlagLayer());
    }

    /** The renderer of one white piece kind ("pawn" .. "king"). */
    public static WhitePieceRenderer<?, ?> create(EntityRendererProvider.Context ctx, String kind) {
        return switch (kind) {
            case "pawn" -> new WhitePieceRenderer<>(ctx, new PawnModel(ctx.bakeLayer(ModModelLayers.PAWN)),
                    PawnRenderState::new, 0.35F, kind, -5.0F, -1.0F, -1.0F, 0.7F,
                    PieceKind.PAWN, ModModelLayers.WHITE_ARMOR_PAWN, 1.5F, 3.0F, 3.6F);
            case "knight" -> new WhitePieceRenderer<>(ctx, new KnightModel(ctx.bakeLayer(ModModelLayers.KNIGHT)),
                    KnightRenderState::new, 0.4F, kind, -4.5F, -4.0F, -2.0F, 0.8F,
                    PieceKind.KNIGHT, ModModelLayers.WHITE_ARMOR_KNIGHT, 2.2F, -1.0F, 4.0F);
            case "bishop" -> new WhitePieceRenderer<>(ctx, new BishopModel(ctx.bakeLayer(ModModelLayers.BISHOP)),
                    BishopRenderState::new, 0.5F, kind, -6.0F, -1.0F, -1.5F, 0.9F,
                    PieceKind.BISHOP, ModModelLayers.WHITE_ARMOR_BISHOP, 2.0F, 0.0F, 3.6F);
            case "rook" -> new WhitePieceRenderer<>(ctx, new RookModel(ctx.bakeLayer(ModModelLayers.ROOK)),
                    RookRenderState::new, 0.55F, kind, -6.5F, 9.0F, -1.5F, 1.0F,
                    PieceKind.ROOK, ModModelLayers.WHITE_ARMOR_ROOK, 2.5F, 4.0F, 5.6F);
            case "queen" -> new WhitePieceRenderer<>(ctx, new QueenModel(ctx.bakeLayer(ModModelLayers.QUEEN)),
                    QueenRenderState::new, 0.45F, kind, -5.0F, 3.0F, -1.5F, 0.95F,
                    PieceKind.QUEEN, ModModelLayers.WHITE_ARMOR_QUEEN, 2.0F, 1.0F, 4.6F);
            default -> new WhitePieceRenderer<>(ctx, new KingModel(ctx.bakeLayer(ModModelLayers.KING)),
                    KingRenderState::new, 0.5F, "king", -5.5F, 4.0F, -1.5F, 1.0F,
                    PieceKind.KING, ModModelLayers.WHITE_ARMOR_KING, 2.5F, 1.0F, 5.1F);
        };
    }

    @Override
    public S createRenderState() {
        return this.stateFactory.get();
    }

    @Override
    public Identifier getTextureLocation(S state) {
        return state.tamed ? this.tamedTexture : this.texture;
    }

    @Override
    public void extractRenderState(WhitePieceEntity entity, S state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        PieceAction action = entity.getAction();
        Tracker tr = this.trackers.get(entity, e -> new Tracker(action, entity.tickCount, entity.onGround()));
        if (tr.action != action) {
            tr.previous = tr.action;
            tr.previousTimeAtSwitch = Math.max(0, entity.tickCount - tr.actionStartTick);
            tr.action = action;
            tr.actionStartTick = entity.tickCount;
        }
        if (tr.onGround != entity.onGround()) {
            tr.onGround = entity.onGround();
            if (tr.onGround) {
                tr.landTick = entity.tickCount;
            }
        }
        tr.smooth.frame(state.ageInTicks);
        float actionTime = entity.getActionTicks() + partialTick;
        state.kind = entity.getKind();
        state.action = action;
        state.previousAction = tr.previous;
        state.actionTime = actionTime;
        state.previousActionTime = tr.previousTimeAtSwitch + actionTime;
        state.verticalSpeed = (float) (entity.getY() - entity.yOld);
        double dx = entity.getX() - entity.xOld;
        double dz = entity.getZ() - entity.zOld;
        state.horizontalSpeed = (float) Math.sqrt(dx * dx + dz * dz);
        state.airborne = !entity.onGround();
        state.side = (entity.getId() & 1) == 0 ? 1.0F : -1.0F;
        state.seed = (entity.getId() * 7919) % 1000;
        state.tamed = entity.isTame();
        state.attackTime = entity.getAttackAnim(partialTick);
        this.itemModelResolver.updateForLiving(state.heldItem, entity.getMainHandItem(),
                ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, entity);
        // v8: off-hand item, armour per slot, garrison pennant
        this.itemModelResolver.updateForLiving(state.offhandItem, entity.getOffhandItem(),
                ItemDisplayContext.THIRD_PERSON_LEFT_HAND, entity);
        for (int i = 0; i < 4; i++) {
            ItemStack stack = entity.getItemBySlot(ARMOR_SLOTS[i]);
            String material = armorMaterial(stack, ARMOR_SLOTS[i]);
            if (material == null) {
                state.armorTexture[i] = null;
                continue;
            }
            state.armorTexture[i] = this.armorTextures.computeIfAbsent(material, m ->
                    TheChessPeaDoor.id("textures/entity/white_piece/armor/" + this.kindName + "_" + m + ".png"));
            state.armorColor[i] = material.equals("leather")
                    ? ARGB.opaque(DyedItemColor.getOrDefault(stack, DyedItemColor.LEATHER_COLOR)) : -1;
            state.armorFoil[i] = stack.hasFoil();
        }
        state.garrison = entity.isTame() && entity.getOrder() == ArmyOrder.GARRISON;

        // per-kind extras of the shared piece models
        if (state instanceof PawnRenderState p) {
            p.promoteProgress = action == PieceAction.PROMOTE ? Mth.clamp(actionTime / PawnRenderer.PROMOTE_TICKS, 0.0F, 1.0F) : 0.0F;
        } else if (state instanceof KnightRenderState k) {
            k.ticksSinceLanding = Mth.clamp(entity.tickCount - tr.landTick + partialTick, 0.0F, 100.0F);
        } else if (state instanceof BishopRenderState b) {
            b.watched = 0.0F;
            b.scout = false;
        } else if (state instanceof RookRenderState r) {
            float target = action == PieceAction.DASH ? Mth.clamp(state.horizontalSpeed / 0.7F, 0.0F, 1.0F) : 0.0F;
            r.chargeSpeed = tr.smooth.ease(0, target, 0.3F);
        } else if (state instanceof QueenRenderState q) {
            q.hover = tr.smooth.ease(0, Mth.clamp((state.horizontalSpeed - 0.12F) / 0.3F, 0.0F, 1.0F), 0.08F);
            q.shadow = false;
            q.shadowAlpha = 1.0F;
        } else if (state instanceof KingRenderState k) {
            k.commandProgress = action == PieceAction.COMMAND ? PoseBlender.smooth(actionTime / 10.0F) : 0.0F;
        }
        state.eyeGlow = Mth.clamp(eyeGlow(state, entity.isAggressive()), 0.0F, 1.0F);
        state.inlayGlow = Mth.clamp(inlayGlow(state), 0.0F, 1.0F);
    }

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    /**
     * The armour texture family of a worn item: its {@code equippable} asset id (vanilla materials by name,
     * turtle scute -> "turtle", the mod's rookite / knight sets; any other armour falls back to iron), or null if the
     * stack is not armour for that slot (pumpkins, banners, ...).
     */
    static String armorMaterial(ItemStack stack, EquipmentSlot slot) {
        if (stack.isEmpty()) {
            return null;
        }
        Equippable eq = stack.get(DataComponents.EQUIPPABLE);
        if (eq == null || eq.slot() != slot || eq.assetId().isEmpty()) {
            return null;
        }
        Identifier id = eq.assetId().get().identifier();
        String path = id.getPath();
        if (TheChessPeaDoor.MOD_ID.equals(id.getNamespace())) {
            return path.equals("knight") ? "knight" : path.equals("rookite") ? "rookite" : "iron";
        }
        return switch (path) {
            case "leather", "chainmail", "copper", "iron", "gold", "diamond", "netherite" -> path;
            case "turtle_scute" -> "turtle";
            default -> "iron";
        };
    }

    /** Calm azure eyes; brighter when fighting, flickering when stunned. */
    private static float eyeGlow(ChessPieceRenderState s, boolean aggressive) {
        float age = s.ageInTicks;
        float base = aggressive ? 1.0F : 0.7F + 0.12F * Mth.sin(age * 0.06F + s.seed);
        return switch (s.action) {
            case STUNNED -> PoseBlender.hash((int) (age / 2.0F), s.seed) < 0.5F ? 0.15F : 0.6F;
            case HIDE, CRASHED -> 0.25F;
            case SLEEP -> 0.0F;
            case DASH, LEAP, COMMAND, PROMOTE, WINDUP -> 1.0F;
            // v8 work: content half-closed eyes while munching, keen while hammering / flinging, busy flicker crafting
            case EAT -> 0.45F + 0.2F * Math.max(0.0F, Mth.sin(s.actionTime * 1.3F));
            case BUILD, THROW -> 0.95F;
            case CRAFT -> 0.8F + 0.2F * Mth.sin(age * 0.5F + s.seed);
            default -> base;
        };
    }

    /** Gold inlay glow: wind-up telegraph, the king's command, promotion. */
    private static float inlayGlow(ChessPieceRenderState s) {
        return switch (s.action) {
            case WINDUP -> PoseBlender.smooth(s.actionTime / 6.0F) * (0.75F + 0.25F * Mth.sin(s.ageInTicks * 2.3F));
            case DASH -> 0.55F;
            case LEAP -> 0.35F;
            case COMMAND -> (s instanceof KingRenderState k ? k.commandProgress : 1.0F) * (0.8F + 0.2F * Mth.sin(s.ageInTicks * 0.9F));
            case PROMOTE -> s instanceof PawnRenderState p ? 0.35F + 0.65F * p.promoteProgress : 0.8F;
            // v8: a gold flash on every hammer strike; a soft shimmer while crafting
            case BUILD -> {
                float ph = ChessPieceModel.buildPhase(s.actionTime);
                yield ph > 0.6F && ph < 0.8F ? 0.45F * (1.0F - (ph - 0.6F) / 0.2F) : 0.0F;
            }
            case CRAFT -> 0.12F + 0.12F * Mth.sin(s.ageInTicks * 0.35F);
            default -> 0.0F;
        };
    }

    /**
     * "Arm" pitch of the invisible hand holding an item (radians; negative = raised forward): idle sway, the melee
     * swing (main hand) and the v8 work actions.
     */
    static float armPitch(ChessPieceRenderState s, boolean main) {
        float arm = -0.25F + Mth.sin(s.ageInTicks * 0.07F + s.seed + (main ? 0.0F : 2.1F)) * 0.05F;
        if (main && s.attackTime > 0.0F) {
            arm -= 1.4F * Mth.sin(s.attackTime * Mth.PI);
        }
        float t = s.actionTime;
        float in = PoseBlender.smooth(t / 4.0F);
        float work = switch (s.action) {
            // hammer: raised high (-1.9) .. struck down in front (-0.6); the off hand steadies the block
            case BUILD -> main ? -1.25F + 0.65F * ChessPieceModel.hammer(ChessPieceModel.buildPhase(t)) : -0.75F;
            // fiddling at the table, hands alternating
            case CRAFT -> -0.8F + Mth.sin(t * 0.9F + (main ? 0.0F : Mth.PI)) * 0.35F;
            // wound back (+0.9) .. flung through (-1.6)
            case THROW -> main ? -0.35F - 1.25F * ChessPieceModel.fling(ChessPieceModel.throwPhase(t)) : -0.1F;
            // tools lowered while it eats
            case EAT -> 0.05F;
            default -> Float.NaN;
        };
        return Float.isNaN(work) ? arm : Mth.lerp(in, arm, work);
    }

    /** The held pickaxe / sword at the piece's right side, the off-hand item mirrored at its left side. */
    private final class HeldItemLayer extends RenderLayer<S, M> {
        HeldItemLayer() {
            super(WhitePieceRenderer.this);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
            if (!state.heldItem.isEmpty()) {
                this.hand(poseStack, collector, light, state, true);
            }
            if (!state.offhandItem.isEmpty()) {
                this.hand(poseStack, collector, light, state, false);
            }
        }

        private void hand(PoseStack poseStack, SubmitNodeCollector collector, int light, S state, boolean main) {
            WhitePieceRenderer<S, M> r = WhitePieceRenderer.this;
            float side = main ? 1.0F : -1.0F;
            poseStack.pushPose();
            r.getModel().translateToUpper(poseStack);
            float bob = Mth.sin(state.ageInTicks * 0.09F + state.seed + (main ? 0.0F : 1.7F)) * 0.4F;
            poseStack.translate(side * r.handX / 16.0F, (r.handY + bob) / 16.0F, r.handZ / 16.0F);
            poseStack.scale(r.itemScale, r.itemScale, r.itemScale);
            // an invisible 10 px "arm" from a virtual shoulder: the vanilla third-person hand transform below
            // expects the pose at the shoulder; the melee swing / work actions rotate the arm
            poseStack.translate(0.0F, -10.0F / 16.0F, 0.0F);
            poseStack.mulPose(Axis.XP.rotation(armPitch(state, main)));
            poseStack.mulPose(Axis.ZP.rotation(0.12F * side));
            poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            poseStack.translate(side / 16.0F, 0.125F, -0.625F);
            (main ? state.heldItem : state.offhandItem)
                    .submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poseStack.popPose();
        }
    }

    /** v9 SLEEP: ivory lids with a dark lash line painted over the (switched off) eyes. */
    private final class SleepEyesLayer extends RenderLayer<S, M> {
        SleepEyesLayer() {
            super(WhitePieceRenderer.this);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
            if (state.action == PieceAction.SLEEP) {
                coloredCutoutModelCopyLayerRender(this.getParentModel(), WhitePieceRenderer.this.sleepTexture, poseStack,
                        collector, light, state, -1, 1);
            }
        }
    }

    /** Armour plates per slot, fitted to the piece part they ride on. */
    private final class ArmorLayer extends RenderLayer<S, M> {
        ArmorLayer() {
            super(WhitePieceRenderer.this);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
            if (state.isInvisible) {
                return;
            }
            WhitePieceRenderer<S, M> r = WhitePieceRenderer.this;
            for (int i = 0; i < 4; i++) {
                Identifier tex = state.armorTexture[i];
                if (tex == null) {
                    continue;
                }
                poseStack.pushPose();
                r.getModel().translateTo(poseStack, r.armor.attachOf(i));
                collector.order(1).submitModelPart(r.armor.slot(i), poseStack, RenderTypes.armorCutoutNoCull(tex),
                        light, OverlayTexture.NO_OVERLAY, null, false, state.armorFoil[i], state.armorColor[i], null,
                        state.outlineColor);
                poseStack.popPose();
            }
        }
    }

    /** GARRISON: a small white pennant on a gilt staff on the piece's back, swaying in the wind. */
    private final class GarrisonFlagLayer extends RenderLayer<S, M> {
        private final Identifier texture = TheChessPeaDoor.id("textures/entity/white_piece/garrison_flag.png");

        GarrisonFlagLayer() {
            super(WhitePieceRenderer.this);
        }

        @Override
        public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
            if (!state.garrison || state.isInvisible) {
                return;
            }
            WhitePieceRenderer<S, M> r = WhitePieceRenderer.this;
            poseStack.pushPose();
            r.getModel().translateTo(poseStack, PieceArmorModel.UPPER);
            poseStack.translate(r.flagX / 16.0F, r.flagY / 16.0F, r.flagZ / 16.0F);
            // the staff leans back a little and rocks with the piece
            poseStack.mulPose(Axis.XP.rotation(0.12F + Mth.sin(state.ageInTicks * 0.05F + state.seed) * 0.03F));
            collector.order(1).submitModelPart(r.flag.pole(), poseStack, RenderTypes.entityCutoutNoCull(this.texture),
                    light, OverlayTexture.NO_OVERLAY, null, -1, null);
            poseStack.translate(0.5F / 16.0F, -GarrisonFlagModel.FLAG_TOP / 16.0F, 0.0F);
            float wind = Mth.sin(state.ageInTicks * 0.13F + state.seed) * 0.3F
                    + Mth.sin(state.ageInTicks * 0.31F + state.seed * 0.7F) * 0.1F;
            poseStack.mulPose(Axis.YP.rotation(-0.5F - wind - Math.min(0.6F, state.horizontalSpeed * 2.5F)));
            collector.order(1).submitModelPart(r.flag.flag(), poseStack, RenderTypes.entityCutoutNoCull(this.texture),
                    light, OverlayTexture.NO_OVERLAY, null, -1, null);
            poseStack.popPose();
        }
    }

    private static final class Tracker {
        PieceAction action;
        PieceAction previous;
        int actionStartTick;
        int previousTimeAtSwitch;
        boolean onGround;
        int landTick = -1000;
        final Smoother smooth = new Smoother(1);

        Tracker(PieceAction action, int tick, boolean onGround) {
            this.action = action;
            this.previous = action;
            this.actionStartTick = tick;
            this.onGround = onGround;
        }
    }
}
