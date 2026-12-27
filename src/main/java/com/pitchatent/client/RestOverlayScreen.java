package com.pitchatent.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.pitchatent.network.C2SStopRestPacket;
import com.pitchatent.network.C2STransitionToSleepPacket;
import com.pitchatent.network.ModNetwork;
import com.pitchatent.sleepingbag.RestRegenerationRules;
import com.pitchatent.sleepingbag.RestThoughtRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Random;

/**
 * Minimalist, non-pausing, transparent overlay extending {@link ChatScreen} (matching
 * vanilla {@code InBedChatScreen}) shown during Cozy Rest Mode inside a complete tent.
 * Keeps live chat and the native HUD (including hearts regenerating live) unobstructed,
 * exits only via the "Get Up" button or ESC, and word-wraps biome-aware ambient thoughts.
 */
public class RestOverlayScreen extends ChatScreen {
    private static final int FADE_IN_TICKS = 30;
    private static final int HOLD_TICKS = 110;
    private static final int FADE_OUT_TICKS = 30;
    private static final int QUIET_PAUSE_TICKS = 45;
    private static final int INITIAL_DELAY_TICKS = 20;

    private static final int THOUGHT_RGB = 0xF5EFE0;
    private static final int BUTTON_WIDTH = 148;
    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_GAP = 10;
    private static final int SAFE_HORIZONTAL_MARGIN = 32;

    @SuppressWarnings("removal")
    private static final ResourceLocation GUI_ICONS_LOCATION = new ResourceLocation("textures/gui/icons.png");
    private static final int HEART_SIZE = 9;
    private static final int HEART_CONTAINER_U = 16;
    private static final int HEART_FULL_U = 52;
    private static final int HEART_NORMAL_V = 0;
    private static final int HEART_HARDCORE_V = 45;

    private final ClientRestState.Entry restEntry;
    private final Random random = new Random();

    @Nullable
    private Button sleepUntilDawnButton;
    @Nullable
    private Button getUpButton;

    @Nullable
    private String currentThoughtKey = null;
    private int phaseTicks = 0;
    private ThoughtPhase thoughtPhase = ThoughtPhase.INITIAL_WAIT;
    private boolean nightSleepAvailable = false;
    private boolean closingRequested = false;

    private boolean regenActive;
    private int regenIntervalTicks;
    private int regenElapsedTicks;

    private enum ThoughtPhase {
        INITIAL_WAIT,
        FADE_IN,
        HOLD,
        FADE_OUT,
        PAUSE
    }

    public RestOverlayScreen(ClientRestState.Entry restEntry) {
        super("");
        this.restEntry = restEntry;
        applyRegenState(restEntry);
    }

    public void onRestStateUpdated(ClientRestState.Entry updated) {
        applyRegenState(updated);
    }

    private void applyRegenState(ClientRestState.Entry entry) {
        this.regenActive = entry.regenActive();
        this.regenIntervalTicks = Math.max(0, entry.regenIntervalTicks());
        this.regenElapsedTicks = this.regenActive && this.regenIntervalTicks > 0
                ? Mth.clamp(entry.regenElapsedTicks(), 0, this.regenIntervalTicks)
                : 0;
    }

    @Override
    protected void init() {
        super.init();
        this.nightSleepAvailable = canSleepUntilDawn();
        rebuildActionButtons();
        enforceChatInputFocus();
    }

    private void rebuildActionButtons() {
        if (this.sleepUntilDawnButton != null) {
            this.removeWidget(this.sleepUntilDawnButton);
            this.sleepUntilDawnButton = null;
        }
        if (this.getUpButton != null) {
            this.removeWidget(this.getUpButton);
            this.getUpButton = null;
        }

        // Positioned above the native HUD (hotbar + XP + hearts/food end around height - 48)
        int buttonY = this.height - 68;

        if (this.nightSleepAvailable) {
            int btnWidth = Math.min(BUTTON_WIDTH, Math.max(88, (this.width - 24 - BUTTON_GAP) / 2));
            int totalWidth = btnWidth * 2 + BUTTON_GAP;
            int leftX = (this.width - totalWidth) / 2;

            this.sleepUntilDawnButton = this.addRenderableWidget(
                    Button.builder(
                                    Component.translatable("gui.pitchatent.rest.sleep_until_dawn"),
                                    btn -> requestTransitionToSleep()
                            )
                            .bounds(leftX, buttonY, btnWidth, BUTTON_HEIGHT)
                            .build()
            );
            this.getUpButton = this.addRenderableWidget(
                    Button.builder(
                                    Component.translatable("gui.pitchatent.rest.get_up"),
                                    btn -> requestStandUp()
                            )
                            .bounds(leftX + btnWidth + BUTTON_GAP, buttonY, btnWidth, BUTTON_HEIGHT)
                            .build()
            );
        } else {
            int btnWidth = Math.min(BUTTON_WIDTH, Math.max(100, this.width - 24));
            this.getUpButton = this.addRenderableWidget(
                    Button.builder(
                                    Component.translatable("gui.pitchatent.rest.get_up"),
                                    btn -> requestStandUp()
                            )
                            .bounds((this.width - btnWidth) / 2, buttonY, btnWidth, BUTTON_HEIGHT)
                            .build()
            );
        }
        enforceChatInputFocus();
    }

