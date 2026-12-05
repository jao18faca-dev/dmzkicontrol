package com.dmzkicontrol.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Habilidades fracas do DMZ que ficam no codigo (o resto esta no {@code race.SkillTune}): Penetracao de Defesa
 * 2,5% -> 4% por nivel (40% no 10) e Reducao de Cura 2% -> 3,5% por nivel (35% no 10; o DMZ ainda limita a soma em
 * 40%). So a conta da habilidade muda (o encantamento de penetracao usa a mesma constante mais adiante e fica).
 * Desliga com {@code story.skillRebalance}.
 */
@Pseudo
@Mixin(targets = "com.dragonminez.server.events.players.combat.CombatEvent", remap = false)
public abstract class SkillBalanceMixin {
    @ModifyConstant(method = "computeDefensePenetration", constant = @Constant(doubleValue = 0.025, ordinal = 0), remap = false, require = 0)
    private static double dmzkicontrol$penetrationPerLevel(double v) {
        return on() ? 0.04 : v;
    }

    @ModifyConstant(method = "onLivingHurt", constant = @Constant(doubleValue = 0.02, ordinal = 0), remap = false, require = 0)
    private static double dmzkicontrol$healingReductionPerLevel(double v) {
        return on() ? 0.035 : v;
    }

    private static boolean on() {
        try {
            return com.dmzkicontrol.config.KiControlConfig.get().story.skillRebalance;
        } catch (Throwable t) {
            return false;
        }
    }
}
