package dev.aurora;

import net.minecraft.block.entity.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.*;

/** Effects placed in the 3D world, drawn smoothly on top of it. */
public final class Fx {
    public static float fov = 70;
    private static final Random R = new Random();
    private static final class P {
        double x, y, z, vx, vy, vz;
        int age;
        final int life;
        String text;
        P(double x, double y, double z, int life) { this.x = x; this.y = y; this.z = z; this.life = life; }
    }
    private static final List<P> sparks = new ArrayList<>(), rings = new ArrayList<>(), numbers = new ArrayList<>(),
            flies = new ArrayList<>(), stars = new ArrayList<>();
    private static final Deque<Vec3d> trail = new ArrayDeque<>();
    static LivingEntity target;
    private static int targetTime, age;
    private static float lastHealth;
    private static boolean wasGround = true;

    // camera state for this frame
    private static Vec3d eye;
    private static double sy, cy, sp, cp, scale;
    private static int w, h;

    static void clear() {
        sparks.clear(); rings.clear(); numbers.clear(); flies.clear(); stars.clear(); trail.clear();
        target = null;
    }

    static void hit(Entity e) {
        if (!(e instanceof LivingEntity living)) return;
        if (target != living) lastHealth = living.getHealth();
        target = living;
        targetTime = 80;
        for (int i = 0; i < 28; i++) {
            P p = new P(e.getX(), e.getY() + e.getHeight() * .6, e.getZ(), 12 + R.nextInt(8));
            p.vx = R.nextGaussian() * .13;
            p.vy = R.nextGaussian() * .13 + .08;
            p.vz = R.nextGaussian() * .13;
            sparks.add(p);
        }
    }

    static void tick(MinecraftClient mc) {
        var me = mc.player;
        age++;
        Vec3d pos = new Vec3d(me.getX(), me.getY(), me.getZ());
        if (!trail.isEmpty() && trail.peekLast().squaredDistanceTo(pos) > 64) trail.clear();
        trail.addLast(pos);
        while (trail.size() > 22) trail.removeFirst();

        if (wasGround && !me.isOnGround() && me.getVelocity().y > 0) rings.add(new P(pos.x, pos.y + .05, pos.z, 16));
        wasGround = me.isOnGround();

        if (mc.targetedEntity instanceof LivingEntity l) {
            if (target != l) lastHealth = l.getHealth();
            target = l;
            targetTime = 40;
        }
        if (target != null) {
            float now = target.getHealth();
            if (now < lastHealth - .05f) {
                P p = new P(target.getX() + R.nextGaussian() * .25, target.getY() + target.getHeight(), target.getZ() + R.nextGaussian() * .25, 24);
                p.text = String.format("-%.1f", lastHealth - now);
                p.vy = .05;
                numbers.add(p);
            }
            lastHealth = now;
            if (--targetTime <= 0 || target.isRemoved() || !target.isAlive()) target = null;
        }

        if (flies.size() < 45) {
            P p = new P(pos.x + R.nextGaussian() * 9, pos.y + .3 + R.nextDouble() * 4, pos.z + R.nextGaussian() * 9, 80 + R.nextInt(80));
            flies.add(p);
        }
        for (P p : flies) {
            p.vx = p.vx * .9 + R.nextGaussian() * .006;
            p.vy = p.vy * .9 + R.nextGaussian() * .004;
            p.vz = p.vz * .9 + R.nextGaussian() * .006;
        }
        if (R.nextInt(45) == 0) {
            double a = R.nextDouble() * Math.PI * 2;
            P p = new P(Math.cos(a) * 80, 45 + R.nextDouble() * 35, Math.sin(a) * 80, 16);
            p.vx = -Math.sin(a) * 3;
            p.vy = -1.2;
            p.vz = Math.cos(a) * 3;
            stars.add(p);
        }
        for (List<P> list : List.of(sparks, rings, numbers, flies, stars)) {
            for (P p : list) {
                p.x += p.vx;
                p.y += p.vy;
                p.z += p.vz;
                if (list == sparks) p.vy -= .016;
                p.age++;
            }
            list.removeIf(p -> p.age >= p.life);
        }
    }

    /** World position to screen {x, y, depth}, or null when behind the camera. */
    private static double[] at(double x, double y, double z) {
        double dx = x - eye.x, dy = y - eye.y, dz = z - eye.z;
        double f = -sy * cp * dx - sp * dy + cy * cp * dz;
        if (f < .25) return null;
        double r = -cy * dx - sy * dz, u = -sy * sp * dx + cp * dy + cy * sp * dz;
        return new double[]{w / 2.0 + r / f * scale, h / 2.0 - u / f * scale, f};
    }

