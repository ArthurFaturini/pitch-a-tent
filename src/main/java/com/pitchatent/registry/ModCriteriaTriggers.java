package com.pitchatent.registry;

import com.pitchatent.advancement.TentActionTrigger;
import net.minecraft.advancements.CriteriaTriggers;

public final class ModCriteriaTriggers {
    public static final TentActionTrigger TENT_ACTION = new TentActionTrigger();

    private ModCriteriaTriggers() {
    }

    public static void register() {
        CriteriaTriggers.register(TENT_ACTION);
    }
}
