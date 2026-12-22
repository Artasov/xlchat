package com.xlchat;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

/** Rounded GUI quad with a one-screen-pixel alpha fringe, batched with other GUI geometry. */
final class MenuPanel {
    private static final int STEPS = 8;
    private static final float[] SIN = new float[STEPS + 1];

    static {
        for (int i = 0; i <= STEPS; i++) SIN[i] = (float) Math.sin(Math.PI * i / (2 * STEPS));
    }

    private MenuPanel() {}

    static void draw(GuiGraphics graphics, float left, float top, float right, float bottom, float radius, float pixel, int color) {
        var matrix = graphics.pose().last().pose();
        var buffer = graphics.bufferSource().getBuffer(RenderType.gui());
        float cx = (left + right) / 2;
        float cy = (top + bottom) / 2;
        float x = right - pixel / 2, y = top + radius;
        float outerX = x + pixel, outerY = y;
        for (int corner = 0; corner < 4; corner++) {
            int sx = corner == 0 || corner == 3 ? 1 : -1;
            int sy = corner < 2 ? 1 : -1;
            float ox = sx > 0 ? right - radius : left + radius;
            float oy = sy > 0 ? bottom - radius : top + radius;
            for (int i = 0; i <= STEPS; i++) {
                int step = corner % 2 == 0 ? i : STEPS - i;
                float dx = sx * SIN[STEPS - step], dy = sy * SIN[step];
                float nx = ox + (radius - pixel / 2) * dx, ny = oy + (radius - pixel / 2) * dy;
                float ex = nx + pixel * dx, ey = ny + pixel * dy;
                vertex(buffer, matrix, cx, cy, color);
                vertex(buffer, matrix, nx, ny, color);
                vertex(buffer, matrix, x, y, color);
                vertex(buffer, matrix, cx, cy, color);
                vertex(buffer, matrix, x, y, color);
                vertex(buffer, matrix, nx, ny, color);
                vertex(buffer, matrix, ex, ey, color & 0xFFFFFF);
                vertex(buffer, matrix, outerX, outerY, color & 0xFFFFFF);
                x = nx;
                y = ny;
                outerX = ex;
                outerY = ey;
            }
        }
    }

    private static void vertex(VertexConsumer buffer, Matrix4f pose, float x, float y, int color) {
        buffer.addVertex(pose, x, y, 0).setColor(color);
    }
}
