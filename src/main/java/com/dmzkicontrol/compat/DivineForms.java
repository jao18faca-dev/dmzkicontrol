package com.dmzkicontrol.compat;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.config.KiControlConfig;
import com.dmzkicontrol.control.AuraSealManager;
import com.dragonminez.common.network.NetworkHandler;
import com.dragonminez.common.network.S2C.StatsSyncS2C;
import com.dragonminez.common.stats.StatsData;
import com.dragonminez.common.stats.character.Character;
import com.dragonminez.common.stats.extras.FormMasteries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;

/**
 * Instinto Superior e Ultra Ego como formas normais (5.12.0). O DMZ cuida das formas sozinho; o Sparking (desvio do
 * Instinto, raiva do Ultra Ego, treinos do Whis e do Beerus, aura) e o Noea (Instinto Verdadeiro, combate divino) so
 * olham o stack. Os mixins {@code SparkingDivineFormsMixin}, {@code NoeaDivineFormsMixin} e
 * {@code NoeaAbsorbedFormsMixin} passam essas leituras por aqui, e a forma normal aparece para eles como se fosse a
 * somada de antes ({@code instinctforms.sign} = {@code ultrainstinct.sign}).
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DivineForms {
    public static final String UI = "ultrainstinct", UE = "ultraego";
    public static final String UI_RACE = "instinctforms", UE_RACE = "egoforms";
    private static final String[] LOW = {"sign", "mastered"};

    private DivineForms() {}

    public static boolean on() {
        KiControlConfig.DivineForms d = KiControlConfig.get().divineForms;
        return d == null || d.normalForms;
    }

    /** Grupo do stack que o grupo normal representa (ou null). */
    static String stackOf(String raceGroup) {
        if (UI_RACE.equalsIgnoreCase(raceGroup)) return UI;
        if (UE_RACE.equalsIgnoreCase(raceGroup)) return UE;
        return null;
    }

    private static boolean low(String form) {
        return "sign".equalsIgnoreCase(form) || "mastered".equalsIgnoreCase(form);
    }

    private static boolean empty(String s) {
        return s == null || s.isEmpty();
    }

    /**
     * Grupo e forma "somada" que o addon deve ver. {@code onlyFree}: so troca com o stack vazio (o Noea usa o stack para
     * outras coisas, como as formas absorvidas); senao a forma normal vence, menos quando o stack ja e Pressagio/Completo
     * do mesmo grupo. Completo + Verdadeiro aparece como Completo (o desvio do Sparking so conhece Pressagio e Completo).
     */
    private static String[] view(Character c, boolean onlyFree) {
        String sg = c.getActiveStackFormGroup(), sf = c.getActiveStackForm();
        if (!on() || !c.hasActiveForm()) return new String[]{sg, sf};
        String mapped = stackOf(c.getActiveFormGroup());
        String rf = c.getActiveForm();
        if (mapped == null || empty(rf)) return new String[]{sg, sf};
        if (empty(sg)) return new String[]{mapped, rf};
        if (onlyFree) return new String[]{sg, sf};
        if (sg.equalsIgnoreCase(mapped) && low(sf)) return new String[]{sg, sf};
        return new String[]{mapped, rf};
    }

    public static String group(Character c, boolean onlyFree) {
        return view(c, onlyFree)[0];
    }

    public static String form(Character c, boolean onlyFree) {
        return view(c, onlyFree)[1];
    }

    /** Dominio do stack com o das formas normais por cima ({@code instinctforms.x} conta como {@code ultrainstinct.x}). So leitura. */
    public static FormMasteries mergedStack(Character c) {
        FormMasteries stack = c.getStackFormMasteries();
        if (!on()) return stack;
        FormMasteries m = new FormMasteries();
        m.copyFrom(stack);
        for (Map.Entry<String, Double> e : c.getFormMasteries().entries().entrySet()) {
            String k = e.getKey();
            if (k == null || e.getValue() == null) continue;
            String to = null;
            if (k.startsWith(UI_RACE)) to = UI + k.substring(UI_RACE.length());
            else if (k.startsWith(UE_RACE)) to = UE + k.substring(UE_RACE.length());
            if (to != null) m.putMax(to, e.getValue());
        }
        return m;
    }

    /** Dominio de {@code group.form} do stack, contando a forma normal (para os mixins por retorno). */
    public static double mastery(StatsData d, String group, String form, double current) {
        if (!on() || d == null || group == null || form == null) return current;
        String race = UI.equalsIgnoreCase(group) ? UI_RACE : UE.equalsIgnoreCase(group) ? UE_RACE : null;
        if (race == null) return current;
        return Math.max(current, d.getCharacter().getFormMasteries().getMastery(race, form));
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) sp.server.execute(() -> settle(sp));
    }

    /**
     * Quem ja tinha dominio no Pressagio/Completo/Ego somados leva para as formas normais (o maior vale); quem entrou
     * no jogo ainda somado numa delas sai (o stack delas esta trancado).
     */
    static void settle(ServerPlayer sp) {
        if (!on()) return;
        try {
            StatsData data = AuraSealManager.stats(sp);
            if (data == null) return;
            Character c = data.getCharacter();
            FormMasteries race = c.getFormMasteries(), stack = c.getStackFormMasteries();
            boolean changed = false;
            for (String f : LOW) {
                changed |= carry(stack, race, UI, UI_RACE, f);
                changed |= carry(stack, race, UE, UE_RACE, f);
            }
            if (c.hasActiveStackForm()) {
                String g = c.getActiveStackFormGroup(), f = c.getActiveStackForm();
                if ((UI.equalsIgnoreCase(g) || UE.equalsIgnoreCase(g)) && low(f)) {
                    KiControlMod.LOGGER.info("[Formas] {} estava em {}.{} somada, que virou forma normal: sai dela.",
                            sp.getGameProfile().getName(), g, f);
                    c.clearActiveStackForm(sp);
                    changed = true;
                }
            }
            if (changed) NetworkHandler.sendToTrackingEntityAndSelf(new StatsSyncS2C(sp), sp);
        } catch (Throwable t) {
            KiControlMod.LOGGER.debug("[Formas] Instinto/Ego no login: {}", t.toString());
        }
    }

    private static boolean carry(FormMasteries stack, FormMasteries race, String from, String to, String form) {
        double s = stack.getMastery(from, form);
        if (!(s > race.getMastery(to, form))) return false;
        race.setMastery(to, form, s, Math.max(s, 100.0));
        return true;
    }
}
