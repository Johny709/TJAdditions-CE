package tj.mui;

import gregtech.api.gui.resources.TextureArea;
import gregtech.api.util.PositionedRect;
import gregtech.api.util.Size;
import net.minecraft.util.ResourceLocation;

public abstract class TextureAreaWrapper extends TextureArea {

    public TextureAreaWrapper(ResourceLocation resourceLocation, double offsetX, double offsetY, double width, double height) {
        super(resourceLocation, offsetX, offsetY, width, height);
    }

    public abstract void drawAtMouse(int x, int y, int width, int height, int mouseX, int mouseY);

    @Override
    public void draw(double x, double y, int width, int height) {
        // use the object's method to draw
        // referring to the object this wrapper is wrapped around
    }

    @Override
    public void drawSubArea(double x, double y, int width, int height, double drawnU, double drawnV, double drawnWidth, double drawnHeight) {
        // use the object's method to draw
        // referring to the object this wrapper is wrapped around
    }

    @Override
    public void drawRotated(int x, int y, Size areaSize, PositionedRect positionedRect, int orientation) {
        // use the object's method to draw
        // referring to the object this wrapper is wrapped around
    }
}
