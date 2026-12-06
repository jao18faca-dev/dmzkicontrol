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
    /** Centro da esfera da nave durante a viagem: no ceu do mundo normal, longe das bases. */
    private static final BlockPos SHIP = new BlockPos(24000, 300, 24000);
    /** Onde fica o aparelho de gravidade da nave montada (para manter carregado). */
    private static BlockPos shipDevice;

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
            case "saiyans" -> toSnakeWay(sp) || toKaio(sp);
            case "namek" -> toShip(sp);
            case "kaioshin" -> toSacredWorld(sp);
            case "cell_games" -> toLookout(sp);
            case "golden_frieza" -> toBeerusPlanet(sp);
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
        if (moved && window.equals("namek")) {
            try {
                landShip(sp);
            } catch (Throwable ex) {
                KiControlMod.LOGGER.warn("[Viagem] nao deu para pousar a nave em Namekusei ({}).", ex.toString());
            }
        }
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
        // treino com o Whis: o Freeza Dourado chega na Terra
        if (dim.equals("dmzsparking:beerus_planet")) return true;
        return sp.level().dimension().equals(Level.OVERWORLD) && sp.blockPosition().distSqr(SHIP) < 32 * 32;
    }

    // ------------------------------------------------------------ Planeta do Senhor Kaio

    /**
     * Como o Goku depois do Raditz: chega no palacio do Enma e corre o Caminho da Serpente ate o Senhor Kaio (o treino
     * do Caminho, nivel 1). Se o treino nao comecar, vai direto para o planeta.
     */
    static boolean toSnakeWay(ServerPlayer sp) {
        if (!cfg().snakeWayTrip) return false;
        try {
            com.dmzkicontrol.trial.Trial t = com.dmzkicontrol.trial.Trials.get("snake_way");
            if (t == null) return false;
            fade(sp);
            if (!com.dmzkicontrol.trial.Trials.start(sp, t, null, null, true, 1)) return false;
            sp.sendSystemMessage(Component.translatable("story.dmzkicontrol.trip.snake_way").withStyle(ChatFormatting.GOLD));
            return true;
        } catch (Throwable ex) {
            KiControlMod.LOGGER.warn("[Viagem] Caminho da Serpente: {}", ex.toString());
            return false;
        }
    }

    /**
     * Depois do Gotenks SSJ3: como o Gohan, para o Mundo Sagrado dos Kaioshins treinar com o Velho Kaioshin (a missao
     * da Espada Z do DMZ e no mesmo mundo). A volta e pelo Teletransporte, como no anime.
     */
    static boolean toSacredWorld(ServerPlayer sp) {
        if (!StoryStages.sendTo(sp, "sacredkaiplanet", false)) return false;
        sp.sendSystemMessage(Component.translatable("story.dmzkicontrol.trip.sacred").withStyle(ChatFormatting.GOLD));
        return true;
    }

    /** Depois do Cell Semi-Perfeito: como o Vegeta e o Trunks, para o Templo de Kami e a Sala do Espirito e do Tempo. */
    static boolean toLookout(ServerPlayer sp) {
        if (!StoryStages.sendTo(sp, "kamilookout", false)) return false;
        sp.sendSystemMessage(Component.translatable("story.dmzkicontrol.trip.lookout").withStyle(ChatFormatting.GOLD));
        return true;
    }

    /** Depois do Bills: como o Goku e o Vegeta, treinar com o Whis no planeta do Bills (treino "Acertar o Whis"). */
    static boolean toBeerusPlanet(ServerPlayer sp) {
        if (!StoryStages.sendTo(sp, "beerus_planet", false)) return false;
        sp.sendSystemMessage(Component.translatable("story.dmzkicontrol.trip.beerus").withStyle(ChatFormatting.GOLD));
        return true;
    }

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
        BlockPos in = buildShip(lvl);
        fade(sp);
        // na entrada, de frente para o meio da sala
        sp.teleportTo(lvl, in.getX() + 0.5, in.getY(), in.getZ() + 0.5, -90f, 0f);
        sp.fallDistance = 0;
        sp.sendSystemMessage(Component.translatable("story.dmzkicontrol.trip.ship").withStyle(ChatFormatting.GOLD));
        sp.sendSystemMessage(Component.translatable("story.dmzkicontrol.trip.ship_hint").withStyle(ChatFormatting.GRAY));
        lvl.playSound(null, sp.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.8f, 0.7f);
        return true;
    }

    /**
     * A nave da Capsule Corp por dentro (desenho do Sparking ou esfera simples), no ceu: a sala de gravidade redonda
     * com o aparelho do DMZ e o gerador. Monta de novo so se o aparelho sumiu. Devolve o ponto da entrada.
     */
    private static BlockPos buildShip(ServerLevel lvl) {
        CapsuleShip.Shape s = CapsuleShip.interior();
        BlockPos dev = CapsuleShip.device(s);
        shipDevice = dev == null ? null : SHIP.offset(dev);
        Block device = gravityDevice();
        lvl.getChunk(SHIP.getX() >> 4, SHIP.getZ() >> 4);
        // a sala grande da 5.30 tem o painel na frente da janela leste: sem ele, e a nave antiga (desmonta e monta)
        boolean built = shipDevice != null && device != null && lvl.getBlockState(shipDevice).is(device)
                && !lvl.getBlockState(SHIP.offset(s.entrance()).below()).isAir()
                && lvl.getBlockState(SHIP.offset(6, -3, 0)).is(Blocks.POLISHED_ANDESITE);
        if (!built) {
            // limpa a nave antiga inteira (a do Sparking ia ate raio 7,3; a 4.29 ate 8)
            CapsuleShip.place(lvl, SHIP, s, CapsuleShip.RADIUS + 1.6);
            // comida para a viagem
            BlockPos barrel = SHIP.offset(s.entrance()).offset(0, 0, 2);
            if (lvl.getBlockState(barrel).isAir()) {
                lvl.setBlock(barrel, Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
                if (lvl.getBlockEntity(barrel) instanceof BarrelBlockEntity b) {
                    b.setItem(0, new ItemStack(Items.BREAD, 32));
                    b.setItem(1, new ItemStack(Items.COOKED_BEEF, 32));
                }
            }
        }
        // o aparelho do DMZ so liga em sala fechada: confere e tampa fresta (porta caida, bloco quebrado)
        int sealed = CapsuleShip.seal(lvl, SHIP, s);
        if (sealed > 0) KiControlMod.LOGGER.info("[Viagem] nave: {} fresta(s) tampada(s) para a sala de gravidade valer.", sealed);
        return SHIP.offset(s.entrance());
    }

    /**
     * Chegada em Namekusei: a nave pousa perto do grupo (uma so por mundo; quem chega depois sai da mesma nave) e
     * o grupo sai pela porta.
     */
    private static void landShip(ServerPlayer sp) {
        ServerLevel lvl = sp.serverLevel();
        if (!lvl.dimension().equals(NAMEK)) return;
        CapsuleShip.Shape s = CapsuleShip.exterior();
        CapsuleShip.Landed landed = CapsuleShip.Landed.of(lvl);
        BlockPos c = landed.centre;
        if (c == null) {
            BlockPos at = sp.blockPosition();
            // a nave fica a leste do grupo, que sai pela porta do lado oeste
            int x = at.getX() + 10, z = at.getZ();
            lvl.getChunk(x >> 4, z >> 4);
            int ground = lvl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            c = new BlockPos(x, ground + s.centreY(), z);
            CapsuleShip.place(lvl, c, s, 6.6);
            CapsuleShip.legs(lvl, c, s);
            landed.centre = c;
            landed.setDirty();
            lvl.playSound(null, c, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 1.2f, 1.6f);
            lvl.sendParticles(ParticleTypes.CLOUD, c.getX() + 0.5, c.getY() - s.centreY() + 0.5, c.getZ() + 0.5, 60, 6, 0.3, 6, 0.05);
        }
        BlockPos out = CapsuleShip.outside(lvl, c, s);
        List<ServerPlayer> group = new java.util.ArrayList<>();
        for (ServerPlayer p : lvl.players()) if (p == sp || (p.distanceTo(sp) < 12 && !p.isSpectator())) group.add(p);
        int i = 0;
        for (ServerPlayer p : group) {
            // em fila na frente da porta, de costas para a nave
            p.teleportTo(lvl, out.getX() + 0.5, out.getY(), out.getZ() + 0.5 + (i - (group.size() - 1) / 2.0) * 1.6, 90f, 0f);
            p.fallDistance = 0;
            i++;
        }
    }

    /** O aparelho de gravidade da nave fica sempre carregado enquanto tem alguem a bordo. */
    private static void chargeShip(MinecraftServer server) {
        ServerLevel lvl = server.overworld();
        if (shipDevice == null) {
            BlockPos d = CapsuleShip.device(CapsuleShip.interior());
            if (d == null) return;
            shipDevice = SHIP.offset(d);
        }
        BlockPos dev = shipDevice;
        if (!lvl.isLoaded(dev)) return;
        boolean aboard = false;
        for (ServerPlayer p : lvl.players()) if (p.blockPosition().distSqr(SHIP) < 24 * 24) aboard = true;
        if (!lvl.isLoaded(SHIP)) aboard = false;
        shipGravity(lvl);
        if (!aboard) return;
        BlockEntity be = lvl.getBlockEntity(dev);
        if (be == null) return;
        be.getCapability(ForgeCapabilities.ENERGY).ifPresent(e -> {
            for (int i = 0; i < 8 && e.canReceive() && e.getEnergyStored() < e.getMaxEnergyStored(); i++) {
                if (e.receiveEnergy(Integer.MAX_VALUE, false) <= 0) break;
            }
        });
    }

    /** Esta dentro da sala da nave (viagem a Namekusei). */
    public static boolean aboardShip(ServerPlayer sp) {
        return sp.level().dimension().equals(Level.OVERWORLD)
                && sp.position().distanceToSqr(SHIP.getX() + 0.5, SHIP.getY() + 0.5, SHIP.getZ() + 0.5) < 9.2 * 9.2;
    }

    /**
     * Como o Goku na nave: agachar e clicar no aparelho de gravidade comeca o treino das rajadas que voltam
     * (ship_rebound), sem precisar do mestre.
     */
    @SubscribeEvent
    public static void onDeviceClick(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer sp) || !sp.isShiftKeyDown() || !aboardShip(sp)) return;
        Block device = gravityDevice();
        if (device == null || !sp.level().getBlockState(e.getPos()).is(device)) return;
        // a outra mao chega num segundo evento e encerraria o treino que acabou de comecar
        if (e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) {
            e.setCanceled(true);
            return;
        }
        com.dmzkicontrol.trial.Trial t = com.dmzkicontrol.trial.Trials.get("ship_rebound");
        if (t == null) return;
        e.setCanceled(true);
        com.dmzkicontrol.trial.Trials.start(sp, t, null, e.getPos(), false, 0);
    }

    /** Gravidade da sala agora (0 = desligada). */
    private static int shipG;
    private static int shipCalm;

    /**
     * Gravidade da nave como no anime: o Goku comeca em 10x e vai subindo ate 100x nos 6 dias de viagem. O aparelho
     * do DMZ so liga com a sala toda fechada (a porta da nave abre para o ceu) e pelo menu, entao a zona e registrada
     * direto no GravityDeviceManager do DMZ, cobrindo a esfera. Sobe 10x por vez, de 15 em 15 s, so quando todos a
     * bordo ja aguentam (gravidade liquida do DMZ abaixo de 40); o teto anda com o prazo: 10x no comeco, 100x no fim.
     */
    private static void shipGravity(ServerLevel lvl) {
        List<ServerPlayer> aboard = new java.util.ArrayList<>();
        for (ServerPlayer p : lvl.players())
            if (!p.isSpectator() && p.position().distanceToSqr(SHIP.getX() + 0.5, SHIP.getY() + 0.5, SHIP.getZ() + 0.5) < 9.2 * 9.2) aboard.add(p);
        if (aboard.isEmpty() || !cfg().shipGravity) {
            if (shipG != 0) {
                com.dragonminez.server.util.GravityDeviceManager.unregister(lvl, SHIP);
                shipG = 0;
            }
            return;
        }
        double prog = 0;
        for (ServerPlayer p : aboard) {
            StoryDeadlines.Window w = StoryDeadlines.active(p);
            if (w != null && w.id().equals("namek")) prog = Math.max(prog, StoryDeadlines.progress(p));
        }
        int top = (int) Math.min(100, 10 + Math.floor(prog * 10) * 10);
        int was = shipG;
        if (shipG == 0) shipG = 10;
        else if (shipG > top) shipG = top;
        else if (shipG < top && ++shipCalm >= 15) {
            boolean ready = true;
            for (ServerPlayer p : aboard)
                if (com.dragonminez.server.util.GravityLogic.getNetGravity(p) > 40) ready = false;
            if (ready) shipG += 10;
            shipCalm = 0;
        }
        net.minecraft.world.phys.AABB room = new net.minecraft.world.phys.AABB(SHIP).inflate(8);
        com.dragonminez.server.util.GravityDeviceManager.register(lvl, SHIP, room, shipG);
        if (shipG != was) {
            for (ServerPlayer p : aboard)
                p.displayClientMessage(Component.translatable("story.dmzkicontrol.trip.ship_gravity", shipG).withStyle(ChatFormatting.GOLD), true);
            lvl.playSound(null, SHIP, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.0f, 0.5f + shipG / 200f);
        }
    }

    // ------------------------------------------------------------ Namekusei explode

    public static boolean blasting(ServerPlayer sp) {
        CompoundTag t = data(sp);
        return t.getLong("blast") > 0 || t.getBoolean("erupting");
    }

    // Missao do DMZ Sparking: Namek se despedacando, sair do planeta e voltar para a Terra (frieza_saga:16).

    /**
     * Com a historia do Sparking, a fuga e a missao 16 dele (achar uma capsula espacial e escolher a Terra; so a
     * propria fuga conta). Entao o relogio comeca com essa missao e ninguem e teleportado no fim: o planeta so
     * explode em volta ate a pessoa sair. Sem o Sparking, continua como na 4.29.
     */
    private static boolean sparkingEscape() {
        return com.dmzkicontrol.compat.AddonCompat.sparkingStory();
    }

    /** A missao da fuga esta aceita e ainda nao terminou. */
    private static boolean onEscapeQuest(ServerPlayer sp) {
        try {
            com.dragonminez.common.stats.StatsData d = com.dragonminez.common.stats.StatsProvider
                    .get(com.dragonminez.common.stats.StatsCapability.INSTANCE, sp).resolve().orElse(null);
            com.dragonminez.common.quest.PlayerQuestData q = d == null ? null : d.getPlayerQuestData();
            String key = com.dragonminez.common.quest.PlayerQuestData.sagaQuestKey("frieza_saga", 16);
            return q != null && q.isQuestAccepted(key) && !q.isQuestCompleted(key);
        } catch (Throwable ex) {
            return false;
        }
    }

    private static void endBlast(ServerPlayer sp, CompoundTag t) {
        t.remove("blast");
        t.remove("erupting");
        t.remove("blastTest");
        save(sp, t);
        blastHud(sp, t);
    }

    @SubscribeEvent
    public static void onQuestDone(DMZEvent.QuestCompletedEvent event) {
        if (!cfg().namekExplodes || event.getQuest() == null) return;
        // com o Sparking quem comeca o relogio e a missao da fuga dele (ver tickBlast)
        if (sparkingEscape()) return;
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
        t.putBoolean("blastStarted", true);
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
        // tempo acabou e ainda esta no planeta: 0:00 piscando em vermelho
        if (t.getBoolean("erupting")) {
            KiControlNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new PrepHudS2C("namek_blast", 1, 100, 0));
            return;
        }
        PrepHudS2C msg = left <= 0 ? new PrepHudS2C("", 0, 1, 0)
                : new PrepHudS2C("namek_blast", (int) Math.min(Integer.MAX_VALUE, left), (int) Math.min(Integer.MAX_VALUE, Math.max(1, t.getLong("blastTotal"))), 0);
        KiControlNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), msg);
    }

    private static void tickBlast(ServerPlayer sp) {
        CompoundTag t = data(sp);
        boolean onNamek = sp.level().dimension().equals(NAMEK);
        boolean sparking = sparkingEscape();
        // com o Sparking: a missao da fuga aberta em Namekusei comeca o relogio (uma vez por missao)
        if (sparking && cfg().namekExplodes && onNamek && !blasting(sp)) {
            boolean quest = onEscapeQuest(sp);
            if (quest && !t.getBoolean("blastStarted")) startBlast(sp);
            else if (!quest && t.getBoolean("blastStarted")) {
                t.remove("blastStarted");
                save(sp, t);
            }
            t = data(sp);
        }
        long left = t.getLong("blast");
        boolean erupting = t.getBoolean("erupting");
        if (left <= 0 && !erupting) return;
        if (!onNamek) {
            // saiu do planeta (capsula, nave): escapou
            endBlast(sp, t);
            return;
        }
        if (sparking && !t.getBoolean("blastTest") && !onEscapeQuest(sp)) {
            // a missao terminou (ou foi abandonada) com ele ainda aqui: o relogio some
            endBlast(sp, t);
            return;
        }
        if (erupting) {
            erupt(sp, t);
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
            lvl.sendParticles(ParticleTypes.FLASH, sp.getX(), sp.getY() + 1, sp.getZ(), 1, 0, 0, 0, 0);
            if (sparking) {
                // com o Sparking a fuga tem que ser dele mesmo: nada de teleporte; o planeta explode em volta
                t.putBoolean("erupting", true);
                t.remove("blast");
                save(sp, t);
                lvl.playSound(null, sp.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.AMBIENT, 8f, 0.4f);
                erupt(sp, t);
                return;
            }
            endBlast(sp, t);
            fade(sp);
            if (!StoryStages.sendTo(sp, "kamilookout", true)) home(sp);
            return;
        }
        blastHud(sp, t);
    }

    /**
     * Passou do tempo e ele ainda esta em Namekusei: explosoes colando nele e a cada 3 s um tranco que tira vida
     * (nunca abaixo de 1: morrer aqui poderia travar a missao da fuga do Sparking). Acaba quando sair do planeta.
     */
    private static void erupt(ServerPlayer sp, CompoundTag t) {
        ServerLevel lvl = sp.serverLevel();
        RandomSource r = sp.getRandom();
        for (int i = 0; i < 2; i++) {
            double a = r.nextDouble() * Math.PI * 2, dist = 4 + r.nextDouble() * 12;
            int x = (int) (sp.getX() + Math.cos(a) * dist), z = (int) (sp.getZ() + Math.sin(a) * dist);
            int y = lvl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            lvl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, x + 0.5, y + 1, z + 0.5, 1, 0, 0, 0, 0);
            lvl.sendParticles(ParticleTypes.LAVA, x + 0.5, y + 1, z + 0.5, 20, 2, 0.6, 2, 0.15);
            lvl.sendParticles(ParticleTypes.FLAME, x + 0.5, y + 1, z + 0.5, 30, 2, 1.5, 2, 0.05);
            lvl.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.AMBIENT, 6f, 0.4f + r.nextFloat() * 0.3f);
        }
        if (sp.tickCount % 60 < 20 && !sp.isCreative() && !sp.isSpectator()) {
            float next = Math.max(1f, sp.getHealth() - sp.getMaxHealth() * 0.08f);
            if (next < sp.getHealth()) {
                sp.setHealth(next);
                sp.hurtMarked = true;
                sp.setDeltaMovement(sp.getDeltaMovement().add((r.nextDouble() - 0.5) * 0.8, 0.5, (r.nextDouble() - 0.5) * 0.8));
                lvl.playSound(null, sp.blockPosition(), SoundEvents.PLAYER_HURT, SoundSource.PLAYERS, 1f, 0.8f);
            }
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
                                case "namek" -> {
                                    boolean went = StoryStages.sendTo(sp, "namek", true);
                                    if (went) landShip(sp);
                                    yield went;
                                }
                                case "explosao" -> {
                                    if (!sp.level().dimension().equals(NAMEK)) StoryStages.sendTo(sp, "namek", true);
                                    CompoundTag t = data(sp);
                                    t.remove("blast");
                                    t.remove("erupting");
                                    t.remove("blastStarted");
                                    t.putBoolean("blastTest", true);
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
