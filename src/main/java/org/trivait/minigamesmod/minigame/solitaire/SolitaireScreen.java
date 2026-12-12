package org.trivait.minigamesmod.minigame.solitaire;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import org.trivait.minigamesmod.MinigamesMod;
import org.trivait.minigamesmod.api.MinigameRegistry;
import org.trivait.minigamesmod.api.PlayingSoundManager;
import org.trivait.minigamesmod.gui.widget.ConfigButton;

import java.util.ArrayList;
import java.util.List;

public final class SolitaireScreen extends Screen {
    private static final int BOARD_WIDTH = 310;
    private static final int BOARD_HEIGHT = 260;
    private static final int CARD_WIDTH = 37;
    private static final int CARD_HEIGHT = 49;
    private static final int COLUMN_GAP = 5;
    private static final int COLUMN_STEP = CARD_WIDTH + COLUMN_GAP;
    private static final int DEAL_DELAY = 30;
    private static final int DEAL_DURATION = 140;
    private static final int DRAW_DURATION = 120;
    private static final int RECYCLE_DURATION = 160;
    private static final int AUTO_MOVE_DURATION = 140;

    private final Screen parent;
    private final Solitaire minigame;
    private static SolitaireGame game;
    private int boardLeft;
    private int boardTop;

    private int selectedColumn = -1;
    private int selectedIndex = -1;
    private int selectedFoundation = -1;
    private boolean selectedWaste;
    private boolean dragging;
    private int dragX;
    private int dragY;
    private static boolean wonTriggered;

    private long lastClickTime = 0;
    private int lastClickColumn = -2;
    private int lastClickIndex = -2;

    private final List<DealStep> dealSteps = new ArrayList<>();
    private long dealStartTime;
    private boolean dealing;

    private boolean drawAnimActive;
    private long drawStartTime;
    private SolitaireGame.Card drawAnimCard;

    private boolean recycleAnimActive;
    private long recycleStartTime;

    private boolean autoMoveActive;
    private long autoMoveStartTime;
    private SolitaireGame.Card autoMoveCard;
    private int autoMoveFromX;
    private int autoMoveFromY;
    private int autoMoveToX;
    private int autoMoveToY;
    private boolean autoMoveFromWaste;
    private int autoMoveFoundation = -1;

    public SolitaireScreen(Screen parent, Solitaire minigame) {
        super(Component.empty());
        this.parent = parent;
        this.minigame = minigame;
    }

    @Override
    protected void init() {
        if (game == null) {
            startGame();
        }
        layout();
        clearWidgets();
        Button back = SpriteIconButton.builder(Component.empty(), button -> onClose(), true)
                .sprite(Identifier.fromNamespaceAndPath(MinigamesMod.MOD_ID, "icon/return"), 15, 15).build();
        back.setTooltip(Tooltip.create(Component.translatable("minigame.2048.undo")));
        back.setRectangle(20, 20, 10, 10);
        Button restart = SpriteIconButton.builder(Component.empty(), button -> restart(), true)
                .sprite(Identifier.fromNamespaceAndPath(MinigamesMod.MOD_ID, "icon/restart"), 15, 15).build();
        restart.setTooltip(Tooltip.create(Component.translatable("minigame.restart")));
        restart.setRectangle(20, 20, 35, 10);
        addRenderableWidget(restart);
        addRenderableWidget(back);
        addRenderableWidget(new ConfigButton(60, 10, minigame));
    }

    private void startGame() {
        layout();
        game = new SolitaireGame();
        wonTriggered = false;
        clearSelection();
        drawAnimActive = false;
        recycleAnimActive = false;
        autoMoveActive = false;
        setupDeal();
        playSound(SoundEvents.WOOL.placeSound().get(), 1.2f);
    }

    private void setupDeal() {
        dealSteps.clear();
        int step = 0;
        for (int c = 0; c < 7; c++) {
            List<SolitaireGame.Card> pile = game.tableau.get(c);
            for (int r = 0; r < pile.size(); r++) {
                dealSteps.add(new DealStep(pile.get(r), c, r, step * DEAL_DELAY));
                step++;
            }
        }
        dealStartTime = System.currentTimeMillis();
        dealing = true;
    }

