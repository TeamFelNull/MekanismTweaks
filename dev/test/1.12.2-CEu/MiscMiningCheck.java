// devtest: with Mixins

import com.google.common.collect.Multimap;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import dev.felnull.mekanismtweaks.ClientSettings;
import dev.felnull.mekanismtweaks.MekanismTweaks;
import dev.felnull.mekanismtweaks.enchant.EnchantmentEffect;
import dev.felnull.mekanismtweaks.enchant.LevelExperience;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerContinuousMining;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerEnergy;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerHarvest;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerParticles;
import dev.felnull.mekanismtweaks.misc.AtomicDisassemblerSearch;
import dev.felnull.mekanismtweaks.misc.DigitalMinerOverflow;
import dev.felnull.mekanismtweaks.misc.GabaAna;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search.Candidate;
import dev.felnull.mekanismtweaks.misc.GabaAna.Search.OreNames;
import dev.felnull.mekanismtweaks.misc.Ikistep;
import dev.felnull.mekanismtweaks.misc.MekaToolEnergy;
import dev.felnull.mekanismtweaks.misc.MekaToolPreview;
import dev.felnull.mekanismtweaks.misc.MekaToolVeinMining;
import dev.felnull.mekanismtweaks.misc.MekaToolVeinMining.Mode;
import dev.felnull.mekanismtweaks.misc.MiningAim;
import dev.felnull.mekanismtweaks.misc.MiningBlockUpdates;
import dev.felnull.mekanismtweaks.misc.MiningPower;
import dev.felnull.mekanismtweaks.misc.OreVisualScan;
import dev.felnull.mekanismtweaks.module.MekanismTextureTweaks;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import mekanism.api.Coord4D;
import mekanism.api.EnumColor;
import mekanism.api.NBTConstants;
import mekanism.api.TileNetworkList;
import mekanism.api.energy.IEnergyContainer;
import mekanism.api.energy.IStrictEnergyHandler;
import mekanism.api.gear.ModuleData;
import mekanism.api.inventory.IInventorySlot;
import mekanism.common.MekanismModules;
import mekanism.common.capabilities.Capabilities;
import mekanism.common.config.MekanismConfig;
import mekanism.common.content.gear.Module;
import mekanism.common.content.gear.ModuleConfigItem;
import mekanism.common.content.gear.mekatool.ModuleAttackAmplificationUnit;
import mekanism.common.content.gear.mekatool.ModuleAttackAmplificationUnit.AttackDamage;
import mekanism.common.content.gear.mekatool.ModuleBlastingUnit;
import mekanism.common.content.gear.mekatool.ModuleBlastingUnit.BlastRadius;
import mekanism.common.content.gear.mekatool.ModuleExcavationEscalationUnit;
import mekanism.common.content.gear.mekatool.ModuleExcavationEscalationUnit.ExcavationMode;
import mekanism.common.content.gear.mekatool.ModuleVeinMiningUnit;
import mekanism.common.content.gear.mekatool.ModuleVeinMiningUnit.ExcavationRange;
import mekanism.common.content.miner.ThreadMinerSearch;
import mekanism.common.item.ItemAtomicDisassembler;
import mekanism.common.item.ItemAtomicDisassembler.DisassemblerMode;
import mekanism.common.item.ItemMekaTool;
import mekanism.common.item.armor.ItemMekaSuitBoots;
import mekanism.common.tile.machine.TileEntityDigitalMiner;
import mekanism.common.util.ItemDataUtils;
import mekanism.common.util.StorageUtils;
import moremekasuitmodules.common.MekaSuitMoreModules;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleAutomaticAttackUnit;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleImpactWaveUnit;
import moremekasuitmodules.common.content.gear.mekanism.mekasuit.ModuleOreVisualEnhancementUnit;
import net.minecraft.block.Block;
import net.minecraft.block.BlockTripWire;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.multiplayer.ChunkProviderClient;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.Packet;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.management.PlayerChunkMap;
import net.minecraft.server.management.PlayerChunkMapEntry;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.translation.I18n;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.WorldType;
import net.minecraft.world.border.WorldBorder;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraftforge.common.ForgeModContainer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.fml.common.LoadController;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.MinecraftDummyContainer;
import vazkii.quark.client.feature.VisualStatDisplay;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

public class MiscMiningCheck extends Machines {

    public static void main(String[] args) throws Exception {
        setUp();
        MekanismTweaks.enableGabaAna = true;
        MekanismTweaks.enableIkistep = true;
        MekanismTweaks.mekaToolBlastingZeroHardness = true;
        configureGabaAna(true, true, false, true, true, 512, 2);
        Capabilities.STRICT_ENERGY_CAPABILITY = capability(IStrictEnergyHandler.class);
        MekanismConfig.current().general.disassemblerVeinMining.set(true);
        MekanismConfig.current().general.disassemblerFastMode.set(true);
        MekanismTweaks.enableEfficiencyAtomicDisassembler = true;
        ItemAtomicDisassembler disassembler = new ItemAtomicDisassembler();
        ItemStack tool = new ItemStack(disassembler);
        disassembler.setMode(tool, null, DisassemblerMode.FAST);
        tool.addEnchantment(Enchantments.EFFICIENCY, 5);
        List<String> hud = new ArrayList<>();
        disassembler.addHUDStrings(hud, null, tool, EntityEquipmentSlot.MAINHAND);
        check("Atomic Disassembler shows the coloured Efficiency formula in its HUD", hud.get(1).endsWith(
                EnumColor.PINK + "3456" + EnumColor.GREY + "=" + EnumColor.INDIGO + "128" + EnumColor.GREY + "x" + EnumColor.PINK + "27"));
        DisassemblerMode extended = DisassemblerMode.valueOf("EXTENDED_VEIN");
        check("Extended Vein is appended without changing stored mode ordinals", extended.ordinal() == 5 && DisassemblerMode.OFF.ordinal() == 4);
        check("the CEu mode switch can select Extended Vein", DisassemblerMode.byIndexStatic(5) == extended && extended.getEfficiency() == 20);
        List<DisassemblerMode> hudModes = disassembler.getRadialData(tool).getModes();
        check("the enabled CEu radial menu offers both vein modes", hudModes.contains(DisassemblerMode.VEIN) && hudModes.contains(extended));
        check("extended is between vein and off and retains its network ID",
                hudModes.indexOf(extended) == hudModes.indexOf(DisassemblerMode.VEIN) + 1
                        && hudModes.indexOf(DisassemblerMode.OFF) == hudModes.indexOf(extended) + 1
                        && disassembler.getRadialData(tool).getNetworkRepresentation(extended) == 5);
        MekanismConfig.current().general.disassemblerVeinMining.set(false);
        hudModes = disassembler.getRadialData(tool).getModes();
        check("the CEu radial menu honours DisassemblerVeinMiningMode", !hudModes.contains(DisassemblerMode.VEIN) && !hudModes.contains(extended));
        MekanismConfig.current().general.disassemblerVeinMining.set(true);

        TileEntityDigitalMiner miner = miner();
        List<IInventorySlot> slots = miner.getMiningOutputSlots();
        slots.get(0).setStack(new ItemStack(Items.DIAMOND, 63));
        for (int i = 1; i < slots.size(); i++) slots.get(i).setStack(new ItemStack(Blocks.DIRT, 64));
        miner.add(Collections.singletonList(new ItemStack(Items.DIAMOND, 3)));
        check("CEu inserts what fits and keeps the remainder", slots.get(0).getCount() == 64 && packetOverflow(miner));

        NBTTagCompound tag = new NBTTagCompound();
        miner.writeCustomNBT(tag);
        TileEntityDigitalMiner loaded = miner();
        loaded.readCustomNBT(tag);
        check("the CEu miner persists and syncs its overflow", packetOverflow(loaded));
        loaded.onUpdateServer();
        check("a full output retains its pending items on a tick", packetOverflow(loaded));
        IInventorySlot output = loaded.getMiningOutputSlots().get(0);
        output.setStack(ItemStack.EMPTY);
        loaded.onUpdateServer();
        check("the miner puts the saved remainder back in its output", output.getStack().getItem() == Items.DIAMOND && output.getCount() == 2 && !packetOverflow(loaded));
        check("the overflow is empty once it has been inserted", ((DigitalMinerOverflow.Holder) loaded).nin$getOverflow().isEmpty());
        checkMinerSnapshots();

        checkMekaSuit();
        checkExpandedAddonModules();
        checkMekaToolModes();
        checkSavedModuleCount();
        checkServerToggles();
        checkMekaToolEfficiencyHud();
        checkMiningPowerAndAim();
        checkContinuousMining();
        checkMekaToolAttackEnergy();
        checkMekaToolVeinBudget();
        checkBlastOrderAndParticles();
        checkExtraHarvest();
        checkMekaToolVeinCallback();
        checkPlayerChunkUpdates();
        checkExcavation((TestWorld) miner.getWorld());
        checkWidePreview();
        checkExcavationTimings();
        System.exit(fails == 0 ? 0 : 1);
    }

