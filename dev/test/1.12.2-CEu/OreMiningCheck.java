// devtest: with Mixins

import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerDrops;
import dev.felnull.mekanismtweaks.misc.GabaAna;
import dev.felnull.mekanismtweaks.misc.MiningPower;
import dev.felnull.mekanismtweaks.misc.OreVisualScan;
import dev.felnull.mekanismtweaks.module.ModuleEffect;
import dev.felnull.mekanismtweaks.module.OreMiningWaves;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import mekanism.api.energy.IEnergizedItem;
import mekanism.api.energy.IEnergyContainer;
import mekanism.common.MekanismModules;
import mekanism.common.content.gear.IModuleContainerItem;
import mekanism.common.content.gear.Module;
import mekanism.common.content.gear.ModuleConfigItem;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.item.armor.ItemMekaSuitHelmet;
import mekanism.common.util.StorageUtils;
import moremekasuitmodules.common.CommonPlayerTickHandler;
import moremekasuitmodules.common.MekaSuitMoreModules;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.OreVisualScanServerCache;
import moremekasuitmodules.common.content.gear.mekanism.mekatool.AutomaticOreMiningTracker;
import moremekasuitmodules.common.content.gear.mekanism.mekatool.ModuleAutomaticOreMiningUnit;
import moremekasuitmodules.common.network.to_client.PacketOreVisualScan.OreEntry;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.entity.player.PlayerCapabilities;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.Packet;
import net.minecraft.server.management.PlayerChunkMap;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameRules;
import net.minecraft.world.GameType;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.oredict.OreDictionary;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/** The Automatic Ore Mining Unit breaking blocks, as MoreMekaSuitModules forgets each from the scan with its break event. */
public class OreMiningCheck extends Gear {

    static class Network extends SimpleNetworkWrapper {

        List<IMessage> sent;

        Network() { super(null); }

        @Override public void sendTo(IMessage message, EntityPlayerMP player) { sent.add(message); }

    }

    static class Ores extends WorldServer {

        Set<BlockPos> ores;
        PlayerChunkMap chunks;
        EntityPlayerMP miner;
        List<Entity> spawned;

        Ores() { super(null, null, null, 0, null); }

        @Override public boolean isBlockLoaded(BlockPos pos) { return true; }
        @Override public boolean isBlockLoaded(BlockPos pos, boolean allowEmpty) { return true; }
        @Override public long getTotalWorldTime() { return 0; }
        @Override public PlayerChunkMap getPlayerChunkMap() { return chunks; }
        @Override public IBlockState getBlockState(BlockPos pos) { return (ores.contains(pos) ? Blocks.GOLD_ORE : Blocks.AIR).getDefaultState(); }
        @Override public GameRules getGameRules() {
            GameRules rules = new GameRules();
            rules.setOrCreateGameRule("doTileDrops", "false");
            return rules;
        }

        @Override
        public boolean spawnEntity(Entity entity) {
            return AtomicDisassemblerDrops.capture(this, entity) || spawned.add(entity);
        }

        @Override
        public boolean setBlockState(BlockPos pos, IBlockState state, int flags) {
            return ores.remove(pos);
        }

        @Override
        public TileEntity getTileEntity(BlockPos pos) {
            return null;
        }

    }

    static class Watched extends PlayerChunkMap {

        Watched() { super(null); }

        @Override public boolean isPlayerWatchingChunk(EntityPlayerMP player, int chunkX, int chunkZ) { return true; }

    }

    static class Miner extends FakePlayer {

        ItemStack tool;
        UUID id;

        Miner() { super(null, null); }

        @Override public UUID getUniqueID() { return id; }
        @Override public ItemStack getHeldItemMainhand() { return tool; }
        @Override public boolean canHarvestBlock(IBlockState state) { return true; }

    }

    /** Forgets the ore as its block is told to be gone, right before the break event. */
    static class Connection extends NetHandlerPlayServer {

