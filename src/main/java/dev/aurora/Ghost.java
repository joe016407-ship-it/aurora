package dev.aurora;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetworkSide;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.common.CommonPongC2SPacket;
import net.minecraft.network.packet.c2s.common.KeepAliveC2SPacket;
import net.minecraft.network.packet.c2s.play.*;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.nio.file.Path;
import java.util.*;

/**
 * A client-only world. While active, the server receives only keep-alives and chat,
 * so your real player stays where it was.
 */
public class Ghost {
    public static volatile boolean active;
    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.FORCE_STATE | Block.SKIP_DROPS;
    private static final Map<BlockPos, BlockState> originals = new LinkedHashMap<>();
    private static final List<BlockEntity> originalEntities = new ArrayList<>();
    private static final Map<BlockPos, Map<Integer, ItemStack>> containers = new HashMap<>();
    private static Vec3d home;
    private static float health;
    static boolean fly;
    private static boolean couldFly, wasFlying;

    public static boolean blocks(Packet<?> p) {
        if (!active || p.getPacketType().side() != NetworkSide.SERVERBOUND) return false;
        return !(p instanceof KeepAliveC2SPacket || p instanceof CommonPongC2SPacket || p instanceof TeleportConfirmC2SPacket
                || p instanceof AcknowledgeChunksC2SPacket || p instanceof ChatMessageC2SPacket
                || p instanceof CommandExecutionC2SPacket || p instanceof ClientTickEndC2SPacket);
    }

    private static void say(String s) {
        var p = MinecraftClient.getInstance().player;
        if (p != null) p.sendMessage(Text.literal("[Aurora] " + s), false);
    }

    /** file == null means fly around the real world. */
    public static void enter(Path file) {
        MinecraftClient mc = MinecraftClient.getInstance();
        var p = mc.player;
        if (active || p == null) return;
        if (!p.isOnGround()) { say("Stand on the ground first."); return; }
        Schem s = null;
        if (file != null) {
            try { s = Schem.load(file); }
            catch (Exception e) { say("Could not load: " + e.getMessage()); return; }
        }
        home = new Vec3d(p.getX(), p.getY(), p.getZ());
        health = p.getHealth();
        fly = file == null;
        couldFly = p.getAbilities().allowFlying;
        wasFlying = p.getAbilities().flying;
        active = true;
        if (s != null) place(s);
        if (fly) {
            p.getAbilities().allowFlying = true;
            p.getAbilities().flying = true;
        }
        say(fly ? "Ghost fly on." : "Loaded " + s.blocks.size() + " blocks. Break and open things freely, it is all visual.");
    }

    private static void place(Schem s) {
        MinecraftClient mc = MinecraftClient.getInstance();
        BlockPos spot = s.spawn();
        BlockPos at = mc.player.getBlockPos();
        BlockPos origin = at.subtract(spot);
        for (int y = 0; y < s.h; y++)
            for (int z = 0; z < s.l; z++)
                for (int x = 0; x < s.w; x++) {
                    BlockPos pos = origin.add(x, y, z);
                    BlockState next = s.blocks.getOrDefault(new BlockPos(x, y, z), Blocks.AIR.getDefaultState());
                    BlockState old = mc.world.getBlockState(pos);
                    if (old == next) continue;
                    BlockEntity be = mc.world.getBlockEntity(pos);
                    if (be != null) originalEntities.add(be);
                    if (mc.world.setBlockState(pos, next, FLAGS)) originals.put(pos, old);
                }
        s.items.forEach((pos, items) -> containers.put(origin.add(pos), items));
        mc.player.setPosition(at.getX() + .5, at.getY(), at.getZ() + .5);
    }

    static void mine(BlockPos pos) {
        var world = MinecraftClient.getInstance().world;
        originals.putIfAbsent(pos.toImmutable(), world.getBlockState(pos));
        world.setBlockState(pos, Blocks.AIR.getDefaultState(), FLAGS);
        containers.remove(pos);
    }

    static void use(BlockPos pos) {
        MinecraftClient mc = MinecraftClient.getInstance();
        BlockState state = mc.world.getBlockState(pos);
        if (containers.containsKey(pos)) mc.setScreen(new ChestView(containers.get(pos)));
        else if (mc.world.getBlockEntity(pos) != null) mc.setScreen(new ChestView(Map.of()));
        else if (state.contains(Properties.OPEN)) {
            originals.putIfAbsent(pos.toImmutable(), state);
            mc.world.setBlockState(pos, state.cycle(Properties.OPEN), FLAGS);
        }
    }

    static void tick() {
        var p = MinecraftClient.getInstance().player;
        if (!active) return;
        if (p.getHealth() < health) exit("you took damage!");
        else {
            health = p.getHealth();
            if (fly) p.getAbilities().flying = true;
        }
    }

    public static void exit(String why) {
        if (!active) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world != null && mc.player != null) {
            originals.forEach((pos, state) -> mc.world.setBlockState(pos, state, FLAGS));
            originalEntities.forEach(be -> { be.cancelRemoval(); mc.world.addBlockEntity(be); });
            mc.player.setPosition(home);
            mc.player.setVelocity(Vec3d.ZERO);
            mc.player.getAbilities().allowFlying = couldFly;
            mc.player.getAbilities().flying = wasFlying;
        }
        discard();
        say("Back to the real world (" + why + ").");
    }

    static void discard() {
        active = false;
        originals.clear();
        originalEntities.clear();
        containers.clear();
    }
}