    @SuppressWarnings("unchecked")
    private static void configureGabaAna(boolean disassembler, boolean vein, boolean expansion, boolean depthFirst, boolean gather, int particles, int range) {
        ClientSettings settings = new ClientSettings();
        try {
            Map<String, String> values = (Map<String, String>) accessibleField(ClientSettings.class, "settings").get(settings);
            values.put("gabaAnaDisassembler", Boolean.toString(disassembler));
            values.put("gabaAnaVein", Boolean.toString(vein));
            values.put("gabaAnaExpansion", Boolean.toString(expansion));
            values.put("gabaAnaDepthFirst", Boolean.toString(depthFirst));
            values.put("gabaAnaGather", Boolean.toString(gather));
            values.put("gabaAnaParticleLimit", Integer.toString(particles));
            values.put("mekaToolSelectiveBlasting", "false");
            values.put("mekaToolSelectiveVeinBlasting", "true");
            values.put("mekaToolBlastingZeroHardness", Boolean.toString(MekanismTweaks.mekaToolBlastingZeroHardness));
            values.put("mekaToolBlastingTrim", "0.125");
            accessibleField(ClientSettings.class, "local").set(null, settings);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        GabaAna.setNeighborRange(range);
    }

    private static void checkMinerSnapshots() throws Exception {
        BurstWorld world = (BurstWorld) unsafe.allocateInstance(BurstWorld.class);
        accessibleField(World.class, "provider").set(world, new net.minecraft.world.WorldProviderSurface());
        world.states = new HashMap<>();
        world.tasks = new LinkedBlockingQueue<>();
        IBlockState stone = Blocks.STONE.getDefaultState();
        world.states.put(BlockPos.ORIGIN, stone);
        world.states.put(new BlockPos(16, 0, 0), stone);
        Chunk chunk = new Chunk(world, 0, 0);
        chunk.getBlockStorageArray()[0] = new ExtendedBlockStorage(0, false);
        chunk.getBlockStorageArray()[0].set(0, 0, 0, stone);
        accessibleField(World.class, "chunkProvider").set(world, new ChunkProviderServer(world, null, null) {
            @Override public Chunk getLoadedChunk(int x, int z) { return x == 0 && z == 0 ? chunk : null; }
        });
        TileEntityDigitalMiner miner = new TileEntityDigitalMiner();
        miner.setRadius(8);
        miner.setPos(new BlockPos(8, 100, 8));
        miner.setWorld(world);
        miner.inverse = true;
        miner.minY = 0;
        miner.maxY = 59;
        ThreadMinerSearch search = miner.searcher;
        if (!search.prepare()) throw new AssertionError("Digital Miner could not prepare its snapshot search");
        Queue<?> batches = (Queue<?>) accessibleField(ThreadMinerSearch.class, "snapshotBatches").get(search);
        Field captured = accessibleField(ThreadMinerSearch.class, "captureIndex");
        Loader loader = Loader.instance();
        LoadController controller = new LoadController(loader);
        accessibleField(LoadController.class, "activeContainer").set(controller, new MinecraftDummyContainer("1.12.2"));
        Field modController = accessibleField(Loader.class, "modController");
        Object previous = modController.get(loader);
        modController.set(loader, controller);
        try {
            search.captureSnapshotBatch();
        } finally {
            modController.set(loader, previous);
        }
        int firstPass = captured.getInt(search);
        search.captureSnapshotBatch();
        check("Digital Miner captures four batches and stops when the worker queue is full",
                firstPass == 4 * 4096 && captured.getInt(search) == firstPass && batches.size() == 4);
        check("Digital Miner reads only the 4096 positions in the populated section", world.blockReads == 4096);
        Object firstBatch = batches.remove();
        int[] ids = (int[]) accessibleField(firstBatch.getClass(), "stateIds").get(firstBatch);
        check("Digital Miner snapshots preserve loaded block states and skip unloaded chunks",
                ids[0] == Block.getStateId(stone) && ids[16] == 0);
        search.captureSnapshotBatch();
        check("Digital Miner capture continues when the worker frees queue space",
                captured.getInt(search) == 17 * 17 * 60 && batches.size() == 4);

        batches.clear();
        @SuppressWarnings("unchecked") Queue<Object> snapshots = (Queue<Object>) batches;
        snapshots.add(firstBatch);
        search.start();
        Runnable batch = world.tasks.poll(5, TimeUnit.SECONDS);
        if (batch == null) throw new AssertionError("Digital Miner did not publish its first batch");
        batch.run();
        check("Digital Miner publishes matching blocks while the worker is still searching",
                search.state == ThreadMinerSearch.State.SEARCHING && miner.getSize() == 1);
        search.captureSnapshotBatch();
        Runnable finished = world.tasks.poll(5, TimeUnit.SECONDS);
        if (finished == null) throw new AssertionError("Digital Miner did not finish after receiving the end marker");
        finished.run();
        check("Completing Digital Miner search keeps already published candidates",
                search.state == ThreadMinerSearch.State.FINISHED && miner.getSize() == 1);
    }

    private static void checkPlayerChunkUpdates() throws Exception {
        WorldServer world = (WorldServer) unsafe.allocateInstance(BurstWorld.class);
        PlayerChunkMap map = (PlayerChunkMap) unsafe.allocateInstance(PlayerChunkMap.class);
        Long2ObjectOpenHashMap<PlayerChunkMapEntry> entries = new Long2ObjectOpenHashMap<>();
        Set<PlayerChunkMapEntry> dirty = new HashSet<>();
        accessibleField(PlayerChunkMap.class, "world").set(map, world);
        accessibleField(PlayerChunkMap.class, "entryMap").set(map, entries);
        accessibleField(PlayerChunkMap.class, "dirtyEntries").set(map, dirty);
        Method index = PlayerChunkMap.class.getDeclaredMethod("getIndex", int.class, int.class);
        index.setAccessible(true);
        int threshold = ForgeModContainer.clumpingThreshold;
        ForgeModContainer.clumpingThreshold = 64;
        try {
            for (int count : new int[]{2, 96}) {
                PlayerChunkMapEntry entry = (PlayerChunkMapEntry) unsafe.allocateInstance(PlayerChunkMapEntry.class);
                accessibleField(PlayerChunkMapEntry.class, "playerChunkMap").set(entry, map);
                accessibleField(PlayerChunkMapEntry.class, "sentToPlayers").setBoolean(entry, true);
                short[] positions = new short[64];
                accessibleField(PlayerChunkMapEntry.class, "changedBlocks").set(entry, positions);
                entries.put((long) index.invoke(null, 0, 0), entry);
                Field changes = accessibleField(PlayerChunkMapEntry.class, "changes");
                boolean deferred = MiningBlockUpdates.during(world, () -> {
                    boolean queued = true;
                    for (int i = 0; i < count; i++) {
                        BlockPos pos = new BlockPos(i & 15, 15 + (i & 1), i >> 4);
                        queued &= MiningBlockUpdates.remove(world, pos, () -> MiningBlockUpdates.deferPlayerUpdate(map, pos, Blocks.STONE));
                    }
                    return queued && positions[1] == 0;
                });
                check("Player chunk batching keeps " + (count < 64 ? "individual positions" : "only the changed sections at the Forge threshold"),
                        deferred && dirty.contains(entry) && changes.getInt(entry) == Math.min(count, 64)
                                && accessibleField(PlayerChunkMapEntry.class, "changedSectionFilter").getInt(entry) == 3
                                && positions[1] == (count < 64 ? (1 << 12 | 16) : 0));
            }
        } finally {
            ForgeModContainer.clumpingThreshold = threshold;
        }
    }

    private static Field accessibleField(Class<?> type, String name) throws ReflectiveOperationException {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    private static void checkSavedModuleCount() {
        ModuleData<ModuleAttackAmplificationUnit> data = new ModuleData<>(ModuleData.ModuleDataBuilder
                .custom(ModuleAttackAmplificationUnit::new).name("test_attack_amplification_unit").maxStackSize(4));
        ItemStack stack = new ItemStack(new ItemMekaTool());
        Module<ModuleAttackAmplificationUnit> module = new Module<>(data, stack);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger(NBTConstants.AMOUNT, 8);
        module.read(tag);
        check("Loading eight saved modules respects the unexpanded four-unit limit",
                module.getInstalledCount() == 4 && tag.getInteger(NBTConstants.AMOUNT) == 8);
        module.save(null);
        NBTTagCompound saved = ItemDataUtils.getCompound(stack, NBTConstants.MODULES).getCompoundTag(data.getName().toString());
        Module<ModuleAttackAmplificationUnit> expanded = new Module<>(MekanismModules.ATTACK_AMPLIFICATION_UNIT, stack);
        expanded.read(saved);
        check("Saving settings at the smaller limit preserves all eight modules for the expanded limit",
                saved.getInteger(NBTConstants.AMOUNT) == 8 && expanded.getInstalledCount() == 8);
    }

    private static void checkExpandedAddonModules() {
        check("Motorized Servo supports eight installed units", MekanismModules.MOTORIZED_SERVO_UNIT.getMaxStackSize() == 8);
        check("Automatic Attack supports eight units with 64-block range and a delay of 0",
                MekaSuitMoreModules.AUTOMATIC_ATTACK_UNIT.getMaxStackSize() == 8
                        && ModuleAutomaticAttackUnit.Range.values()[8].getRange() == 64
                        && ModuleAutomaticAttackUnit.TickAttack.values()[8].getTick() == 0);
        check("Impact Wave extends to a 40-block radius, 1.85x damage and an activation height of -15",
                MekaSuitMoreModules.IMPACT_WAVE_UNIT.getMaxStackSize() == 8
                        && ModuleImpactWaveUnit.ImpactRadius.values()[7].getRadius() == 40
                        && ModuleImpactWaveUnit.DamageScale.values()[7].getMultiplier() == 1.85F
                        && ModuleImpactWaveUnit.TriggerHeight.values()[7].getHeight() == -15);
        check("Ore Visual Enhancement exposes a 512-block radius and scans every tick",
                MekaSuitMoreModules.ORE_VISUAL_ENHANCEMENT_UNIT.getMaxStackSize() == 8
                        && ModuleOreVisualEnhancementUnit.Range.values()[8].getRadius() == 512
                        && ModuleOreVisualEnhancementUnit.ScanDelay.values()[8].getTextComponent().getUnformattedText().equals("0"));
    }

    @SuppressWarnings("unchecked")
    private static void checkMekaToolVeinBudget() throws ReflectiveOperationException {
        ItemMekaTool item = new ItemMekaTool();
        ItemStack tool = new ItemStack(item);
        for (int units = 1; units <= 8; units++) {
            item.addModule(tool, MekanismModules.VEIN_MINING_UNIT);
            Module<ModuleVeinMiningUnit> module = (Module<ModuleVeinMiningUnit>) item.getModule(tool, MekanismModules.VEIN_MINING_UNIT);
            ModuleConfigItem<ExcavationRange> range = (ModuleConfigItem<ExcavationRange>) module.getConfigItems().stream()
                    .filter(setting -> setting.getName().equals("excavation_range")).findFirst().get();
            range.set(ExcavationRange.values()[units]);
            int selected = item.getModule(tool, MekanismModules.VEIN_MINING_UNIT).getCustomInstance().getExcavationRange();
            check("Vein range " + units + " chooses " + units * 2 + " and adds 32 blocks per stage",
                    selected == units * 2 && MekaToolVeinMining.maxCount(selected, 1, 1, 1) == units * 32);
        }
        MekaToolVeinMining.Targets mixed = new MekaToolVeinMining.Targets(32, 16, 17);
        check("Mixed widths use the geometric area and subtract direct roots", mixed.extraBlocks(1, 15) == 8444 - 15
                && MekaToolVeinMining.maxCount(32, 16, 17, 2) == 16888 && MekaToolVeinMining.maxCount(16, 16, 16, 1) == 4096);
        int sizePerRange = MekanismTweaks.veinSizePerRange;
        int sizePerBlasting = MekanismTweaks.veinSizePerBlasting;
        int neighborsPerBlasting = MekanismTweaks.neighborRangePerBlasting;
        try {
            MekanismTweaks.veinSizePerRange = 0;
            MekanismTweaks.veinSizePerBlasting = 0;
            check("With both modifiers off, each series uses the source count",
                    MiningPower.veinLimit(128, 16, 16, 16, 2) == 256);
            MekanismTweaks.veinSizePerRange = 20;
            MekanismTweaks.veinSizePerBlasting = 2;
            check("Range, the Blasting geometric mean and series multiply independently",
                    MiningPower.veinLimit(128, 3, 4, 9, 2) == 1440);
            MiningPower.VeinBudget budget = new MiningPower.VeinBudget(128, 3, 4, 9);
            check("Vein energy divides the cap by twice the configured blocks per range",
                    budget.extraBlocks(2, 1) == 1439 && budget.nextEnergy(1, 1) == 36 && budget.energyForMultiplier(1, 1) == 36);
            MekanismTweaks.veinSizePerRange = 0;
            for (int range : new int[]{2, 16}) {
                budget = new MiningPower.VeinBudget(96, range, 4, 9);
                check("With range scaling off, the cap and cost keep Blasting and series at range " + range,
                        budget.extraBlocks(2, 1) == 2303 && budget.nextEnergy(1, 1) == 24 && budget.energyForMultiplier(1, 1) == 24);
            }
            MekanismTweaks.neighborRangePerBlasting = 0;
            check("No Blasting neighbor modifier retains the server range", MiningPower.veinNeighbors(3) == GabaAna.neighborRange());
            MekanismTweaks.neighborRangePerBlasting = 2;
            check("The modifier adds neighbors per Blasting radius", MiningPower.veinNeighbors(3) == GabaAna.neighborRange() + 6);
        } finally {
            MekanismTweaks.veinSizePerRange = sizePerRange;
            MekanismTweaks.veinSizePerBlasting = sizePerBlasting;
            MekanismTweaks.neighborRangePerBlasting = neighborsPerBlasting;
        }
        check("Blasting edge strips keep the aimed side", MekaToolVeinMining.Blasting.width(8, 0) == 17
                && MekaToolVeinMining.Blasting.width(8, -1) == 16 && MekaToolVeinMining.Blasting.width(0, -1) == 1);
        double base = MekanismConfig.current().meka.mekaToolEnergyUsage.val();
        check("Both vein modes charge for the selected limit, sequence number and distance from the parent",
                MekaToolEnergy.veinEnergy(128, 1, 4) == 16 * base
                        && Math.abs(MekaToolEnergy.veinEnergy(128, 9, 4) - 16 * base * Math.pow(2, 2D / 3)) < 1E-9);
        check("Bait adds the same cast speed per effective Lure level", EnchantmentEffect.castSpeed(0) == 1
                && EnchantmentEffect.castSpeed(1) == 1.5 && EnchantmentEffect.castSpeed(6) == 4 && EnchantmentEffect.castSpeed(8) == 5);
        check("Bait catches as often as below 0 the wait is and once more, up to the casts that reach the hook in a tick", EnchantmentEffect.catches(0, 4, 1) == 1
                && EnchantmentEffect.catches(-2, 4, 1) == 3 && EnchantmentEffect.catches(-50, 4, 0.5) == 8 && EnchantmentEffect.catches(-50, 4, 10) == 1);
    }

    private static void checkMekaToolModes() {
        MekanismConfig.current().meka.mekaToolExtendedMining.set(true);
        ItemMekaTool item = new ItemMekaTool();
        ItemStack tool = new ItemStack(item);
        item.addModule(tool, MekanismModules.VEIN_MINING_UNIT);
        check("Meka-Tool has off, vein and extended choices", item.getRadialData(tool).getModes()
                .equals(Arrays.asList(Mode.OFF, Mode.VEIN, Mode.EXTENDED)));
        item.setMode(tool, null, Mode.RADIAL, Mode.OFF);
        check("Meka-Tool can reopen its radial after selecting off", item.getRadialData(tool) != null
                && item.getMode(tool, Mode.RADIAL) == Mode.OFF);
        ItemStack reverse = new ItemStack(item);
        item.addModule(tool, MekanismModules.BLASTING_UNIT);
        item.addModule(tool, MekanismModules.EXCAVATION_ESCALATION_UNIT);
        item.addModule(reverse, MekanismModules.EXCAVATION_ESCALATION_UNIT);
        item.addModule(reverse, MekanismModules.BLASTING_UNIT);
        item.addModule(reverse, MekanismModules.VEIN_MINING_UNIT);
        for (ItemStack stack : new ItemStack[]{tool, reverse}) {
            mekanism.common.lib.radial.data.NestingRadialData radial = (mekanism.common.lib.radial.data.NestingRadialData) item.getRadialData(stack);
            List<String> order = new ArrayList<>();
            radial.getModes().forEach(mode -> order.add(mode.nestedData().getIdentifier().getPath()));
            check("Meka-Tool orders radial menus by Speed, Blasting and Vein regardless of installation order",
                    order.equals(Arrays.asList("excavation_mode", "blasting_mode", "vein_mining_mode")));
        }
        check("All three modules allow eight units", MekanismModules.BLASTING_UNIT.getMaxStackSize() == 8
                && MekanismModules.EXCAVATION_ESCALATION_UNIT.getMaxStackSize() == 8 && MekanismModules.VEIN_MINING_UNIT.getMaxStackSize() == 8);
        BlastRadius ultimate = BlastRadius.values()[8];
        ExcavationMode lunatic = ExcavationMode.OFF.byIndex(9);
        MekanismTextureTweaks textures = new MekanismTextureTweaks();
        check("Blasting extends to 17×17 with its icon where Mekanism's are, which MekanismTextureTweaks draws and resource packs may replace",
                ultimate.getRadius() == 8 && ultimate.icon().toString().equals("mekanism:gui/radial/blasting_ultimate.png") && textures.resourceExists(ultimate.icon()));
        check("Excavation Speed reaches Lunatic through its radial index",
                lunatic.getEfficiency() == 2048 && lunatic.icon().toString().equals("mekanism:gui/radial/speed_lunatic.png") && textures.resourceExists(lunatic.icon()));
        check("Excavation Speed preserves CEu's Fast, Super Fast and Extreme colors",
                ExcavationMode.FAST.color() == EnumColor.YELLOW && ExcavationMode.FAST.sliceName().getStyle().getColor() == EnumColor.YELLOW.textFormatting
                        && ExcavationMode.SUPER_FAST.color() == EnumColor.ORANGE && ExcavationMode.EXTREME.color() == EnumColor.RED);
        check("The eighth Vein range is 16", ExcavationRange.values()[8].getRange() == 16);
        check("Eight Attack Amplification and Farming units expose +64 damage and a 15-block diameter",
                mekanism.common.content.gear.mekatool.ModuleAttackAmplificationUnit.AttackDamage.values()[9].getDamage() == 64
                        && mekanism.common.content.gear.mekatool.ModuleFarmingUnit.FarmingRadius.values()[8].getRadius() == 15);
        check("The eighth Jetpack and Hydraulic settings extend thrust and step assist",
                mekanism.common.content.gear.mekasuit.ModuleJetpackUnit.ThrustMultiplier.values()[8].getMultiplier() == 8
                        && mekanism.common.content.gear.mekasuit.ModuleHydraulicPropulsionUnit.StepAssist.values()[8].getHeight() == 4);
        ItemStack blastingTool = new ItemStack(item);
        item.addModule(blastingTool, MekanismModules.BLASTING_UNIT);
        Module<ModuleBlastingUnit> blasting = (Module<ModuleBlastingUnit>) item.getModule(blastingTool, MekanismModules.BLASTING_UNIT);
        blasting.getCustomInstance().changeMode(blasting, null, blastingTool, 1, false);
        check("The Blasting key cycles Low to Off with one unit",
                item.getModule(blastingTool, MekanismModules.BLASTING_UNIT).getCustomInstance().getBlastRadius() == 0);
        blasting = (Module<ModuleBlastingUnit>) item.getModule(blastingTool, MekanismModules.BLASTING_UNIT);
        blasting.getCustomInstance().changeMode(blasting, null, blastingTool, -1, false);
        check("The Blasting scroll key wraps from Off to Low in the opposite direction",
                item.getModule(blastingTool, MekanismModules.BLASTING_UNIT).getCustomInstance().getBlastRadius() == 1);
    }

    private static void checkServerToggles() {
        configureGabaAna(true, true, true, false, true, 512, 2);
        MekanismTweaks.enableGabaAna = false;
        GabaAna disabled = GabaAna.of(null);
        check("The server may disable GabaAna even when all local options are enabled",
                !disabled.disassembler && !disabled.vein && !disabled.expansion && !disabled.gather && disabled.particleLimit == 0);
        MekanismTweaks.enableGabaAna = true;
        check("Re-enabling GabaAna restores the local options", GabaAna.of(null).gather && GabaAna.of(null).expansion);
        configureGabaAna(true, true, false, true, true, 512, 2);

        ItemMekaSuitBoots item = new ItemMekaSuitBoots();
        ItemStack boots = new ItemStack(item);
        item.addModule(boots, MekanismModules.HYDRAULIC_PROPULSION_UNIT);
        MekanismTweaks.enableIkistep = false;
        check("The server may disable Ikistep for Hydraulic Propulsion", Ikistep.stepBoost(boots) == 0);
        MekanismTweaks.enableIkistep = true;
        check("Re-enabling Ikistep restores the Hydraulic Propulsion boost", Ikistep.stepBoost(boots) == 0.5F);
    }

    private static void checkMekaToolEfficiencyHud() {
        ItemMekaTool item = new ItemMekaTool();
        ItemStack tool = new ItemStack(item);
        item.addModule(tool, MekanismModules.EXCAVATION_ESCALATION_UNIT);
        IEnergyContainer energy = StorageUtils.getEnergyContainer(tool, 0);
        energy.setEnergy(energy.getMaxEnergy());
        double normalEnergy = item.getDestroyEnergy(tool, false);
        double silkEnergy = item.getDestroyEnergy(tool, true);
        double veinBaseEnergy = item.getDestroyEnergy(false);
        tool.addEnchantment(Enchantments.EFFICIENCY, 5);
        Module<ModuleExcavationEscalationUnit> module = (Module<ModuleExcavationEscalationUnit>) item.getModule(tool, MekanismModules.EXCAVATION_ESCALATION_UNIT);
        int base = (int) module.getCustomInstance().getEfficiency();
        List<String> hud = new ArrayList<>();
        module.getCustomInstance().addHUDStrings(module, null, hud::add);
        check("Meka-Tool's HUD shows the Efficiency multiplier", hud.size() == 1 && hud.get(0).endsWith(
                EnumColor.PINK.toString() + base * 27 + EnumColor.GREY + "=" + EnumColor.INDIGO + base + EnumColor.GREY + "x" + EnumColor.PINK + "27"));
        check("Meka-Tool continuous mining shares the Efficiency multiplier", AtomicDisassemblerContinuousMining.limit(tool) == 27);
        double power = base * 27;
        double normal = MiningPower.energy(power, normalEnergy / base), silk = MiningPower.energy(power, silkEnergy / base);
        check("Meka-Tool charges for the enchanted efficiency in ordinary and silk mining",
                Math.abs(item.getDestroyEnergy(tool, false) - normal) < 1e-6 && Math.abs(item.getDestroyEnergy(tool, true) - silk) < 1e-6);
        check("Meka-Tool applies hardness scaling after calculating the energy",
                Math.abs(item.getDestroyEnergy(tool, 1.5F, false) - normal) < 1e-6 && Math.abs(item.getDestroyEnergy(tool, 0F, false) - normal / 2) < 1e-6);
        check("Meka-Tool base Vein cost stays at the configured rate", item.getDestroyEnergy(false) == veinBaseEnergy);
    }

    private static void checkMiningPowerAndAim() {
        check("Efficiency 128 costs the same as before", MiningPower.energy(128, 10) == 1_280);
        check("The mining energy curve preserves its slope at 128", Math.abs((MiningPower.energy(128.001, 10) - 1_280) / 0.001 - 10) < 0.001);
        double cost = MiningPower.energy(256, 10);
        check("At partial charge the configured speed interpolates from 1",
                MiningPower.available(256, 10, 0) == 1 && MiningPower.available(256, 10, cost / 2) == 128.5
                        && MiningPower.available(256, 10, cost) == 256 && MiningPower.available(4, 10, 20) == 2.5);
        check("Adaptive halves the cost of the available output at low charge",
                MiningPower.breakCost(1000, 10, 500, 4) == 252.5
                        && MiningPower.breakCost(1000, 10, 500, 1) == 505
                        && MiningPower.breakCost(1000, 10, 1000, 4) == 500);
        check("The burst charge scales by virtual attempts divided by successful activations and caps at available charge",
                MiningPower.extraBurstCost(10, 1, 27, 1000) == 260
                        && MiningPower.extraBurstCost(90, 9, 27, 1000) == 180
                        && MiningPower.extraBurstCost(10, 1, 27, 13) == 13);

        MiningAim aim = new MiningAim();
        aim.reset(-60, 0);
        check("A frame without a break keeps the previous submitted aim", aim.request(1_000_000, 27) == 0 && aim.yaw() == -60);
        check("A full tick earns 27 break requests at Efficiency V", aim.request(49_000_000, 27) == 27);
        int samples = MiningAim.samples(120, 0, 1, 27, 0);
        check("A single request still samples a fast turn across its path", samples == 40);
        check("Pitch changes include intermediate traces and remain bounded across packets",
                MiningAim.samples(0, 90, 1, 27, 0) == 30 && MiningAim.samples(90, 0, 1, 27, 249) == 7
                        && MiningAim.samples(120, 90, 27, 27, 256) == 0);
        check("A stationary hold traces once per requested break", MiningAim.samples(0, 0, 6, 27, 0) == 6);
        check("Crossing the yaw seam follows the short turn in both directions", MiningAim.turn(179, -179) == 2 && MiningAim.turn(-179, 179) == -2);
        Vec3d eye = new Vec3d(0.5, 0.5, 0);
        Set<Integer> hit = new HashSet<>();
        float turn = MiningAim.turn(aim.yaw(), 60);
        for (int sample = 1; sample <= samples; sample++) {
            Vec3d end = eye.add(Vec3d.fromPitchYaw(0, aim.yaw() + turn * sample / samples).scale(5));
            for (int x = -3; x <= 3; x++) {
                if (new AxisAlignedBB(x, 0, 3, x + 1, 1, 4).calculateIntercept(eye, end) != null) hit.add(x);
            }
        }
        check("A 120-degree turn samples every reachable block along the test wall", hit.size() == 7);
    }

    private static void checkContinuousMining() throws Exception {
        BurstWorld world = (BurstWorld) unsafe.allocateInstance(BurstWorld.class);
        world.states = new HashMap<>();
        world.border = new WorldBorder();
        world.server = (BurstServer) unsafe.allocateInstance(BurstServer.class);
        Field players = World.class.getField("playerEntities");
        players.setAccessible(true);
        BurstPlayer player = (BurstPlayer) unsafe.allocateInstance(BurstPlayer.class);
        players.set(world, Collections.singletonList(player));
        player.world = world;
        player.connection = (SilentConnection) unsafe.allocateInstance(SilentConnection.class);
        Field manager = EntityPlayerMP.class.getField("interactionManager");
        manager.setAccessible(true);
        BurstWorld testWorld = world;
        BurstPlayer miner = player;
        manager.set(player, new PlayerInteractionManager(world) {
            @Override public double getBlockReachDistance() { return 5; }
            @Override public void onBlockClicked(BlockPos pos, EnumFacing side) {
                IBlockState state = testWorld.states.remove(pos);
                if (state != null) miner.tool.getItem().onBlockDestroyed(miner.tool, testWorld, state, pos, miner);
            }
        });
        ItemMekaTool item = new ItemMekaTool();
        player.tool = new ItemStack(item);
        player.tool.addEnchantment(Enchantments.EFFICIENCY, 5);
        IEnergyContainer energy = StorageUtils.getEnergyContainer(player.tool, 0);
        energy.setEnergy(energy.getMaxEnergy());
        world.protectedPos = new BlockPos(0, 64, 3);
        for (int x = -2; x <= 2; x++) world.states.put(new BlockPos(x, 64, 3), Blocks.STONE.getDefaultState());
        world.states.put(new BlockPos(-2, 64, 3), Blocks.OBSIDIAN.getDefaultState());
        Method mine = AtomicDisassemblerContinuousMining.class.getDeclaredMethod("mine", EntityPlayerMP.class, float.class, float.class,
                float.class, float.class, int.class);
        mine.setAccessible(true);

        AtomicDisassemblerContinuousMining.startedMining(player);
        mine.invoke(null, player, -45F, 0F, 45F, 0F, 1);
        check("The first-click tick leaves no room for a burst packet", world.states.size() == 5);
        world.tick++;
        mine.invoke(null, player, -45F, 0F, 45F, 0F, 1);
        check("One fast sweep harvests the stone in reach while skipping protected and slow blocks",
                world.states.keySet().equals(new HashSet<>(Arrays.asList(world.protectedPos, new BlockPos(-2, 64, 3)))));

        world.tick++;
        BlockPos frontOfSweep = new BlockPos(2, 64, 2), behindSweep = new BlockPos(3, 64, 3), tooFar = new BlockPos(5, 64, 5);
        for (BlockPos block : Arrays.asList(frontOfSweep, behindSweep, tooFar)) world.states.put(block, Blocks.STONE.getDefaultState());
        mine.invoke(null, player, -55F, 0F, 25F, 0F, 1);
        check("A moving sweep revisits an opened ray and mines behind the new opening within reach",
                !world.states.containsKey(frontOfSweep) && !world.states.containsKey(behindSweep) && world.states.containsKey(tooFar));

        world.tick++;
        world.states.clear();
        for (int z = 1; z <= 5; z++) world.states.put(new BlockPos(0, 64, z), Blocks.STONE.getDefaultState());
        mine.invoke(null, player, 0F, 0F, 0F, 0F, 27);
        check("A hold retraces opened space and stops at the protected block without reaching through it",
                world.states.size() == 3 && world.states.containsKey(new BlockPos(0, 64, 5)));
        world.protectedPos = null;
        world.tick++;
        energy.setEnergy(0);
        mine.invoke(null, player, 0F, 0F, 0F, 0F, 27);
        check("A held burst and a direct Meka-Tool break both fail without charge",
                world.states.size() == 3 && item.onBlockStartBreak(player.tool, new BlockPos(0, 64, 3), player));

        energy.setEnergy(energy.getMaxEnergy());
        world.states.clear();
        world.tick++;
        BlockPos front = new BlockPos(0, 64, 1);
        int broken = 0;
        for (int packet = 0; packet < 40; packet++) {
            world.states.put(front, Blocks.GLASS.getDefaultState());
            mine.invoke(null, player, 0F, 0F, 0F, 0F, 1);
            if (!world.states.containsKey(front)) broken++;
        }
        check("Separate held packets share the same 27-break limit", broken == 27);
        world.tick++;
        mine.invoke(null, player, 0F, 0F, 0F, 0F, 1);
        check("The next tick starts with a fresh budget", world.states.isEmpty());

        world.tick++;
        world.states.put(new BlockPos(1, 64, 3), Blocks.GLASS.getDefaultState());
        world.states.put(new BlockPos(3, 64, 3), Blocks.GLASS.getDefaultState());
        player.eye = new Vec3d(3.5, 64.5, 0.5);
        mine.invoke(null, player, 0F, 0F, 0F, 0F, 1);
        check("A moving player can mine a block crossed between the sampled eye positions", world.states.isEmpty());

        world.tick++;
        AtomicDisassemblerContinuousMining.startedMining(player);
        energy.setEnergy(energy.getMaxEnergy());
        IBlockState slime = Blocks.SLIME_BLOCK.getDefaultState();
        BlockPos first = new BlockPos(3, 64, 3);
        world.states.put(first, slime);
        double initial = energy.getEnergy();
        boolean result = AtomicDisassemblerContinuousMining.firstHarvest(player, first, () -> {
            world.states.remove(first);
            return item.onBlockDestroyed(player.tool, world, slime, first, player);
        });
        double paid = initial - energy.getEnergy();
        world.tick++;
        AtomicDisassemblerContinuousMining.finishPreviousTick(player);
        double total = initial - energy.getEnergy();
        check("One instant first click charges up to 27 times the base expense (" + paid + " → " + total + ")",
                result && paid > 0 && Math.abs(total - 27 * paid) < 1e-6);
    }

    @SuppressWarnings("unchecked")
    private static void checkMekaToolAttackEnergy() throws ReflectiveOperationException {
        double reference = MekanismConfig.current().meka.mekaToolEnergyUsageWeapon.val() * 8;
        int base = MekanismConfig.current().meka.mekaToolBaseDamage.val();

        ItemMekaTool item = new ItemMekaTool();
        ItemStack tool = new ItemStack(item);
        item.setModule(tool, MekanismModules.ATTACK_AMPLIFICATION_UNIT);
        Module<ModuleAttackAmplificationUnit> module = (Module<ModuleAttackAmplificationUnit>) item.getModule(tool, MekanismModules.ATTACK_AMPLIFICATION_UNIT);
        ModuleConfigItem<AttackDamage> setting = (ModuleConfigItem<AttackDamage>) module.getConfigItems().stream()
                .filter(option -> option.getName().equals("attack_damage")).findFirst().get();
        setting.set(AttackDamage.MAX);
        IEnergyContainer energy = StorageUtils.getEnergyContainer(tool, 0);
        energy.setEnergy(reference / 2);
        double damage = item.getAttributeModifiers(EntityEquipmentSlot.MAINHAND, tool).get(SharedMonsterAttributes.ATTACK_DAMAGE.getName())
                .iterator().next().getAmount();
        check("Meka-Tool uses its affordable damage at low charge", damage == MekanismConfig.current().meka.mekaToolBaseDamage.val() + 16);

        energy.setEnergy(reference * 2);
        EnchantmentEffect.Hit full = MekaToolEnergy.hit(tool, EnumCreatureAttribute.UNDEFINED, energy.getEnergy());
        check("Damage +32 takes Mekanism's weapon energy, its 2000 J per 4", full.damage == base + 32 && full.energy == reference);
        EntityLivingBase target = (EntityLivingBase) unsafe.allocateInstance(EntityPig.class);
        ThreadLocal<Float> neededHit = (ThreadLocal<Float>) accessibleField(AtomicDisassemblerEnergy.class, "neededHit").get(null);
        neededHit.set(0.5F);
        try {
            module.getCustomInstance().hitEntity(module, tool, target, null);
        } finally {
            neededHit.remove();
        }
        check("Meka-Tool Attack Amplification charges for the needed part of a hit", energy.getEnergy() == reference * 1.5);

        MekanismTweaks.allowAdditiveEnchantModularGear = true;
        MekanismTweaks.energyPerXp = 400;
        tool.addEnchantment(Enchantments.SHARPNESS, 5);
        check("Sharpness V adds 3 times the powered 32 to the Meka-Tool's hit, for the experience to the table's level 2091, Sharpness CXCI's",
                MekaToolEnergy.meleeBonus(tool, EnumCreatureAttribute.UNDEFINED, 1e15) == 96
                        && MekaToolEnergy.hit(tool, EnumCreatureAttribute.UNDEFINED, 1e15).energy == reference + 400 * LevelExperience.to(2091));

        EntityPlayer player = (EntityPlayer) unsafe.allocateInstance(HarvestPlayer.class);
        player.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(1);
        player.getAttributeMap().registerAttribute(SharedMonsterAttributes.ATTACK_SPEED).setBaseValue(4);
        tool.getTagCompound().setInteger("HideFlags", 32);
        boolean damageEnchant = MekanismTweaks.enableDamageAtomicDisassembler;
        MekanismTweaks.energyPerXp = 0;
        try {
            MekanismTweaks.enableDamageAtomicDisassembler = true;
            energy.setEnergy(reference);
            String attack = I18n.translateToLocal("attribute.name.generic.attackDamage");
            String powered = " " + I18n.translateToLocalFormatted("attribute.modifier.equals.0", ItemStack.DECIMALFORMAT.format(base + 32 + 96 + 1), attack);
            check("The item tooltip includes the amplified Sharpness damage", tool.getTooltip(player, ITooltipFlag.TooltipFlags.NORMAL).contains(powered));
            Method shown = VisualStatDisplay.class.getDeclaredMethod("getAttribute", EntityPlayer.class, EntityEquipmentSlot.class, ItemStack.class, Multimap.class, String.class);
            shown.setAccessible(true);
            Object quark = shown.invoke(unsafe.allocateInstance(VisualStatDisplay.class), player, EntityEquipmentSlot.MAINHAND, tool, tool.getAttributeModifiers(EntityEquipmentSlot.MAINHAND), SharedMonsterAttributes.ATTACK_DAMAGE.getName());
            check("Quark's Visual stat display shows the same damage (" + quark + ")", quark.equals((double) base + 32 + 96 + 1));
            MekanismTweaks.enableDamageAtomicDisassembler = false;
            String vanilla = " " + I18n.translateToLocalFormatted("attribute.modifier.equals.0", ItemStack.DECIMALFORMAT.format(base + 32 + 3 + 1), attack);
            check("Turning off Damage Enchantment restores vanilla Sharpness in the tooltip", tool.getTooltip(player, ITooltipFlag.TooltipFlags.NORMAL).contains(vanilla));
        } finally {
            MekanismTweaks.energyPerXp = 400;
            MekanismTweaks.enableDamageAtomicDisassembler = damageEnchant;
        }
    }

    private static void checkBlastOrderAndParticles() {
        BlockPos origin = new BlockPos(10, 64, 10);
        Map<BlockPos, IBlockState> roots = new LinkedHashMap<>();
        for (BlockPos pos : Arrays.asList(origin.east(), origin.north(2), origin.up(), origin, origin.north()))
            roots.put(pos, Blocks.STONE.getDefaultState());
        check("Blast origins are ordered from the struck block by distance and facing", new ArrayList<>(GabaAna.orderedOrigins(null, origin, roots).keySet())
                .equals(Arrays.asList(origin, origin.north(), origin.up(), origin.east(), origin.north(2))));
        roots.clear();
        for (BlockPos pos : Arrays.asList(origin.east(8), origin.up(8), origin.north(8), origin.north(5), origin))
            roots.put(pos, Blocks.STONE.getDefaultState());
        check("Ultimate Blasting preserves the facing order at equal distances", new ArrayList<>(GabaAna.orderedOrigins(null, origin, roots).keySet())
                .equals(Arrays.asList(origin, origin.north(5), origin.north(8), origin.up(8), origin.east(8))));

        AtomicDisassemblerParticles particles = new AtomicDisassemblerParticles();
        for (int i = 0; i < 100; i++) particles.add(Blocks.STONE, 0);
        particles.add(Blocks.DIRT, 0);
        Map<Integer, Integer> counts = new HashMap<>();
        particles.send(AtomicDisassemblerParticles.DEFAULT_LIMIT, counts::put);
        check("A rare variant gets 64 from the cube-root budget", counts.size() == 2
                && counts.get(Block.getIdFromBlock(Blocks.DIRT)) == 64 && counts.get(Block.getIdFromBlock(Blocks.STONE)) == 234);
        AtomicDisassemblerParticles twoChests = new AtomicDisassemblerParticles();
        twoChests.add(Blocks.CHEST, 2);
        twoChests.add(Blocks.CHEST, 2);
        counts.clear();
        twoChests.send(AtomicDisassemblerParticles.MAX_LIMIT, counts::put);
        check("Two chests emit 81 particles even at the maximum setting", counts.size() == 1 && counts.containsValue(81));
    }

    private static void checkMekaSuit() {
        ItemMekaSuitBoots item = new ItemMekaSuitBoots();
        ItemStack boots = new ItemStack(item);
        check("MekaSuit boots without hydraulics keep the ordinary step", Ikistep.stepBoost(boots) == 0);
        item.addModule(boots, MekanismModules.HYDRAULIC_PROPULSION_UNIT);
        check("Ikistep uses the enabled Hydraulic Propulsion Unit's step assist", Ikistep.stepBoost(boots) == 0.5F);
        check("The base step is free and doubling the extra height quadruples the cost",
                Ikistep.stepCost(10, 2, 2) == 0 && Ikistep.stepCost(10, 4, 2) == 10 && Ikistep.stepCost(10, 6, 2) == 40);
        check("air-jump energy is zero at ground level", Ikistep.midairJumpCost(0, 50, 0.6) == 0);
        check("air-jump energy scales by ground distance in normal step heights", Ikistep.midairJumpCost(1.2, 50, 0.6) == 100);
        check("air-jump energy preserves fractional ground distance", Ikistep.midairJumpCost(0.3, 50, 0.6) == 25);
        ((Module<?>) item.getModule(boots, MekanismModules.HYDRAULIC_PROPULSION_UNIT)).setDisabledForce(false);
        check("a disabled Hydraulic Propulsion Unit never assists steps", Ikistep.stepBoost(boots) == 0);
    }

    private static void checkExcavation(TestWorld world) {
        IBlockState grass = Blocks.TALLGRASS.getDefaultState();
        MekanismTweaks.mekaToolBlastingZeroHardness = true;
        configureGabaAna(true, true, false, true, false, 0, 0);
        boolean blastsGrass = MekaToolVeinMining.Blasting.canBlast(world, BlockPos.ORIGIN, grass, GabaAna.of(null));
        MekanismTweaks.mekaToolBlastingZeroHardness = false;
        configureGabaAna(true, true, false, true, false, 0, 0);
        check("Zero hardness is optional for Blasting while negative hardness stays excluded",
                blastsGrass && !MekaToolVeinMining.Blasting.canBlast(world, BlockPos.ORIGIN, grass, GabaAna.of(null))
                        && !MekaToolVeinMining.Blasting.canBlast(world, BlockPos.ORIGIN, Blocks.BEDROCK.getDefaultState(), GabaAna.of(null)));
        MekanismTweaks.mekaToolBlastingZeroHardness = true;
        configureGabaAna(true, true, false, true, false, 0, 0);
        Coord4D first = new Coord4D(0, 64, 0, 0), blast = new Coord4D(6, 64, 0, 0);
        Set<Coord4D> found = new HashSet<>();
        Map<Integer, Integer> depths = new LinkedHashMap<>();
        Search<Object> search = new Search<>(first, found, 20, GabaAna.of(null), true, -1, world);
        MekaToolVeinMining.Range range = new MekaToolVeinMining.Range(Arrays.asList(first.getPos(), blast.getPos()), 2);
        search.limitRange(coord -> range.contains(coord.x, coord.y, coord.z));
        check("Excavation includes horizontal corners with no vertical limit",
                range.contains(2, 255, 2) && range.contains(2, 0, 2) && !range.contains(3, 64, 3));
        MekaToolVeinMining.Range tiers = new MekaToolVeinMining.Range(Arrays.asList(first.getPos(), first.getPos().add(2, 5, 0)), 2);
        check("A column reached from any origin accepts blocks above and below that origin",
                tiers.contains(2, 62, 0) && tiers.contains(2, 61, 0) && tiers.contains(3, 66, 0) && tiers.contains(3, 67, 0));
        search.recordDepth((coord, depth) -> depths.put(coord.x, depth));
        Candidate<Object> match = new Candidate<>(null, OreNames.EMPTY, null, null, null);
        search.follow(Arrays.asList(new Candidate<>(first, OreNames.EMPTY, null, null, null), new Candidate<>(blast, OreNames.EMPTY, null, null, null)),
                (active, pos) -> pos.y == 64 && pos.z == 0 && pos.x >= 0 && pos.x <= 6 ? match : Candidate.skip(),
                (from, to, ores) -> true, null, null);
        check("the strike and blast are both depth-zero seeds, with chains bounded by distance",
                found.size() == 6 && depths.size() == 4 && Integer.valueOf(2).equals(depths.get(2)) && Integer.valueOf(2).equals(depths.get(4)) && !depths.containsKey(3));
        check("excavation honours DFS with the module distance limit", new ArrayList<>(depths.keySet()).equals(Arrays.asList(1, 2, 5, 4)));

        found.clear();
        depths.clear();
        Search<Object> plane = new Search<>(first, found, 20, GabaAna.of(null), true, -1, world);
        plane.prepareOrigins(false, false, null);
        plane.limitRange(coord -> range.contains(coord.x, coord.y, coord.z));
        plane.recordDepth((coord, depth) -> depths.put(coord.x, depth));
        plane.follow(Arrays.asList(new Candidate<>(first, OreNames.EMPTY, null, null, null), new Candidate<>(blast, OreNames.EMPTY, null, null, null)),
                (active, pos) -> pos.y == 64 && pos.z == 0 && pos.x >= 0 && pos.x <= 6 ? match : Candidate.skip(),
                (from, to, ores) -> true, null, null);
        check("DFS advances both blasting origins before drilling further from either", new ArrayList<>(depths.keySet()).equals(Arrays.asList(1, 5, 2, 4)));

        Set<Coord4D> grouped = new LinkedHashSet<>();
        Search<Integer> groupSearch = new Search<>(first, grouped, 0, GabaAna.of(null), true, -1, world);
        int[] groups = {0};
        groupSearch.limitExtraBlocks((count, roots) -> groups[0] = count);
        List<Candidate<Integer>> seeds = Arrays.asList(new Candidate<>(first, OreNames.EMPTY, 0, null, null),
                new Candidate<>(blast, OreNames.EMPTY, 2, null, null),
                new Candidate<>(new Coord4D(10, 64, 0, 0), OreNames.EMPTY, 1, null, null),
                new Candidate<>(new Coord4D(18, 64, 0, 0), OreNames.EMPTY, 4, null, null));
        groupSearch.follow(seeds, (active, candidate) -> new Candidate<>(null, OreNames.EMPTY, 0, null, null),
                (from, to, ores) -> Math.abs(from - to) <= 1, null, null);
        check("The budget groups remote seeds transitively and counts only additional blocks", groups[0] == 2 && grouped.size() == 6);

        grouped.clear();
        Search<Object> normalVein = new Search<>(first, grouped, 0, GabaAna.of(null), false, -1, world);
        normalVein.prepareOrigins(false, true, null);
        normalVein.limitExtraBlocks((count, roots) -> {
            groups[0] = count;
            return 2;
        });
        ItemStack ore = new ItemStack(Blocks.IRON_ORE);
        net.minecraftforge.oredict.OreDictionary.registerOre("oreIron", ore);
        OreNames oreNames = normalVein.ores(ore);
        Coord4D aimedOre = new Coord4D(first.x + 1, first.y, first.z, first.dimensionId);
        Coord4D distantOre = new Coord4D(blast.x + 1, blast.y, blast.z, blast.dimensionId);
        normalVein.follow(Arrays.asList(new Candidate<>(first, oreNames, null, null, null),
                        new Candidate<>(blast, oreNames, null, null, null)),
                (active, candidate) -> candidate.equals(aimedOre) || candidate.equals(distantOre)
                        ? new Candidate<>(null, oreNames, null, null, null) : Candidate.skip(),
                (from, to, ores) -> false, null, null);
        check("Normal Vein spreads from both eligible ores in the blasting plane",
                groups[0] == 1 && grouped.size() == 4 && grouped.contains(aimedOre) && grouped.contains(distantOre));

        for (boolean extended : new boolean[]{false, true}) {
            grouped.clear();
            Search<Integer> aimed = new Search<>(first, grouped, 0, GabaAna.of(null), extended, -1, world);
            aimed.prepareOrigins(true, !extended, null);
            aimed.limitExtraBlocks((count, roots) -> {
                groups[0] = count;
                return 3;
            });
            List<Coord4D> seedsFromAim = new ArrayList<>();
            aimed.recordSeeds(seedsInUse -> seedsInUse.forEach(seed -> seedsFromAim.add(seed.position())));
            Coord4D chainedBlast = new Coord4D(first.x, first.y + 1, first.z, first.dimensionId);
            Coord4D chainedOre = new Coord4D(first.x, first.y + 2, first.z, first.dimensionId);
            Coord4D otherKind = new Coord4D(first.x + 3, first.y, first.z, first.dimensionId);
            aimed.follow(Arrays.asList(new Candidate<>(first, oreNames, 0, null, null), new Candidate<>(chainedBlast, oreNames, 0, null, null),
                            new Candidate<>(otherKind, OreNames.EMPTY, 1, null, null), new Candidate<>(blast, oreNames, 0, null, null)),
                    (active, candidate) -> candidate.equals(distantOre) || candidate.equals(chainedOre) || candidate.equals(aimedOre)
                            ? new Candidate<>(null, oreNames, 0, null, null) : Candidate.skip(),
                    (from, to, ores) -> from.equals(to), null, null);
            check((extended ? "Extended" : "Normal") + " Vein starts from the Blasting positions of the same kind at any distance (" + seedsFromAim + "; found " + grouped + ")",
                    groups[0] == 1 && seedsFromAim.equals(Arrays.asList(first, chainedBlast, blast)) && !grouped.contains(otherKind)
                            && grouped.contains(aimedOre) && grouped.contains(chainedOre) && grouped.contains(distantOre));
        }

        grouped.clear();
        Search<Integer> extendedPlane = new Search<>(first, grouped, 0, GabaAna.of(null), true, -1, world);
        extendedPlane.prepareOrigins(false, false, null);
        extendedPlane.limitExtraBlocks((count, roots) -> {
            groups[0] = count;
            return 0;
        });
        List<Coord4D> planeSeeds = new ArrayList<>();
        extendedPlane.recordSeeds(seedsInUse -> seedsInUse.forEach(seed -> planeSeeds.add(seed.position())));
        Coord4D near = new Coord4D(1, 64, 0, 0);
        extendedPlane.follow(new ArrayList<>(Arrays.asList(new Candidate<>(first, OreNames.EMPTY, 0, null, null),
                        new Candidate<>(near, OreNames.EMPTY, 1, null, null), new Candidate<>(blast, OreNames.EMPTY, 0, null, null))),
                (active, candidate) -> Candidate.skip(), (from, to, ores) -> from.equals(to), null, null);
        check("When the entire blast plane starts veins, every direct block seeds its series and only distinct series increase the budget",
                groups[0] == 2 && planeSeeds.equals(Arrays.asList(first, near, blast)));

        grouped.clear();
        List<Coord4D> directAttempts = new ArrayList<>();
        new GabaAna.Harvest(null, coord -> {
            directAttempts.add(coord);
            return coord.equals(near) ? GabaAna.Harvest.Result.SKIP : GabaAna.Harvest.Result.MINED;
        }).during(() -> {
            Search<Integer> protectedPlane = new Search<>(first, grouped, 0, GabaAna.of(null), true, -1, world);
            protectedPlane.prepareOrigins(false, false, null);
            protectedPlane.limitExtraBlocks((count, roots) -> {
                groups[0] = count;
                return 0;
            });
            protectedPlane.follow(Arrays.asList(new Candidate<>(first, OreNames.EMPTY, 0, null, null),
                            new Candidate<>(near, OreNames.EMPTY, 1, null, null), new Candidate<>(blast, OreNames.EMPTY, 2, null, null)),
                    (active, candidate) -> Candidate.skip(), (from, to, ores) -> Math.abs(from - to) <= 1, null, null);
            return null;
        });
        check("Blasting tests protection once and groups only the successfully harvested roots",
                directAttempts.equals(Arrays.asList(near, blast)) && groups[0] == 2 && grouped.contains(blast) && !grouped.contains(near));

        found.clear();
        Search<Object> resumed = new Search<>(first, found, 2, GabaAna.of(null), true, -1, world);
        resumed.limitTime(0);
        resumed.follow(new Candidate<>(first, OreNames.EMPTY, null, null, null),
                (active, candidate) -> candidate.equals(near) || candidate.equals(new Coord4D(2, 64, 0, 0)) ? match : Candidate.skip(),
                (from, to, ores) -> true, null, null);
        boolean paused = resumed.hasRemaining() && found.equals(Collections.singleton(first));
        check("Preview resumes the same search after its frame budget expires", paused && resumed.resume(1_000_000_000L)
                && !resumed.hasRemaining() && found.size() == 3);

        found.clear();
        Coord4D end = new Coord4D(2, 64, 0, 0);
        Set<Coord4D> winding = new HashSet<>(Arrays.asList(new Coord4D(0, 64, -1, 0), new Coord4D(1, 64, -1, 0),
                new Coord4D(1, 64, 0, 0), end));
        Search<Object> windingSearch = new Search<>(first, found, 20, GabaAna.of(null), true, -1, world);
        windingSearch.limitRange(coord -> range.contains(coord.x, coord.y, coord.z));
        Map<Coord4D, Integer> windingDepths = new HashMap<>();
        windingSearch.recordDepth(windingDepths::put);
        windingSearch.follow(new Candidate<>(first, OreNames.EMPTY, null, null, null),
                (active, pos) -> winding.contains(pos) ? match : Candidate.skip(),
                (from, to, ores) -> true, null, null);
        check("encountering an in-range block after more steps than the radius is allowed", Integer.valueOf(4).equals(windingDepths.get(end)));

        found.clear();
        GabaAna.Harvest harvest = new GabaAna.Harvest(null, pos -> pos.x == 2 ? GabaAna.Harvest.Result.SKIP : GabaAna.Harvest.Result.MINED);
        harvest.during(() -> {
            new Search<Object>(first, found, 20, GabaAna.of(null), true, -1, world).follow(new Candidate<>(first, OreNames.EMPTY, null, null, null),
                    (active, pos) -> pos.y == 64 && pos.z == 0 && pos.x > 0 && pos.x < 5 ? match : Candidate.skip(),
                    (from, to, ores) -> true, null, null);
            return null;
        });
        check("Harvest feedback excludes failed blocks and their branches", found.size() == 2 && found.contains(new Coord4D(1, 64, 0, 0)));

        Coord4D root = new Coord4D(15, 64, 15, 0), nearGap = new Coord4D(18, 64, 15, 0);
        Coord4D protectedBlock = new Coord4D(19, 64, 16, 0), diagonal = new Coord4D(20, 65, 17, 0);
        Coord4D farGap = new Coord4D(29, 65, 17, 0);
        List<Coord4D> positions = Arrays.asList(nearGap, protectedBlock, diagonal, farGap);
        for (boolean dfs : new boolean[]{false, true}) {
            configureGabaAna(true, true, false, dfs, false, 0, 10);
            Map<Coord4D, Double> charged = new HashMap<>();
            found.clear();
            new GabaAna.Harvest(null, pos -> {
                if (pos.equals(protectedBlock)) return GabaAna.Harvest.Result.SKIP;
                charged.put(pos, GabaAna.Harvest.jumpSquared());
                return GabaAna.Harvest.Result.MINED;
            }).during(() -> {
                Search<Object> nearest = new Search<>(root, found, 20, GabaAna.of(null), true, -1, world);
                nearest.follow(new Candidate<>(root, OreNames.EMPTY, null, null, null),
                        (active, pos) -> positions.contains(pos) ? match : Candidate.skip(), (from, to, ores) -> true, null, null);
                return null;
            });
            check((dfs ? "DFS" : "BFS") + " charges the nearest successful link across diagonal and section boundaries",
                    charged.size() == 3 && Double.valueOf(9).equals(charged.get(nearGap))
                            && Double.valueOf(4).equals(charged.get(diagonal)) && Double.valueOf(81).equals(charged.get(farGap)));
        }
        configureGabaAna(true, true, false, true, false, 0, 0);

    }

    private static void checkExtraHarvest() throws Exception {
        HarvestWorld blocks = (HarvestWorld) unsafe.allocateInstance(HarvestWorld.class);
        blocks.tiles = Collections.singletonMap(BlockPos.ORIGIN, new TileEntity() {});
        HarvestPlayer player = (HarvestPlayer) unsafe.allocateInstance(HarvestPlayer.class);
        player.world = blocks;
        Field manager = EntityPlayerMP.class.getField("interactionManager");
        manager.setAccessible(true);
        manager.set(player, new PlayerInteractionManager(null));

        List<String> calls = new ArrayList<>();
        player.tool = new ItemStack(new Item() {
            @Override public boolean onBlockStartBreak(ItemStack tool, BlockPos pos, EntityPlayer player) {
                calls.add("start");
                return false;
            }
            @Override public boolean onBlockDestroyed(ItemStack tool, World world, IBlockState state, BlockPos pos, EntityLivingBase player) {
                calls.add("tool");
                return false; // The test item has no registered use stat.
            }
        });
        blocks.state = new Block(Material.WOOD) {
            @Override public boolean canHarvestBlock(IBlockAccess world, BlockPos pos, EntityPlayer player) { return true; }
            @Override public boolean removedByPlayer(IBlockState state, World world, BlockPos pos, EntityPlayer player, boolean harvest) {
                calls.add("remove");
                return true;
            }
            @Override public void harvestBlock(World world, EntityPlayer player, BlockPos pos, IBlockState state, TileEntity tile, ItemStack tool) {
                calls.add("drops");
            }
        }.getDefaultState();
        ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
        // The dev runner omits Forge's transformer that makes BreakEvent cancelable.
        Method harvest = AtomicDisassemblerHarvest.class.getDeclaredMethod("harvestBlock", EntityPlayerMP.class, BlockPos.class, ItemStack.class, boolean.class, int.class);
        harvest.setAccessible(true);
        boolean mined = (boolean) harvest.invoke(null, player, BlockPos.ORIGIN, tool, true, 0);
        check("PlayerAction invokes the actual held tool before removing and harvesting the block", mined && calls.equals(Arrays.asList("start", "tool", "remove", "drops")));
        calls.clear();
        mined = (boolean) harvest.invoke(null, player, BlockPos.ORIGIN, tool, false, 0);
        check("Mekanism rules remove and harvest the block without player tool callbacks", mined && calls.equals(Arrays.asList("remove", "drops")));
    }

    private static void checkMekaToolVeinCallback() throws ReflectiveOperationException {
        HarvestWorld world = (HarvestWorld) unsafe.allocateInstance(HarvestWorld.class);
        BurstPlayer player = (BurstPlayer) unsafe.allocateInstance(BurstPlayer.class);
        player.world = world;
        Field manager = EntityPlayerMP.class.getField("interactionManager");
        manager.setAccessible(true);
        manager.set(player, new PlayerInteractionManager(null));
        ItemMekaTool item = new ItemMekaTool();
        ItemStack tool = new ItemStack(item);
        player.tool = tool;
        item.addModule(tool, MekanismModules.SHEARING_UNIT);
        IEnergyContainer energy = StorageUtils.getEnergyContainer(tool, 0);
        energy.setEnergy(energy.getMaxEnergy());
        BlockPos pos = BlockPos.ORIGIN;
        world.state = Blocks.STONE.getDefaultState();
        double stored = energy.getEnergy();
        item.onBlockDestroyed(tool, world, world.state, pos, player);
        check("Meka-Tool still charges a normal break", energy.getEnergy() < stored);

        double beforeVein = energy.getEnergy();
        GabaAna.Harvest harvest = new GabaAna.Harvest(player, coord -> {
            item.onBlockDestroyed(tool, world, world.state, pos, player);
            return GabaAna.Harvest.Result.MINED;
        });
        Coord4D origin = new Coord4D(pos, 0);
        harvest.during(() -> harvest.breakBlock(origin));
        check("A vein's Meka-Tool callback leaves charging to the harvest", energy.getEnergy() == beforeVein);
        world.state = Blocks.TRIPWIRE.getDefaultState();
        harvest.during(() -> harvest.breakBlock(origin));
        check("The Meka-Tool still disarms a tripwire during a vein harvest",
                world.state.getValue(BlockTripWire.DISARMED) && energy.getEnergy() == beforeVein);
    }

    private static class HarvestWorld extends TestWorld {
        IBlockState state;

        @Override public IBlockState getBlockState(BlockPos pos) { return state; }
        @Override public boolean setBlockState(BlockPos pos, IBlockState state, int flags) {
            this.state = state;
            return true;
        }
    }

    private static class HarvestPlayer extends FakePlayer {
        ItemStack tool;

        HarvestPlayer() { super(null, null); }

        @Override public ItemStack getHeldItemMainhand() { return tool; }

        @Override public boolean isSneaking() { return false; }
    }

    private static class BurstPlayer extends HarvestPlayer {

        private Vec3d eye;

        @Override public boolean isEntityAlive() { return true; }
        @Override public Vec3d getPositionEyes(float partialTicks) { return eye == null ? new Vec3d(0.5, 64.5, 0.5) : eye; }
        // The game applies Mekanism's access transformer to the Block field used by getDestroySpeed.
        @Override public float getDigSpeed(IBlockState state, BlockPos pos) { return StorageUtils.getStoredEnergy(tool) > 0 ? 432 : 1; }
        @Override public boolean canHarvestBlock(IBlockState state) { return true; }

    }

    private static class BurstWorld extends WorldServer {

        Map<BlockPos, IBlockState> states;
        BurstServer server;
        WorldBorder border;
        BlockPos protectedPos;
        long tick;
        int blockReads;
        BlockingQueue<Runnable> tasks;

        BurstWorld() { super(null, null, null, 0, null); }

        @Override public MinecraftServer getMinecraftServer() { return server; }
        @Override public WorldBorder getWorldBorder() { return border; }
        @Override public boolean isBlockLoaded(BlockPos pos) { return true; }
        @Override public long getTotalWorldTime() { return tick; }
        @Override public WorldType getWorldType() { return WorldType.DEFAULT; }
        @Override public ListenableFuture<Object> addScheduledTask(Runnable task) {
            tasks.add(task);
            return Futures.immediateFuture(null);
        }
        @Override public IBlockState getBlockState(BlockPos pos) {
            blockReads++;
            return states.getOrDefault(pos, Blocks.AIR.getDefaultState());
        }

    }

    private static class BurstServer extends DedicatedServer {

        BurstServer() { super(null, null, null, null, null, null); }

        @Override public boolean isBlockProtected(World world, BlockPos pos, EntityPlayer player) {
            return pos.equals(((BurstWorld) world).protectedPos);
        }

    }

    private static class SilentConnection extends NetHandlerPlayServer {

        SilentConnection() { super(null, null, null); }

        @Override public void sendPacket(Packet<?> packetIn) {
        }

    }

    private static void checkWidePreview() throws Exception {
        PreviewWorld world = (PreviewWorld) unsafe.allocateInstance(PreviewWorld.class);
        Chunk chunk = new Chunk(world, 0, 0);
        world.chunk = chunk;
        world.chunks = new ChunkProviderClient(world) {
            @Override public Chunk getLoadedChunk(int x, int z) {
                world.chunkLookups++;
                return x == 0 && z == 0 ? chunk : null;
            }
        };
        IBlockState stone = Blocks.STONE.getDefaultState();
        ExtendedBlockStorage section = new ExtendedBlockStorage(64, false);
        chunk.getBlockStorageArray()[4] = section;
        for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) section.set(x, y, z, stone);
        BlockPos pos = new BlockPos(8, 72, 8);
        MekaToolVeinMining.Blasting wall = new MekaToolVeinMining.Blasting(world, pos, EnumFacing.NORTH, null, 3, true, GabaAna.of(null));
        MekaToolVeinMining.Blasting floor = new MekaToolVeinMining.Blasting(world, pos, EnumFacing.UP, null, 3, true, GabaAna.of(null));
        check("Side Blasting uses CEu's wall shape starting one below the aim; top Blasting stays flat",
                wall.size() == 49 && wall.containsKey(pos.down()) && wall.containsKey(pos.up(5)) && !wall.containsKey(pos.down(2))
                        && floor.size() == 49 && floor.containsKey(pos.north(3)) && !floor.containsKey(pos.up()));
        Coord4D origin = new Coord4D(pos.getX(), pos.getY(), pos.getZ(), 0);
        HarvestPlayer player = (HarvestPlayer) unsafe.allocateInstance(HarvestPlayer.class);
        player.world = world;
        player.tool = new ItemStack(Items.DIAMOND_PICKAXE);
        check("Normal Vein eligibility uses the aimed block's Ore Dictionary entry",
                !GabaAna.of(player).matchesVein(new ItemStack(Blocks.STONE))
                        && GabaAna.of(player).matchesVein(new ItemStack(Blocks.IRON_ORE)));
        MekaToolPreview aimPreview = new MekaToolPreview();
        aimPreview.get(world, player, player.tool, pos, stone, EnumFacing.UP, () -> Collections.singletonMap(pos, stone));
        BlockPos moved = pos.east();
        check("Preview updates after the aim moves within a single world tick",
                aimPreview.get(world, player, player.tool, moved, stone, EnumFacing.UP, () -> Collections.singletonMap(moved, stone)).containsKey(moved));
        int previousNeighbors = GabaAna.neighborRange();
        try {
            GabaAna.setNeighborRange(previousNeighbors == 2 ? 1 : 2);
            check("Preview recalculates when the shared neighbor range changes",
                    aimPreview.get(world, player, player.tool, moved, stone, EnumFacing.UP, Collections::emptyMap).isEmpty());
        } finally {
            GabaAna.setNeighborRange(previousNeighbors);
        }
        ItemStack meka = new ItemStack(new ItemMekaTool());
        IEnergyContainer previewEnergy = StorageUtils.getEnergyContainer(meka, 0);
        previewEnergy.setEnergy(1000);
        MekaToolPreview progressive = new MekaToolPreview();
        AtomicDisassemblerSearch pendingPreview = new AtomicDisassemblerSearch(player, meka, null, origin, true, 1, -1, null);
        Object2IntLinkedOpenHashMap<BlockPos> raw = new Object2IntLinkedOpenHashMap<>();
        raw.put(pos, 0);
        Search<Object> progressiveSearch = new Search<>(origin, new LinkedHashSet<>(), 1, GabaAna.of(null), true, -1, world);
        progressiveSearch.recordCostDistances((candidate, distance) -> raw.put(candidate.getPos(), distance));
        progressiveSearch.limitTime(1);
        progressiveSearch.follow(new Candidate<>(origin, OreNames.EMPTY, null, stone, null), (active, candidate) ->
                new Candidate<>(null, OreNames.EMPTY, null, stone, null), (from, to, ores) -> true);
        accessibleField(AtomicDisassemblerSearch.class, "search").set(pendingPreview, progressiveSearch);
        Map<BlockPos, IBlockState> firstFrame = progressive.get(world, player, meka, pos, stone, null, () -> {
            check("The first frame reads the search's own candidate map", MekaToolPreview.keepSearch(pendingPreview, raw) == raw);
            return Collections.singletonMap(pos, stone);
        });
        previewEnergy.setEnergy(1100);
        progressive.get(world, player, meka, pos, stone, null, () -> {
            Object2IntMap<BlockPos> resumed = MekaToolPreview.resumeTargets();
            check("A charge change retains the previous preview traversal and resumes its next candidate",
                    firstFrame.size() == 1 && resumed == raw && resumed.size() == 2);
            return Collections.singletonMap(pos, stone);
        });
        ItemMekaTool tool = (ItemMekaTool) meka.getItem();
        accessibleField(World.class, "worldBorder").set(world, new WorldBorder());
        previewEnergy.setEnergy(0);
        check("An unaffordable preview leaves its search candidates intact",
                MekaToolPreview.affordableBlocks(tool, world, player, meka, pos, stone, raw).isEmpty() && raw.size() == 2);
        previewEnergy.setEnergy(1100);
        MekaToolPreview fullyPowered = new MekaToolPreview();
        Map<BlockPos, IBlockState> fullPreview = fullyPowered.get(world, player, meka, pos, stone, null, () -> {
            MekaToolPreview.recordFullBudget(900);
            return Collections.singletonMap(pos, stone);
        });
        previewEnergy.setEnergy(1050);
        check("A fully affordable preview survives charging and discharging",
                fullyPowered.get(world, player, meka, pos, stone, null,
                        () -> { throw new AssertionError("fully affordable preview was repeated"); }) == fullPreview);
        previewEnergy.setEnergy(1200);
        check("Recharging a fully affordable preview keeps the same result",
                fullyPowered.get(world, player, meka, pos, stone, null,
                        () -> { throw new AssertionError("recharging repeated the preview"); }) == fullPreview);
        previewEnergy.setEnergy(800);
        check("Dropping below the full budget updates the affordable preview",
                fullyPowered.get(world, player, meka, pos, stone, null, Collections::emptyMap).isEmpty());
        MekaToolPreview tracked = MekaToolPreview.client;
        Map<BlockPos, IBlockState> trackedPreview = tracked.get(world, player, meka, pos, stone, null, () -> {
            MekaToolPreview.observe(new BlockPos(32, 80, 0));
            return Collections.singletonMap(pos, stone);
        });
        MekaToolPreview.changed(world, 2, 0, 1 << 4);
        MekaToolPreview.changed(world, 5, 0, 1 << 5);
        check("Updates outside the preview's observed sections preserve the search",
                tracked.get(world, player, meka, pos, stone, null,
                        () -> { throw new AssertionError("unrelated section invalidated the preview"); }) == trackedPreview);
        MekaToolPreview.changed(world, 2, 0, 1 << 5);
        check("A previously inspected section invalidates the preview, including an empty section",
                tracked.get(world, player, meka, pos, stone, null, Collections::emptyMap).isEmpty());
        for (boolean dfs : new boolean[]{true, false}) {
            configureGabaAna(true, true, false, dfs, false, 512, 127);
            Set<Coord4D> found = new HashSet<>();
            int[] inspections = {0};
            world.chunkLookups = 0;
            MekaToolPreview preview = new MekaToolPreview();
            long start = System.nanoTime();
            Map<BlockPos, IBlockState> visible = preview.get(world, player, player.tool, pos, stone, null, () -> {
                Search<Object> search = new Search<>(origin, found, 1023, GabaAna.of(null), true, -1, world);
                search.follow(new Candidate<>(origin, OreNames.EMPTY, null, stone, null), (current, candidate) -> {
                    inspections[0]++;
                    return current.inspectionChunk() == chunk ? new Candidate<>(null, OreNames.EMPTY, null, stone, null) : Candidate.skip();
                }, (from, to, ores) -> true, null);
                Map<BlockPos, IBlockState> surface = new HashMap<>();
                for (Coord4D target : found) surface.put(target.getPos(), stone);
                return surface;
            });
            String mode = dfs ? "DFS" : "BFS";
            long elapsed = (System.nanoTime() - start) / 1_000_000;
            check(mode + " range-127 preview reaches the cap without inspecting unloaded or empty sections (" + elapsed + " ms, "
                    + inspections[0] + " inspections, " + world.chunkLookups + " chunk lookups)", found.size() == 1024 && inspections[0] <= 1023);
            check(mode + " preview reuses its surface within the same frame inputs", preview.get(world, player, player.tool, pos, stone, null,
                    () -> { throw new AssertionError("preview searched twice"); }) == visible);
        }
        configureGabaAna(true, true, false, true, false, 512, 2);
    }

    private static class PreviewWorld extends TestWorld implements MekaToolPreview.ClientWorld {
        Chunk chunk;
        IChunkProvider chunks;
        int chunkLookups;

        @Override public int getHeight() { return 256; }
        @Override public WorldType getWorldType() { return WorldType.DEFAULT; }
        @Override public IChunkProvider getChunkProvider() { return chunks; }
        @Override public IBlockState getBlockState(BlockPos pos) {
            return (pos.getX() >> 4) == 0 && (pos.getZ() >> 4) == 0 ? chunk.getBlockState(pos) : Blocks.AIR.getDefaultState();
        }
    }

    private static void checkExcavationTimings() throws Exception {
        SurveyWorld world = (SurveyWorld) unsafe.allocateInstance(SurveyWorld.class);
        world.chunks = new HashMap<>();
        world.tiles = new HashMap<>();
        Field provider = World.class.getField("provider");
        provider.setAccessible(true);
        provider.set(world, new net.minecraft.world.WorldProviderSurface());
        Field random = World.class.getField("rand");
        random.setAccessible(true);
        random.set(world, new java.util.Random(1));
        IBlockState stone = Blocks.STONE.getDefaultState();
        ItemStack pick = new ItemStack(Blocks.STONE);
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            Chunk chunk = new Chunk(world, x, z);
            ExtendedBlockStorage layer = new ExtendedBlockStorage(64, false);
            chunk.getBlockStorageArray()[4] = layer;
            if (x != 0 || z != 0)
                for (int a = 0; a < 16; a++) for (int b = 0; b < 16; b++) for (int c = 0; c < 16; c++) layer.set(a, b, c, stone);
            world.chunks.put(ChunkPos.asLong(x, z), chunk);
        }
        world.providerChunks = new ChunkProviderClient(world) {
            @Override public Chunk getLoadedChunk(int x, int z) { return world.chunks.get(ChunkPos.asLong(x, z)); }
        };
        HarvestPlayer player = (HarvestPlayer) unsafe.allocateInstance(HarvestPlayer.class);
        player.world = world;
        player.tool = new ItemStack(Items.DIAMOND_PICKAXE);
        BlockPos origin = new BlockPos(8, 72, 8);
        Coord4D start = new Coord4D(origin, 0);
        List<BlockPos> cube = new ArrayList<>();
        for (BlockPos pos : BlockPos.getAllInBox(origin.add(-2, -2, -2), origin.add(2, 2, 2))) cube.add(pos);
        MekaToolVeinMining.Range radius = new MekaToolVeinMining.Range(Collections.singletonList(origin), 2);
        Field traversal = accessibleField(AtomicDisassemblerSearch.class, "search");
        for (int neighbors : new int[]{22, 127}) {
            configureGabaAna(true, true, false, true, false, 512, neighbors);
            for (boolean mine : new boolean[]{false, true}) {
                long[] before = new long[5], after = new long[5];
                for (int run = -1; run < before.length; run++) {
                    for (boolean optimized : new boolean[]{false, true}) {
                        cube.forEach(pos -> world.set(pos, stone));
                        Supplier<Set<Coord4D>> find = () -> GabaAna.mining(player, player.tool, start, () -> {
                            AtomicDisassemblerSearch search = new AtomicDisassemblerSearch(player, player.tool, null, start, true, 127, -1, null);
                            if (optimized) search.excavation(2, false, null, block -> {});
                            else {
                                try {
                                    ((Search<?>) traversal.get(search)).limitRange(coord -> radius.contains(coord.x, coord.y, coord.z));
                                } catch (IllegalAccessException e) {
                                    throw new AssertionError(e);
                                }
                            }
                            return search.find(start, stone, pick);
                        });
                        long started = System.nanoTime();
                        Set<Coord4D> found = mine ? new GabaAna.Harvest(player, coord -> {
                            world.set(coord.getPos(), Blocks.AIR.getDefaultState());
                            return GabaAna.Harvest.Result.MINED;
                        }).during(find) : find.get();
                        if (found.size() != cube.size()) throw new AssertionError("Expected " + cube.size() + " stone blocks, got " + found.size());
                        if (run >= 0) (optimized ? after : before)[run] = System.nanoTime() - started;
                    }
                }
                Arrays.sort(before);
                Arrays.sort(after);
                check("±" + neighbors + (mine ? " search with writes" : " preview search") + ", 25 populated sections, median ms "
                        + String.format(java.util.Locale.ROOT, "%.2f → %.2f", before[2] / 1e6, after[2] / 1e6), true);
            }
        }
        Chunk far = new Chunk(world, (origin.getX() + 512) >> 4, origin.getZ() >> 4);
        far.getBlockStorageArray()[4] = new ExtendedBlockStorage(64, false);
        world.chunks.put(ChunkPos.asLong(far.x, far.z), far);
        BlockPos within = origin.east(512);
        IBlockState ore = Blocks.IRON_ORE.getDefaultState();
        world.set(origin.east(), ore);
        world.set(within, ore);
        world.set(within.east(), ore);
        OreVisualScan scan = OreVisualScan.scan(world, world.chunks.values(), origin, 512, name -> -1);
        check("Ore Visual finds ore at radius 512 but not outside", scan.count() == 2 && scan.at(origin.east()) != null && scan.at(within) != null);
        for (int x = 1; x <= 10; x++)
            for (int z = 1; z <= 10; z++)
                for (int y = 1; y <= 3; y++) world.set(origin.add(x, y, z), ore);
        OreVisualScan next = OreVisualScan.scan(world, world.chunks.values(), origin, 32, name -> -1);
        check("Ore Visual sees what changed since, and more than 256 ores", next.count() == 301 && next.at(origin.east()) != null);
        check("Those between two radii are as far", next.between(origin, 5, 9).size() == next.between(origin, 0, 9).size() - next.between(origin, 0, 5).size()
                && next.between(origin, 5, 9).stream().allMatch(found -> found.getPos().distanceSq(origin) > 25 && found.getPos().distanceSq(origin) <= 81));
        check("Only the sections that changed are sent", new OreVisualScan.Message(origin, OreVisualScan.scan(world, world.chunks.values(), origin, 32, name -> -1), next).changed.isEmpty());
        configureGabaAna(true, true, false, true, false, 512, 2);
    }

