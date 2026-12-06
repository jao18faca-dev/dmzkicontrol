package com.dmzkicontrol.story;

import com.dmzkicontrol.KiControlMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A nave redonda da Capsule Corp em que o Goku vai para Namekusei: por dentro (a sala de gravidade da viagem) e por
 * fora (pousada em Namekusei). O desenho e o do DMZ Sparking ({@code ShipTemplate}: casco, faixa de janelas, pernas,
 * porta, painel, aparelho de gravidade ligado ao gerador); a viagem de nave dele ainda vem desligada, entao aqui so
 * usamos o desenho. Sem o Sparking, uma esfera simples no mesmo formato.
 */
final class CapsuleShip {
    private CapsuleShip() {}

    /** Desenho da nave: blocos relativos ao centro da esfera. */
    record Shape(Map<BlockPos, BlockState> blocks, BlockPos entrance, int centreY) {}

    private static Shape interior, exterior;
    private static boolean loaded;

    private static synchronized void load() {
        if (loaded) return;
        loaded = true;
        try {
            Class<?> t = Class.forName("com.yami.dmzsparking.space.ShipTemplate");
            @SuppressWarnings("unchecked")
            Map<BlockPos, BlockState> in = (Map<BlockPos, BlockState>) t.getMethod("interior").invoke(null);
            @SuppressWarnings("unchecked")
            Map<BlockPos, BlockState> out = (Map<BlockPos, BlockState>) t.getMethod("exterior").invoke(null);
            BlockPos entrance = (BlockPos) t.getField("ENTRANCE").get(null);
            int centreY = t.getField("EXTERIOR_CENTRE_Y").getInt(null);
            if (in != null && out != null && in.size() > 100 && out.size() > 100) {
                interior = new Shape(in, entrance, centreY);
                exterior = new Shape(out, entrance, centreY);
                KiControlMod.LOGGER.info("[Viagem] nave da Capsule Corp pelo desenho do Sparking ({} blocos dentro, {} fora).", in.size(), out.size());
                return;
            }
        } catch (Throwable ex) {
            KiControlMod.LOGGER.info("[Viagem] desenho da nave do Sparking indisponivel ({}); uso a esfera simples.", ex.toString());
        }
        interior = simple(true);
        exterior = simple(false);
    }

    /** Raio da sala por dentro (o casco vai ate RADIUS + 0,3). */
    static final double RADIUS = 9.0;
    private static Shape room;

