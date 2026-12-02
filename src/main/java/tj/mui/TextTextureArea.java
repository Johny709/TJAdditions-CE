package tj.mui;

import gregtech.api.gui.resources.TextureArea;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import tj.TJ;

public class TextTextureArea extends TextureArea {

    private final String text;

    public TextTextureArea(String text) {
        super(new ResourceLocation(TJ.MODID, ""), 0, 0, 1, 1);
        this.text = text;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void drawSubArea(double x, double y, int width, int height, double drawnU, double drawnV, double drawnWidth, double drawnHeight) {
        if (this.text != null) {
            final int offsetX = Math.max(2, width / 2 - this.text.length() * 3);
            final int offsetY = Math.max(2, height / 2 - 4);
            Minecraft.getMinecraft().fontRenderer.drawString(this.text, (int) (offsetX + x), (int) (offsetY + y), 0xFFFFFF);
        }
    }
}