    private static void seg(DrawContext c, double[] a, double[] b, double thick, int rgb, int alpha) {
        if (a == null || b == null) return;
        Draw.line(c, a[0], a[1], b[0], b[1], thick * 3, Draw.argb(alpha / 6, rgb));
        Draw.line(c, a[0], a[1], b[0], b[1], thick, Draw.argb(alpha, rgb));
    }

    private static void circle(DrawContext c, double x, double y, double z, double rad, double spin, double thick, int alpha) {
        double[] prev = null;
        for (int i = 0; i <= 48; i++) {
            double a = i * Math.PI / 24;
            double[] now = at(x + Math.cos(a) * rad, y, z + Math.sin(a) * rad);
            if (i > 0) seg(c, prev, now, thick, Aurora.color((float) (i / 48.0 + spin)), alpha);
            prev = now;
        }
    }

    private static void box(DrawContext c, double x1, double y1, double z1, double x2, double y2, double z2, int rgb, int alpha) {
        double[][] p = new double[8][];
        for (int i = 0; i < 8; i++) p[i] = at((i & 1) == 0 ? x1 : x2, (i & 2) == 0 ? y1 : y2, (i & 4) == 0 ? z1 : z2);
        for (int i = 0; i < 8; i++)
            for (int bit = 1; bit < 8; bit *= 2)
                if ((i & bit) == 0) seg(c, p[i], p[i | bit], .5, rgb, alpha);
    }

