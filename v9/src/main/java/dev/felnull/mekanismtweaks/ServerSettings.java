package dev.felnull.mekanismtweaks;

import dev.felnull.mekanismtweaks.misc.GabaAna;
import io.netty.buffer.ByteBuf;
import net.minecraftforge.common.config.Property;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import java.lang.reflect.Field;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The server's settings its clients follow while they play on it, as Mekanism's ConfigSyncMessage: all but each client's own (OrderedConfiguration.local),
 * the render category's and those a restart applies. A client sets them over its own fields, leaving its config file as it is, until it leaves.
 */
public class ServerSettings implements IMessage, IMessageHandler<ServerSettings, IMessage> {

    private static Map<String, String> told; // The client's: the server's it plays on, by field name.

    private final Map<String, String> settings = new LinkedHashMap<>();

    public ServerSettings() {
    }

    /** The server's own, to tell a client at login. */
    public ServerSettings(OrderedConfiguration config) {
        for (String category : config.getCategoryNames()) {
            if (category.equals("render")) continue; // Each client draws as it likes.
            for (Property property : config.getCategory(category).values()) {
                String name = property.getName();
                if (!property.requiresMcRestart() && !config.local.contains(name)) settings.put(Character.toLowerCase(name.charAt(0)) + name.substring(1), property.getString());
            }
        }
    }

    /** Sets the server's settings over the client's own fields, again whenever it reads its own. */
    public static void apply() {
        if (told == null) return;
        for (Map.Entry<String, String> setting : told.entrySet()) {
            try {
                Field field = MekanismTweaks.class.getField(setting.getKey());
                Class<?> type = field.getType();
                String value = setting.getValue();
                field.set(null, type == boolean.class ? (Object) Boolean.parseBoolean(value) : type == int.class ? (Object) Integer.parseInt(value) : type == float.class ? (Object) Float.parseFloat(value) : (Object) Double.parseDouble(value)); // Objects, not promoted to a double.
            } catch (ReflectiveOperationException | IllegalArgumentException ignored) { // A setting of another version.
            }
        }
        GabaAna.setNeighborRange(MekanismTweaks.atomicDisassemblerNeighborRange);
    }

    /** Leaves the server's settings, for the client's own to be read again. */
    public static void forget() {
        told = null;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        for (int i = buf.readInt(); i > 0; i--) settings.put(ByteBufUtils.readUTF8String(buf), ByteBufUtils.readUTF8String(buf));
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(settings.size());
        settings.forEach((name, value) -> {
            ByteBufUtils.writeUTF8String(buf, name);
            ByteBufUtils.writeUTF8String(buf, value);
        });
    }

    @Override
    public IMessage onMessage(ServerSettings message, MessageContext context) {
        if (FMLCommonHandler.instance().getMinecraftServerInstance() == null) { // On its own server (single player, a LAN host), the client's settings are the server's, which its config screen changes.
            told = message.settings;
            apply();
        }
        ClientSettings.tell(); // In reply to the server telling this at login.
        return null;
    }

}
