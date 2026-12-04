package com.dmzkicontrol.client.trial;

import net.minecraft.client.Minecraft;

import java.util.Map;

/**
 * Quais treinos da historia cada mestre do DMZ mostra no dialogo (id do NPC no DMZ 2.2.1 -&gt; ids dos treinos).
 * O botao fecha o dialogo e pede o treino ao servidor (/dmztreino &lt;id&gt;).
 */
public final class TrialTab {
    /** Aba "Treinar" do dialogo. */
    private static final Map<String, String[]> TAB = Map.of(
            "roshi", new String[]{"milk_run", "roshi_stone", "roshi_field", "roshi_lake", "roshi_work"},
            "piccolo", new String[]{"piccolo_dodge", "gohan_survival"},
            "goku", new String[]{"goku_fish", "ship_rebound", "full_power"},
            "gohan", new String[]{"learn_to_fly"},
            "krillin", new String[]{"hide_ki"},
            "oldkai", new String[]{"z_sword"},
            "kingkai", new String[]{"genki_dama"});
    /** Mestres sem a aba "Treinar" no DMZ (Enma, Karin, Mr. Popo): a opcao vai na lista principal. */
    private static final Map<String, String[]> ROOT = Map.of(
            "enma", new String[]{"snake_way"},
            "karin", new String[]{"sacred_water", "karin_ultra"},
            "popo", new String[]{"popo_hit", "time_chamber"},
            "whis", new String[]{"whis_hit"});

    private TrialTab() {}

    public static String[] tab(String npcId) {
        return npcId == null ? null : TAB.get(npcId);
    }

    public static String[] root(String npcId) {
        return npcId == null ? null : ROOT.get(npcId);
    }

    public static void run(String id) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        mc.setScreen(null);
        // a Agua Sagrada (5.2) tem motor proprio (training/karin)
        mc.player.connection.sendCommand(id.equals("sacred_water") ? "dmzkarin pegar" : "dmztreino " + id);
    }
}
