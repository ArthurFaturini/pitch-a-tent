package com.pitchatent.advancement;

import com.google.gson.JsonObject;
import com.pitchatent.PitchATentMod;
import net.minecraft.advancements.critereon.AbstractCriterionTriggerInstance;
import net.minecraft.advancements.critereon.ContextAwarePredicate;
import net.minecraft.advancements.critereon.DeserializationContext;
import net.minecraft.advancements.critereon.SerializationContext;
import net.minecraft.advancements.critereon.SimpleCriterionTrigger;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.GsonHelper;
import org.jetbrains.annotations.Nullable;

/**
 * Reusable advancement criterion trigger for tactile Pitch A Tent gameplay milestones.
 */
public class TentActionTrigger extends SimpleCriterionTrigger<TentActionTrigger.TriggerInstance> {
    @SuppressWarnings("removal")
    public static final ResourceLocation ID = new ResourceLocation(PitchATentMod.MOD_ID, "tent_action");

    public enum Action {
        PITCH_TENT("pitch_tent"),
        LAY_GROUNDSHEET("lay_groundsheet"),
        HANG_LANTERN("hang_lantern"),
        USE_DYED_FABRIC("use_dyed_fabric"),
        WASH_FABRIC("wash_fabric"),
        UNROLL_SLEEPING_BAG("unroll_sleeping_bag"),
        REST_IN_TENT("rest_in_tent");

        private final String serializedName;

        Action(String serializedName) {
            this.serializedName = serializedName;
        }

        public String getSerializedName() {
            return this.serializedName;
        }

        @Nullable
        public static Action fromSerializedName(String name) {
            for (Action action : values()) {
                if (action.serializedName.equals(name)) {
                    return action;
                }
            }
            return null;
        }
    }

    @Override
    public ResourceLocation getId() {
        return ID;
    }

    @Override
    protected TriggerInstance createInstance(JsonObject json, ContextAwarePredicate player, DeserializationContext context) {
        String raw = GsonHelper.getAsString(json, "action");
        Action action = Action.fromSerializedName(raw);
        if (action == null) {
            throw new IllegalArgumentException("Unknown pitchatent:tent_action action: " + raw);
        }
        return new TriggerInstance(player, action);
    }

    public void trigger(ServerPlayer player, Action action) {
        this.trigger(player, instance -> instance.matches(action));
    }

    public static class TriggerInstance extends AbstractCriterionTriggerInstance {
        private final Action action;

        public TriggerInstance(ContextAwarePredicate player, Action action) {
            super(ID, player);
            this.action = action;
        }

        public boolean matches(Action candidate) {
            return this.action == candidate;
        }

        @Override
        public JsonObject serializeToJson(SerializationContext context) {
            JsonObject json = super.serializeToJson(context);
            json.addProperty("action", this.action.getSerializedName());
            return json;
        }
    }
}
