package com.voidtitan;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

@Mod.EventBusSubscriber(modid = VoidTitanMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(VoidTitanMod.TITAN.get(), Renderer::new);
    }

    static class Renderer extends GeoEntityRenderer<VoidTitanEntity> {
        Renderer(EntityRendererProvider.Context ctx) {
            super(ctx, new DefaultedEntityGeoModel<>(new ResourceLocation(VoidTitanMod.ID, "void_titan")));
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
            withScale(VoidTitanMod.HEIGHT.get() / 5.6F);
            shadowRadius = 6F;
        }

        @Override
        protected float getDeathMaxRotation(VoidTitanEntity entity) {
            return 0F;
        }
    }
}
