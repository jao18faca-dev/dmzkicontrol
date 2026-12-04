package com.dmzkicontrol.trial;

import com.dmzkicontrol.network.KiControlNetwork;
import com.dmzkicontrol.network.TrainBlastS2C;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Efeitos dos treinos: aneis, colunas de luz, sons por id, blocos e itens "de enfeite" (entidades de exibicao). */
public final class TrialFx {
    public static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1f, 0.85f, 0.25f), 1.3f);
    public static final DustParticleOptions GREY = new DustParticleOptions(new Vector3f(0.75f, 0.75f, 0.75f), 0.9f);
    public static final DustParticleOptions RED = new DustParticleOptions(new Vector3f(1f, 0.2f, 0.15f), 1.2f);
    public static final DustParticleOptions BLUE = new DustParticleOptions(new Vector3f(0.45f, 0.8f, 1f), 1.2f);
    public static final DustParticleOptions GREEN = new DustParticleOptions(new Vector3f(0.4f, 1f, 0.45f), 1.1f);
    public static final DustParticleOptions EARTH = new DustParticleOptions(new Vector3f(0.55f, 0.38f, 0.2f), 1.1f);

    private TrialFx() {}

    public static void sound(ServerLevel level, Vec3 at, String id, float vol, float pitch) {
        SoundEvent ev = ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation(id));
        if (ev != null) level.playSound(null, at.x, at.y, at.z, ev, SoundSource.PLAYERS, vol, pitch);
    }

    /** Som que so o jogador ouve. */
    public static void soundTo(ServerPlayer sp, String id, float vol, float pitch) {
        SoundEvent ev = ForgeRegistries.SOUND_EVENTS.getValue(new ResourceLocation(id));
        if (ev != null) sp.playNotifySound(ev, SoundSource.PLAYERS, vol, pitch);
    }

    /** Anel no chao (so para um jogador quando {@code sp} nao e null). */
    public static void ring(ServerLevel level, ServerPlayer sp, Vec3 c, double r, ParticleOptions p, int pts, double phase) {
        for (int i = 0; i < pts; i++) {
            double a = i * Math.PI * 2 / pts + phase;
            send(level, sp, p, c.x + Math.cos(a) * r, c.y, c.z + Math.sin(a) * r, 1, 0, 0, 0, 0);
        }
    }

    /** Anel de pe (aro para passar por dentro), virado para {@code facing}. */
    public static void hoop(ServerLevel level, ServerPlayer sp, Vec3 c, Vec3 facing, double r, ParticleOptions p, int pts, double phase) {
        Vec3 f = facing.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : facing.normalize();
        Vec3 side = f.cross(new Vec3(0, 1, 0));
        if (side.lengthSqr() < 1e-6) side = new Vec3(1, 0, 0);
        side = side.normalize();
        Vec3 up = side.cross(f).normalize();
        for (int i = 0; i < pts; i++) {
            double a = i * Math.PI * 2 / pts + phase;
            Vec3 q = c.add(side.scale(Math.cos(a) * r)).add(up.scale(Math.sin(a) * r));
            send(level, sp, p, q.x, q.y, q.z, 1, 0, 0, 0, 0);
        }
    }

    /** Coluna de luz que da para ver de longe. */
    public static void pillar(ServerLevel level, ServerPlayer sp, Vec3 p, int h, boolean main) {
        for (int y = 0; y < h; y += main ? 1 : 2) {
            send(level, sp, main ? ParticleTypes.END_ROD : ParticleTypes.WHITE_ASH, p.x, p.y + 0.5 + y, p.z, 1, 0.05, 0.1, 0.05, 0);
        }
    }

    /** Linha de particulas de {@code a} ate {@code b}. */
    public static void line(ServerLevel level, ServerPlayer sp, Vec3 a, Vec3 b, ParticleOptions p, double step) {
        double len = a.distanceTo(b);
        int n = Math.max(1, (int) (len / step));
        for (int i = 0; i <= n; i++) {
            Vec3 q = a.lerp(b, i / (double) n);
            send(level, sp, p, q.x, q.y, q.z, 1, 0, 0, 0, 0);
        }
    }

    public static void send(ServerLevel level, ServerPlayer sp, ParticleOptions p, double x, double y, double z, int n, double dx, double dy, double dz, double speed) {
        if (sp != null) level.sendParticles(sp, p, true, x, y, z, n, dx, dy, dz, speed);
        else level.sendParticles(p, x, y, z, n, dx, dy, dz, speed);
    }

    /** Altura do chao (bloco de cima livre) na coluna. */
    public static int ground(ServerLevel level, double x, double z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
    }

    // ------------------------------------------------------------ entidades de enfeite

    private static ListTag floats(float... v) {
        ListTag l = new ListTag();
        for (float f : v) l.add(FloatTag.valueOf(f));
        return l;
    }

    private static CompoundTag transform(float sx, float sy, float sz, float tx, float ty, float tz, Quaternionf rot) {
        CompoundTag tr = new CompoundTag();
        tr.put("translation", floats(tx, ty, tz));
        tr.put("scale", floats(sx, sy, sz));
        tr.put("left_rotation", floats(rot.x, rot.y, rot.z, rot.w));
        tr.put("right_rotation", floats(0, 0, 0, 1));
        return tr;
    }

    /** Bloco de enfeite centrado em x/z, com a base em {@code pos.y}. */
    public static Entity block(ServerLevel level, Vec3 pos, BlockState state, float scale) {
        Entity e = EntityType.BLOCK_DISPLAY.create(level);
        if (e == null) return null;
        CompoundTag t = new CompoundTag();
        t.put("block_state", NbtUtils.writeBlockState(state));
        t.put("transformation", transform(scale, scale, scale, -scale / 2f, 0f, -scale / 2f, new Quaternionf()));
        e.load(t);
        e.moveTo(pos.x, pos.y, pos.z, 0, 0);
        level.addFreshEntity(e);
        return e;
    }

    /** Item de enfeite (ex.: a Espada Z do DMZ cravada na pedra). */
    public static Entity item(ServerLevel level, Vec3 pos, ItemStack stack, float scale, Quaternionf rot) {
        Entity e = EntityType.ITEM_DISPLAY.create(level);
        if (e == null) return null;
        CompoundTag t = new CompoundTag();
        t.put("item", stack.save(new CompoundTag()));
        t.putString("item_display", "fixed");
        t.put("transformation", transform(scale, scale, scale, 0f, 0f, 0f, rot));
        e.load(t);
        e.moveTo(pos.x, pos.y, pos.z, 0, 0);
        level.addFreshEntity(e);
        return e;
    }

    /** Caixa invisivel que recebe clique e golpe (para pegar, puxar, quebrar). */
    public static Entity hitbox(ServerLevel level, Vec3 pos, float w, float h) {
        Entity e = EntityType.INTERACTION.create(level);
        if (e == null) return null;
        CompoundTag t = new CompoundTag();
        t.putFloat("width", w);
        t.putFloat("height", h);
        t.putBoolean("response", true);
        e.load(t);
        e.moveTo(pos.x, pos.y, pos.z, 0, 0);
        level.addFreshEntity(e);
        return e;
    }

    // ------------------------------------------------------------ rajadas (visual de ki do DMZ, desenhado no cliente)

    /** Paletas do {@code TrainingFx}: 0 = amarela (Piccolo), 1 = Genki Dama, 2 = azul (Goku). */
    public static final int PAL_YELLOW = 0, PAL_GENKI = 1, PAL_BLUE = 2;

    public static void blast(ServerPlayer sp, int kind, int id, Vec3 at, Vec3 dir, float speed, float size, long tick, int palette) {
        TrainBlastS2C m = new TrainBlastS2C(kind, id, at.x, at.y, at.z, (float) dir.x, (float) dir.y, (float) dir.z, speed, size, tick, palette);
        KiControlNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> sp), m);
    }

    public static void blastPop(ServerPlayer sp, int id, Vec3 at, boolean boom, long tick) {
        KiControlNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> sp),
                new TrainBlastS2C(TrainBlastS2C.POP, id, at.x, at.y, at.z, 0, 0, 0, 0, boom ? 1.2f : 0, tick, boom ? 1 : 0));
    }

    public static void blastClear(ServerPlayer sp) {
        KiControlNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> sp),
                new TrainBlastS2C(TrainBlastS2C.CLEAR, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0));
    }

    public static BlockPos below(Vec3 p) {
        return BlockPos.containing(p.x, p.y - 0.5, p.z);
    }
}
