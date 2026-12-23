package com.ahorcado.client;

import com.ahorcado.entity.StationEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * GeckoLib solo gira el modelo con el yaw de cuerpo de las entidades VIVAS (para el resto usa 0),
 * por eso la pizarra no rotaba. Aquí se le pasa el yaw real de la entidad.
 */
public abstract class StationRenderer<T extends StationEntity> extends GeoEntityRenderer<T> {
    protected StationRenderer(EntityRendererProvider.Context ctx, GeoModel<T> model) {
        super(ctx, model);
    }

    @Override
    protected void applyRotations(T animatable, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick) {
        super.applyRotations(animatable, poseStack, ageInTicks,
                Mth.rotLerp(partialTick, animatable.yRotO, animatable.getYRot()), partialTick);
    }
}
