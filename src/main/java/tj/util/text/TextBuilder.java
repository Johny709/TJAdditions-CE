package tj.util.text;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.common.FMLCommonHandler;
import tj.network.NetworkUtils;

import java.util.ArrayList;
import java.util.List;

public final class TextBuilder {

    private final Int2ObjectMap<List<TextBuilder.TooltipComponent>> lines = new Int2ObjectOpenHashMap<>();
    private int index;

    public TextBuilder() {
        this.lines.put(this.index, new ArrayList<>());
    }

    public TextBuilder add(TextBuilder.TooltipComponent tooltipComponent) {
        this.lines.get(this.index).add(tooltipComponent);
        return this;
    }

    public TextBuilder addLine(TextBuilder.TooltipComponent tooltipComponent) {
        this.lines.computeIfAbsent(this.index++, k -> new ArrayList<>())
                .add(tooltipComponent);
        return this;
    }

    public void writeToBuffer(PacketBuffer buffer) {
        buffer.writeInt(this.lines.size());
        for (Int2ObjectMap.Entry<List<TextBuilder.TooltipComponent>> entry : this.lines.int2ObjectEntrySet()) {
            buffer.writeInt(entry.getIntKey());
            buffer.writeInt(entry.getValue().size());
            for (TextBuilder.TooltipComponent tooltipComponent : entry.getValue())
                tooltipComponent.writeToBuffer(buffer);
        }
    }

    public static TextBuilder readFromBuffer(PacketBuffer buffer) {
        final TextBuilder builder = new TextBuilder();
        final int size = buffer.readInt();
        for (int i = 0; i < size; i++) {
            final int key = buffer.readInt();
            final int size1 = buffer.readInt();
            final List<TextBuilder.TooltipComponent> tooltipComponents = new ArrayList<>(size1);
            for (int j = 0; j < size1; j++) {
                tooltipComponents.add(TextBuilder.TooltipComponent.readFromBuffer(buffer));
            }
            builder.lines.put(key, tooltipComponents);
        }
        return builder;
    }

    public List<String> build() {
        final boolean isClient = FMLCommonHandler.instance().getSide().isClient();
        final List<String> textList = new ArrayList<>();
        for (Int2ObjectMap.Entry<List<TextBuilder.TooltipComponent>> entry : this.lines.int2ObjectEntrySet()) {
            final StringBuilder line = new StringBuilder();
            for (TextBuilder.TooltipComponent tooltipComponent : entry.getValue()) {
                line.append(tooltipComponent.color)
                        .append(isClient && tooltipComponent.lang ? net.minecraft.client.resources.I18n.format(tooltipComponent.text, tooltipComponent.args) :
                                tooltipComponent.text)
                        .append(tooltipComponent.sep);
            }
            textList.add(line.toString());
        }
        return textList;
    }

    public static class TooltipComponent {

        private final String text;
        private final Object[] args;
        private final boolean lang;
        private String color = "";
        private String sep = " ";

        TooltipComponent(boolean lang, String text, Object... args) {
            this.lang = lang;
            this.text = text;
            this.args = args;
        }

        public TextBuilder.TooltipComponent setTextColor(String color) {
            this.color = color;
            return this;
        }

        public TextBuilder.TooltipComponent setSep(String sep) {
            this.sep = sep;
            return this;
        }

        public void writeToBuffer(PacketBuffer buffer) {
            buffer.writeBoolean(this.lang);
            buffer.writeString(this.text);
            buffer.writeString(this.color);
            buffer.writeString(this.sep);
            buffer.writeInt(this.args.length);
            for (Object arg : this.args)
                NetworkUtils.writeObjectToBuffer(arg, buffer);
        }

        public static TextBuilder.TooltipComponent readFromBuffer(PacketBuffer buffer) {
            final boolean lang = buffer.readBoolean();
            final String text = buffer.readString(Short.MAX_VALUE);
            final String color = buffer.readString(Short.MAX_VALUE);
            final String sep = buffer.readString(Short.MAX_VALUE);
            final Object[] args = new Object[buffer.readInt()];
            for (int i = 0; i < args.length; i++) {
                args[i] = NetworkUtils.readObjectFromBuffer(buffer);
            }
            return new TextBuilder.TooltipComponent(lang, text, args)
                    .setTextColor(color)
                    .setSep(sep);
        }
    }
}
