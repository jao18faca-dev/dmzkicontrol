package com.dmzkicontrol.trial;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.config.KiControlConfig;
import com.dmzkicontrol.network.KiControlNetwork;
import com.dmzkicontrol.network.TrialHudS2C;
import com.dmzkicontrol.training.TrainingKit;
import com.dragonminez.common.events.DMZEvent;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Motor dos treinos da historia (5.3). Os botoes ficam no dialogo dos mestres do DMZ (aba "Treinar"; Karin e Enma na
 * lista principal) e chamam /dmztreino. O treino escolhido mostra objetivo e tempo no HUD (sem falas), confere as
 * regras (sem voar, sem teletransporte, queda e "morte" sem perder nada) e paga TP pelo {@link TrainingKit} - que ja
 * passa pela curva de treino da historia ({@code StoryGains}/{@code StoryTraining}).
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Trials {
    public static final String PROP_TAG = "dmzk_trial";
    private static final Map<String, Trial> ALL = new LinkedHashMap<>();
    private static final Map<UUID, Run> RUNS = new HashMap<>();

    static {
        // Mestre Kame
        add(Legacy.milk());
        add(new RoshiStone());
        add(new RoshiField());
        add(new RoshiLake());
        add(new RoshiWork());
        add(new GokuFish());
        // Torre Karin (a subida e a Agua Sagrada sao da 5.2: training/karin)
        add(new UltraDivineWater());
        // Outro Mundo
        add(new SnakeWay());
        add(new GenkiDama());
        // Piccolo
        add(Legacy.piccolo());
        add(new GohanSurvival());
        // nave
        add(new ShipRebound());
        // Namekusei, Androides, Boo
        add(new HideKi());
        add(new FullPower());
        add(new TimeChamberWalk());
        add(new LearnToFly());
        add(new ZSword());
        // Dragon Ball Super
        add(new WhisHit());
        add(WhisHit.popo());
    }

    private static void add(Trial t) {
        ALL.put(t.id, t);
    }

    private Trials() {}

    private static KiControlConfig.Trials cfg() {
        KiControlConfig.Trials c = KiControlConfig.get().trials;
        return c == null ? new KiControlConfig.Trials() : c;
    }

    @Nullable
    public static Trial get(String id) {
        return ALL.get(id);
    }

    @Nullable
    public static Run running(ServerPlayer sp) {
        return RUNS.get(sp.getUUID());
    }

    public static int cleared(ServerPlayer sp, String id) {
        return TrainingKit.getInt(sp, "trial_" + id);
    }

    private static int best(ServerPlayer sp, String id) {
        return TrainingKit.getInt(sp, "trial_" + id + "_best");
    }

    private static String masterKey(Entity e) {
        ResourceLocation id = ForgeRegistries.ENTITY_TYPES.getKey(e.getType());
        if (id == null || !"dragonminez".equals(id.getNamespace())) return null;
        return id.getPath();
    }

    /** Cliques durante o treino (pegar a pedra, agarrar o peixe...). */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide() || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        Run r = RUNS.get(sp.getUUID());
        if (r != null && r.onInteract(sp, event.getTarget())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    // ------------------------------------------------------------ comecar

    public static boolean start(ServerPlayer sp, Trial t, @Nullable Entity master, @Nullable BlockPos device, boolean command, int levelOverride) {
        long now = sp.serverLevel().getGameTime();
        Run old = RUNS.get(sp.getUUID());
        if (old != null) {
            boolean same = old.trial == t;
            end(sp, old, "stopped", now);
            if (same && !command) return false;
        }
        if (t.legacy()) {
            t.startLegacy(sp, master, device);
            return true;
        }
        String why = t.refuse(sp, master, command);
        if (why != null) {
            sp.displayClientMessage(Component.translatable("trial.dmzkicontrol.refuse." + why).withStyle(ChatFormatting.RED), false);
            TrialFx.soundTo(sp, "minecraft:entity.villager.no", 0.6f, 1.0f);
            return false;
        }
        int lvl = levelOverride > 0 ? Math.min(t.maxLevel, levelOverride) : t.nextLevel(sp);
        Run r;
        try {
            r = t.create(sp, lvl, master, device);
        } catch (Throwable e) {
            KiControlMod.LOGGER.warn("[Treinos] {} nao comecou: {}", t.id, e.toString());
            return false;
        }
        if (r == null) return false;
        RUNS.put(sp.getUUID(), r);
        r.startTick = now;
        r.last = sp.position();
        try {
            r.begin(sp, now);
        } catch (Throwable e) {
            KiControlMod.LOGGER.warn("[Treinos] {} falhou no comeco: {}", t.id, e.toString());
            RUNS.remove(sp.getUUID());
            removeProps(r);
            return false;
        }
        r.last = sp.position();
        TrainingKit.title(sp, Component.translatable(t.nameKey()).withStyle(ChatFormatting.GOLD),
                Component.translatable("trial.dmzkicontrol." + t.id + ".sub", lvl));
        TrialFx.soundTo(sp, "dragonminez:switch_on", 0.8f, 1.0f);
        hud(sp, r, now);
        return true;
    }

    // ------------------------------------------------------------ relogio

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || RUNS.isEmpty()) return;
        MinecraftServer server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        for (Run r : new ArrayList<>(RUNS.values())) {
            ServerPlayer sp = server.getPlayerList().getPlayer(r.player);
            if (sp == null) {
                RUNS.remove(r.player);
                removeProps(r);
                continue;
            }
            long now = r.level.getGameTime();
            String why;
            try {
                why = rules(sp, r, now);
                if (why == null) why = r.tick(sp, now);
            } catch (Throwable e) {
                KiControlMod.LOGGER.warn("[Treinos] erro em {}: {}", r.trial.id, e.toString());
                why = "stopped";
            }
            if (why == null && r.deadline > 0 && now >= r.deadline) why = r.timeoutWins ? "win" : "time";
            if (why != null) {
                end(sp, r, why, now);
                continue;
            }
            if (now % 5 == 0) hud(sp, r, now);
        }
    }

    /** Regras comuns: sem voar, sem teletransporte, no mesmo mundo. */
    private static String rules(ServerPlayer sp, Run r, long now) {
        if (!sp.isAlive()) return "down";
        if (r.keepDimension && sp.level() != r.level) return "left";
        Vec3 pos = sp.position();
        if (r.noTeleport && r.last != null && now > r.ignoreMoveUntil && pos.distanceTo(r.last) > 14) return "teleport";
        r.moved = r.last == null || now <= r.ignoreMoveUntil ? 0 : Math.sqrt(Math.pow(pos.x - r.last.x, 2) + Math.pow(pos.z - r.last.z, 2));
        r.last = pos;
        if (r.noFly) {
            if (sp.getAbilities().flying) {
                if (++r.flyTicks == 1) sp.displayClientMessage(Component.translatable("trial.dmzkicontrol.nofly").withStyle(ChatFormatting.RED), true);
                if (r.flyTicks > 30) return "flew";
            } else r.flyTicks = 0;
        }
        if (r.noFly && !r.airAllowed) {
            boolean air = !sp.onGround() && !sp.isInWater() && !sp.onClimbable() && aboveGround(sp) > 4;
            r.airTicks = air ? r.airTicks + 1 : 0;
            if (r.airTicks == 30) sp.displayClientMessage(Component.translatable("trial.dmzkicontrol.nofly").withStyle(ChatFormatting.RED), true);
            if (r.airTicks > 80) return "flew";
        }
        boolean sneak = sp.isShiftKeyDown();
        if (sneak && !r.sneaking) r.onSneakPress(sp, now);
        r.sneaking = sneak;
        return null;
    }

    public static double aboveGround(ServerPlayer sp) {
        BlockPos p = sp.blockPosition();
        for (int i = 0; i <= 8; i++) {
            BlockPos q = p.below(i);
            if (!sp.level().getBlockState(q).getCollisionShape(sp.level(), q).isEmpty()) return i;
        }
        return 99;
    }

    // ------------------------------------------------------------ fim

    static void end(ServerPlayer sp, Run r, String why, long now) {
        RUNS.remove(r.player);
        boolean win = "win".equals(why);
        try {
            r.cleanup(sp, win);
        } catch (Throwable e) {
            KiControlMod.LOGGER.warn("[Treinos] limpeza de {}: {}", r.trial.id, e.toString());
        }
        removeProps(r);
        if ("quit".equals(why)) return;
        Trial t = r.trial;
        boolean firstClear = win && r.lvl > cleared(sp, t.id);
        boolean record = false;
        if (win) {
            if (firstClear) TrainingKit.putInt(sp, "trial_" + t.id, r.lvl);
            int mark = r.record(now);
            int old = best(sp, t.id);
            if (mark > 0 && (old <= 0 || mark < old)) {
                TrainingKit.putInt(sp, "trial_" + t.id + "_best", mark);
                record = old > 0;
            }
        }
        double pts = "stopped".equals(why) ? 0 : Math.max(0, r.points(win));
        if (firstClear) pts *= 1.5;
        pts *= Math.max(0, cfg().rewardMultiplier);
        long tp = pts > 0 ? TrainingKit.reward(sp, pts) : 0;
        MutableComponent main = Component.translatable(win ? "trial.dmzkicontrol.win" : "trial.dmzkicontrol.fail")
                .withStyle(win ? ChatFormatting.GOLD : ChatFormatting.RED);
        MutableComponent sub = Component.translatable("trial.dmzkicontrol.fail." + why);
        if (win) sub = Component.translatable(t.nameKey());
        if (!"stopped".equals(why)) TrainingKit.title(sp, main, sub);
        MutableComponent sum = Component.translatable("trial.dmzkicontrol.summary", Component.translatable(t.nameKey()), r.lvl, tp)
                .withStyle(win ? ChatFormatting.YELLOW : ChatFormatting.GRAY);
        if (win && t.timed) sum.append(Component.translatable("trial.dmzkicontrol.time", clock(r.record(now))).withStyle(ChatFormatting.AQUA));
        if (record) sum.append(Component.translatable("trial.dmzkicontrol.record").withStyle(ChatFormatting.LIGHT_PURPLE));
        sp.sendSystemMessage(sum);
        if (firstClear && r.lvl < t.maxLevel) sp.sendSystemMessage(Component.translatable("trial.dmzkicontrol.next", r.lvl + 1).withStyle(ChatFormatting.GREEN));
        if (win) {
            TrialFx.soundTo(sp, "minecraft:entity.player.levelup", 0.8f, 1.1f);
        } else if (!"stopped".equals(why)) {
            TrialFx.soundTo(sp, "dragonminez:switch_off", 0.9f, 0.8f);
        }
        KiControlNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new TrialHudS2C("stopped".equals(why) ? TrialHudS2C.NONE : win ? TrialHudS2C.WIN : TrialHudS2C.FAIL,
                t.id, r.lvl, r.phase, r.cur, r.max, r.extra, -1, 0, 1, why, tp));
    }

    public static String clock(int ticks) {
        int s = Math.max(0, ticks) / 20;
        return String.format("%d:%02d", s / 60, s % 60);
    }

    private static void removeProps(Run r) {
        for (Entity e : r.props) {
            if (e != null && !e.isRemoved()) e.discard();
        }
        r.props.clear();
    }

    private static void hud(ServerPlayer sp, Run r, long now) {
        int left = r.deadline > 0 ? (int) Math.max(0, r.deadline - now) : 0;
        KiControlNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> sp), new TrialHudS2C(TrialHudS2C.RUNNING, r.trial.id, r.lvl, r.phase,
                r.cur, r.max, r.extra, r.meter, left, r.deadline > 0 ? r.limitTicks : 0, "", 0));
    }

    // ------------------------------------------------------------ eventos repassados ao treino

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onAttack(AttackEntityEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        Run r = RUNS.get(sp.getUUID());
        if (r != null && r.onAttack(sp, event.getTarget())) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLeftClick(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof ServerPlayer sp)) return;
        Run r = RUNS.get(sp.getUUID());
        if (r != null && r.onLeftClickBlock(sp, event.getPos(), event.getAction() == PlayerInteractEvent.LeftClickBlock.Action.START)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onFall(LivingFallEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        Run r = RUNS.get(sp.getUUID());
        if (r != null && r.safeFall) {
            event.setDistance(0);
            event.setDamageMultiplier(0);
        }
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        Run r = RUNS.get(sp.getUUID());
        if (r != null) r.onHurt(sp, event.getAmount());
    }

    /** Ninguem morre treinando: quem cairia fica com um pouco de vida e o treino acaba. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        Run r = RUNS.get(sp.getUUID());
        if (r == null || !r.safeDeath) return;
        event.setCanceled(true);
        sp.setHealth(Math.max(2f, sp.getMaxHealth() * 0.1f));
        end(sp, r, "down", sp.serverLevel().getGameTime());
    }

    @SubscribeEvent
    public static void onDash(DMZEvent.PlayerDashEvent event) {
        ServerPlayer sp = event.getPlayer();
        if (sp == null || !event.isCancelable()) return;
        Run r = RUNS.get(sp.getUUID());
        if (r == null || !r.noDash) return;
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        Run r = RUNS.get(sp.getUUID());
        if (r != null) end(sp, r, "quit", sp.serverLevel().getGameTime());
    }

    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent event) {
        for (Run r : new ArrayList<>(RUNS.values())) {
            ServerPlayer sp = event.getServer().getPlayerList().getPlayer(r.player);
            if (sp != null) end(sp, r, "quit", 0);
            else removeProps(r);
        }
        RUNS.clear();
    }

    /** Enfeites que sobraram de um treino (servidor fechou no meio) somem quando o pedaco carrega. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !event.getEntity().getTags().contains(PROP_TAG)) return;
        for (Run r : RUNS.values()) if (r.props.contains(event.getEntity())) return;
        if (event.loadedFromDisk()) event.setCanceled(true);
    }

    // ------------------------------------------------------------ /dmztreino

    /**
     * /dmztreino &lt;id&gt;: o que os botoes do dialogo dos mestres chamam. Jogador comum precisa estar perto do mestre
     * daquele treino; op pode comecar em qualquer lugar e escolher o nivel (teste). Tambem: parar, lista, zerar (op).
     */
    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("dmztreino")
                .then(Commands.literal("lista").requires(s -> s.hasPermission(2)).executes(c -> list(c.getSource())))
                .then(Commands.literal("parar").executes(c -> {
                    ServerPlayer sp = c.getSource().getPlayerOrException();
                    Run r = RUNS.get(sp.getUUID());
                    if (r != null) end(sp, r, "stopped", sp.serverLevel().getGameTime());
                    return 1;
                }))
                .then(Commands.literal("zerar").requires(s -> s.hasPermission(2)).executes(c -> {
                    ServerPlayer sp = c.getSource().getPlayerOrException();
                    for (Trial t : ALL.values()) {
                        TrainingKit.putInt(sp, "trial_" + t.id, 0);
                        TrainingKit.putInt(sp, "trial_" + t.id + "_best", 0);
                    }
                    c.getSource().sendSuccess(() -> Component.translatable("trial.dmzkicontrol.cmd.reset"), false);
                    return 1;
                }))
                .then(Commands.argument("id", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(ALL.keySet(), b))
                        .executes(c -> cmdStart(c.getSource(), StringArgumentType.getString(c, "id"), 0))
                        .then(Commands.argument("nivel", IntegerArgumentType.integer(1, 10)).requires(s -> s.hasPermission(2))
                                .executes(c -> cmdStart(c.getSource(), StringArgumentType.getString(c, "id"), IntegerArgumentType.getInteger(c, "nivel"))))));
    }

    private static int list(CommandSourceStack src) {
        for (Trial t : ALL.values()) {
            MutableComponent line = Component.literal(t.id).withStyle(ChatFormatting.YELLOW).append(" - ").append(Component.translatable(t.nameKey()));
            src.sendSuccess(() -> line, false);
        }
        return ALL.size();
    }

    private static int cmdStart(CommandSourceStack src, String id, int lvl) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer sp = src.getPlayerOrException();
        Trial t = ALL.get(id);
        if (t == null) {
            src.sendFailure(Component.translatable("trial.dmzkicontrol.cmd.unknown", id));
            return 0;
        }
        if (!cfg().enabled) return 0;
        boolean op = src.hasPermission(2);
        Entity master = null;
        if (t.master != null) {
            double bestD = Math.pow(op ? 64 : 24, 2);
            for (Entity e : sp.serverLevel().getEntities(sp, sp.getBoundingBox().inflate(op ? 64 : 24))) {
                if (t.master.equals(masterKey(e)) && e.distanceToSqr(sp) < bestD) {
                    bestD = e.distanceToSqr(sp);
                    master = e;
                }
            }
        }
        if (master == null && t.master != null && (!op || t.legacy())) {
            sp.displayClientMessage(Component.translatable("trial.dmzkicontrol.refuse.far",
                    Component.translatable("entity.dragonminez." + t.master)).withStyle(ChatFormatting.GOLD), false);
            return 0;
        }
        return start(sp, t, master, null, op, op ? lvl : 0) ? 1 : 0;
    }
}
