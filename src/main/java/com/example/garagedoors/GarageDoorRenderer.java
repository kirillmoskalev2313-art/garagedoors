package com.example.garagedoors;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Нижний блок у петли рисует всю свою створку целиком. */
public class GarageDoorRenderer implements BlockEntityRenderer<GarageDoorEntity> {
    @Override
    public void render(GarageDoorEntity door, float partial, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        Level level = door.getLevel();
        BlockState s = door.getBlockState();
        int x = s.getValue(GarageDoorBlock.X);
        if (level == null || s.getValue(GarageDoorBlock.Y) != 0 || (x != 0 && x != 3)) return;

        boolean low = x == 0;
        int first = low ? 0 : 2;
        float hinge = low ? 0 : 1;
        float angle = 90F * smooth(door.leaf(partial));
        BlockPos o = GarageDoorBlock.origin(s, door.getBlockPos());

        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180F - s.getValue(GarageDoorBlock.FACING).toYRot()));
        pose.translate(-0.5, 0, -0.5);
        pose.translate(hinge, 0, 0);
        pose.mulPose(Axis.YP.rotationDegrees(low ? angle : -angle));
        pose.translate(-hinge, 0, 0);

        for (int i = first; i < first + 2; i++) {
            for (int y = 0; y < 3; y++) {
                BlockPos p = GarageDoorBlock.part(s, o, i, y);
                BlockState cell = level.getBlockState(p);
                if (!cell.is(GarageDoors.DOOR.get())) continue;
                int cellLight = LevelRenderer.getLightColor(level, p);
                pose.pushPose();
                pose.translate(i - x, y, 0);
                draw(cell, pose, buffers, cellLight, overlay);
                BlockState extra = cell.setValue(GarageDoorBlock.PANEL, true);
                if (i >= 2) { // калитка
                    float pivot = (57 - 16 * i) / 16F;
                    pose.translate(pivot, 0, 3 / 16F);
                    pose.mulPose(Axis.YP.rotationDegrees(90F * smooth(door.wicket(partial))));
                    pose.translate(-pivot, 0, -3 / 16F);
                    draw(extra, pose, buffers, cellLight, overlay);
                } else if (i == 1 && y == 1) { // засов
                    pose.translate(smooth(door.bolt(partial)) * 4 / 16F, 0, 0);
                    draw(extra, pose, buffers, cellLight, overlay);
                }
                pose.popPose();
            }
        }
        pose.popPose();
    }

    private static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }

    private static void draw(BlockState s, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockRenderDispatcher br = Minecraft.getInstance().getBlockRenderer();
        br.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                s, br.getBlockModel(s), 1F, 1F, 1F, light, overlay);
    }

    @Override
    public boolean shouldRenderOffScreen(GarageDoorEntity door) {
        return true;
    }
}
