package com.example.garagedoors;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.state.BlockState;

/** Поворачивает каждую часть вокруг петли своей створки. */
public class GarageDoorRenderer implements BlockEntityRenderer<GarageDoorEntity> {
    @Override
    public void render(GarageDoorEntity door, float partial, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        BlockState s = door.getBlockState();
        int x = s.getValue(GarageDoorBlock.X);
        float t = door.progress(partial);
        float angle = 90F * t * t * (3 - 2 * t);
        boolean low = x < 2;
        float hinge = low ? -x : 4 - x;

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180F - s.getValue(GarageDoorBlock.FACING).toYRot()));
        pose.translate(-0.5, 0, -0.5);
        pose.translate(hinge, 0, 0);
        pose.mulPose(Axis.YP.rotationDegrees(low ? angle : -angle));
        pose.translate(-hinge, 0, 0);

        BlockRenderDispatcher br = Minecraft.getInstance().getBlockRenderer();
        br.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                s, br.getBlockModel(s), 1F, 1F, 1F, light, overlay);
        if (x >= 2) {
            float w = door.wicket(partial);
            BlockState panel = s.setValue(GarageDoorBlock.PANEL, true);
            float pivot = (57 - 16 * x) / 16F; // петля калитки
            pose.translate(pivot, 0, 3 / 16F);
            pose.mulPose(Axis.YP.rotationDegrees(90F * w * w * (3 - 2 * w)));
            pose.translate(-pivot, 0, -3 / 16F);
            br.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                    panel, br.getBlockModel(panel), 1F, 1F, 1F, light, overlay);
        }
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(GarageDoorEntity door) {
        return true;
    }
}
