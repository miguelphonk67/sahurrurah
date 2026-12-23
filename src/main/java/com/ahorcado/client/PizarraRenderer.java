package com.ahorcado.client;

import com.ahorcado.Board;
import com.ahorcado.entity.PizarraEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * Dibuja el modelo GeckoLib y encima el dibujo como quads sobre la cara frontal del panel
 * (panel del modelo: x -34..34, y 14..54 visibles, frente en z = -1.325 -> hacia delante de la entidad).
 */
public class PizarraRenderer extends StationRenderer<PizarraEntity> {
    private static final float U = 1f / 16f;
    private static final float CELL = 0.5f * U;
    private static final float Z = 1.325f * U + 0.004f;

    public PizarraRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new SimpleModel<>("pizarra"));
    }

    @Override
    public void render(PizarraEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
        super.render(e, yaw, pt, ps, buf, light);

        float y = Mth.rotLerp(pt, e.yRotO, e.getYRot());
        ps.pushPose();
        ps.mulPose(Axis.YP.rotationDegrees(-y));          // x local = derecha del espectador, z local = hacia delante
        Matrix4f m = ps.last().pose();
        VertexConsumer vc = buf.getBuffer(RenderType.debugQuads());
        byte[] px = e.pixels;
        for (int row = 0; row < Board.H; row++) {
            int col = 0;
            while (col < Board.W) {
                byte v = px[row * Board.W + col];
                int end = col;
                while (end < Board.W && px[row * Board.W + end] == v) end++;
                if (v > 0 && v <= Board.PALETTE.length) {
                    int c = Board.PALETTE[v - 1];
                    int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                    float x0 = -34f * U + col * CELL, x1 = -34f * U + end * CELL;
                    float y1 = 54f * U - row * CELL, y0 = y1 - CELL;
                    vc.vertex(m, x0, y0, Z).color(r, g, b, 255).endVertex();
                    vc.vertex(m, x1, y0, Z).color(r, g, b, 255).endVertex();
                    vc.vertex(m, x1, y1, Z).color(r, g, b, 255).endVertex();
                    vc.vertex(m, x0, y1, Z).color(r, g, b, 255).endVertex();
                }
                col = end;
            }
        }
        ps.popPose();
    }
}