    private void enforceChatInputFocus() {
        if (this.sleepUntilDawnButton != null) {
            this.sleepUntilDawnButton.setFocused(false);
        }
        if (this.getUpButton != null) {
            this.getUpButton.setFocused(false);
        }
        if (this.input != null) {
            super.setFocused(this.input);
            this.input.setFocused(true);
        }
    }

    @Override
    protected void changeFocus(ComponentPath path) {
        // Keep keyboard focus permanently on the chat EditBox so UP/DOWN history,
        // LEFT/RIGHT cursor movement, and TAB completion never shift focus to buttons.
        enforceChatInputFocus();
    }

    @Override
    public void setFocused(@Nullable GuiEventListener focused) {
        if (this.input != null && focused != this.input) {
            enforceChatInputFocus();
            return;
        }
        super.setFocused(focused);
    }

    private void requestStandUp() {
        if (this.closingRequested) {
            return;
        }
        this.closingRequested = true;
        ModNetwork.sendToServer(C2SStopRestPacket.INSTANCE);
        this.onClose();
    }

    private void requestTransitionToSleep() {
        if (this.closingRequested) {
            return;
        }
        this.closingRequested = true;
        ModNetwork.sendToServer(C2STransitionToSleepPacket.INSTANCE);
        this.onClose();
    }

