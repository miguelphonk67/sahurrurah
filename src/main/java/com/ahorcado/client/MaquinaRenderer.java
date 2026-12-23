package com.ahorcado.client;

import com.ahorcado.entity.MaquinaEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public class MaquinaRenderer extends StationRenderer<MaquinaEntity> {
    public MaquinaRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new SimpleModel<>("maquinadeescribir"));
    }
}