    private void restart() {
        clearSelection();
        startGame();
        init();
    }

    private void layout() {
        boardLeft = (width - BOARD_WIDTH) / 2;
        boardTop = (height - BOARD_HEIGHT) / 2;
    }

    private int startX() {
        return boardLeft + 9;
    }

    private int topY() {
        return boardTop + 10;
    }

    private int tableauY() {
        return topY() + CARD_HEIGHT + 8;
    }

    private int stockX() {
        return startX();
    }

    private int wasteX() {
        return startX() + COLUMN_STEP;
    }

    private int foundationX(int slot) {
        return startX() + (3 + slot) * COLUMN_STEP;
    }

    private int columnX(int column) {
        return startX() + column * COLUMN_STEP;
    }

    private int columnAt(int x) {
        int col = (x - startX()) / COLUMN_STEP;
        return (col >= 0 && col < 7) ? col : -1;
    }

    private int cardY(int column, int index) {
        List<SolitaireGame.Card> pile = game.tableau.get(column);
        int y = tableauY();
        int faceDownStep = 10;
        int faceUpStep = 15;
        int totalEstimated = 0;
        for (int i = 0; i < pile.size() - 1; i++) {
            totalEstimated += pile.get(i).faceUp ? faceUpStep : faceDownStep;
        }
        int available = BOARD_HEIGHT - 12 - (tableauY() - boardTop) - CARD_HEIGHT;
        if (totalEstimated > available && totalEstimated > 0) {
            float factor = (float) available / totalEstimated;
            faceDownStep = Math.max(4, Math.round(faceDownStep * factor));
            faceUpStep = Math.max(6, Math.round(faceUpStep * factor));
        }
        for (int i = 0; i < index; i++) {
            y += pile.get(i).faceUp ? faceUpStep : faceDownStep;
        }
        return y;
    }

    private int cardAt(int column, int mouseY) {
        List<SolitaireGame.Card> pile = game.tableau.get(column);
        if (pile.isEmpty() || mouseY < tableauY()) {
            return -1;
        }
        for (int i = pile.size() - 1; i >= 0; i--) {
            int cy = cardY(column, i);
            if (selectedColumn == column && !dragging && i >= selectedIndex) {
                cy -= 3;
            }
            if (mouseY >= cy && mouseY < cy + CARD_HEIGHT) {
                return i;
            }
        }
        return -1;
    }

    private boolean inside(int x, int y, int left, int top) {
        return x >= left && x < left + CARD_WIDTH && y >= top && y < top + CARD_HEIGHT;
    }

    private boolean selected() {
        return selectedColumn >= 0 || selectedWaste || selectedFoundation >= 0;
    }

    private void clearSelection() {
        selectedColumn = -1;
        selectedIndex = -1;
        selectedFoundation = -1;
        selectedWaste = false;
        dragging = false;
    }

    private float volume() {
        return Math.max(0.1f, PlayingSoundManager.vol(MinigameRegistry.getConfig(SolitaireVisibleConfig.class).volume));
    }

    private void playSound(SoundEvent event, float pitch) {
        PlayingSoundManager.playSound(event, pitch, volume());
    }
    private void playSound(Holder<SoundEvent> event, float pitch) {
        PlayingSoundManager.playSound(event, pitch, volume());
    }

