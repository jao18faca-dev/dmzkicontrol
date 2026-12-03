package com.dmzkicontrol.story;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.config.KiControlConfig;
import com.dmzkicontrol.network.KiControlNetwork;
import com.dmzkicontrol.network.PrepHudS2C;
import com.dragonminez.common.events.DMZEvent;
import com.dragonminez.common.quest.QuestObjective;
import com.dragonminez.common.quest.objectives.KillObjective;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

/**
 * Viagens da historia, ligadas aos prazos de treino ({@link StoryDeadlines}):
 * <ul>
 *   <li>o ano antes dos Saiyajins: o jogador vai para o Planeta do Senhor Kaio (o do DMZ, com a gravidade da
 *       {@code KaiPlanet}) e volta para a Terra, na cratera, quando eles pousam;</li>
 *   <li>a viagem ate Namekusei: a sala de gravidade redonda da nave da Capsule Corp, com o aparelho de gravidade do
 *       proprio DMZ no meio (sempre carregado durante a viagem); no fim do prazo, pouso em Namekusei;</li>
 *   <li>forma final do Freeza vencida em Namekusei: o planeta explode em 5 minutos (relogio no HUD, tremores e
 *       explosoes em volta); quem ainda estiver la vai para a Terra, no Palacio de Kami;</li>
 *   <li>fim dos 10 dias: Arena do Cell; fim dos 7 anos: Torneio de Artes Marciais.</li>
 * </ul>
 * Sem falas: so o nome do lugar no chat e o relogio.
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class StoryTrips {
    private static final String TAG = "dmzkicontrol_trip";
    private static final ResourceKey<Level> NAMEK = ResourceKey.create(Registries.DIMENSION, new ResourceLocation("dragonminez", "namek"));
    /** Centro do piso da sala de gravidade da nave: no ceu do mundo normal, longe das bases. */
    private static final BlockPos SHIP = new BlockPos(24000, 296, 24000);
    private static final int SHIP_R = 7, SHIP_H = 6;

    private StoryTrips() {}

    private static KiControlConfig.Story cfg() {
        return KiControlConfig.get().story;
    }

    private static CompoundTag data(Player p) {
        return p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(TAG);
    }

    private static void save(Player p, CompoundTag tag) {
        CompoundTag keep = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        keep.put(TAG, tag);
        p.getPersistentData().put(Player.PERSISTED_NBT_TAG, keep);
    }

    // ------------------------------------------------------------ ganchos dos prazos

    /** Comeco de um prazo: algumas partes da historia levam o jogador para treinar em outro lugar. */
    static void onStart(ServerPlayer sp, String window) {
        if (!cfg().tripScenes) return;
        boolean ok = switch (window) {
            case "saiyans" -> toKaio(sp);
            case "namek" -> toShip(sp);
            default -> false;
        };
        if (!ok) return;
        CompoundTag t = data(sp);
        t.putString("trip", window);
        save(sp, t);
    }

    /** Fim de um prazo: leva o jogador para onde o inimigo chega. Devolve true se levou. */
    static boolean onArrive(ServerPlayer sp, String window) {
        CompoundTag t = data(sp);
        String trip = t.getString("trip");
        t.remove("trip");
        save(sp, t);
        if (!cfg().tripScenes) return false;
        String key = switch (window) {
            case "saiyans" -> "saiyan_crater";
            case "namek" -> "namek";
            case "cell_games" -> "cell_arena";
            case "buu" -> "budokai";
            default -> null;
        };
        boolean moved = key != null && StoryStages.sendTo(sp, key, false);
        if (!moved && !trip.isEmpty() && inTripPlace(sp)) {
            // nao achou o lugar da chegada: pelo menos sai da nave / do Outro Mundo
            home(sp);
            moved = true;
        }
        if (moved) fade(sp);
        return moved;
    }

    private static boolean inTripPlace(ServerPlayer sp) {
        String dim = sp.level().dimension().location().toString();
        if (dim.equals(KiControlConfig.get().planet.dimension)) return true;
        return sp.level().dimension().equals(Level.OVERWORLD) && sp.blockPosition().distSqr(SHIP) < 32 * 32;
    }

    // ------------------------------------------------------------ Planeta do Senhor Kaio

    static boolean toKaio(ServerPlayer sp) {
        KiControlConfig.Planet c = KiControlConfig.get().planet;
        MinecraftServer server = sp.getServer();
        if (server == null) return false;
        ServerLevel lvl;
        try {
            lvl = server.getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(c.dimension)));
        } catch (Throwable ex) {
            lvl = null;
        }
        if (lvl == null) return false;
        double x = c.centerX + 4, z = c.centerZ;
        int top = (int) Math.floor(c.centerY + Math.sqrt(Math.max(0, c.radius * c.radius - 16)));
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, top - 3, z);
        lvl.getChunk(p.getX() >> 4, p.getZ() >> 4);
        int y = top + 1;
        for (int yy = top - 3; yy < top + 30; yy++) {
            p.setY(yy);
            BlockState below = lvl.getBlockState(p.below());
            if (!below.isAir() && below.blocksMotion() && lvl.getBlockState(p).isAir() && lvl.getBlockState(p.above()).isAir()) {
                y = yy;
                break;
            }
        }
        fade(sp);
        sp.teleportTo(lvl, x, y, z, 90f, 0f);
        sp.fallDistance = 0;
        sp.sendSystemMessage(Component.translatable("story.dmzkicontrol.trip.kaio").withStyle(ChatFormatting.GOLD));
        lvl.playSound(null, sp.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.8f, 0.6f);
        return true;
    }

    // ------------------------------------------------------------ nave de gravidade

    private static Block gravityDevice() {
        Block b = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("dragonminez", "gravity_device"));
        return b == null || b == Blocks.AIR ? null : b;
    }

    static boolean toShip(ServerPlayer sp) {
        MinecraftServer server = sp.getServer();
        ServerLevel lvl = server == null ? null : server.overworld();
        if (lvl == null) return false;
        buildShip(lvl);
        fade(sp);
        sp.teleportTo(lvl, SHIP.getX() + 0.5 + 4, SHIP.getY() + 1, SHIP.getZ() + 0.5, 90f, 0f);
        sp.fallDistance = 0;
        sp.sendSystemMessage(Component.translatable("story.dmzkicontrol.trip.ship").withStyle(ChatFormatting.GOLD));
        sp.sendSystemMessage(Component.translatable("story.dmzkicontrol.trip.ship_hint").withStyle(ChatFormatting.GRAY));
        lvl.playSound(null, sp.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8f, 0.7f);
        return true;
    }

    /** Sala redonda da nave (paredes brancas, piso cinza, luzes no teto) com o aparelho de gravidade do DMZ. */
    private static void buildShip(ServerLevel lvl) {
        BlockPos dev = SHIP.above();
        Block device = gravityDevice();
        for (int cx = (SHIP.getX() - SHIP_R - 1) >> 4; cx <= (SHIP.getX() + SHIP_R + 1) >> 4; cx++)
            for (int cz = (SHIP.getZ() - SHIP_R - 1) >> 4; cz <= (SHIP.getZ() + SHIP_R + 1) >> 4; cz++) lvl.getChunk(cx, cz);
        if (lvl.getBlockState(SHIP.above(SHIP_H)).is(Blocks.WHITE_CONCRETE) && lvl.getBlockState(SHIP).is(Blocks.LIGHT_GRAY_CONCRETE)
                && (device == null || lvl.getBlockState(dev).is(device))) return;
        BlockState wall = Blocks.WHITE_CONCRETE.defaultBlockState();
        BlockState floor = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        BlockState trim = Blocks.GRAY_CONCRETE.defaultBlockState();
        BlockState light = Blocks.SEA_LANTERN.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        int flags = Block.UPDATE_CLIENTS;
        for (int dx = -SHIP_R - 1; dx <= SHIP_R + 1; dx++) {
            for (int dz = -SHIP_R - 1; dz <= SHIP_R + 1; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > SHIP_R + 0.5) continue;
                boolean edge = d > SHIP_R - 0.5;
                for (int y = 0; y <= SHIP_H; y++) {
                    BlockPos p = SHIP.offset(dx, y, dz);
                    BlockState s;
                    if (y == 0) s = edge ? trim : floor;
                    else if (y == SHIP_H) s = Math.abs(d - 4) < 0.5 && (Math.abs(dx) == 0 || Math.abs(dz) == 0 || Math.abs(dx) == Math.abs(dz)) ? light : wall;
                    else if (edge) s = y == 1 ? trim : wall;
                    else s = air;
                    lvl.setBlock(p, s, flags);
                }
            }
        }
        // luzes na parede para nao ficar escuro nos cantos
        for (Direction dir : Direction.Plane.HORIZONTAL) lvl.setBlock(SHIP.relative(dir, SHIP_R).above(3), light, flags);
        if (device != null) lvl.setBlock(dev, device.defaultBlockState(), Block.UPDATE_ALL);
        // comida para a viagem
        BlockPos barrel = SHIP.offset(-SHIP_R + 1, 1, 0);
        lvl.setBlock(barrel, Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
        if (lvl.getBlockEntity(barrel) instanceof BarrelBlockEntity b) {
            b.setItem(0, new ItemStack(Items.BREAD, 32));
            b.setItem(1, new ItemStack(Items.COOKED_BEEF, 32));
        }
    }

    /** O aparelho de gravidade da nave fica sempre carregado enquanto tem alguem a bordo. */
    private static void chargeShip(MinecraftServer server) {
        ServerLevel lvl = server.overworld();
        BlockPos dev = SHIP.above();
        if (!lvl.isLoaded(dev)) return;
        boolean aboard = false;
        for (ServerPlayer p : lvl.players()) if (p.blockPosition().distSqr(SHIP) < 24 * 24) aboard = true;
        if (!aboard) return;
        BlockEntity be = lvl.getBlockEntity(dev);
        if (be == null) return;
        be.getCapability(ForgeCapabilities.ENERGY).ifPresent(e -> {
            for (int i = 0; i < 8 && e.canReceive() && e.getEnergyStored() < e.getMaxEnergyStored(); i++) {
                if (e.receiveEnergy(Integer.MAX_VALUE, false) <= 0) break;
            }
        });
    }

    // ------------------------------------------------------------ Namekusei explode

    public static boolean blasting(ServerPlayer sp) {
        return data(sp).getLong("blast") > 0;
    }

    @SubscribeEvent
    public static void onQuestDone(DMZEvent.QuestCompletedEvent event) {
        if (!cfg().namekExplodes || event.getQuest() == null) return;
        for (QuestObjective o : event.getQuest().getObjectives()) {
            if (!(o instanceof KillObjective k)) continue;
            String id = k.getEntityId() == null ? "" : k.getEntityId();
            if (!id.contains(":")) id = "dragonminez:" + id;
            if (!id.equals("dragonminez:saga_frieza_fp")) continue;
            startBlast(event.getPlayer());
            if (event.getPartyMembers() != null) for (ServerPlayer m : event.getPartyMembers()) if (m != event.getPlayer()) startBlast(m);
            return;
        }
    }

    static void startBlast(ServerPlayer sp) {
        if (sp == null || !sp.level().dimension().equals(NAMEK) || blasting(sp)) return;
        long total = Math.max(20L, cfg().namekExplosionSeconds * 20L);
        CompoundTag t = data(sp);
        t.putLong("blast", total);
        t.putLong("blastTotal", total);
        save(sp, t);
        sp.connection.send(new ClientboundSetTitlesAnimationPacket(10, 60, 20));
        sp.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("story.dmzkicontrol.trip.blast_sub", Math.max(1, cfg().namekExplosionSeconds / 60))));
        sp.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("story.dmzkicontrol.trip.blast").withStyle(ChatFormatting.RED)));
        sp.level().playSound(null, sp.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.AMBIENT, 4f, 0.5f);
        blastHud(sp, t);
    }

    private static void blastHud(ServerPlayer sp, CompoundTag t) {
        long left = t.getLong("blast");
        PrepHudS2C msg = left <= 0 ? new PrepHudS2C("", 0, 1, 0)
                : new PrepHudS2C("namek_blast", (int) Math.min(Integer.MAX_VALUE, left), (int) Math.min(Integer.MAX_VALUE, Math.max(1, t.getLong("blastTotal"))), 0);
        KiControlNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), msg);
    }

    private static void tickBlast(ServerPlayer sp) {
        CompoundTag t = data(sp);
        long left = t.getLong("blast");
        if (left <= 0) return;
        if (!sp.level().dimension().equals(NAMEK)) {
            // saiu do planeta antes (nave, capsula): escapou
            t.remove("blast");
            save(sp, t);
            blastHud(sp, t);
            return;
        }
        left -= 20;
        t.putLong("blast", left);
        save(sp, t);
        ServerLevel lvl = sp.serverLevel();
        RandomSource r = sp.getRandom();
        long total = Math.max(1, t.getLong("blastTotal"));
        // tremores: mais perto e mais vezes no fim
        boolean late = left < total / 5;
        if (late || r.nextInt(2) == 0) {
            double a = r.nextDouble() * Math.PI * 2, dist = late ? 10 + r.nextDouble() * 20 : 20 + r.nextDouble() * 30;
            int x = (int) (sp.getX() + Math.cos(a) * dist), z = (int) (sp.getZ() + Math.sin(a) * dist);
            int y = lvl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            lvl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, x + 0.5, y + 1, z + 0.5, 1, 0, 0, 0, 0);
            lvl.sendParticles(ParticleTypes.LAVA, x + 0.5, y + 1, z + 0.5, 12, 1.5, 0.5, 1.5, 0.1);
            lvl.sendParticles(ParticleTypes.LARGE_SMOKE, x + 0.5, y + 2, z + 0.5, 20, 2, 2, 2, 0.05);
            lvl.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.AMBIENT, late ? 6f : 4f, 0.5f + r.nextFloat() * 0.3f);
        }
        if (left <= 0) {
            t.remove("blast");
            save(sp, t);
            blastHud(sp, t);
            lvl.sendParticles(ParticleTypes.FLASH, sp.getX(), sp.getY() + 1, sp.getZ(), 1, 0, 0, 0, 0);
            fade(sp);
            if (!StoryStages.sendTo(sp, "kamilookout", true)) home(sp);
            return;
        }
        blastHud(sp, t);
    }

    // ------------------------------------------------------------ comum

    /** Passagem curta de tela entre um lugar e outro. */
    private static void fade(ServerPlayer sp) {
        sp.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, false, false, false));
    }

    /** Terra, perto do ponto de nascimento do mundo. */
    private static void home(ServerPlayer sp) {
        MinecraftServer server = sp.getServer();
        if (server == null) return;
        ServerLevel lvl = server.overworld();
        BlockPos s = lvl.getSharedSpawnPos();
        lvl.getChunk(s.getX() >> 4, s.getZ() >> 4);
        int y = lvl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, s.getX(), s.getZ());
        sp.teleportTo(lvl, s.getX() + 0.5, Math.max(y, lvl.getMinBuildHeight() + 2) + 1, s.getZ() + 0.5, sp.getYRot(), 0f);
        sp.fallDistance = 0;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.getTickCount() % 20 != 0) return;
        try {
            chargeShip(server);
        } catch (Throwable ex) {
            KiControlMod.LOGGER.debug("[Viagem] nave: {}", ex.toString());
        }
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) tickBlast(sp);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && blasting(sp)) blastHud(sp, data(sp));
    }

    // ------------------------------------------------------------ comando de teste

    private static final List<String> SCENES = List.of("kaio", "nave", "namek", "explosao", "cratera", "arena", "torneio", "palacio", "terra");

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("dmzviagem").requires(s -> s.hasPermission(2))
                .then(Commands.argument("cena", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(SCENES, b))
                        .executes(c -> {
                            if (!(c.getSource().getEntity() instanceof ServerPlayer sp)) return 0;
                            String scene = StringArgumentType.getString(c, "cena");
                            boolean ok = switch (scene) {
                                case "kaio" -> toKaio(sp);
                                case "nave" -> toShip(sp);
                                case "namek" -> StoryStages.sendTo(sp, "namek", true);
                                case "explosao" -> {
                                    if (!sp.level().dimension().equals(NAMEK)) StoryStages.sendTo(sp, "namek", true);
                                    CompoundTag t = data(sp);
                                    t.remove("blast");
                                    save(sp, t);
                                    startBlast(sp);
                                    yield blasting(sp);
                                }
                                case "cratera" -> StoryStages.sendTo(sp, "saiyan_crater", true);
                                case "arena" -> StoryStages.sendTo(sp, "cell_arena", true);
                                case "torneio" -> StoryStages.sendTo(sp, "budokai", true);
                                case "palacio" -> StoryStages.sendTo(sp, "kamilookout", true);
                                case "terra" -> {
                                    home(sp);
                                    yield true;
                                }
                                default -> false;
                            };
                            if (!ok) sp.sendSystemMessage(Component.translatable("story.dmzkicontrol.trip.fail", scene).withStyle(ChatFormatting.RED));
                            return ok ? 1 : 0;
                        })));
    }
}
