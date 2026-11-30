package tj.network;

import net.minecraft.network.PacketBuffer;

public final class NetworkUtils {

    private NetworkUtils() {}

    public static void writeObjectToBuffer(Object object, PacketBuffer buffer) {
        if (object instanceof Byte) {
            buffer.writeInt(1);
            buffer.writeByte(((Byte) object));
        } else if (object instanceof Short) {
            buffer.writeInt(2);
            buffer.writeShort(((Short) object));
        } else if (object instanceof Integer) {
            buffer.writeInt(3);
            buffer.writeInt(((Integer) object));
        } else if (object instanceof Long) {
            buffer.writeInt(4);
            buffer.writeLong(((Long) object));
        } else if (object instanceof Float) {
            buffer.writeInt(5);
            buffer.writeFloat(((Float) object));
        } else if (object instanceof Double) {
            buffer.writeInt(6);
            buffer.writeDouble(((Double) object));
        } else if (object instanceof String) {
            buffer.writeInt(8);
            buffer.writeString(((String) object));
        } else {
            buffer.writeInt(8);
            buffer.writeString(object.toString());
        }
    }

    public static Object readObjectFromBuffer(PacketBuffer buffer) {
        switch (buffer.readInt()) {
            case 1: return buffer.readByte();
            case 2: return buffer.readShort();
            case 3: return buffer.readInt();
            case 4: return buffer.readLong();
            case 5: return buffer.readFloat();
            case 6: return buffer.readDouble();
            default: return buffer.readString(Short.MAX_VALUE);
        }
    }
}
