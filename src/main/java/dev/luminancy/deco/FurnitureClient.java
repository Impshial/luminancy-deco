package dev.luminancy.deco;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.luminancy.SoulVessel;
import dev.luminancy.client.SoulVesselRenderer;
import java.util.EnumMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid=Architecture.ID, value=Dist.CLIENT, bus=Mod.EventBusSubscriber.Bus.MOD)
final class FurnitureClient implements BlockEntityRenderer<FurnitureEntity> {
    private static final ResourceLocation EARTH = ResourceLocation.fromNamespaceAndPath(Architecture.ID, "block/globe_sphere");

    // The 3px cube sweeps at most 3*sqrt(2) pixels across a 4.5px slot.
    private static final AABB BINDER = AABB.ofSize(Vec3.ZERO, 3.0/16, 3.0/16, 3.0/16);

    private static void renderRack(FurnitureEntity entity, double time, PoseStack pose,
                                   MultiBufferSource buffers, int light, int overlay) {
        var rack = Furnishing.SOUL_VESSEL_RACK;
        boolean preview = Screen.hasShiftDown();
        for (int slot = 0; slot < rack.slots(); slot++) {
            var stack = entity.items.getItem(slot);
            if (stack.isEmpty()) continue;
            double x = (slot % rack.columns - 1) * 4.5;
            double y = rack.shelfY(slot / rack.columns) + 3 + .3 * Math.sin(time * .06 + slot * 2.4);
            pose.pushPose();
            pose.translate(x/16, y/16, -4.375/16);
            // The shared renderer already spins the creature during Shift previews.
            if (!preview || !SoulVessel.isOccupied(stack)) {
                pose.mulPose(Axis.YP.rotationDegrees((float)((time % 160) * 2.25 + slot * 37)));
            }
            SoulVesselRenderer.render(stack, BINDER, pose, buffers, light, overlay);
            pose.popPose();
        }
    }