    static void render(DrawContext c, float delta) {
        MinecraftClient mc = MinecraftClient.getInstance();
        var cam = mc.gameRenderer.getCamera();
        eye = cam.getCameraPos();
        double yaw = Math.toRadians(cam.getYaw()), pitch = Math.toRadians(cam.getPitch());
        sy = Math.sin(yaw);
        cy = Math.cos(yaw);
        sp = Math.sin(pitch);
        cp = Math.cos(pitch);
        w = c.getScaledWindowWidth();
        h = c.getScaledWindowHeight();
        scale = h / 2.0 / Math.tan(Math.toRadians(fov) / 2);
        float time = (age + delta) / 100f;
        boolean sky = !Ghost.active && mc.world.isSkyVisible(BlockPos.ofFloored(eye));

        if (sky && Aurora.Mod.AURORA.on)
            for (int band = 0; band < 2; band++) {
                double[] pb = null;
                for (int i = 0; i <= 90; i++) {
                    double a = i * Math.PI / 45;
                    double wave = Math.sin(a * 3 + time * 2 + band * 2) * 5 + Math.sin(a * 7 - time * 3) * 2;
                    double base = 36 + band * 20 + wave, rad = 80 - band * 12;
                    double[] low = at(eye.x + Math.cos(a) * rad, eye.y + base, eye.z + Math.sin(a) * rad);
                    double[] high = at(eye.x + Math.cos(a) * rad, eye.y + base + 16 + wave, eye.z + Math.sin(a) * rad);
                    if (low != null && high != null && pb != null) {
                        double dx = high[0] - low[0], dy = high[1] - low[1], len = Math.sqrt(dx * dx + dy * dy);
                        double wide = Math.hypot(low[0] - pb[0], low[1] - pb[1]) + .6;
                        if (len < 2000 && wide < 200) {
                            var m = c.getMatrices();
                            m.pushMatrix();
                            m.translate((float) low[0], (float) low[1]);
                            m.rotate((float) (Math.atan2(dy, dx) - Math.PI / 2));
                            m.scale((float) wide / 16, (float) len / 64);
                            int rgb = Aurora.color((float) (i / 90.0 + band * .4 + time * .2));
                            int alpha = (int) (48 + 30 * Math.sin(a * 11 + time * 5));
                            c.fillGradient(-8, 0, 8, 64, Draw.argb(alpha, rgb), Draw.argb(0, rgb));
                            c.fillGradient(-8, -6, 8, 0, Draw.argb(0, rgb), Draw.argb(alpha, rgb));
                            m.popMatrix();
                        }
                    }
                    pb = low;
                }
            }

        if (sky && Aurora.Mod.STARS.on)
            for (P p : stars) {
                double x = eye.x + p.x + p.vx * delta, y = eye.y + p.y + p.vy * delta, z = eye.z + p.z + p.vz * delta;
                seg(c, at(x, y, z), at(x - p.vx * 3, y - p.vy * 3, z - p.vz * 3), .5, 0xE8F4FF, 255 - p.age * 255 / p.life);
            }

        if (Aurora.Mod.FIREFLIES.on && !Ghost.active)
            for (P p : flies) {
                double[] s = at(p.x + p.vx * delta, p.y + p.vy * delta, p.z + p.vz * delta);
                if (s == null || s[2] < 1.5) continue;
                int alpha = (int) (220 * Math.sin(Math.PI * (p.age + delta) / p.life));
                Draw.glow(c, s[0], s[1], Math.min(2.2, scale * .025 / s[2]), Aurora.color(p.life / 90f), alpha);
            }

        if (Aurora.Mod.TRAIL.on && trail.size() > 2 && !mc.options.getPerspective().isFirstPerson()) {
            List<Vec3d> pts = new ArrayList<>(trail);
            double[] low = null, high = null;
            for (int i = 0; i < pts.size() - 1; i++) {
                Vec3d p = pts.get(i);
                double[] a = at(p.x, p.y + .15, p.z), b = at(p.x, p.y + .75, p.z);
                int rgb = Aurora.color(i / 30f - time), alpha = i * 230 / pts.size();
                if (i > 0 && low != null && a != null && Math.hypot(a[0] - low[0], a[1] - low[1]) > .3) {
                    for (int k = 0; k <= 4; k++) {
                        double f = k / 4.0;
                        if (a != null && b != null && high != null)
                            Draw.line(c, low[0] + (high[0] - low[0]) * f, low[1] + (high[1] - low[1]) * f,
                                    a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, 2.5, Draw.argb(alpha / 6, rgb));
                    }
                    seg(c, low, a, .6, rgb, alpha);
                    seg(c, high, b, .6, rgb, alpha);
                }
                low = a;
                high = b;
            }
        }

        if (Aurora.Mod.JUMP.on)
            for (P p : rings) {
                double t = Math.min(1, (p.age + delta) / p.life), ease = 1 - Math.pow(1 - t, 3);
                int alpha = (int) (255 * (1 - t));
                circle(c, p.x, p.y, p.z, .25 + ease * 1.7, time, 1.2, alpha);
                circle(c, p.x, p.y, p.z, .15 + ease * 1.2, -time, .5, alpha / 2);
            }

        if (Aurora.Mod.HALO.on && !mc.options.getPerspective().isFirstPerson()) {
            Vec3d p = mc.player.getLerpedPos(delta);
            circle(c, p.x, p.y + mc.player.getHeight() + .3 + Math.sin(time * 6) * .03, p.z, .38, time, 1.1, 240);
        }

        if (Aurora.Mod.TARGET.on && target != null) {
            Vec3d p = target.getLerpedPos(delta);
            double sweep = (Math.sin(time * 6) + 1) / 2 * target.getHeight();
            for (int i = 0; i < 5; i++)
                circle(c, p.x, p.y + sweep - Math.cos(time * 6) * i * .06, p.z, target.getWidth() * .95, time + .2, i == 0 ? 1 : .4, 230 - i * 45);
        }

        if (Aurora.Mod.HITS.on)
            for (P p : sparks) {
                double x = p.x + p.vx * delta, y = p.y + p.vy * delta, z = p.z + p.vz * delta;
                seg(c, at(x, y, z), at(x - p.vx * 1.8, y - p.vy * 1.8, z - p.vz * 1.8), .7, Aurora.color(p.life / 20f), 255 - p.age * 255 / p.life);
            }

        if (Aurora.Mod.DAMAGE.on)
            for (P p : numbers) {
                double[] s = at(p.x, p.y + p.vy * delta, p.z);
                if (s != null) Draw.center(c, p.text, (int) s[0], (int) s[1], Draw.argb(255 - p.age * 200 / p.life, 0xFF6B81));
            }

        if (Aurora.Mod.OUTLINE.on && mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos b = hit.getBlockPos();
            box(c, b.getX(), b.getY(), b.getZ(), b.getX() + 1, b.getY() + 1, b.getZ() + 1, Aurora.color(time), 190);
        }

        if (Aurora.Mod.STORAGE.on) {
            int px = mc.player.getBlockX() >> 4, pz = mc.player.getBlockZ() >> 4;
            for (int i = -4; i <= 4; i++)
                for (int j = -4; j <= 4; j++)
                    for (BlockEntity be : mc.world.getChunk(px + i, pz + j).getBlockEntities().values()) {
                        if (!(be instanceof ChestBlockEntity || be instanceof EnderChestBlockEntity
                                || be instanceof ShulkerBoxBlockEntity || be instanceof BarrelBlockEntity)) continue;
                        BlockPos b = be.getPos();
                        int rgb = be instanceof EnderChestBlockEntity ? 0xB45CFF : be instanceof ShulkerBoxBlockEntity ? 0xFF6FCF : 0xFFC857;
                        box(c, b.getX() + .06, b.getY(), b.getZ() + .06, b.getX() + .94, b.getY() + .88, b.getZ() + .94, rgb, 220);
                    }
        }

        if (Aurora.Mod.TRACERS.on)
            for (PlayerEntity other : mc.world.getPlayers()) {
                if (other == mc.player) continue;
                Vec3d p = other.getLerpedPos(delta);
                double[] s = at(p.x, p.y + 1, p.z);
                if (s != null) Draw.line(c, w / 2.0, h / 2.0, s[0], s[1], .5, Draw.argb(170, Aurora.color(time)));
            }
    }
}
