package com.dmzkicontrol.trial;

import com.dmzkicontrol.training.MilkRun;
import com.dmzkicontrol.training.PiccoloDodge;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/** Os treinos que ja existiam entram na aba Treinar do mestre, com o codigo e o HUD deles. */
final class Legacy extends Trial {
    interface Starter {
        void start(ServerPlayer sp, @Nullable Entity master, @Nullable BlockPos device);
    }

    private final Starter starter;

    private Legacy(String id, String master, Starter starter) {
        super(id, master, 5, false);
        this.starter = starter;
    }

    static Legacy milk() {
        return new Legacy("milk_run", "master_roshi", (sp, m, d) -> {
            if (m != null) MilkRun.begin(sp, m);
        });
    }

    static Legacy piccolo() {
        return new Legacy("piccolo_dodge", "master_piccolo", (sp, m, d) -> {
            if (m != null) PiccoloDodge.begin(sp, m);
        });
    }

    @Override
    public boolean legacy() {
        return true;
    }

    @Override
    public void startLegacy(ServerPlayer sp, @Nullable Entity master, @Nullable BlockPos device) {
        starter.start(sp, master, device);
    }

    @Override
    public Run create(ServerPlayer sp, int level, @Nullable Entity master, @Nullable BlockPos device) {
        return null;
    }
}