    private static final EnumMap<Furnishing, ResourceLocation[]> DOORS = new EnumMap<>(Furnishing.class);
    static {
        for (var piece : Furnishing.values()) if (piece.hasDoors()) {
            DOORS.put(piece, new ResourceLocation[]{
                    ResourceLocation.fromNamespaceAndPath(Architecture.ID, "block/"+piece.doorModel(true)),
                    ResourceLocation.fromNamespaceAndPath(Architecture.ID, "block/"+piece.doorModel(false))});
        }
    }
    private static final ResourceLocation FLAME = ResourceLocation.parse("minecraft:textures/particle/flame.png");

    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> MenuScreens.register(LuminancyDeco.STORAGE.get(), StorageScreen::new));
    }
    @SubscribeEvent public static void models(ModelEvent.RegisterAdditional event) {
        event.register(EARTH);
        for (var pair : DOORS.values()) for (var door : pair) event.register(door);
    }
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(LuminancyDeco.FURNITURE.get(), context -> new FurnitureClient());
    }

    @Mod.EventBusSubscriber(modid=Architecture.ID, value=Dist.CLIENT)
    static final class Input {
        // Candles in 0.3.0 saves have no block entity. Create their renderer on chunk receipt.
        @SubscribeEvent public static void load(ChunkEvent.Load event) {
            if (!event.getLevel().isClientSide() || !(event.getChunk() instanceof LevelChunk chunk)) return;
            chunk.findBlocks(s -> s.getBlock() instanceof FurnitureBlock b && b.piece.candle(),
                    (pos, state) -> chunk.getBlockEntity(pos.immutable(),
                            LevelChunk.EntityCreationType.IMMEDIATE));
        }

        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public static void use(InputEvent.InteractionKeyMappingTriggered event) {
            var mc = Minecraft.getInstance();
            if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND || mc.player == null
                    || mc.gameMode == null || mc.screen != null || !FloatingCandleItem.gesture(mc.player)) return;
            if (mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit
                    && mc.level.getBlockState(hit.getBlockPos()).getBlock() instanceof FurnitureBlock block
                    && block.piece.storage()) return;
            // Suppress both vanilla hand passes. This single vanilla packet also sends the current look.
            event.setCanceled(true);
            event.setSwingHand(false);
            mc.gameMode.useItem(mc.player, InteractionHand.OFF_HAND);
        }
    }

    @Override public void render(FurnitureEntity entity, float partial, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay) {
        var mc = Minecraft.getInstance();
        var piece = entity.piece;
        double time = entity.getLevel().getGameTime() + (double)partial;
        pose.pushPose();
        pose.translate(.5, 0, .5);
        float yaw = entity.getBlockState().getValue(HorizontalDirectionalBlock.FACING).toYRot();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        if (piece.candle()) {
            double phase = time + (entity.getBlockPos().asLong() % 251);
            if (piece == Furnishing.FLOATING_CANDLE) {
                pose.translate(0, (4 + 1.25*Math.sin(phase*.047))/16, 0);
                pose.pushPose();
                pose.translate(-.5, 0, -.5);
                var blocks = mc.getBlockRenderer();
                // The pose already supplies the block's facing.
                var body = blocks.getBlockModel(entity.getBlockState().getBlock().defaultBlockState());
                blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.solid()),
                        null, body, 1, 1, 1, light, overlay);
                pose.popPose();
            }
            var flame = buffers.getBuffer(RenderType.entityTranslucentEmissive(FLAME));
            for (var wick : piece.wicks()) {
                double t = phase + wick.x()*3;
                pose.pushPose();
                pose.translate((wick.x()-8)/16, wick.y()/16, 0);
                pose.mulPose(Axis.YP.rotationDegrees(yaw));
                pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
                float sway = (float)(.009*Math.sin(t*.48) + .004*Math.sin(t*1.31));
                float height = (float)(.174 + .015*Math.sin(t*.81) + .009*Math.sin(t*1.37));
                float width = .074f + (.174f-height)*.35f;
                tip(flame, pose.last(), -width, -.026f, 0, 1);
                tip(flame, pose.last(), width, -.026f, 1, 1);
                tip(flame, pose.last(), width+sway, height, 1, 0);
                tip(flame, pose.last(), -width+sway, height, 0, 0);
                pose.popPose();
            }
        } else if (piece == Furnishing.SOUL_VESSEL_RACK) {
            renderRack(entity, time, pose, buffers, light, overlay);
        } else if (piece == Furnishing.GLOBE) {
            pose.mulPose(Axis.YP.rotationDegrees((float)entity.rotation(time)));
            pose.translate(-.5, 0, -.5);
            mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.solid()),
                    null, mc.getModelManager().getModel(EARTH), 1, 1, 1, light, overlay);
        } else {
            if (piece.hasDoors()) {
                double progress = entity.doorPosition(time);
                float angle = (float)(88 * progress * progress * (3 - 2*progress));
                double z = piece.doorFront() / 16.0;
                var pair = DOORS.get(piece);
                for (int side=0; side<2; side++) {
                    double x = (side == 0 ? 1 : 15) / 16.0;
                    pose.pushPose();
                    pose.translate(x-.5, 0, z-.5);
                    pose.mulPose(Axis.YP.rotationDegrees(side == 0 ? -angle : angle));
                    pose.translate(-x, 0, -z);
                    mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.cutout()),
                            null, mc.getModelManager().getModel(pair[side]), 1, 1, 1, light, overlay);
                    pose.popPose();
                }
            }
            for (int slot = 0; slot < piece.slots(); slot++) {
                var stack = entity.items.getItem(slot);
                if (stack.isEmpty()) continue;
                var copy = stack.copyWithCount(1);
                var renderer = mc.getItemRenderer();
                boolean cube = renderer.getModel(copy, entity.getLevel(), null, 0).isGui3d();
                pose.pushPose();
                float scale;
                switch (piece) {
                    case TABLETOP_WAND_DISPLAY, WALL_WAND_DISPLAY -> {
                        boolean wall = piece.wall();
                        pose.translate(0, (wall ? 8.5 : 4.25)/16, wall ? -4.75/16 : 0);
                        pose.mulPose(Axis.ZP.rotationDegrees(-45));
                        scale = .68f;
                    }
                    case DISPLAY_PEDESTAL -> {
                        pose.translate(0, 1.36 + .045 * Math.sin(time * .09), 0);
                        pose.mulPose(Axis.YP.rotationDegrees((float)(time * 2 % 360)));
                        scale = cube ? .42f : .55f;
                    }
                    case SMALL_INGREDIENT_JAR, MEDIUM_INGREDIENT_JAR, LARGE_INGREDIENT_JAR -> {
                        pose.translate(0, piece.jarWidth()/32.0, 0);
                        scale = (piece.jarWidth()-1.5f)/16;
                    }
                    default -> {
                        boolean bottles = piece == Furnishing.POTION_WALL_SHELF;
                        boolean tall = piece == Furnishing.STANDING_APOTHECARY;
                        double x = (slot % piece.columns - (piece.columns-1)*.5) * (bottles ? 4.8 : 6.75);
                        double y = piece.shelfY(slot / piece.columns) + (bottles ? 3 : tall ? 2.45 : 2.85);
                        pose.translate(x/16, y/16, (bottles ? -4.8 : tall ? 0 : -4.45)/16);
                        scale = (bottles ? 5.9f : tall ? 4.7f : 4.8f) / 16;
                    }
                }
                if (piece.storage() && piece != Furnishing.POTION_WALL_SHELF) {
                    pose.mulPose(Axis.YP.rotationDegrees((float)((time * 1.25 + slot * 45) % 360)));
                    // A rotating cube needs room for its diagonal between the door and back panel.
                    if (cube) scale *= .70f;
                }
                pose.scale(scale, scale, scale);
                renderer.renderStatic(copy, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY,
                        pose, buffers, entity.getLevel(), 0);
                pose.popPose();
            }
        }
        pose.popPose();
    }

    private static void tip(VertexConsumer out, PoseStack.Pose pose, float x, float y, float u, float v) {
        out.vertex(pose.pose(), x, y, 0).color(255,255,255,255).uv(u,v)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.normal(), 0, 0, 1).endVertex();
    }
}
