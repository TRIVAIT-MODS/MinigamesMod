package org.trivait.minigamesmod.gui.widget;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ScaledWidgetSprites;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class RearrangeButton extends SpriteIconButton {

    private static final Identifier DEFAULT_TEXTURE = Identifier.fromNamespaceAndPath("minigamesmod", "icon/rearrange");
    private static final Identifier HOVER_TEXTURE = Identifier.fromNamespaceAndPath("minigamesmod", "icon/rearrange_hover");

    public RearrangeButton(int x, int y, Button.OnPress onPress) {
        super(x, y, 20, 20, Component.empty(), new ScaledWidgetSprites(new WidgetSprites(DEFAULT_TEXTURE, HOVER_TEXTURE), 20, 20), DisplayState.ICON_ONLY, onPress, Tooltip.create(Component.translatable("minigame.layout.btn")), Button.DEFAULT_NARRATION, false);
    }
}