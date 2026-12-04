package com.dmzkicontrol.story;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.config.KiControlConfig;
import com.dmzkicontrol.network.AgeS2C;
import com.dmzkicontrol.network.KiControlNetwork;
import com.dragonminez.common.quest.PlayerQuestData;
import com.dragonminez.common.stats.StatsCapability;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.StatsProvider;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Idade pela historia (4.34): o jogador tem a idade do Goku na parte da historia em que esta. Crianca (12-13) no
 * comeco do Dragon Ball, um pouco maior (15) no 22o Torneio, adulto (18) depois dos tres anos de treino com o Kami;
 * depois a idade so segue o calendario (24 no Raditz, 30 no Cell, 37 no Boo...). Sem velhice: ninguem envelhece na
 * historia. Quem comeca direto na saga Saiyajin ja e adulto. So o corpo muda; a forca e a mesma.
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class StoryAge {
    private StoryAge() {}

    /** Saga da historia e a idade do Goku no comeco e no fim dela (ids antigos e novos do Sparking/Ultra juntos). */
    private record Span(int from, int to, String... ids) {}

    private static final Span[] LATER = {
            new Span(24, 25, "saiyan_saga"),
            new Span(25, 25, "frieza_saga"),
            new Span(27, 30, "android_saga"),
            new Span(37, 37, "buu_saga"),
            new Span(41, 41, "dmzsparking_s1_beerus", "beerus_saga"),
            new Span(42, 42, "dmzsparking_s2_rof", "rof_saga", "dmzsparking_s3_u7vsu6", "u7vsu6_saga"),
            new Span(43, 43, "dmzsparking_s4_black", "black_saga", "dmzsparking_s5_top", "top_saga",
                    "dmzkicontrol_s1_moro", "moro_saga", "dmzkicontrol_s2_granolah", "granolah_saga",
                    "dmzsparking_s6_broly", "broly_saga"),
            new Span(45, 45, "dmzsparking_s7_superhero", "superhero_saga"),
            new Span(52, 53, "gt_saga"),
    };

    /**
     * Sagas da infancia: a partir de qual missao vem cada idade. Dragon Ball do DMZ (52 missoes): Exercito da Fita
     * Vermelha (13), 22o Torneio (31), 23o Torneio depois do treino no Templo (47). Dragon Ball do Sparking (56):
     * Fita Vermelha (13), depois dos "Tres Anos" (37), depois da Sala do Pendulo (52).
     */
    private static final String[] CHILD = {"classic_saga", "dball_saga"};
    private static final int[][] CHILD_STEPS = {{13, 13, 31, 15, 47, 18}, {13, 13, 37, 15, 52, 18}};
    private static final int START_AGE = 12;
    private static final String OVERRIDE = "dmzkicontrol_age";

    private record State(int age, float scale) {}

    private static final Map<UUID, State> WANT = new HashMap<>();
    private static final Map<UUID, State> SENT = new HashMap<>();

    private static KiControlConfig.Story cfg() {
        return KiControlConfig.get().story;
    }

    /** Escala do corpo para a idade (1 = adulto). */
    public static float scaleFor(int age) {
        if (age <= 0 || age >= 18) return 1f;
        KiControlConfig.Story c = cfg();
        double s = age <= 13 ? c.childScale : c.teenScale;
        return (float) Math.max(0.3, Math.min(1.0, s));
    }

    /** Idade do jogador pela historia; -1 = sem idade (sem personagem, modo historia desligado ou aging desligado). */
    static int compute(ServerPlayer sp, StatsData data) {
        if (!cfg().aging || data == null || data.getStatus() == null || !data.getStatus().isHasCreatedCharacter()) return -1;
        try {
            var gameplay = com.dragonminez.common.config.ConfigManager.getServerConfig().getGameplay();
            if (Boolean.FALSE.equals(gameplay.getStoryModeEnabled())) return -1;
        } catch (Throwable ignored) {
        }
        int forced = persisted(sp).getInt(OVERRIDE);
        if (forced > 0) return forced;
        PlayerQuestData q = data.getPlayerQuestData();
        if (q == null) return -1;
        Set<String> done = q.getCompletedQuestIds(), took = q.getAcceptedQuestIds();
        int best = -1;
        for (Span s : LATER)
            for (String id : s.ids) {
                List<?> quests = quests(id);
                if (quests == null || !touched(id, done, took)) continue;
                int n = 0;
                for (Object o : quests) if (done.contains(PlayerQuestData.sagaQuestKey(id, questId(o)))) n++;
                best = Math.max(best, s.from + (int) Math.floor((s.to - s.from) * (double) n / quests.size()));
            }
        if (best > 0) return best;
        boolean childhood = false;
        for (int i = 0; i < CHILD.length; i++) {
            List<?> quests = quests(CHILD[i]);
            if (quests == null) continue;
            childhood = true;
            if (!touched(CHILD[i], done, took)) continue;
            int current = Integer.MAX_VALUE;
            for (Object o : quests) {
                int qid = questId(o);
                if (!done.contains(PlayerQuestData.sagaQuestKey(CHILD[i], qid))) {
                    current = qid;
                    break;
                }
            }
            int age = START_AGE;
            int[] st = CHILD_STEPS[i];
            for (int k = 0; k + 1 < st.length; k += 2) if (current >= st[k]) age = st[k + 1];
            return age;
        }
        return childhood ? START_AGE : -1;
    }

    private static boolean touched(String saga, Set<String> done, Set<String> took) {
        String p = saga + ":";
        for (String k : done) if (k.startsWith(p)) return true;
        for (String k : took) if (k.startsWith(p)) return true;
        return false;
    }

    private static List<?> quests(String sagaId) {
        try {
            var saga = com.dragonminez.common.quest.QuestRegistry.getSaga(sagaId);
            if (saga == null || saga.getQuests() == null || saga.getQuests().isEmpty()) return null;
            return saga.getQuests();
        } catch (Throwable t) {
            return null;
        }
    }

    private static int questId(Object quest) {
        return ((com.dragonminez.common.quest.Quest) quest).getId();
    }

    private static CompoundTag persisted(Player p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(Player.PERSISTED_NBT_TAG)) root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }

    /** Poe a escala no personagem do DMZ deste lado (servidor ou cliente) e refaz a caixa de colisao se mudou. */
    public static void applyLocal(Player p, float scale) {
        StatsProvider.get(StatsCapability.INSTANCE, p).ifPresent(d -> {
            Object c = d.getCharacter();
            if (c instanceof AgeScaled a && Math.abs(a.dmzkicontrol$ageScale() - scale) > 1e-4f) {
                a.dmzkicontrol$setAgeScale(scale);
                p.refreshDimensions();
            }
        });
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer sp)) return;
        UUID id = sp.getUUID();
        if ((sp.tickCount + id.hashCode()) % 20 == 0) {
            try {
                if (com.dragonminez.server.storage.StorageManager.isLoadPending(sp)) return;
            } catch (Throwable ignored) {
            }
            StatsData data = StatsProvider.get(StatsCapability.INSTANCE, sp).resolve().orElse(null);
            int age = compute(sp, data);
            State now = new State(age, scaleFor(age));
            WANT.put(id, now);
            State before = SENT.get(id);
            if (!now.equals(before)) {
                SENT.put(id, now);
                KiControlNetwork.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> sp), new AgeS2C(id, now.age, now.scale));
                if (before != null && before.age > 0 && now.age > before.age && now.scale > before.scale)
                    sp.displayClientMessage(Component.translatable("message.dmzkicontrol.grew", now.age), true);
            }
        }
        State want = WANT.get(id);
        if (want != null) applyLocal(sp, want.scale);
    }

    @SubscribeEvent
    public static void onTrack(PlayerEvent.StartTracking e) {
        if (!(e.getEntity() instanceof ServerPlayer viewer) || !(e.getTarget() instanceof ServerPlayer target)) return;
        State s = SENT.get(target.getUUID());
        if (s != null) KiControlNetwork.CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), new AgeS2C(target.getUUID(), s.age, s.scale));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        WANT.remove(e.getEntity().getUUID());
        SENT.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        SENT.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        SENT.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        SENT.remove(e.getEntity().getUUID());
    }

    /** /dmzidade [anos|historia]: ve a idade, forca uma idade para testar, ou volta a seguir a historia. */
    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("dmzidade")
                .executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    State s = SENT.get(sp.getUUID());
                    int age = s == null ? -1 : s.age;
                    ctx.getSource().sendSuccess(() -> age > 0
                            ? Component.translatable("message.dmzkicontrol.age", age)
                            : Component.translatable("message.dmzkicontrol.age_none"), false);
                    return 1;
                })
                .then(Commands.literal("historia").requires(src -> src.hasPermission(2)).executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    persisted(sp).remove(OVERRIDE);
                    ctx.getSource().sendSuccess(() -> Component.translatable("message.dmzkicontrol.age_story"), false);
                    return 1;
                }))
                .then(Commands.argument("anos", IntegerArgumentType.integer(1, 120)).requires(src -> src.hasPermission(2)).executes(ctx -> {
                    ServerPlayer sp = ctx.getSource().getPlayerOrException();
                    int a = IntegerArgumentType.getInteger(ctx, "anos");
                    persisted(sp).putInt(OVERRIDE, a);
                    ctx.getSource().sendSuccess(() -> Component.translatable("message.dmzkicontrol.age_forced", a), false);
                    return 1;
                })));
    }
}
