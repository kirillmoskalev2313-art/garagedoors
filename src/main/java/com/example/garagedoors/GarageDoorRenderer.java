package com.example.garagedoors;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Нижний блок у петли рисует всю свою створку целиком. */
public class GarageDoorRenderer implements BlockEntityRenderer<GarageDoorEntity> {
    private static final float[] DEFAULT = {0.66F, 0.27F, 0.20F};
    private static final float[] WHITE = {1F, 1F, 1F};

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
        if (!(level.getBlockEntity(o) instanceof GarageDoorEntity data)) return;
        GarageDoorEntity.Part gate = data.part(0), small = data.part(1);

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
                int l = LevelRenderer.getLightColor(level, p);
                BlockState parts = GarageDoors.PARTS.get().defaultBlockState()
                        .setValue(PartsBlock.X, i).setValue(PartsBlock.Y, y);
                pose.pushPose();
                pose.translate(i - x, y, 0);
                draw(parts, PartsBlock.Kind.FRAME, color(gate), pose, buffers, l, overlay);
                drawRust(gate.rust, i, y, false, pose, buffers, l, overlay);
                if (i == 1 && y == 1) {
                    pose.pushPose();
                    pose.translate(smooth(door.bolt(partial)) * 4 / 16F, 0, 0);
                    draw(parts, PartsBlock.Kind.BOLT, WHITE, pose, buffers, l, overlay);
                    pose.popPose();
                    if (gate.lock != null)
                        draw(parts, gate.locked ? PartsBlock.Kind.LOCK_CLOSED : PartsBlock.Kind.LOCK_OPEN,
                                WHITE, pose, buffers, l, overlay);
                }
                if (i >= 2) { // калитка открывается наружу
                    float pivot = (57 - 16 * i) / 16F;
                    pose.translate(pivot, 0, 0);
                    pose.mulPose(Axis.YP.rotationDegrees(-90F * smooth(door.wicket(partial))));
                    pose.translate(-pivot, 0, 0);
                    draw(parts, PartsBlock.Kind.WICKET, color(small), pose, buffers, l, overlay);
                    drawRust(small.rust, i, y, true, pose, buffers, l, overlay);
                    if (i == 2 && y == 1 && small.lock != null)
                        draw(parts, small.locked ? PartsBlock.Kind.WLOCK_CLOSED : PartsBlock.Kind.WLOCK_OPEN,
                                WHITE, pose, buffers, l, overlay);
                }
                pose.popPose();
            }
        }
        pose.popPose();
    }

    /** Ржавчина рисуется поверх листов металла с обеих сторон. */
    private static void drawRust(int stage, int x, int y, boolean wicket, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay) {
        if (stage <= 0 || (wicket && x < 2)) return;
        VertexConsumer v = buffers.getBuffer(RenderType.entityCutout(
                new ResourceLocation(GarageDoors.ID, "textures/block/rust_" + Math.min(stage, 3) + ".png")));
        if (x < 2) {
            sheet(v, pose, 0, 0, 16, 16, light, overlay);
            return;
        }
        int a = x == 2 ? 9 : 0, b = x == 2 ? 16 : 9;
        int y0 = y == 0 ? 2 : 0, y1 = y == 2 ? 9 : 16;
        if (wicket) {
            sheet(v, pose, a, y0, b, y1, light, overlay);
            return;
        }
        if (x == 2) sheet(v, pose, 0, 0, 9, 16, light, overlay);
        else sheet(v, pose, 9, 0, 16, 16, light, overlay);
        if (y0 > 0) sheet(v, pose, a, 0, b, y0, light, overlay);
        if (y1 < 16) sheet(v, pose, a, y1, b, 16, light, overlay);
    }

    private static void sheet(VertexConsumer v, PoseStack pose, int x1, int y1, int x2, int y2,
                              int light, int overlay) {
        float l = x1 / 16F, r = x2 / 16F, b = y1 / 16F, t = y2 / 16F;
        float front = -0.02F / 16F, back = 3.02F / 16F;
        point(v, pose, r, t, front, l, 1 - t, -1, light, overlay);
        point(v, pose, r, b, front, l, 1 - b, -1, light, overlay);
        point(v, pose, l, b, front, r, 1 - b, -1, light, overlay);
        point(v, pose, l, t, front, r, 1 - t, -1, light, overlay);
        point(v, pose, l, t, back, l, 1 - t, 1, light, overlay);
        point(v, pose, l, b, back, l, 1 - b, 1, light, overlay);
        point(v, pose, r, b, back, r, 1 - b, 1, light, overlay);
        point(v, pose, r, t, back, r, 1 - t, 1, light, overlay);
    }

    private static void point(VertexConsumer v, PoseStack pose, float x, float y, float z, float u, float w,
                              int nz, int light, int overlay) {
        v.vertex(pose.last().pose(), x, y, z).color(255, 255, 255, 255).uv(u, w).overlayCoords(overlay)
                .uv2(light).normal(pose.last().normal(), 0, 0, nz).endVertex();
    }

    private static float[] color(GarageDoorEntity.Part p) {
        return p.color < 0 ? DEFAULT : DyeColor.byId(p.color).getTextureDiffuseColors();
    }

    private static float smooth(float t) {
        return t * t * (3 - 2 * t);
    }

    private static void draw(BlockState s, PartsBlock.Kind kind, float[] c, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay) {
        BlockState state = s.setValue(PartsBlock.KIND, kind);
        BlockRenderDispatcher br = Minecraft.getInstance().getBlockRenderer();
        br.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()),
                state, br.getBlockModel(state), c[0], c[1], c[2], light, overlay);
    }

    @Override
    public boolean shouldRenderOffScreen(GarageDoorEntity door) {
        return true;
    }
}
