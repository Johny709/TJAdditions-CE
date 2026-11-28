package tj.mui;

import gregtech.api.gui.resources.TextureArea;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.RenderItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import tj.TJ;

public class ItemTextureArea extends TextureArea {

    private final ItemStack itemStack;

    public ItemTextureArea(ItemStack itemStack) {
        super(new ResourceLocation(TJ.MODID, ""), 0, 0, 1, 1);
        this.itemStack = itemStack;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void drawSubArea(double x, double y, int width, int height, double drawnU, double drawnV, double drawnWidth, double drawnHeight) {
        if (this.itemStack != null) {
            final int offsetX = width / 2 - 9 + 1;
            final int offsetY = height / 2 - 9 + 1;
            final Minecraft mc = Minecraft.getMinecraft();
            final RenderItem itemRender = mc.getRenderItem();
            RenderHelper.enableGUIStandardItemLighting();
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0f, 240.0f);
            itemRender.renderItemAndEffectIntoGUI(this.itemStack, (int) (offsetX + x), (int) (offsetY + y));
            itemRender.renderItemOverlayIntoGUI(mc.fontRenderer, this.itemStack, (int) (offsetX + x), (int) (offsetY + y), null);
        }
    }
}
