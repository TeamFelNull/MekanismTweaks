import net.minecraft.block.Block;

/** A block and its metadata, for the tests of blocks in a world. */
public class BlockState {

    final Block block;
    final int meta;

    BlockState(Block block, int meta) {
        this.block = block;
        this.meta = meta;
    }

}