    @Override
    public void removed() {
        if (!this.closingRequested) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && ClientRestState.get(mc.player.getUUID()) != null) {
                this.closingRequested = true;
                ModNetwork.sendToServer(C2SStopRestPacket.INSTANCE);
            }
        }
        super.removed();
    }

    @Override
    public void tick() {
        super.tick();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || ClientRestState.get(mc.player.getUUID()) == null) {
            this.onClose();
            return;
        }

        boolean nowCanSleep = canSleepUntilDawn();
        if (nowCanSleep != this.nightSleepAvailable) {
            this.nightSleepAvailable = nowCanSleep;
            rebuildActionButtons();
        }

        if (this.regenActive && this.regenIntervalTicks > 0) {
            this.regenElapsedTicks = Math.min(this.regenIntervalTicks, this.regenElapsedTicks + 1);
        } else {
            this.regenElapsedTicks = 0;
        }

        advanceThoughtCycle();
    }

    private void advanceThoughtCycle() {
        this.phaseTicks++;
        switch (this.thoughtPhase) {
            case INITIAL_WAIT -> {
                if (this.phaseTicks >= INITIAL_DELAY_TICKS) {
                    selectNextThought();
                    this.thoughtPhase = ThoughtPhase.FADE_IN;
                    this.phaseTicks = 0;
                }
            }
            case FADE_IN -> {
                if (this.phaseTicks >= FADE_IN_TICKS) {
                    this.thoughtPhase = ThoughtPhase.HOLD;
                    this.phaseTicks = 0;
                }
            }
            case HOLD -> {
                if (this.phaseTicks >= HOLD_TICKS) {
                    this.thoughtPhase = ThoughtPhase.FADE_OUT;
                    this.phaseTicks = 0;
                }
            }
            case FADE_OUT -> {
                if (this.phaseTicks >= FADE_OUT_TICKS) {
                    this.thoughtPhase = ThoughtPhase.PAUSE;
                    this.phaseTicks = 0;
                }
            }
            case PAUSE -> {
                if (this.phaseTicks >= QUIET_PAUSE_TICKS) {
                    selectNextThought();
                    this.thoughtPhase = ThoughtPhase.FADE_IN;
                    this.phaseTicks = 0;
                }
            }
        }
    }

    private void selectNextThought() {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        boolean hasRainPrecipitation = false;
        RestThoughtRules.BiomeClimate climate = RestThoughtRules.BiomeClimate.TEMPERATE;

        if (level != null) {
            Biome biome = level.getBiome(this.restEntry.headPos()).value();
            climate = RestThoughtRules.classifyBiomeTemperature(biome.getBaseTemperature());
            hasRainPrecipitation = biome.getPrecipitationAt(this.restEntry.headPos()) == Biome.Precipitation.RAIN;
        }

        boolean raining = level != null && level.isRaining() && hasRainPrecipitation;
        boolean thundering = level != null && level.isThundering() && hasRainPrecipitation;
        boolean night = level != null && isNightOrStorm(level);

        RestThoughtRules.ThoughtContext context = new RestThoughtRules.ThoughtContext(
                raining,
                thundering,
                night,
                this.restEntry.tier().isInsulated(),
                this.restEntry.hasGroundsheet(),
                climate
        );
        this.currentThoughtKey = RestThoughtRules.pickNextKey(context, this.currentThoughtKey, this.random::nextInt);
    }

    private boolean canSleepUntilDawn() {
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null || !level.dimensionType().bedWorks()) {
            return false;
        }
        return isNightOrStorm(level);
    }

    private static boolean isNightOrStorm(Level level) {
        if (level.isThundering()) {
            return true;
        }
        long dayTime = level.getDayTime() % 24000L;
        if (level.isRaining()) {
            return dayTime >= 12010L && dayTime <= 23991L;
        }
        return dayTime >= 12542L && dayTime <= 23459L;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            requestStandUp();
            return true;
        }
        enforceChatInputFocus();
        if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            String message = this.input.getValue();
            if (!message.isEmpty()) {
                this.handleChatInput(message, true);
            }
            this.input.setValue("");
            if (this.minecraft != null) {
                this.minecraft.gui.getChat().resetChatScroll();
            }
            enforceChatInputFocus();
            return true;
        }
        boolean handled = super.keyPressed(keyCode, scanCode, modifiers);
        enforceChatInputFocus();
        return handled;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean handled = super.mouseClicked(mouseX, mouseY, button);
        if (!this.closingRequested) {
            enforceChatInputFocus();
        }
        return handled;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderAmbientThought(graphics, partialTick);
        renderRegenHeartTimer(graphics, partialTick);
    }

    private void renderRegenHeartTimer(GuiGraphics graphics, float partialTick) {
        if (!this.regenActive || this.regenIntervalTicks <= 0) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui) {
            return;
        }
        if (mc.player.isCreative() || mc.player.isSpectator()) {
            return;
        }
        if (mc.player.getHealth() <= 0.0F || mc.player.getHealth() >= mc.player.getMaxHealth()) {
            return;
        }

        float smoothElapsed = Math.min((float) this.regenIntervalTicks, (float) this.regenElapsedTicks + partialTick);
        float progress = RestRegenerationRules.computeProgress(true, smoothElapsed, this.regenIntervalTicks);

        // Placed discreetly immediately to the left of the vanilla health bar (which starts at width/2 - 91, height - 39)
        int heartX = this.width / 2 - 103;
        int heartY = this.height - 39;
        int heartV = mc.level.getLevelData().isHardcore() ? HEART_HARDCORE_V : HEART_NORMAL_V;

        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 0.78F);
        graphics.blit(
                GUI_ICONS_LOCATION,
                heartX,
                heartY,
                HEART_CONTAINER_U,
                HEART_NORMAL_V,
                HEART_SIZE,
                HEART_SIZE,
                256,
                256
        );

        float scaledRows = progress * HEART_SIZE;
        int fullRows = Mth.clamp((int) Math.floor(scaledRows), 0, HEART_SIZE);
        float topRowAlpha = scaledRows - fullRows;

        if (fullRows > 0) {
            int yOffset = HEART_SIZE - fullRows;
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 0.95F);
            graphics.blit(
                    GUI_ICONS_LOCATION,
                    heartX,
                    heartY + yOffset,
                    HEART_FULL_U,
                    heartV + yOffset,
                    HEART_SIZE,
                    fullRows,
                    256,
                    256
            );
        }
        if (fullRows < HEART_SIZE && topRowAlpha > 0.02F) {
            int yOffset = HEART_SIZE - fullRows - 1;
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, topRowAlpha * 0.95F);
            graphics.blit(
                    GUI_ICONS_LOCATION,
                    heartX,
                    heartY + yOffset,
                    HEART_FULL_U,
                    heartV + yOffset,
                    HEART_SIZE,
                    1,
                    256,
                    256
            );
        }

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
    }

    private void renderAmbientThought(GuiGraphics graphics, float partialTick) {
        if (this.currentThoughtKey == null) {
            return;
        }
        float alpha = computeThoughtAlpha(partialTick);
        if (alpha <= 0.02F) {
            return;
        }

        int alphaByte = Mth.clamp(Math.round(alpha * 255.0F), 4, 255);
        int textColor = (alphaByte << 24) | THOUGHT_RGB;

        Component thought = Component.translatable(this.currentThoughtKey);
        int maxWidth = Math.max(80, Math.min(260, this.width - SAFE_HORIZONTAL_MARGIN * 2));
        List<FormattedCharSequence> lines = this.font.split(thought, maxWidth);

        int lineHeight = 11;
        int totalHeight = lines.size() * lineHeight;
        int baseY = Math.max(16, this.height - 86 - totalHeight);

        for (int i = 0; i < lines.size(); i++) {
            FormattedCharSequence line = lines.get(i);
            int lineWidth = this.font.width(line);
            int x = Math.max(SAFE_HORIZONTAL_MARGIN / 2, (this.width - lineWidth) / 2);
            int y = baseY + i * lineHeight;
            graphics.drawString(this.font, line, x, y, textColor, true);
        }
    }

    private float computeThoughtAlpha(float partialTick) {
        float t = this.phaseTicks + partialTick;
        return switch (this.thoughtPhase) {
            case FADE_IN -> Mth.clamp(t / FADE_IN_TICKS, 0.0F, 1.0F);
            case HOLD -> 1.0F;
            case FADE_OUT -> Mth.clamp(1.0F - (t / FADE_OUT_TICKS), 0.0F, 1.0F);
            case INITIAL_WAIT, PAUSE -> 0.0F;
        };
    }
}
