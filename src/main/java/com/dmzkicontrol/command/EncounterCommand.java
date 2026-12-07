package com.dmzkicontrol.command;

import com.dmzkicontrol.KiControlMod;
import com.dmzkicontrol.encounter.EncScript;
import com.dmzkicontrol.encounter.EncScripts;
import com.dmzkicontrol.encounter.EncounterDirector;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.Map;

/**
 * Teste das lutas cinematograficas sem precisar fazer a missao.
 * /dmzluta <chefe> [fase]   -> invoca o chefe na sua frente (ou usa um que ja esteja perto) e comeca a fase
 * /dmzluta parar            -> encerra a cena em andamento
 * Chefes: os nomes do autocompletar (raditz ate cellmax). Precisa de permissao de comandos (cheats ligados no LAN).
 */
@Mod.EventBusSubscriber(modid = KiControlMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class EncounterCommand {
    private static final Map<String, String> ALIASES = Map.ofEntries(
            Map.entry("freeza", "frieza_base"), Map.entry("frieza", "frieza_base"),
            Map.entry("freeza100", "frieza_fp"),
            Map.entry("freeza2", "frieza_second"),
            Map.entry("cell", "cell_perfect"),
            Map.entry("cellsuper", "cell_superperfect"),
            Map.entry("vegetamajin", "vegeta_majin"), Map.entry("majinvegeta", "vegeta_majin"),
            Map.entry("superbuu", "superbuu"), Map.entry("buusala", "superbuu_chamber"), Map.entry("buu", "kidbuu"), Map.entry("kidbuu", "kidbuu"),
            Map.entry("beerus", "beerus"), Map.entry("bills", "beerus"),
            Map.entry("raditz", "raditz"), Map.entry("nappa", "nappa"), Map.entry("vegeta", "vegeta_saiyan"),
            Map.entry("oozaru", "ozaru_vegeta"), Map.entry("ginyu", "ginyu"), Map.entry("freeza1", "frieza_first"),
            Map.entry("freeza3", "frieza_third"), Map.entry("a19", "a19"), Map.entry("cellimperfeito", "cell_imperfect"),
            Map.entry("cellsemi", "cell_semiperfect"), Map.entry("dabura", "dabura"), Map.entry("boogordo", "buu_fat"),
            Map.entry("freezadourado", "golden_frieza"), Map.entry("hit", "hit"), Map.entry("black", "black_rose"),
            Map.entry("zamasu", "zamasu_fused"), Map.entry("jiren", "jiren"), Map.entry("broly", "broly"),
            Map.entry("moro", "moro"), Map.entry("gas", "gas"), Map.entry("granolah", "granolah"),
            Map.entry("gamma", "gamma2"), Map.entry("cellmax", "cell_max"),
            Map.entry("cui", "cui"), Map.entry("dodoria", "dodoria"), Map.entry("zarbon", "zarbon"),
            Map.entry("zarbonmonstro", "zarbon_monster"), Map.entry("guldo", "guldo"), Map.entry("recoome", "recoome"),
            Map.entry("burter", "burter"), Map.entry("freezamecha", "mecha_frieza"), Map.entry("reicold", "king_cold"),
            Map.entry("celljr", "cell_jr"), Map.entry("puipui", "puipui"), Map.entry("yakon", "yakon"), Map.entry("jeice", "jeice"), Map.entry("ginyugoku", "ginyu_goku"));
    private static final List<String> NAMES = List.of("raditz", "nappa", "vegeta", "oozaru", "ginyu", "freeza1", "freeza2",
            "freeza3", "freeza", "freeza100", "a19", "cellimperfeito", "cellsemi", "cell", "cellsuper", "dabura", "vegetamajin",
            "boogordo", "superbuu", "buusala", "kidbuu", "beerus", "freezadourado", "hit", "black", "zamasu", "jiren", "broly", "moro",
            "gas", "granolah", "gamma", "cellmax", "cui", "dodoria", "zarbon", "zarbonmonstro", "guldo", "recoome", "burter",
            "jeice", "ginyugoku", "freezamecha", "reicold", "celljr", "puipui", "yakon");

    private EncounterCommand() {}

    @SubscribeEvent
    public static void onRegister(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("dmzluta")
                .requires(s -> s.hasPermission(2))
                .then(Commands.literal("parar").executes(EncounterCommand::stop))
                .then(Commands.argument("chefe", StringArgumentType.word())
                        .suggests((c, b) -> SharedSuggestionProvider.suggest(NAMES, b))
                        .executes(c -> start(c, 1))
                        .then(Commands.argument("fase", IntegerArgumentType.integer(1, 9))
                                .executes(c -> start(c, IntegerArgumentType.getInteger(c, "fase"))))));
        // so no cliente de teste (runClient): pula direto para uma batida
        if (!net.minecraftforge.fml.loading.FMLEnvironment.production)
            event.getDispatcher().register(Commands.literal("dmzcena")
                    .requires(s -> s.hasPermission(2))
                    .then(Commands.argument("chefe", StringArgumentType.word())
                            .suggests((c, b) -> SharedSuggestionProvider.suggest(NAMES, b))
                            .then(Commands.argument("fase", IntegerArgumentType.integer(1, 9))
                                    .then(Commands.argument("batida", IntegerArgumentType.integer(1, 99))
                                            .executes(c -> start(c, IntegerArgumentType.getInteger(c, "fase"), IntegerArgumentType.getInteger(c, "batida")))))));
        if (!net.minecraftforge.fml.loading.FMLEnvironment.production)
            event.getDispatcher().register(Commands.literal("dmzduo")
                    .requires(s -> s.hasPermission(2))
                    .then(Commands.argument("chefe", StringArgumentType.word())
                            .suggests((c, b) -> SharedSuggestionProvider.suggest(NAMES, b))
                            .executes(c -> startDuo(c, 1))
                            .then(Commands.argument("fase", IntegerArgumentType.integer(1, 9))
                                    .executes(c -> startDuo(c, IntegerArgumentType.getInteger(c, "fase"))))));
    }

    private static int start(CommandContext<CommandSourceStack> c, int phase) {
        return start(c, phase, 1);
    }

    private static int start(CommandContext<CommandSourceStack> c, int phase, int beat) {
        return start(c, phase, beat, false);
    }

    private static int startDuo(CommandContext<CommandSourceStack> c, int phase) {
        return start(c, phase, 1, true);
    }

    private static int start(CommandContext<CommandSourceStack> c, int phase, int beat, boolean testDuo) {
        CommandSourceStack src = c.getSource();
        if (!(src.getEntity() instanceof ServerPlayer sp)) {
            src.sendFailure(Component.literal("Use dentro do jogo."));
            return 0;
        }
        String raw = StringArgumentType.getString(c, "chefe").toLowerCase();
        String id = ALIASES.getOrDefault(raw, raw);
        EncScript script = id == null ? null : EncScripts.byId(id);
        if (script == null) {
            src.sendFailure(Component.literal("Chefe desconhecido. Use: " + String.join(", ", NAMES) + "."));
            return 0;
        }
        if (phase > script.phases.size()) {
            src.sendFailure(Component.literal("Esse chefe tem " + script.phases.size() + " fase(s)."));
            return 0;
        }
        if (beat > script.phases.get(phase - 1).beats.size()) {
            src.sendFailure(Component.literal("Essa fase tem " + script.phases.get(phase - 1).beats.size() + " batida(s)."));
            return 0;
        }
        String err = testDuo
                ? EncounterDirector.debugDuoStart(sp, script, phase - 1, beat - 1)
                : EncounterDirector.debugStart(sp, script, phase - 1, beat - 1);
        if (err != null) {
            src.sendFailure(Component.literal(err));
            return 0;
        }
        src.sendSuccess(() -> Component.literal((testDuo ? "Dupla de teste: " : "Cena ")
                + script.id + ", fase " + phase + " de " + script.phases.size()
                + (beat > 1 ? ", batida " + beat : "") + "."), false);
        return 1;
    }

    private static int stop(CommandContext<CommandSourceStack> c) {
        int n = EncounterDirector.stopAll();
        c.getSource().sendSuccess(() -> Component.literal(n == 0 ? "Nenhuma cena em andamento." : "Cena encerrada."), false);
        return n;
    }
}