    /**
     * A sala de dentro e nossa (o desenho do Sparking e so por fora): esfera de raio 9 fechada por construcao, com
     * piso em y -4, porta de ferro a oeste, faixa de janelas, luzes no teto, painel e o aparelho de gravidade no meio.
     * 15 x 11 x 15 de ar: o DMZ aceita (5 a 25 de lado) e cabem 2 a 4 pessoas treinando.
     */
    static synchronized Shape interior() {
        if (room != null) return room;
        Map<BlockPos, BlockState> m = new LinkedHashMap<>();
        BlockState hull = Blocks.WHITE_CONCRETE.defaultBlockState();
        BlockState band = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        BlockState glass = Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
        BlockState floor = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        BlockState ring = Blocks.GRAY_CONCRETE.defaultBlockState();
        int R = (int) Math.ceil(RADIUS + 0.5);
        for (int x = -R; x <= R; x++)
            for (int y = -R; y <= R; y++)
                for (int z = -R; z <= R; z++) {
                    double d = Math.sqrt(x * x + y * y + z * z);
                    BlockPos p = new BlockPos(x, y, z);
                    // casco grosso (1,5 bloco): sem fresta entre vizinhos
                    if (d > RADIUS - 1.2 && d <= RADIUS + 0.3) {
                        boolean window = (y == 1 || y == 2) && Math.abs(z) > 1 && Math.abs(x) > 1;
                        m.put(p, y <= -5 ? band : window ? glass : hull);
                    } else if (d <= RADIUS + 0.3 && y <= -4) {
                        // piso e o fundo cheio: o anel cinza em volta do aparelho
                        double h = Math.sqrt(x * x + z * z);
                        m.put(p, y == -4 && h >= 2 && h < 3 ? ring : floor);
                    }
                }
        Block dev = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("dragonminez", "gravity_device"));
        if (dev != null && dev != Blocks.AIR) m.put(new BlockPos(0, -3, 0), dev.defaultBlockState());
        // luzes no teto
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4;
            m.put(new BlockPos((int) Math.round(Math.cos(a) * 4), 7, (int) Math.round(Math.sin(a) * 4)), Blocks.SEA_LANTERN.defaultBlockState());
        }
        // painel de controle na frente da janela leste
        for (int z = -1; z <= 1; z++) m.put(new BlockPos(6, -3, z), Blocks.POLISHED_ANDESITE.defaultBlockState());
        BlockState door = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
        m.put(new BlockPos(-8, -3, 0), door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        m.put(new BlockPos(-8, -2, 0), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        room = new Shape(m, new BlockPos(-6, -3, 0), 0);
        return room;
    }

    /**
     * Confere a sala como o aparelho de gravidade do DMZ confere (enche a partir dele pelo que nao tem colisao; porta
     * e alcapao fecham) e tampa com casco qualquer fresta por onde o ar escapa para fora da esfera. Devolve quantos
     * blocos tampou.
     */
    static int seal(ServerLevel lvl, BlockPos c, Shape s) {
        BlockPos dev = device(s);
        if (dev == null) return 0;
        BlockPos start = c.offset(dev);
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        java.util.ArrayDeque<BlockPos> q = new java.util.ArrayDeque<>();
        java.util.Set<BlockPos> holes = new java.util.LinkedHashSet<>();
        q.add(start);
        seen.add(start);
        double limit = RADIUS + 0.3;
        while (!q.isEmpty() && seen.size() < 20000) {
            BlockPos p = q.poll();
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (seen.contains(n) || !passable(lvl, n)) continue;
                double dist = Math.sqrt(n.distSqr(c));
                // ar na altura do casco: fresta; tampa e nao segue por ela
                if (dist > RADIUS - 1.2) {
                    holes.add(n);
                    continue;
                }
                seen.add(n);
                q.add(n);
            }
        }
        BlockState hull = Blocks.WHITE_CONCRETE.defaultBlockState();
        for (BlockPos h : holes) if (Math.sqrt(h.distSqr(c)) <= limit + 1) lvl.setBlock(h, hull, Block.UPDATE_ALL);
        return holes.size();
    }

    private static boolean passable(ServerLevel lvl, BlockPos p) {
        BlockState st = lvl.getBlockState(p);
        Block dev = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("dragonminez", "gravity_device"));
        if (dev != null && st.is(dev)) return false;
        if (st.getBlock() instanceof DoorBlock || st.getBlock() instanceof net.minecraft.world.level.block.TrapDoorBlock) return false;
        return st.getCollisionShape(lvl, p).isEmpty();
    }

    static Shape exterior() {
        load();
        return exterior;
    }

    /** Esfera simples no formato da nave: casco branco, faixa de janelas, porta a oeste, pernas, aparelho no meio. */
    private static Shape simple(boolean inside) {
        Map<BlockPos, BlockState> m = new LinkedHashMap<>();
        double r = inside ? 7.0 : 6.6;
        BlockState hull = Blocks.WHITE_CONCRETE.defaultBlockState();
        BlockState band = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        BlockState glass = Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
        int R = (int) Math.ceil(r);
        for (int x = -R; x <= R; x++)
            for (int y = -R; y <= R; y++)
                for (int z = -R; z <= R; z++) {
                    double d = Math.sqrt(x * x + y * y + z * z);
                    if (d > r || d < r - 1.05) continue;
                    m.put(new BlockPos(x, y, z), y <= -4 ? band : (y == -1 || y == 0) && Math.abs(z) > 1 ? glass : hull);
                }
        if (inside) {
            for (int x = -6; x <= 6; x++)
                for (int z = -6; z <= 6; z++) if (x * x + z * z <= 40) m.put(new BlockPos(x, -3, z), band);
            Block dev = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("dragonminez", "gravity_device"));
            if (dev != null && dev != Blocks.AIR) m.put(new BlockPos(0, -2, 0), dev.defaultBlockState());
            for (Direction d : Direction.Plane.HORIZONTAL) m.put(new BlockPos(d.getStepX() * 4, 5, d.getStepZ() * 4), Blocks.SEA_LANTERN.defaultBlockState());
        } else {
            for (int[] leg : new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
                for (int i = 0; i < 3; i++) m.put(new BlockPos(leg[0] * (4 + i), -5 - i, leg[1] * (4 + i)), Blocks.IRON_BLOCK.defaultBlockState());
            }
        }
        BlockState door = Blocks.IRON_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.EAST);
        int dx = inside ? -7 : -6;
        m.put(new BlockPos(dx, -2, 0), door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        m.put(new BlockPos(dx, -1, 0), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        return new Shape(m, new BlockPos(-5, -2, 0), 7);
    }

    /**
     * Poe a nave com o centro em {@code c}: tudo o que nao e casco dentro da esfera vira ar (o terreno ou a sala
     * antiga). Portas e o resto que depende de vizinho vao por ultimo.
     */
    static void place(ServerLevel lvl, BlockPos c, Shape s, double clearR) {
        int R = (int) Math.ceil(clearR);
        for (int cx = (c.getX() - R) >> 4; cx <= (c.getX() + R) >> 4; cx++)
            for (int cz = (c.getZ() - R) >> 4; cz <= (c.getZ() + R) >> 4; cz++) lvl.getChunk(cx, cz);
        int flags = Block.UPDATE_CLIENTS;
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = -R; x <= R; x++)
            for (int y = -R; y <= R; y++)
                for (int z = -R; z <= R; z++) {
                    if (x * x + y * y + z * z > clearR * clearR) continue;
                    BlockPos rel = new BlockPos(x, y, z);
                    if (s.blocks().containsKey(rel)) continue;
                    m.set(c.getX() + x, c.getY() + y, c.getZ() + z);
                    if (!lvl.getBlockState(m).isAir()) lvl.setBlock(m, air, flags);
                }
        Map<BlockPos, BlockState> late = new LinkedHashMap<>();
        for (Map.Entry<BlockPos, BlockState> e : s.blocks().entrySet()) {
            BlockState st = e.getValue();
            if (st.getBlock() instanceof DoorBlock || !st.canSurvive(lvl, c.offset(e.getKey()))) {
                late.put(e.getKey(), st);
                continue;
            }
            lvl.setBlock(c.offset(e.getKey()), st, flags);
        }
        for (Map.Entry<BlockPos, BlockState> e : late.entrySet()) lvl.setBlock(c.offset(e.getKey()), e.getValue(), Block.UPDATE_ALL);
    }

    /** Onde o aparelho de gravidade fica no desenho (null se nao tem). */
    static BlockPos device(Shape s) {
        Block dev = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("dragonminez", "gravity_device"));
        if (dev == null || dev == Blocks.AIR) return null;
        for (Map.Entry<BlockPos, BlockState> e : s.blocks().entrySet()) if (e.getValue().is(dev)) return e.getKey();
        return null;
    }

    /** Pernas ate o chao: cada bloco mais baixo do desenho desce em coluna ate encostar em algo firme. */
    static void legs(ServerLevel lvl, BlockPos c, Shape s) {
        int min = Integer.MAX_VALUE;
        for (BlockPos p : s.blocks().keySet()) min = Math.min(min, p.getY());
        for (Map.Entry<BlockPos, BlockState> e : s.blocks().entrySet()) {
            if (e.getKey().getY() != min) continue;
            BlockPos.MutableBlockPos m = c.offset(e.getKey()).below().mutable();
            for (int i = 0; i < 16 && lvl.getBlockState(m).getCollisionShape(lvl, m).isEmpty(); i++) {
                lvl.setBlock(m, e.getValue(), Block.UPDATE_CLIENTS);
                m.move(0, -1, 0);
            }
        }
    }

    /** Ponto no chao, do lado de fora da porta (a porta fica a oeste, -x). */
    static BlockPos outside(ServerLevel lvl, BlockPos c, Shape s) {
        int x = c.getX() - 10, z = c.getZ();
        int y = lvl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        return new BlockPos(x, Math.max(y, c.getY() - s.centreY()), z);
    }

    // ------------------------------------------------------------ nave pousada em Namekusei

    /** Onde a nave pousou em cada mundo (uma so, como no anime). */
    static final class Landed extends SavedData {
        BlockPos centre;

        static Landed of(ServerLevel lvl) {
            return lvl.getDataStorage().computeIfAbsent(Landed::load, Landed::new, "dmzkicontrol_capsule_ship");
        }

        static Landed load(CompoundTag tag) {
            Landed l = new Landed();
            if (tag.contains("centre")) l.centre = NbtUtils.readBlockPos(tag.getCompound("centre"));
            return l;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            if (centre != null) tag.put("centre", NbtUtils.writeBlockPos(centre));
            return tag;
        }
    }
}