    private void startAutoMove(SolitaireGame.Card card, int fromX, int fromY, int toX, int toY, boolean fromWaste, int foundationSlot) {
        autoMoveActive = true;
        autoMoveStartTime = System.currentTimeMillis();
        autoMoveCard = card;
        autoMoveFromX = fromX;
        autoMoveFromY = fromY;
        autoMoveToX = toX;
        autoMoveToY = toY;
        autoMoveFromWaste = fromWaste;
        autoMoveFoundation = foundationSlot;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {
        if (game.won) {
            return super.mouseClicked(click, doubled);
        }
        if (dealing) {
            dealing = false;
        }
        layout();
        int x = (int) click.x();
        int y = (int) click.y();

        if (click.button() == InputConstants.MOUSE_BUTTON_RIGHT) {
            if (inside(x, y, wasteX(), topY())) {
                if (!game.waste.isEmpty()) {
                    SolitaireGame.Card topCard = game.waste.get(game.waste.size() - 1);
                    int target = game.findFoundationFor(topCard);
                    if (target != -1 && game.moveWasteToFoundation(target)) {
                        startAutoMove(topCard, wasteX(), topY(), foundationX(target), topY(), true, target);
                        playSound(SoundEvents.WOOL.placeSound().get(), 1.1f);
                        clearSelection();
                        checkWon();
                        return true;
                    }
                }
            }
            int column = columnAt(x);
            if (column >= 0 && y >= tableauY()) {
                List<SolitaireGame.Card> pile = game.tableau.get(column);
                if (!pile.isEmpty() && pile.get(pile.size() - 1).faceUp) {
                    SolitaireGame.Card topCard = pile.get(pile.size() - 1);
                    int target = game.findFoundationFor(topCard);
                    int cy = cardY(column, pile.size() - 1);
                    if (target != -1 && game.moveTableauToFoundation(column, target)) {
                        startAutoMove(topCard, columnX(column), cy, foundationX(target), topY(), false, target);
                        playSound(SoundEvents.WOOL.placeSound().get(), 1.1f);
                        clearSelection();
                        checkWon();
                        return true;
                    }
                }
            }
            return true;
        }

        if (click.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return super.mouseClicked(click, doubled);
        }

        if (inside(x, y, stockX(), topY())) {
            long now = System.currentTimeMillis();
            if (game.stock.isEmpty() && !game.waste.isEmpty()) {
                recycleAnimActive = true;
                recycleStartTime = now;
                game.draw();
                playSound(SoundEvents.BUNDLE_DROP_CONTENTS, 1.1f);
            } else if (!game.stock.isEmpty()) {
                game.draw();
                drawAnimActive = true;
                drawStartTime = now;
                drawAnimCard = game.waste.get(game.waste.size() - 1);
                playSound(SoundEvents.WOOL.placeSound().get(), 1.3f);
            }
            clearSelection();
            return true;
        }

        long now = System.currentTimeMillis();

        if (inside(x, y, wasteX(), topY())) {
            if (!game.waste.isEmpty()) {
                boolean isDouble = (now - lastClickTime < 300 && lastClickColumn == -1);
                lastClickTime = now;
                lastClickColumn = -1;
                lastClickIndex = 0;
                if (isDouble) {
                    SolitaireGame.Card topCard = game.waste.get(game.waste.size() - 1);
                    int target = game.findFoundationFor(topCard);
                    if (target != -1 && game.moveWasteToFoundation(target)) {
                        startAutoMove(topCard, wasteX(), topY(), foundationX(target), topY(), true, target);
                        playSound(SoundEvents.WOOL.placeSound().get(), 1.1f);
                        clearSelection();
                        checkWon();
                        return true;
                    }
                }
                if (selectedWaste) {
                    clearSelection();
                } else {
                    clearSelection();
                    selectedWaste = true;
                    playSound(SoundEvents.WOODEN_BUTTON_CLICK_ON, 1.8f);
                }
            }
            return true;
        }

        for (int slot = 0; slot < 4; slot++) {
            if (inside(x, y, foundationX(slot), topY())) {
                if (selected()) {
                    dropFoundation(slot);
                } else if (game.foundations[slot] > 0) {
                    clearSelection();
                    selectedFoundation = slot;
                    playSound(SoundEvents.WOODEN_BUTTON_CLICK_ON, 1.8f);
                }
                return true;
            }
        }

        int column = columnAt(x);
        if (column >= 0 && y >= tableauY()) {
            if (selected()) {
                dropTableau(column);
                return true;
            }
            int index = cardAt(column, y);
            if (index >= 0) {
                SolitaireGame.Card card = game.tableau.get(column).get(index);
                if (!card.faceUp) {
                    if (index == game.tableau.get(column).size() - 1) {
                        game.flip(column);
                        playSound(SoundEvents.WOODEN_BUTTON_CLICK_ON, 1.5f);
                    }
                } else if (game.canMoveRun(game.tableau.get(column), index)) {
                    boolean isDouble = (now - lastClickTime < 300 && lastClickColumn == column && lastClickIndex == index);
                    lastClickTime = now;
                    lastClickColumn = column;
                    lastClickIndex = index;
                    if (isDouble && index == game.tableau.get(column).size() - 1) {
                        int target = game.findFoundationFor(card);
                        int cy = cardY(column, index);
                        if (target != -1 && game.moveTableauToFoundation(column, target)) {
                            startAutoMove(card, columnX(column), cy, foundationX(target), topY(), false, target);
                            playSound(SoundEvents.WOOL.placeSound().get(), 1.1f);
                            clearSelection();
                            checkWon();
                            return true;
                        }
                    }
                    clearSelection();
                    selectedColumn = column;
                    selectedIndex = index;
                    playSound(SoundEvents.WOODEN_BUTTON_CLICK_ON, 1.8f);
                }
            }
            return true;
        }

        clearSelection();
        return super.mouseClicked(click, doubled);
    }

    private void dropTableau(int target) {
        boolean moved = selectedWaste ? game.moveWasteToTableau(target)
                : selectedFoundation >= 0 ? game.moveFoundationToTableau(selectedFoundation, target)
                : selectedColumn >= 0 ? game.moveTableauToTableau(selectedColumn, selectedIndex, target) : false;
        if (moved) {
            playSound(SoundEvents.WOOL.placeSound().get(), 1.1f);
            checkWon();
        } else if (dragging) {
            playSound(SoundEvents.WOODEN_BUTTON_CLICK_ON, 1.0f);
        }
        clearSelection();
    }

    private void dropFoundation(int target) {
        boolean moved = selectedWaste ? game.moveWasteToFoundation(target)
                : selectedColumn >= 0 ? game.moveTableauToFoundation(selectedColumn, target) : false;
        if (moved) {
            playSound(SoundEvents.WOOL.placeSound().get(), 1.1f);
            checkWon();
        } else if (dragging) {
            playSound(SoundEvents.WOODEN_BUTTON_CLICK_ON, 1.0f);
        }
        clearSelection();
    }

    private void checkWon() {
        if (game.won && !wonTriggered) {
            wonTriggered = true;
            minigame.onWin();
            minigame.getLeaderboard().doPost(1);
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent click, double offsetX, double offsetY) {
        if (click.button() == InputConstants.MOUSE_BUTTON_LEFT && selected()) {
            dragging = true;
            dragX = (int) click.x();
            dragY = (int) click.y();
            return true;
        }
        return super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent click) {
        if (click.button() == InputConstants.MOUSE_BUTTON_LEFT && dragging) {
            int x = (int) click.x();
            int y = (int) click.y();
            int column = columnAt(x);
            if (y >= tableauY() && column >= 0) {
                dropTableau(column);
            } else if (y >= topY() && y < topY() + CARD_HEIGHT) {
                boolean dropped = false;
                for (int slot = 0; slot < 4; slot++) {
                    if (x >= foundationX(slot) && x < foundationX(slot) + CARD_WIDTH) {
                        dropFoundation(slot);
                        dropped = true;
                        break;
                    }
                }
                if (!dropped) {
                    clearSelection();
                }
            } else {
                clearSelection();
            }
            return true;
        }
        return super.mouseReleased(click);
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        if (input.key() == InputConstants.KEY_ESCAPE) {
            onClose();
            return true;
        }
        if (input.key() == InputConstants.KEY_Z && (input.modifiers() & InputConstants.MOD_CONTROL) != 0) {
            if (dealing) {
                dealing = false;
            }
            if (game.undo()) {
                clearSelection();
                drawAnimActive = false;
                recycleAnimActive = false;
                autoMoveActive = false;
                playSound(SoundEvents.WOODEN_BUTTON_CLICK_ON, 1.3f);
            }
            return true;
        }
        return super.keyPressed(input);
    }

    private static int lerp(int from, int to, float progress) {
        return Math.round(from + (to - from) * progress);
    }

    private DealStep findDealStep(int column, int index) {
        for (DealStep step : dealSteps) {
            if (step.column == column && step.index == index) {
                return step;
            }
        }
        return null;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context) {
        super.extractRenderState(context);
        layout();
        long now = System.currentTimeMillis();

        if (drawAnimActive && now - drawStartTime >= DRAW_DURATION) {
            drawAnimActive = false;
            drawAnimCard = null;
        }

        if (recycleAnimActive && now - recycleStartTime >= RECYCLE_DURATION) {
            recycleAnimActive = false;
        }

        if (autoMoveActive && now - autoMoveStartTime >= AUTO_MOVE_DURATION) {
            autoMoveActive = false;
            autoMoveCard = null;
            autoMoveFoundation = -1;
        }

        if (dealing && now - dealStartTime >= dealSteps.size() * DEAL_DELAY + DEAL_DURATION) {
            dealing = false;
        }

        context.blit(GuiPipeline.TEXTURED, SolitaireTextures.GUI_TEXTURE, boardLeft, boardTop, 0, 0, BOARD_WIDTH, BOARD_HEIGHT, BOARD_WIDTH, BOARD_HEIGHT);

        slot(context, stockX(), topY());
        if (!game.stock.isEmpty() || recycleAnimActive) {
            texture(context, SolitaireTextures.CLOSED_CARD, stockX(), topY());
        }

        slot(context, wasteX(), topY());
        if (!game.waste.isEmpty() && !recycleAnimActive) {
            if (drawAnimActive) {
                if (game.waste.size() >= 2) {
                    card(context, game.waste.get(game.waste.size() - 2), wasteX(), topY());
                }
            } else if (dragging && selectedWaste) {
                if (game.waste.size() >= 2) {
                    card(context, game.waste.get(game.waste.size() - 2), wasteX(), topY());
                }
            } else if (autoMoveActive && autoMoveFromWaste) {
                if (!game.waste.isEmpty()) {
                    card(context, game.waste.get(game.waste.size() - 1), wasteX(), topY());
                }
            } else {
                int wy = (selectedWaste && !dragging) ? topY() - 3 : topY();
                card(context, game.waste.get(game.waste.size() - 1), wasteX(), wy);
            }
        }

        for (int slot = 0; slot < 4; slot++) {
            slot(context, foundationX(slot), topY());
            int rank = game.foundations[slot];
            if (rank > 0) {
                SolitaireGame.Suit suit = SolitaireGame.Suit.values()[game.foundationSuits[slot]];
                if (dragging && selectedFoundation == slot) {
                    if (rank > 1) {
                        card(context, card(suit, rank - 1), foundationX(slot), topY());
                    }
                } else if (autoMoveActive && autoMoveFoundation == slot) {
                    if (rank > 1) {
                        card(context, card(suit, rank - 1), foundationX(slot), topY());
                    }
                } else {
                    int fy = (selectedFoundation == slot && !dragging) ? topY() - 3 : topY();
                    card(context, card(suit, rank), foundationX(slot), fy);
                }
            }
        }

        for (int col = 0; col < 7; col++) {
            slot(context, columnX(col), tableauY());
            List<SolitaireGame.Card> pile = game.tableau.get(col);
            for (int i = 0; i < pile.size(); i++) {
                if (dealing) {
                    DealStep step = findDealStep(col, i);
                    if (step != null && now < dealStartTime + step.startMs + DEAL_DURATION) {
                        continue;
                    }
                }
                if (dragging && selectedColumn == col && i >= selectedIndex) {
                    continue;
                }
                int y = cardY(col, i);
                if (selectedColumn == col && !dragging && i >= selectedIndex) {
                    y -= 3;
                }
                SolitaireGame.Card current = pile.get(i);
                if (current.faceUp) {
                    card(context, current, columnX(col), y);
                } else {
                    texture(context, SolitaireTextures.CLOSED_CARD, columnX(col), y);
                }
            }
        }

        if (dealing) {
            long elapsed = now - dealStartTime;
            for (DealStep step : dealSteps) {
                if (elapsed >= step.startMs && elapsed < step.startMs + DEAL_DURATION) {
                    float p = (float) (elapsed - step.startMs) / DEAL_DURATION;
                    float t = p * p * (3 - 2 * p);
                    int x = lerp(stockX(), columnX(step.column), t);
                    int y = lerp(topY(), cardY(step.column, step.index), t);
                    if (!step.soundPlayed) {
                        step.soundPlayed = true;
                        playSound(SoundEvents.WOOL.placeSound().get(), 0.9f + step.index * 0.05f);
                    }
                    texture(context, SolitaireTextures.CLOSED_CARD, x, y);
                }
            }
        }

        if (drawAnimActive && drawAnimCard != null) {
            float p = Math.min(1.0f, (float) (now - drawStartTime) / DRAW_DURATION);
            float t = p * p * (3 - 2 * p);
            int x = lerp(stockX(), wasteX(), t);
            card(context, drawAnimCard, x, topY());
        }

        if (recycleAnimActive) {
            float p = Math.min(1.0f, (float) (now - recycleStartTime) / RECYCLE_DURATION);
            float t = p * p * (3 - 2 * p);
            int x = lerp(wasteX(), stockX(), t);
            texture(context, SolitaireTextures.CLOSED_CARD, x, topY());
        }

        if (autoMoveActive && autoMoveCard != null) {
            float p = Math.min(1.0f, (float) (now - autoMoveStartTime) / AUTO_MOVE_DURATION);
            float t = p * p * (3 - 2 * p);
            int x = lerp(autoMoveFromX, autoMoveToX, t);
            int y = lerp(autoMoveFromY, autoMoveToY, t);
            card(context, autoMoveCard, x, y);
        }

        if (dragging) {
            drawDragged(context);
        }

        if (game.won) {
            Component winText = Component.translatable("minigame.solitaire.win").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
            int winWidth = font.width(winText);
            context.text(font, winText, boardLeft + (BOARD_WIDTH - winWidth) / 2, boardTop + BOARD_HEIGHT - 18, 0xFFFFD700, true);
        }
    }

    private void drawDragged(GuiGraphicsExtractor context) {
        if (selectedWaste) {
            int cx = dragX - CARD_WIDTH / 2;
            int cy = dragY - CARD_HEIGHT / 2;
            card(context, game.waste.get(game.waste.size() - 1), cx, cy);
        } else if (selectedFoundation >= 0) {
            int cx = dragX - CARD_WIDTH / 2;
            int cy = dragY - CARD_HEIGHT / 2;
            card(context, card(SolitaireGame.Suit.values()[game.foundationSuits[selectedFoundation]], game.foundations[selectedFoundation]), cx, cy);
        } else if (selectedColumn >= 0) {
            List<SolitaireGame.Card> pile = game.tableau.get(selectedColumn);
            int cx = dragX - CARD_WIDTH / 2;
            int cy = dragY - CARD_HEIGHT / 2;
            for (int i = selectedIndex; i < pile.size(); i++) {
                int cardY = cy + (i - selectedIndex) * 15;
                card(context, pile.get(i), cx, cardY);
            }
        }
    }

    private SolitaireGame.Card card(SolitaireGame.Suit suit, int rank) {
        SolitaireGame.Card card = new SolitaireGame.Card(suit, rank);
        card.faceUp = true;
        return card;
    }

    private void slot(GuiGraphicsExtractor context, int x, int y) {
        texture(context, SolitaireTextures.OVERLAY_CARD, x, y);
    }

    private void card(GuiGraphicsExtractor context, SolitaireGame.Card card, int x, int y) {
        texture(context, SolitaireTextures.cardTexture(card.suit, card.rank), x, y);
    }

    private void texture(GuiGraphicsExtractor context, Identifier texture, int x, int y) {
        context.blit(GuiPipeline.TEXTURED, texture, x, y, 0, 0, CARD_WIDTH, CARD_HEIGHT, CARD_WIDTH, CARD_HEIGHT);
    }

    @Override
    public void onClose() {
        super.onClose();
        Minecraft.getInstance().gui.setScreen(parent);
    }

    private static final class DealStep {
        private final SolitaireGame.Card card;
        private final int column;
        private final int index;
        private final int startMs;
        private boolean soundPlayed;

        private DealStep(SolitaireGame.Card card, int column, int index, int startMs) {
            this.card = card;
            this.column = column;
            this.index = index;
            this.startMs = startMs;
        }
    }
}