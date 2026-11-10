package com.lhy.mekccupgrades.client.gui.element;

import com.lhy.mekccupgrades.mixin.accessor.AbstractContainerScreenAccessor;
import mekanism.client.gui.VirtualSlotContainerScreen;
import mekanism.client.gui.IGuiWrapper;
import mekanism.client.gui.element.GuiElement;
import mekanism.client.gui.element.slot.GuiVirtualSlot;
import mekanism.client.gui.element.slot.SlotType;
import mekanism.common.inventory.container.IGUIWindow;
import mekanism.common.inventory.container.slot.VirtualInventoryContainerSlot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

public class AttachedBagVirtualSlot extends GuiVirtualSlot {
    private final VirtualInventoryContainerSlot attachedSlot;

    public AttachedBagVirtualSlot(IGUIWindow window, SlotType type, IGuiWrapper gui, int x, int y, VirtualInventoryContainerSlot containerSlot) {
        super(window, type, gui, x, y, containerSlot);
        this.attachedSlot = containerSlot;
    }

    @Override
    public GuiElement mouseClickedNested(double mouseX, double mouseY, int button) {
        if (mouseX >= getX() && mouseY >= getY() && mouseX < getX() + width && mouseY < getY() + height) {
            if (gui() instanceof VirtualSlotContainerScreen<?> screen && !screen.getMenu().getCarried().isEmpty()) {
                ((AbstractContainerScreenAccessor) screen).mekccupgrades$invokeSlotClicked(attachedSlot.getSlot(), attachedSlot.getSlot().index, button, ClickType.PICKUP);
                return this;
            }
        }
        return super.mouseClickedNested(mouseX, mouseY, button);
    }

    @Override
    public void renderToolTip(@NotNull GuiGraphics guiGraphics, int mouseX, int mouseY) {
        ItemStack stack = attachedSlot.getStackToRender();
        if (!stack.isEmpty() && isMouseOver(mouseX, mouseY)) {
            gui().renderItemTooltip(guiGraphics, stack, mouseX, mouseY);
        }
        super.renderToolTip(guiGraphics, mouseX, mouseY);
    }
}
