package dev.luminancy.deco;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.*;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid=Architecture.ID, value=Dist.CLIENT, bus=Mod.EventBusSubscriber.Bus.MOD)
final class FurnitureClient implements BlockEntityRenderer<FurnitureEntity> {
    private static final ResourceLocation EARTH = ResourceLocation.fromNamespaceAndPath(Architecture.ID, "block/globe_sphere");

    @SubscribeEvent public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> MenuScreens.register(LuminancyDeco.STORAGE.get(), StorageScreen::new));
    }
    @SubscribeEvent public static void models(ModelEvent.RegisterAdditional event) { event.register(EARTH); }
    @SubscribeEvent public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(LuminancyDeco.FURNITURE.get(), context -> new FurnitureClient());
    }

    @Mod.EventBusSubscriber(modid=Architecture.ID, value=Dist.CLIENT)
    static final class Input {
        @SubscribeEvent(priority = EventPriority.HIGHEST)
        public static void use(InputEvent.InteractionKeyMappingTriggered event) {
            var mc = Minecraft.getInstance();
            if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND || mc.player == null
                    || mc.gameMode == null || mc.screen != null || !FloatingCandleItem.gesture(mc.player)) return;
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
        pose.mulPose(Axis.YP.rotationDegrees(-entity.getBlockState().getValue(HorizontalDirectionalBlock.FACING).toYRot()));
        if (piece == Furnishing.GLOBE) {
            pose.mulPose(Axis.YP.rotationDegrees((float)entity.rotation(time)));
            pose.translate(-.5, 0, -.5);
            mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.solid()),
                    null, mc.getModelManager().getModel(EARTH), 1, 1, 1, light, overlay);
        } else {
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
                        pose.translate(x/16, y/16, (bottles ? -4.8 : tall ? .5 : -4.25)/16);
                        scale = (bottles ? 5.9f : tall ? 4.7f : 5.25f) / 16;
                    }
                }
                if (cube && piece != Furnishing.DISPLAY_PEDESTAL) {
                    pose.mulPose(Axis.YP.rotationDegrees(-24));
                    pose.mulPose(Axis.XP.rotationDegrees(12));
                    scale *= .79f;
                }
                pose.scale(scale, scale, scale);
                renderer.renderStatic(copy, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY,
                        pose, buffers, entity.getLevel(), 0);
                pose.popPose();
            }
        }
        pose.popPose();
    }
}
