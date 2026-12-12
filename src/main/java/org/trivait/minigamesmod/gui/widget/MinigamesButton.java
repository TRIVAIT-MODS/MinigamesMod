package org.trivait.minigamesmod.gui.widget;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ScaledWidgetSprites;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.trivait.minigamesmod.MinigamesMod;
import org.trivait.minigamesmod.gui.MinigameListScreen;

public class MinigamesButton extends SpriteIconButton {

    private static final Identifier DEFAULT_TEXTURE = Identifier.fromNamespaceAndPath("minigamesmod", "icon/button");
    private static final Identifier DEFAULT_STATIC_TEXTURE = Identifier.fromNamespaceAndPath("minigamesmod", "icon/button_static");
    private static final Identifier HOVER_TEXTURE = Identifier.fromNamespaceAndPath("minigamesmod", "icon/button_hover");
    private static final Identifier HOVER_STATIC_TEXTURE = Identifier.fromNamespaceAndPath("minigamesmod", "icon/button_hover_static");

    public MinigamesButton(int x, int y) {
        super(x, y, 20, 20, Component.empty(), new ScaledWidgetSprites(new WidgetSprites(MinigamesMod.CONFIG.staticIconButton ? DEFAULT_STATIC_TEXTURE : DEFAULT_TEXTURE, MinigamesMod.CONFIG.staticIconButton ? HOVER_STATIC_TEXTURE : HOVER_TEXTURE), 16, 16), DisplayState.ICON_ONLY, button -> {
            Minecraft client = Minecraft.getInstance();
            client.gui.setScreen(new MinigameListScreen(client.gui.screen()));
        }, null, Button.DEFAULT_NARRATION, false);
    }
}