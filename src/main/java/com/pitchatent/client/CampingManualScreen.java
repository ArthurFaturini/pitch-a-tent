package com.pitchatent.client;

import com.pitchatent.guide.ManualPages;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.PageButton;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Standalone Vanilla+ Camping Manual book screen using Minecraft's classic book.png frame.
 * Resolves all copy via Component.translatable at render time (live language switching),
 * reserves a dedicated header band for title + item icons so body text never overlaps icons
 * or footer navigation buttons, and supports Left/Right keyboard navigation.
 */
public class CampingManualScreen extends Screen {
    @SuppressWarnings("removal")
    private static final ResourceLocation BOOK_LOCATION = new ResourceLocation("minecraft", "textures/gui/book.png");

    private static final int TEXT_LEFT_OFFSET = 36;
    private static final int PAGE_INDICATOR_Y = 14;
    private static final int TITLE_Y = 25;
    private static final int ICON_ROW_Y = 38;
    private static final int ICON_STRIDE = 20;
    private static final int DIVIDER_Y = 57;
    private static final int BODY_START_Y = 61;
    private static final int LINE_HEIGHT = 9;

    private static final int COLOR_TITLE = 0x3B2818;
    private static final int COLOR_BODY = 0x2B2118;
    private static final int COLOR_INDICATOR = 0x6E5B48;
    private static final int COLOR_DIVIDER = 0x456E5A44;

    private int currentPage = 0;
    private int leftPos;
    private int topPos;
    private PageButton forwardButton;
    private PageButton backButton;
    private List<List<ItemStack>> resolvedPageIcons = List.of();

    public CampingManualScreen() {
        super(Component.translatable("item.pitchatent.camping_manual"));
    }

    @Override
    protected void init() {
        super.init();
        this.leftPos = (this.width - ManualPages.BOOK_WIDTH) / 2;
        this.topPos = Math.max(2, (this.height - ManualPages.BOOK_HEIGHT) / 2 - 10);

        this.resolvedPageIcons = buildResolvedIcons();

        this.forwardButton = this.addRenderableWidget(
                new PageButton(this.leftPos + 116, this.topPos + 159, true, btn -> turnPage(1), true)
        );
        this.backButton = this.addRenderableWidget(
                new PageButton(this.leftPos + 43, this.topPos + 159, false, btn -> turnPage(-1), true)
        );

        this.addRenderableWidget(
                Button.builder(CommonComponents.GUI_DONE, btn -> this.onClose())
                        .bounds(this.width / 2 - 100, this.topPos + 196, 200, 20)
                        .build()
        );

        updateButtonVisibility();
    }

    @SuppressWarnings("removal")
    private static List<List<ItemStack>> buildResolvedIcons() {
        List<List<ItemStack>> result = new ArrayList<>(ManualPages.PAGES.size());
        for (ManualPages.PageSpec spec : ManualPages.PAGES) {
            List<ItemStack> icons = new ArrayList<>(spec.iconItemIds().size());
            for (String itemId : spec.iconItemIds()) {
                Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation(itemId));
                if (item != null && item != Items.AIR) {
                    icons.add(new ItemStack(item));
                }
            }
            result.add(icons);
        }
        return result;
    }

    private void turnPage(int delta) {
        int next = this.currentPage + delta;
        if (next >= 0 && next < ManualPages.PAGES.size()) {
            this.currentPage = next;
            updateButtonVisibility();
        }
    }

    private void updateButtonVisibility() {
        if (this.forwardButton != null) {
            this.forwardButton.visible = this.currentPage < ManualPages.PAGES.size() - 1;
        }
        if (this.backButton != null) {
            this.backButton.visible = this.currentPage > 0;
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_RIGHT || keyCode == GLFW.GLFW_KEY_PAGE_DOWN) {
            if (this.currentPage < ManualPages.PAGES.size() - 1) {
                turnPage(1);
                playPageTurnSound();
                return true;
            }
        } else if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_PAGE_UP) {
            if (this.currentPage > 0) {
                turnPage(-1);
                playPageTurnSound();
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private static void playPageTurnSound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);

        // Classic vanilla book background (192x192)
        graphics.blit(BOOK_LOCATION, this.leftPos, this.topPos, 0, 0, ManualPages.BOOK_WIDTH, ManualPages.BOOK_HEIGHT);

        ManualPages.PageSpec spec = ManualPages.PAGES.get(this.currentPage);
        int textLeft = this.leftPos + TEXT_LEFT_OFFSET;
        int textRight = textLeft + ManualPages.TEXT_MAX_WIDTH;
        int centerX = textLeft + ManualPages.TEXT_MAX_WIDTH / 2;

        // 1. Page indicator (e.g. "1 / 9") aligned to top-right inside book margin
        Component pageIndicator = Component.translatable(
                "manual.pitchatent.page_indicator",
                this.currentPage + 1,
                ManualPages.PAGES.size()
        );
        int indWidth = this.font.width(pageIndicator);
        graphics.drawString(this.font, pageIndicator, textRight - indWidth, this.topPos + PAGE_INDICATOR_Y, COLOR_INDICATOR, false);

        // 2. Centered page title in reserved header band
        Component title = Component.translatable(spec.titleKey()).withStyle(ChatFormatting.BOLD);
        int titleWidth = this.font.width(title);
        graphics.drawString(this.font, title, centerX - titleWidth / 2, this.topPos + TITLE_Y, COLOR_TITLE, false);

        // 3. Centered item icon strip in reserved header band (tracks hovered item for tooltip)
        ItemStack hoveredStack = ItemStack.EMPTY;
        List<ItemStack> icons = this.currentPage < this.resolvedPageIcons.size()
                ? this.resolvedPageIcons.get(this.currentPage)
                : List.of();
        if (!icons.isEmpty()) {
            int stripWidth = (icons.size() - 1) * ICON_STRIDE + 16;
            int startX = centerX - stripWidth / 2;
            int iconY = this.topPos + ICON_ROW_Y;
            for (int i = 0; i < icons.size(); i++) {
                int ix = startX + i * ICON_STRIDE;
                ItemStack icon = icons.get(i);
                graphics.renderItem(icon, ix, iconY);
                if (mouseX >= ix && mouseX < ix + 16 && mouseY >= iconY && mouseY < iconY + 16) {
                    hoveredStack = icon;
                }
            }
        }

        // Subtle divider separating header from body text
        graphics.fill(textLeft + 4, this.topPos + DIVIDER_Y, textRight - 4, this.topPos + DIVIDER_Y + 1, COLOR_DIVIDER);

        // 4. Wrapped body text strictly below header band, clamped to MAX_BODY_LINES above PageButtons
        Component body = Component.translatable(spec.bodyKey());
        List<FormattedCharSequence> lines = this.font.split(body, ManualPages.TEXT_MAX_WIDTH);
        int lineCount = Math.min(lines.size(), ManualPages.MAX_BODY_LINES);
        for (int i = 0; i < lineCount; i++) {
            graphics.drawString(this.font, lines.get(i), textLeft, this.topPos + BODY_START_Y + i * LINE_HEIGHT, COLOR_BODY, false);
        }

        super.render(graphics, mouseX, mouseY, partialTick);

        if (!hoveredStack.isEmpty()) {
            graphics.renderTooltip(this.font, hoveredStack, mouseX, mouseY);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
