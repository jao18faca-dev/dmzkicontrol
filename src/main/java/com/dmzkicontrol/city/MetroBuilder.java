package com.dmzkicontrol.city;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.config.KiControlConfig;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Cidades ENORMES: em volta de cada cidade do DMZ Sparking (West City, Central City, East City, Satan City) nascem
 * bairros inteiros - cada bairro e uma West City completa (os pedacos de 16x16 do proprio Sparking, lidos do jar
 * dele, girados para nao ficarem iguais). Com 2 aneis a cidade vira uma metropole de 5x5 bairros (~2800 blocos).
 * Desde a 4.44 a metropole nasce junto com o mundo: so em mundo novo, planejada assim que o Sparking acha as cidades
 * ({@code StructureSite.start}), e cada pedaco de 16x16 (alinhado aos chunks) e colocado quando o chunk dele e gerado
 * pela primeira vez - nada e construido depois, na frente do jogador. O terreno do pedaco e aplainado no nivel da
 * cidade (aterro embaixo, morro cortado em cima).
 * Nada do Sparking e copiado para este mod: sem o Sparking instalado, nada acontece.
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class MetroBuilder {
    private static final String SPK = "dmzsparking";
    private static final String TILES = "data/dmzsparking/structures/west_city_tiles/";
    private static final String[] CITIES = {"west_city", "central_city", "east_city", "satan_city"};
    private static final int TILE = 16;

    /** Mapa dos pedacos da West City (grade N x N de nomes). */
    private static String[][] grid;
    private static int gridN, ground = 7, clearAbove = 96;
    private static boolean loadTried;
    private static final Map<String, Integer> DOOR_Y = new HashMap<>();
    private static final Map<String, StructureTemplate> TEMPLATES = new HashMap<>();
    private static long nextScan;
    /** Chunks gerados agora (o evento pode vir de outra thread com o C2ME): tratados no tick do servidor. */
    private static final java.util.concurrent.ConcurrentLinkedQueue<Long> NEW_CHUNKS = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private static final java.util.Set<String> WARNED = new java.util.HashSet<>();

    private MetroBuilder() {}

    private static KiControlConfig.Cities cfg() {
        return KiControlConfig.get().cities;
    }

    // ------------------------------------------------------------ dados salvos

    /** Uma metropole: a cidade original e os bairros em volta. */
    static final class Metro {
        String city;
        int minX, minZ, maxX, maxZ, originY;
        final List<District> districts = new ArrayList<>();
    }

    static final class District {
        int x0, z0, rot;
        BitSet placed = new BitSet();
    }

    public static final class Data extends SavedData {
        final Map<String, Metro> metros = new HashMap<>();
        /** Ja decidido se este mundo tem metropoles; so tem se ele era novo quando a 4.44 rodou nele. */
        boolean judged, worldgen;

        static Data load(CompoundTag tag) {
            Data d = new Data();
            d.judged = tag.getBoolean("judged");
            d.worldgen = tag.getBoolean("worldgen");
            ListTag list = tag.getList("metros", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag m = list.getCompound(i);
                Metro mt = new Metro();
                mt.city = m.getString("city");
                mt.minX = m.getInt("minX");
                mt.minZ = m.getInt("minZ");
                mt.maxX = m.getInt("maxX");
                mt.maxZ = m.getInt("maxZ");
                mt.originY = m.getInt("y");
                ListTag ds = m.getList("d", Tag.TAG_COMPOUND);
                for (int j = 0; j < ds.size(); j++) {
                    CompoundTag dt = ds.getCompound(j);
                    District di = new District();
                    di.x0 = dt.getInt("x");
                    di.z0 = dt.getInt("z");
                    di.rot = dt.getInt("r");
                    di.placed = BitSet.valueOf(dt.getLongArray("p"));
                    mt.districts.add(di);
                }
                d.metros.put(m.getString("key"), mt);
            }
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag) {
            ListTag list = new ListTag();
            for (Map.Entry<String, Metro> e : metros.entrySet()) {
                Metro mt = e.getValue();
                CompoundTag m = new CompoundTag();
                m.putString("key", e.getKey());
                m.putString("city", mt.city);
                m.putInt("minX", mt.minX);
                m.putInt("minZ", mt.minZ);
                m.putInt("maxX", mt.maxX);
                m.putInt("maxZ", mt.maxZ);
                m.putInt("y", mt.originY);
                ListTag ds = new ListTag();
                for (District di : mt.districts) {
                    CompoundTag dt = new CompoundTag();
                    dt.putInt("x", di.x0);
                    dt.putInt("z", di.z0);
                    dt.putInt("r", di.rot);
                    dt.putLongArray("p", di.placed.toLongArray());
                    ds.add(dt);
                }
                m.put("d", ds);
                list.add(m);
            }
            tag.put("metros", list);
            tag.putBoolean("judged", judged);
            tag.putBoolean("worldgen", worldgen);
            return tag;
        }
    }

    private static Data data(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(Data::load, Data::new, "dmzkicontrol_metros");
    }

    // ------------------------------------------------------------ leitura do Sparking

    private static Path spk(String rel) {
        try {
            var file = ModList.get().getModFileById(SPK);
            return file == null ? null : file.getFile().findResource(rel);
        } catch (Throwable t) {
            return null;
        }
    }

    private static JsonObject json(String rel) {
        Path p = spk(rel);
        if (p == null || !Files.exists(p)) return null;
        try (Reader r = Files.newBufferedReader(p)) {
            return JsonParser.parseReader(r).getAsJsonObject();
        } catch (Throwable t) {
            return null;
        }
    }

    private static boolean ready() {
        if (grid != null) return true;
        if (loadTried) return false;
        loadTried = true;
        if (!ModList.get().isLoaded(SPK)) return false;
        JsonObject idx = json(TILES + "index.json");
        if (idx == null) {
            KiControlMod.LOGGER.warn("[Metropole] mapa da West City do Sparking nao encontrado; cidades ficam do tamanho normal.");
            return false;
        }
        gridN = idx.get("grid_x").getAsInt();
        if (idx.has("ground")) ground = idx.get("ground").getAsInt();
        if (idx.has("clear_above")) clearAbove = idx.get("clear_above").getAsInt();
        grid = new String[gridN][gridN];
        for (JsonElement e : idx.getAsJsonArray("tiles")) {
            JsonArray a = e.getAsJsonArray();
            int x = a.get(0).getAsInt(), z = a.get(1).getAsInt();
            if (x >= 0 && z >= 0 && x < gridN && z < gridN) grid[x][z] = a.get(2).getAsString();
        }
        for (String c : CITIES) {
            String dir = c.equals("west_city") ? "west_city_tiles" : c;
            JsonObject plan = json("data/dmzsparking/structures/" + dir + "/plan.json");
            int y = c.equals("west_city") ? ground : 5;
            try {
                if (plan != null) y = plan.getAsJsonArray("buildings").get(0).getAsJsonObject().getAsJsonArray("door").get(1).getAsInt();
            } catch (Throwable ignored) {
            }
            DOOR_Y.put(c, y);
        }
        KiControlMod.LOGGER.info("[Metropole] West City do Sparking: {}x{} pedacos; bairros prontos para crescer.", gridN, gridN);
        return true;
    }

    // ------------------------------------------------------------ achar as cidades

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        KiControlConfig.Cities c = cfg();
        if (!c.megaCities || c.rings <= 0) {
            NEW_CHUNKS.clear();
            return;
        }
        MinecraftServer server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null || !ready()) return;
        ServerLevel level = server.getLevel(Level.OVERWORLD);
        if (level == null) return;
        Data d = data(level);
        if (!d.judged) {
            d.judged = true;
            d.worldgen = d.metros.isEmpty() && level.getGameTime() < 1200;
            d.setDirty();
            KiControlMod.LOGGER.info(d.worldgen ? "[Metropole] mundo novo: as metropoles nascem junto com o terreno."
                    : "[Metropole] mundo que ja existia: metropoles so nascem em mundo novo.");
        }
        if (!d.worldgen) {
            NEW_CHUNKS.clear();
            return;
        }
        long now = server.getTickCount();
        if (now >= nextScan) {
            nextScan = now + 600;
            planFromSparking(level, d);
            for (ServerPlayer sp : level.players()) scan(level, sp);
        }
        placeNew(level, d, System.nanoTime() + (long) (Math.max(1, c.buildMillisPerTick) * 1_000_000L));
    }

    /** Chunk gerado agora no mundo de cima: o pedaco de bairro dele (se tiver) entra no proximo tick. */
    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!event.isNewChunk() || !(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        if (!cfg().megaCities) return;
        NEW_CHUNKS.add(event.getChunk().getPos().toLong());
    }

    /** As cidades que o Sparking ja achou no mundo (ele acha logo no comeco, antes do terreno em volta existir). */
    private static void planFromSparking(ServerLevel level, Data d) {
        try {
            Class<?> cities = Class.forName("com.yami.dmzsparking.city.Cities");
            Class<?> site = Class.forName("com.yami.dmzsparking.origin.StructureSite");
            java.lang.reflect.Method start = site.getMethod("start", ResourceKey.class, ResourceKey.class);
            for (Object town : (List<?>) cities.getField("ALL").get(null)) {
                @SuppressWarnings("unchecked")
                ResourceKey<Structure> key = (ResourceKey<Structure>) town.getClass().getMethod("key").invoke(town);
                Object st = start.invoke(null, Level.OVERWORLD, key);
                if (st instanceof StructureStart ss && ss.isValid()) addMetro(level, d, key.location().getPath(), ss);
            }
        } catch (Throwable t) {
            if (WARNED.add("sparking-sites")) KiControlMod.LOGGER.info("[Metropole] nao li as cidades do Sparking ({}); procuro perto dos jogadores.", t.toString());
        }
    }

    /** Coloca os pedacos de bairro dos chunks recem-gerados. */
    private static void placeNew(ServerLevel level, Data d, long deadline) {
        if (d.metros.isEmpty()) {
            if (NEW_CHUNKS.size() > 20000) NEW_CHUNKS.clear();
            return;
        }
        int size = gridN * TILE;
        Long packed;
        while ((packed = NEW_CHUNKS.poll()) != null) {
            int cx = net.minecraft.world.level.ChunkPos.getX(packed), cz = net.minecraft.world.level.ChunkPos.getZ(packed);
            int bx = cx << 4, bz = cz << 4;
            for (Metro mt : d.metros.values()) {
                for (District di : mt.districts) {
                    if (bx < di.x0 || bx >= di.x0 + size || bz < di.z0 || bz >= di.z0 + size) continue;
                    if (Math.floorMod(bx - di.x0, TILE) != 0 || Math.floorMod(bz - di.z0, TILE) != 0) continue; // bairro de antes da 4.44
                    int gx = (bx - di.x0) / TILE, gz = (bz - di.z0) / TILE;
                    if (di.placed.get(gx * gridN + gz) || !level.hasChunk(cx, cz)) continue;
                    place(level, mt, di, gx, gz);
                    di.placed.set(gx * gridN + gz);
                    d.setDirty();
                }
            }
            if (System.nanoTime() > deadline) return;
        }
    }

    private static void scan(ServerLevel level, ServerPlayer sp) {
        try {
            var reg = level.registryAccess().registryOrThrow(Registries.STRUCTURE);
            List<Holder<Structure>> hs = new ArrayList<>();
            for (String c : CITIES) reg.getHolder(ResourceKey.create(Registries.STRUCTURE, new ResourceLocation(SPK, c))).ifPresent(hs::add);
            if (hs.isEmpty()) return;
            // as cidades do Sparking usam um posicionamento proprio que o "locate" do jogo nao enxerga:
            // procura as marcas que a cidade deixa nos pedacos de mundo carregados em volta do jogador
            Pair<BlockPos, Holder<Structure>> r = findByReferences(level, hs, sp);
            if (r == null) {
                try {
                    r = level.getChunkSource().getGenerator().findNearestMapStructure(level, HolderSet.direct(hs), sp.blockPosition(), 160, false);
                } catch (Throwable ignored) {
                }
            }
            if (r == null) return;
            BlockPos p = r.getFirst();
            ChunkAccess chunk = level.getChunk(p.getX() >> 4, p.getZ() >> 4, ChunkStatus.STRUCTURE_STARTS);
            StructureStart start = chunk.getStartForStructure(r.getSecond().value());
            if (start == null || !start.isValid()) {
                if (WARNED.add("start:" + p)) KiControlMod.LOGGER.info("[Metropole] cidade em {} ainda sem inicio pronto; tento de novo depois.", p);
                return;
            }
            String city = r.getSecond().unwrapKey().map(k -> k.location().getPath()).orElse("west_city");
            addMetro(level, data(level), city, start);
        } catch (Throwable t) {
            KiControlMod.LOGGER.warn("[Metropole] busca falhou: {}", t.toString());
        }
    }

    /** Metropole em volta de uma cidade do Sparking (uma vez por cidade). */
    private static void addMetro(ServerLevel level, Data d, String city, StructureStart start) {
        String key = start.getChunkPos().x + "," + start.getChunkPos().z;
        if (d.metros.containsKey(key)) return;
        BoundingBox bb = start.getBoundingBox();
        Metro mt = new Metro();
        mt.city = city;
        mt.minX = bb.minX();
        mt.minZ = bb.minZ();
        mt.maxX = bb.maxX();
        mt.maxZ = bb.maxZ();
        // se a caixa nao tem o tamanho da cidade (so o "plano" dela), usa o tamanho conhecido em volta do centro
        int want = switch (city) {
            case "west_city" -> gridN * TILE;
            case "east_city" -> 240;
            default -> 352;
        };
        if (Math.abs(bb.getXSpan() - want) > 64 || Math.abs(bb.getZSpan() - want) > 64) {
            BlockPos c = bb.getCenter();
            mt.minX = c.getX() - want / 2;
            mt.minZ = c.getZ() - want / 2;
            mt.maxX = mt.minX + want - 1;
            mt.maxZ = mt.minZ + want - 1;
            KiControlMod.LOGGER.info("[Metropole] caixa de {} com {}x{}; usando {} em volta do centro.", city, bb.getXSpan(), bb.getZSpan(), want);
        }
        int doorY = DOOR_Y.getOrDefault(city, 5);
        mt.originY = bb.minY() + doorY - ground + cfg().groundOffset;
        plan(mt, key.hashCode());
        d.metros.put(key, mt);
        d.setDirty();
        KiControlMod.LOGGER.info("[Metropole] {} em {} vira metropole: {} bairros em volta (nascem com o terreno).", city, bb.getCenter(), mt.districts.size());
    }

    /** Procura nos pedacos carregados perto do jogador alguma referencia a uma das cidades e devolve o inicio dela. */
    private static Pair<BlockPos, Holder<Structure>> findByReferences(ServerLevel level, List<Holder<Structure>> hs, ServerPlayer sp) {
        int cx = sp.getBlockX() >> 4, cz = sp.getBlockZ() >> 4;
        int rad = 16;
        for (int dx = -rad; dx <= rad; dx += 2) {
            for (int dz = -rad; dz <= rad; dz += 2) {
                net.minecraft.world.level.chunk.LevelChunk ch = level.getChunkSource().getChunkNow(cx + dx, cz + dz);
                if (ch == null) continue;
                for (Holder<Structure> h : hs) {
                    it.unimi.dsi.fastutil.longs.LongSet refs = ch.getReferencesForStructure(h.value());
                    if (refs == null || refs.isEmpty()) continue;
                    long startChunk = refs.iterator().nextLong();
                    int sx = net.minecraft.world.level.ChunkPos.getX(startChunk), sz = net.minecraft.world.level.ChunkPos.getZ(startChunk);
                    return Pair.of(new BlockPos((sx << 4) + 8, 64, (sz << 4) + 8), h);
                }
            }
        }
        return null;
    }

    /** Distribui os bairros em aneis em volta da cidade original. */
    private static void plan(Metro mt, int seed) {
        int size = gridN * TILE;
        int rings = Math.min(3, cfg().rings);
        int cx = (mt.minX + mt.maxX) / 2, cz = (mt.minZ + mt.maxZ) / 2;
        int halfX = (mt.maxX - mt.minX + 1) / 2, halfZ = (mt.maxZ - mt.minZ + 1) / 2;
        RandomSource r = RandomSource.create(seed);
        for (int dx = -rings; dx <= rings; dx++) {
            for (int dz = -rings; dz <= rings; dz++) {
                if (dx == 0 && dz == 0) continue;
                District di = new District();
                // alinhado aos chunks (cada pedaco de 16x16 cai inteiro num chunk), sempre para fora da cidade
                di.x0 = align(axis(dx, cx, halfX, size), dx);
                di.z0 = align(axis(dz, cz, halfZ, size), dz);
                di.rot = r.nextInt(4);
                mt.districts.add(di);
            }
        }
    }

    private static int align(int v, int d) {
        return d > 0 ? Math.floorDiv(v + TILE - 1, TILE) * TILE : Math.floorDiv(v, TILE) * TILE;
    }

    /** Canto do bairro num eixo: colado na cidade original (que pode ter outro tamanho) e depois de bairro em bairro. */
    private static int axis(int d, int center, int half, int size) {
        if (d == 0) return center - size / 2;
        if (d > 0) return center + half + (d - 1) * size;
        return center - half - (-d) * size;
    }

    // ------------------------------------------------------------ construir perto dos jogadores

    private static void build(ServerLevel level, long deadline) {
        Data d = data(level);
        if (d.metros.isEmpty()) return;
        int radius = Math.max(48, cfg().buildRadius);
        for (ServerPlayer sp : level.players()) {
            int px = sp.getBlockX(), pz = sp.getBlockZ();
            for (Metro mt : d.metros.values()) {
                for (District di : mt.districts) {
                    int size = gridN * TILE;
                    if (px < di.x0 - radius || px > di.x0 + size + radius || pz < di.z0 - radius || pz > di.z0 + size + radius) continue;
                    // pedacos mais perto primeiro
                    int gx0 = Math.max(0, (px - radius - di.x0) / TILE), gx1 = Math.min(gridN - 1, (px + radius - di.x0) / TILE);
                    int gz0 = Math.max(0, (pz - radius - di.z0) / TILE), gz1 = Math.min(gridN - 1, (pz + radius - di.z0) / TILE);
                    int bestX = -1, bestZ = -1;
                    long bestD = Long.MAX_VALUE;
                    for (int gx = gx0; gx <= gx1; gx++) {
                        for (int gz = gz0; gz <= gz1; gz++) {
                            if (di.placed.get(gx * gridN + gz)) continue;
                            int bx = di.x0 + gx * TILE + 8, bz = di.z0 + gz * TILE + 8;
                            if (!tileLoaded(level, di.x0 + gx * TILE, di.z0 + gz * TILE)) continue;
                            long dd = (long) (bx - px) * (bx - px) + (long) (bz - pz) * (bz - pz);
                            if (dd < bestD) {
                                bestD = dd;
                                bestX = gx;
                                bestZ = gz;
                            }
                        }
                    }
                    while (bestX >= 0) {
                        place(level, mt, di, bestX, bestZ);
                        di.placed.set(bestX * gridN + bestZ);
                        d.setDirty();
                        if (System.nanoTime() > deadline) return;
                        bestX = -1;
                        // proximo mais perto no mesmo bairro
                        bestD = Long.MAX_VALUE;
                        for (int gx = gx0; gx <= gx1; gx++) {
                            for (int gz = gz0; gz <= gz1; gz++) {
                                if (di.placed.get(gx * gridN + gz)) continue;
                                int bx = di.x0 + gx * TILE + 8, bz = di.z0 + gz * TILE + 8;
                                if (!tileLoaded(level, di.x0 + gx * TILE, di.z0 + gz * TILE)) continue;
                                long dd = (long) (bx - px) * (bx - px) + (long) (bz - pz) * (bz - pz);
                                if (dd < bestD) {
                                    bestD = dd;
                                    bestX = gx;
                                    bestZ = gz;
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * O pedaco de 16x16 nem sempre cai alinhado com os pedacos de mundo: pode pegar ate 4 deles. So constroi com
     * todos carregados (senao o jogo teria que gerar terreno na hora, travando o servidor).
     */
    private static boolean tileLoaded(ServerLevel level, int x0, int z0) {
        int ax = x0 >> 4, az = z0 >> 4, bx = (x0 + TILE - 1) >> 4, bz = (z0 + TILE - 1) >> 4;
        return level.hasChunk(ax, az) && level.hasChunk(bx, az) && level.hasChunk(ax, bz) && level.hasChunk(bx, bz);
    }

    /** Pedaco da grade original que cai nesta celula, com o giro do bairro. */
    private static String tileFor(int rot, int gx, int gz) {
        int n = gridN - 1;
        return switch (rot) {
            case 1 -> grid[gz][n - gx];      // giro de 90 (horario): (x,z) -> (n-z, x)
            case 2 -> grid[n - gx][n - gz];
            case 3 -> grid[n - gz][gx];
            default -> grid[gx][gz];
        };
    }

    private static void place(ServerLevel level, Metro mt, District di, int gx, int gz) {
        String name = tileFor(di.rot, gx, gz);
        if (name == null) return;
        int x0 = di.x0 + gx * TILE, z0 = di.z0 + gz * TILE, y0 = mt.originY;
        StructureTemplate t = TEMPLATES.computeIfAbsent(name, n -> level.getStructureManager().getOrCreate(new ResourceLocation(SPK, "west_city_tiles/" + n)));
        if (t == null || t.getSize().getX() == 0) {
            if (WARNED.add("tpl:" + name)) KiControlMod.LOGGER.warn("[Metropole] pedaco {} do Sparking nao carregou (vazio).", name);
            return;
        }
        if (WARNED.add("first:" + mt.city + di.x0 + "," + di.z0)) KiControlMod.LOGGER.info("[Metropole] construindo bairro de {} em {}, {} (altura {}).", mt.city, di.x0, di.z0, y0);
        prepare(level, x0, y0, z0, t.getSize().getY());
        Rotation rot = switch (di.rot) {
            case 1 -> Rotation.CLOCKWISE_90;
            case 2 -> Rotation.CLOCKWISE_180;
            case 3 -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        int s = TILE - 1;
        BlockPos at = switch (di.rot) {
            case 1 -> new BlockPos(x0 + s, y0, z0);
            case 2 -> new BlockPos(x0 + s, y0, z0 + s);
            case 3 -> new BlockPos(x0, y0, z0 + s);
            default -> new BlockPos(x0, y0, z0);
        };
        StructurePlaceSettings set = new StructurePlaceSettings().setRotation(rot).setIgnoreEntities(true).setKnownShape(true);
        try {
            level.registryAccess().registryOrThrow(Registries.PROCESSOR_LIST)
                    .getOptional(new ResourceLocation(SPK, "arena_foundation"))
                    .ifPresent((StructureProcessorList pl) -> {
                        for (StructureProcessor pr : pl.list()) set.addProcessor(pr);
                    });
        } catch (Throwable ignored) {
        }
        t.placeInWorld(level, at, at, set, level.getRandom(), 2);
    }

    /** Aplaina a coluna do pedaco: aterro de pedra/terra ate o chao e morro cortado acima. */
    private static void prepare(ServerLevel level, int x0, int y0, int z0, int height) {
        BlockState air = Blocks.AIR.defaultBlockState(), stone = Blocks.STONE.defaultBlockState(), dirt = Blocks.DIRT.defaultBlockState();
        int top = Math.min(level.getMaxBuildHeight() - 1, y0 + ground + clearAbove);
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int x = x0; x < x0 + TILE; x++) {
            for (int z = z0; z < z0 + TILE; z++) {
                int surf = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
                for (int y = Math.min(top, surf); y >= y0 + height; y--) {
                    m.set(x, y, z);
                    if (!level.getBlockState(m).isAir()) level.setBlock(m, air, 2 | 16);
                }
                for (int y = y0 - 1; y > y0 - 48 && y > level.getMinBuildHeight(); y--) {
                    m.set(x, y, z);
                    BlockState b = level.getBlockState(m);
                    if (b.isSolid()) break;
                    level.setBlock(m, y > y0 - 4 ? dirt : stone, 2 | 16);
                }
            }
        }
    }

    // ------------------------------------------------------------ /dmzcidade: onde esta e quanto ja cresceu

    @SubscribeEvent
    public static void onCommands(net.minecraftforge.event.RegisterCommandsEvent event) {
        event.getDispatcher().register(net.minecraft.commands.Commands.literal("dmzcidade").executes(ctx -> {
            var src = ctx.getSource();
            ServerLevel level = src.getServer().getLevel(Level.OVERWORLD);
            if (level == null) return 0;
            if (!cfg().megaCities || cfg().rings <= 0) {
                src.sendSuccess(() -> net.minecraft.network.chat.Component.translatable("dmzkicontrol.city.off"), false);
                return 1;
            }
            if (!ready()) {
                src.sendSuccess(() -> net.minecraft.network.chat.Component.translatable("dmzkicontrol.city.nomap"), false);
                return 1;
            }
            if (src.getEntity() instanceof ServerPlayer sp) scan(level, sp);
            Data d = data(level);
            if (d.metros.isEmpty()) {
                src.sendSuccess(() -> net.minecraft.network.chat.Component.translatable("dmzkicontrol.city.none"), false);
                return 1;
            }
            net.minecraft.world.phys.Vec3 me = src.getPosition();
            for (Metro mt : d.metros.values()) {
                int cx = (mt.minX + mt.maxX) / 2, cz = (mt.minZ + mt.maxZ) / 2;
                int built = 0, total = 0;
                for (District di : mt.districts) {
                    built += di.placed.cardinality();
                    total += gridN * gridN;
                }
                int dist = (int) Math.sqrt((me.x - cx) * (me.x - cx) + (me.z - cz) * (me.z - cz));
                int b = built, t = total;
                src.sendSuccess(() -> net.minecraft.network.chat.Component.translatable("dmzkicontrol.city.status", mt.city, cx, mt.originY, cz, dist, mt.districts.size(), b, t), false);
            }
            return 1;
        }));
    }

    // ------------------------------------------------------------ sem monstros nas ruas

    @SubscribeEvent
    public static void onSpawn(MobSpawnEvent.FinalizeSpawn event) {
        if (event.getSpawnType() != net.minecraft.world.entity.MobSpawnType.NATURAL) return;
        if (event.getEntity().getType().getCategory() != MobCategory.MONSTER) return;
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        if (grid == null) return;
        int x = (int) event.getX(), z = (int) event.getZ();
        for (Metro mt : data(level).metros.values()) {
            for (District di : mt.districts) {
                int size = gridN * TILE;
                if (x >= di.x0 && x < di.x0 + size && z >= di.z0 && z < di.z0 + size) {
                    event.setSpawnCancelled(true);
                    return;
                }
            }
        }
    }
}
