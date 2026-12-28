package dev.aurora;

import net.minecraft.block.BlockState;
import net.minecraft.command.argument.BlockArgumentParser;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.*;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.nio.file.Path;
import java.util.*;

/** Reads Litematica (.litematic) and Sponge (.schem v2/v3) files. */
class Schem {
    int w, h, l;
    final Map<BlockPos, BlockState> blocks = new HashMap<>();
    final Map<BlockPos, Map<Integer, ItemStack>> items = new HashMap<>();

    static Schem load(Path file) throws Exception {
        NbtCompound root = NbtIo.readCompressed(file, NbtSizeTracker.ofUnlimitedBytes());
        Schem s = new Schem();
        if (file.toString().endsWith(".litematic")) s.litematic(root);
        else s.sponge(root);
        if (s.blocks.isEmpty()) throw new IllegalStateException("no blocks found");
        return s;
    }

    private void size(int x, int y, int z) {
        if ((long) x * y * z > 3_000_000) throw new IllegalStateException("too big (3 million block limit)");
        w = x; h = y; l = z;
    }

    private static BlockState state(String text) {
        try { return BlockArgumentParser.block(Registries.BLOCK, text, false).blockState(); }
        catch (Exception e) { return null; }
    }

    private static int axis(NbtCompound region, String a) {
        int size = region.getCompoundOrEmpty("Size").getInt(a, 0);
        return region.getCompoundOrEmpty("Position").getInt(a, 0) + (size < 0 ? size + 1 : 0);
    }

    private void litematic(NbtCompound root) {
        NbtCompound regions = root.getCompoundOrEmpty("Regions");
        int[] min = {Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE}, max = {Integer.MIN_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE};
        String[] ax = {"x", "y", "z"};
        for (String name : regions.getKeys()) {
            NbtCompound r = regions.getCompoundOrEmpty(name);
            for (int i = 0; i < 3; i++) {
                int lo = axis(r, ax[i]);
                min[i] = Math.min(min[i], lo);
                max[i] = Math.max(max[i], lo + Math.abs(r.getCompoundOrEmpty("Size").getInt(ax[i], 0)));
            }
        }
        size(max[0] - min[0], max[1] - min[1], max[2] - min[2]);
        for (String name : regions.getKeys()) {
            NbtCompound r = regions.getCompoundOrEmpty(name);
            NbtCompound size = r.getCompoundOrEmpty("Size");
            int sx = Math.abs(size.getInt("x", 0)), sy = Math.abs(size.getInt("y", 0)), sz = Math.abs(size.getInt("z", 0));
            BlockPos off = new BlockPos(axis(r, "x") - min[0], axis(r, "y") - min[1], axis(r, "z") - min[2]);
            NbtList pal = r.getListOrEmpty("BlockStatePalette");
            BlockState[] states = new BlockState[pal.size()];
            for (int i = 0; i < pal.size(); i++) {
                NbtCompound e = pal.getCompoundOrEmpty(i);
                NbtCompound props = e.getCompoundOrEmpty("Properties");
                StringJoiner j = new StringJoiner(",", "[", "]");
                for (String k : props.getKeys()) j.add(k + "=" + props.getString(k, ""));
                states[i] = state(e.getString("Name", "") + (props.getKeys().isEmpty() ? "" : j.toString()));
            }
            long[] data = r.getLongArray("BlockStates").orElse(new long[0]);
            int bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(pal.size() - 1));
            for (int i = 0; i < sx * sy * sz; i++) {
                long bit = (long) i * bits;
                int word = (int) (bit >>> 6), shift = (int) (bit & 63);
                long v = data[word] >>> shift;
                if (shift + bits > 64) v |= data[word + 1] << (64 - shift);
                int id = (int) (v & ((1L << bits) - 1));
                if (id < states.length) put(off.add(i % sx, i / (sx * sz), i / sx % sz), states[id]);
            }
            NbtList tiles = r.getListOrEmpty("TileEntities");
            for (int i = 0; i < tiles.size(); i++) {
                NbtCompound t = tiles.getCompoundOrEmpty(i);
                contents(off.add(t.getInt("x", 0), t.getInt("y", 0), t.getInt("z", 0)), t);
            }
        }
    }

    private void sponge(NbtCompound root) {
        NbtCompound s = root.getKeys().contains("Schematic") ? root.getCompoundOrEmpty("Schematic") : root;
        size(s.getInt("Width", 0) & 0xFFFF, s.getInt("Height", 0) & 0xFFFF, s.getInt("Length", 0) & 0xFFFF);
        boolean v3 = s.getKeys().contains("Blocks");
        NbtCompound holder = v3 ? s.getCompoundOrEmpty("Blocks") : s;
        NbtCompound pal = holder.getCompoundOrEmpty("Palette");
        Map<Integer, BlockState> states = new HashMap<>();
        for (String k : pal.getKeys()) states.put(pal.getInt(k, 0), state(k));
        byte[] data = holder.getByteArray(v3 ? "Data" : "BlockData").orElse(new byte[0]);
        for (int i = 0, n = 0; i < data.length; n++) {
            int id = 0, shift = 0, b;
            do {
                b = data[i++];
                id |= (b & 127) << shift;
                shift += 7;
            } while ((b & 128) != 0);
            put(new BlockPos(n % w, n / (w * l), n / w % l), states.get(id));
        }
        NbtList tiles = holder.getListOrEmpty("BlockEntities");
        for (int i = 0; i < tiles.size(); i++) {
            NbtCompound t = tiles.getCompoundOrEmpty(i);
            int[] p = t.getIntArray("Pos").orElse(new int[3]);
            contents(new BlockPos(p[0], p[1], p[2]), v3 ? t.getCompoundOrEmpty("Data") : t);
        }
    }

    private void put(BlockPos pos, BlockState state) {
        if (state != null && !state.isAir()) blocks.put(pos, state);
    }

    private void contents(BlockPos pos, NbtCompound tag) {
        NbtList list = tag.getListOrEmpty("Items");
        Map<Integer, ItemStack> out = new HashMap<>();
        for (int i = 0; i < list.size(); i++) {
            NbtCompound it = list.getCompoundOrEmpty(i);
            Identifier id = Identifier.tryParse(it.getString("id", ""));
            if (id != null) out.put(it.getInt("Slot", i), new ItemStack(Registries.ITEM.get(id), it.getInt("count", it.getInt("Count", 1))));
        }
        if (!out.isEmpty()) items.put(pos, out);
    }

    /** A free two-block-high space with a floor, as close to the middle as possible. */
    BlockPos spawn() {
        BlockPos mid = new BlockPos(w / 2, h / 3, l / 2), best = null;
        double dist = Double.MAX_VALUE;
        for (BlockPos floor : blocks.keySet()) {
            BlockPos feet = floor.up();
            if (blocks.containsKey(feet) || blocks.containsKey(feet.up())) continue;
            double d = feet.getSquaredDistance(mid);
            if (d < dist) { dist = d; best = feet; }
        }
        return best != null ? best : mid;
    }
}