    private static class SurveyWorld extends TestWorld implements MekaToolPreview.ClientWorld {

        Map<Long, Chunk> chunks;
        IChunkProvider providerChunks;

        @Override public int getHeight() { return 256; }
        @Override public WorldType getWorldType() { return WorldType.DEFAULT; }
        @Override public IChunkProvider getChunkProvider() { return providerChunks; }

        @Override public IBlockState getBlockState(BlockPos pos) {
            Chunk chunk = chunks.get(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
            return chunk == null ? Blocks.AIR.getDefaultState() : chunk.getBlockState(pos);
        }

        void set(BlockPos pos, IBlockState state) {
            chunks.get(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4)).getBlockStorageArray()[4]
                    .set(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, state);
        }

    }

    private static TileEntityDigitalMiner miner() throws Exception {
        TestWorld world = (TestWorld) unsafe.allocateInstance(TestWorld.class);
        world.tiles = new HashMap<>();
        TileEntityDigitalMiner miner = new TileEntityDigitalMiner();
        miner.setWorld(world);
        miner.setPos(BlockPos.ORIGIN);
        world.tiles.put(BlockPos.ORIGIN, miner);
        return miner;
    }

    private static boolean packetOverflow(TileEntityDigitalMiner miner) {
        TileNetworkList data = miner.getSmallPacket(new TileNetworkList());
        return Boolean.TRUE.equals(data.get(data.size() - 1));
    }

    private static class StoneWorld extends TestWorld {

        @Override
        public IBlockState getBlockState(BlockPos pos) {
            return Blocks.STONE.getDefaultState();
        }

    }

}
