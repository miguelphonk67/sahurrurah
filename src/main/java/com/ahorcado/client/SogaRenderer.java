package com.ahorcado.client;

import com.ahorcado.entity.SogaEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public class SogaRenderer extends StationRenderer<SogaEntity> {
    public SogaRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new SimpleModel<>("soga"));
    }

    /** Una soga agarrada "desaparece" (invisible) hasta que se reinicie. */
    @Override
    public void render(SogaEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        if (e.isTaken()) return;
        super.render(e, yaw, pt, ps, buf, light);
    }
}
