package tj.rendering;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nonnull;

public final class TJRenderUtil {

    private TJRenderUtil() {}

    public static void drawLineBetweenEntityAndBlock(Entity entity, BlockPos pos) {
        final Tessellator tessellator = Tessellator.getInstance();
        final BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION);
        buffer.pos(entity.posX, entity.posY + 1, entity.posZ).endVertex();
        buffer.pos(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5).endVertex();
        tessellator.draw();
    }

    public static void drawLineBetweenBlocks(@Nonnull BlockPos pos, @Nonnull BlockPos otherPos) {
        final Tessellator tessellator = Tessellator.getInstance();
        final BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION);
        buffer.pos(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5).endVertex();
        buffer.pos(otherPos.getX() + 0.5, otherPos.getY() + 0.5, otherPos.getZ() + 0.5).endVertex();
        tessellator.draw();
    }

    public static void drawBlockLineOverlay(@Nonnull BlockPos pos) {
        final int x = pos.getX();
        final int y = pos.getY();
        final int z = pos.getZ();
        final Tessellator tessellator = Tessellator.getInstance();
        final BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_LINES, DefaultVertexFormats.POSITION);

        buffer.pos(x, y, z).endVertex();
        buffer.pos(x + 1, y, z).endVertex();

        buffer.pos(x + 1, y, z).endVertex();
        buffer.pos(x + 1, y, z + 1).endVertex();

        buffer.pos(x + 1, y, z + 1).endVertex();
        buffer.pos(x, y, z + 1).endVertex();

        buffer.pos(x, y, z + 1).endVertex();
        buffer.pos(x, y, z).endVertex();

        buffer.pos(x, y, z).endVertex();
        buffer.pos(x, y + 1, z).endVertex();

        buffer.pos(x + 1, y, z).endVertex();
        buffer.pos(x + 1, y + 1, z).endVertex();

        buffer.pos(x + 1, y, z + 1).endVertex();
        buffer.pos(x + 1, y + 1, z + 1).endVertex();

        buffer.pos(x, y, z + 1).endVertex();
        buffer.pos(x, y + 1, z + 1).endVertex();

        buffer.pos(x, y + 1, z).endVertex();
        buffer.pos(x + 1, y + 1, z).endVertex();

        buffer.pos(x + 1, y + 1, z).endVertex();
        buffer.pos(x + 1, y + 1, z + 1).endVertex();

        buffer.pos(x + 1, y + 1, z + 1).endVertex();
        buffer.pos(x, y + 1, z + 1).endVertex();

        buffer.pos(x, y + 1, z + 1).endVertex();
        buffer.pos(x, y + 1, z).endVertex();
        tessellator.draw();
    }

    public static void drawCube(int radius, int bottom, int top) {
        final Tessellator tessellator = Tessellator.getInstance();
        final BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION);

        buffer.pos(-radius, bottom, -radius).endVertex();
        buffer.pos(radius + 1, bottom, -radius).endVertex();
        buffer.pos(radius + 1, bottom, radius + 1).endVertex();
        buffer.pos(-radius, bottom, radius + 1).endVertex();

        buffer.pos(-radius, bottom, radius + 1).endVertex();
        buffer.pos(radius + 1, bottom, radius + 1).endVertex();
        buffer.pos(radius + 1, top, radius + 1).endVertex();
        buffer.pos(-radius, top, radius + 1).endVertex();

        buffer.pos(-radius, bottom, radius + 1).endVertex();
        buffer.pos(-radius, top, radius + 1).endVertex();
        buffer.pos(-radius, top, -radius).endVertex();
        buffer.pos(-radius, bottom, -radius).endVertex();

        buffer.pos(-radius, bottom,bottom -radius).endVertex();
        buffer.pos(radius + 1, bottom, -radius).endVertex();
        buffer.pos(radius + 1, top, -radius).endVertex();
        buffer.pos(-radius, top, -radius).endVertex();

        buffer.pos(radius + 1, bottom, radius + 1).endVertex();
        buffer.pos(radius + 1, top, radius + 1).endVertex();
        buffer.pos(radius + 1, top, -radius).endVertex();
        buffer.pos(radius + 1, bottom, -radius).endVertex();

        buffer.pos(-radius, top, -radius).endVertex();
        buffer.pos(radius + 1, top, -radius).endVertex();
        buffer.pos(radius + 1, top, radius + 1).endVertex();
        buffer.pos(-radius, top, radius + 1).endVertex();
        tessellator.draw();
    }
}
