package dev.felnull.mekanismtweaks;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.common.config.Property;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Each client's own settings (OrderedConfiguration.local), which it tells the server it plays on, for the server to follow them for its player:
 * the other way from ServerSettings. Features read them by field name, as GabaAna does.
 */
public class ClientSettings implements IMessage, IMessageHandler<ClientSettings, IMessage> {

    private static final Map<EntityPlayer, ClientSettings> players = new WeakHashMap<>(); // The server's: what each client told.
    private static volatile ClientSettings local = new ClientSettings(); // This side's own.

    private final Map<String, String> settings = new HashMap<>();
    private final Map<Class<?>, Object> views = new ConcurrentHashMap<>();

    public ClientSettings() {
    }

    private ClientSettings(OrderedConfiguration config) {
        for (String category : config.getCategoryNames()) {
            for (Property property : config.getCategory(category).values()) {
                String name = property.getName();
                if (config.local.contains(name)) settings.put(Character.toLowerCase(name.charAt(0)) + name.substring(1), property.getString());
            }
        }
    }

    /** Takes this side's own from its config, after reading it. */
    public static void read(OrderedConfiguration config) {
        local = new ClientSettings(config);
    }

    /** The settings of player as its client told, or this side's own. */
    public static ClientSettings of(EntityPlayer player) {
        ClientSettings told = player == null ? null : players.get(player);
        return told != null ? told : local;
    }

    /** One a client of another version does not tell is this side's own. */
    private String get(String name) {
        String value = settings.get(name);
        return value != null ? value : local.settings.get(name);
    }

    public boolean getBoolean(String name) {
        return Boolean.parseBoolean(get(name));
    }

    public int getInt(String name) {
        return Integer.parseInt(get(name));
    }

    public double getDouble(String name) {
        return Double.parseDouble(get(name));
    }

    /** What a feature makes of these settings, made once, so that the same settings give the same object. */
    @SuppressWarnings("unchecked")
    public <T> T view(Class<T> type, Function<ClientSettings, T> make) {
        return (T) views.computeIfAbsent(type, key -> make.apply(this));
    }

    /** Tells the server this client's own, while it plays on one. */
    @SideOnly(Side.CLIENT)
    public static void tell() {
        if (Minecraft.getMinecraft().getConnection() != null) MekanismTweaks.network.sendToServer(local);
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
    public IMessage onMessage(ClientSettings message, MessageContext context) {
        EntityPlayerMP player = context.getServerHandler().player;
        player.getServerWorld().addScheduledTask(() -> players.put(player, message));
        return null;
    }

}