        BlockPos breaking;

        Connection() { super(null, null, null); }

        @Override public void sendPacket(Packet<?> packet) { OreVisualScanServerCache.remove(player, breaking); }

    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void main(String[] args) throws Exception {
        setUp();
        OreDictionary.registerOre("oreGold", Blocks.GOLD_ORE);
        Network network = (Network) unsafe.allocateInstance(Network.class);
        network.sent = new ArrayList<>();
        MekanismTweaks.network = network;
        MekanismTweaks.atomicDisassemblerUnifiedVeinCalc = true;
        MekanismTweaks.veinSizePerRange = 16;

        // A vein of 4, one of them past a gap, and one alone.
        List<BlockPos> ores = Arrays.asList(new BlockPos(10, 60, 0), new BlockPos(11, 60, 0), new BlockPos(12, 61, 0), new BlockPos(14, 61, 0), new BlockPos(0, 40, 30));
        Ores world = (Ores) unsafe.allocateInstance(Ores.class);
        world.ores = new HashSet<>(ores);
        world.chunks = (Watched) unsafe.allocateInstance(Watched.class);
        set(World.class, "provider", world, new WorldProviderSurface());
        set(World.class, "rand", world, new Random(1));
        Miner player = (Miner) unsafe.allocateInstance(Miner.class);
        player.id = UUID.randomUUID();
        player.world = world;
        player.posY = 64;
        player.height = 1.8F;
        player.tool = new ItemStack(register(5000, new ItemMekaTool()));
        player.capabilities = new PlayerCapabilities();
        player.capabilities.disableDamage = true;
        Connection connection = (Connection) unsafe.allocateInstance(Connection.class);
        connection.player = player;
        player.connection = connection;
        PlayerInteractionManager manager = new PlayerInteractionManager(world);
        set(PlayerInteractionManager.class, "gameType", manager, GameType.SURVIVAL);
        set(EntityPlayerMP.class, "interactionManager", player, manager);
        set(World.class, "playerEntities", world, Collections.<EntityPlayer>singletonList(player));

        List<OreEntry> entries = new ArrayList<>();
        for (BlockPos pos : ores) entries.add(new OreEntry(pos, "oreGold", "Gold Ore", 0xFFFF00));
        OreVisualScanServerCache.update(player, new BlockPos(player), 64, entries);
        ((OreVisualScan.Lookup) OreVisualScanServerCache.get(player)).nin$scan(Scans.of(entries));

        Method breakOre = Arrays.stream(ModuleAutomaticOreMiningUnit.class.getDeclaredMethods()).filter(method -> method.getName().equals("breakOreBlock")).findFirst().get();
        breakOre.setAccessible(true);
        Module<ModuleAutomaticOreMiningUnit> module = new Module<>(MekaSuitMoreModules.AUTOMATIC_ORE_MINING_UNIT, player.tool);
        module.setInstalledCount(1);
        module.init();
        ModuleAutomaticOreMiningUnit unit = module.getCustomInstance();
        Method chain = Arrays.stream(ModuleAutomaticOreMiningUnit.class.getDeclaredMethods()).filter(method -> method.getName().equals("findScannedOreVeinCandidates")).findFirst().get();
        chain.setAccessible(true);
        for (int range = 0; range <= 2; range++) {
            GabaAna.setNeighborRange(range);
            Map<BlockPos, Object> vein = new LinkedHashMap<>();
            chain.invoke(unit, world, entries.get(0), 100, OreVisualScanServerCache.get(player), vein);
            check("With a neighbor range of " + range + " the vein is of " + vein.size(), vein.size() == range + 2);
        }
        OreMiningWaves waves = ((OreMiningWaves.Holder) AutomaticOreMiningTracker.getState(player)).nin$waves();
        waves.tick(player, OreVisualScanServerCache.get(player), scan -> {
            for (BlockPos pos : ores) {
                connection.breaking = pos;
                try {
                    breakOre.invoke(unit, player, (IModuleContainerItem) player.tool.getItem(), (IEnergizedItem) player.tool.getItem(), player.tool, pos, false, true, 0);
                } catch (ReflectiveOperationException e) {
                    throw new RuntimeException(e);
                }
            }
        });
        check("All 5 are mined", world.ores.isEmpty());
        check("The scan forgets them", ores.stream().allMatch(pos -> ((OreVisualScan.Lookup) OreVisualScanServerCache.get(player)).nin$at(pos) == null));
        int bolts = 0;
        for (IMessage message : network.sent) bolts += ((List<?>) value(message, "bolts")).size();
        check("Lightning strikes from the player to both veins, on through the 3 others of the one and up from the one alone: " + bolts, network.sent.size() == 1 && bolts == 6);

        // What the tool in hand mines goes on with another in the inventory, and ends with none in hand.
        ItemMekaTool other = (ItemMekaTool) player.tool.getItem();
        ItemStack carried = new ItemStack(other);
        for (ItemStack stack : new ItemStack[]{player.tool, carried}) {
            other.addModule(stack, MekaSuitMoreModules.AUTOMATIC_ORE_MINING_UNIT);
            for (ModuleConfigItem setting : ((Module<?>) other.getModule(stack, MekaSuitMoreModules.AUTOMATIC_ORE_MINING_UNIT)).getConfigItems())
                if (setting.getName().equals(Module.ENABLED_KEY)) setting.set(true);
        }
        ItemStack held = player.tool;
        for (ItemStack hand : new ItemStack[]{held, new ItemStack(other)}) {
            player.tool = hand;
            OreVisualScanServerCache.update(player, new BlockPos(player), 64, entries);
            ((OreVisualScan.Lookup) OreVisualScanServerCache.get(player)).nin$scan(Scans.of(entries));
            waves.tick(player, OreVisualScanServerCache.get(player), scan -> { });
            unit.tickServerUpdate(module, carried, world, player, 9, false);
            int left = ((List<?>) value(waves, "waves")).size();
            check("With a tool carried and one in hand that " + (hand == held ? "mines" : "does not") + ", " + left + " waves are left", hand == held ? left > 0 : left == 0);
        }
        player.tool = held;

        // Two waves in a tick leave one stack, and the experience of both, at the player.
        waves.clear();
        world.spawned = new ArrayList<>();
        for (int scans = 0; scans < 2; scans++) {
            OreVisualScanServerCache.update(player, new BlockPos(player), 64, entries);
            ((OreVisualScan.Lookup) OreVisualScanServerCache.get(player)).nin$scan(Scans.of(entries));
            boolean last = scans == 1;
            waves.tick(player, OreVisualScanServerCache.get(player), scan -> {
                if (!last) return;
                for (BlockPos pos : ores) {
                    world.spawnEntity(new EntityItem(world, pos.getX(), pos.getY(), pos.getZ(), new ItemStack(Items.GOLD_INGOT, 3)));
                    world.spawnEntity(new EntityXPOrb(world, pos.getX(), pos.getY(), pos.getZ(), 2));
                }
            });
        }
        int items = 0, gold = 0, experience = 0;
        for (Entity entity : world.spawned) {
            if (entity instanceof EntityItem) {
                items++;
                gold += ((EntityItem) entity).getItem().getCount();
            } else experience += ((EntityXPOrb) entity).getXpValue();
        }
        check("Two waves of 5 ores leave " + gold + " in " + items + " item and " + experience + " experience at the player", items == 1 && gold == 30 && experience == 20
                && world.spawned.stream().allMatch(entity -> entity.posX == player.posX && entity.posY == player.posY + 0.25 && entity.posZ == player.posZ));

        // Those mined with the scanner on wait for the tick's one message.
        ItemMekaSuitHelmet helmet = new ItemMekaSuitHelmet();
        ItemStack worn = new ItemStack(helmet);
        helmet.addModule(worn, MekaSuitMoreModules.ORE_VISUAL_ENHANCEMENT_UNIT);
        for (ModuleConfigItem setting : ((Module<?>) helmet.getModule(worn, MekaSuitMoreModules.ORE_VISUAL_ENHANCEMENT_UNIT)).getConfigItems()) if (setting.getName().equals(Module.ENABLED_KEY)) setting.set(true);
        player.inventory = new InventoryPlayer(player);
        player.inventory.armorInventory.set(EntityEquipmentSlot.HEAD.getIndex(), worn);
        for (BlockPos pos : ores) new CommonPlayerTickHandler().onBlockBreak(new BlockEvent.BreakEvent(world, pos, Blocks.GOLD_ORE.getDefaultState(), player));
        List<BlockPos> told = ((OreVisualScan.Lookup) OreVisualScanServerCache.get(player)).nin$takeMined();
        ByteBuf buffer = Unpooled.buffer();
        new OreVisualScan.Mined(told).toBytes(buffer);
        OreVisualScan.Mined received = new OreVisualScan.Mined();
        received.fromBytes(buffer);
        check("The player is told of all 5 mined at once, and once", ores.equals(value(received, "ores")) && ((OreVisualScan.Lookup) OreVisualScanServerCache.get(player)).nin$takeMined().isEmpty());
        player.inventory.armorInventory.set(EntityEquipmentSlot.HEAD.getIndex(), ItemStack.EMPTY);

        // Fortune is paid for each ore, as many as there is energy for, and the rest are mined without.
        ItemMekaTool item = (ItemMekaTool) player.tool.getItem();
        double[] paid = new double[2];
        for (int fortune = 0; fortune < 2; fortune++) {
            player.tool = new ItemStack(item);
            for (int i = 0; i < 8; i++) item.addModule(player.tool, MekanismModules.ENERGY_UNIT);
            for (int i = 0; i < 16 * fortune; i++) item.addModule(player.tool, MekanismModules.FORTUNE_UNIT);
            IEnergyContainer energy = StorageUtils.getEnergyContainer(player.tool, 0);
            energy.setEnergy(energy.getMaxEnergy());
            waves.clear();
            world.ores = new HashSet<>(ores);
            OreVisualScanServerCache.update(player, new BlockPos(player), 64, entries);
            ((OreVisualScan.Lookup) OreVisualScanServerCache.get(player)).nin$scan(Scans.of(entries));
            waves.tick(player, OreVisualScanServerCache.get(player), scan -> {
                for (BlockPos pos : ores) {
                    connection.breaking = pos;
                    try {
                        breakOre.invoke(unit, player, item, (IEnergizedItem) item, player.tool, pos, false, false, 0);
                    } catch (ReflectiveOperationException e) {
                        throw new RuntimeException(e);
                    }
                }
            });
            paid[fortune] = energy.getMaxEnergy() - energy.getEnergy();
        }
        double expected = 0;
        int[] jumps = {10, 1, 1, 2, 30};
        for (int i = 0; i < 5; i++) expected += MiningPower.veinEnergy(10, 64, i + 1, jumps[i] * jumps[i]);
        check("The first of each vein is paid from the player and the others from ore to ore: " + paid[0] + " of " + expected + " J", Math.abs(paid[0] - expected) < 1e-3);
        double use = ModuleEffect.enchantingEnergy(Enchantments.FORTUNE, 16);
        check("5 ores in a tick take " + paid[0] + " J, and with 16 Fortune Units " + paid[1] + " J, " + use + " more for each of the 2 it has the energy for", world.ores.isEmpty() && Math.abs(paid[1] - paid[0] - 2 * use) < 1000 && use > 1E8);
        System.exit(fails == 0 ? 0 : 1);
    }

    private static Object value(Object owner, String name) throws Exception {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

}
