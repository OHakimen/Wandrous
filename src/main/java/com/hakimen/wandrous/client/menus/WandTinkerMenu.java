package com.hakimen.wandrous.client.menus;

import com.hakimen.wandrous.common.item.WandItem;
import com.hakimen.wandrous.common.item.component.WandDataComponent;
import com.hakimen.wandrous.common.registers.ContainerRegister;
import com.hakimen.wandrous.common.registers.DataComponentsRegister;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

import java.util.Optional;

public class WandTinkerMenu extends AbstractContainerMenu {

    ItemStack wand;
    IItemHandler playerInventory;
    int wandSlotCount;

    public ItemStack getWand() {
        return wand;
    }

    public int getWandSlotCount() {
        return wandSlotCount;
    }

    public WandTinkerMenu(int pContainerId, Inventory pInventory, Player pPlayer, ItemStack stack) {
        super(ContainerRegister.WAND_TINKER_MENU.get(), pContainerId);

        this.playerInventory = new InvWrapper(pInventory);

        if (stack != null && stack.getItem() instanceof WandItem) {
            this.wand = stack;
        } else if (pPlayer.getMainHandItem().getItem() instanceof WandItem) {
            this.wand = pPlayer.getMainHandItem();
        } else if (pPlayer.getOffhandItem().getItem() instanceof WandItem) {
            this.wand = pPlayer.getOffhandItem();
        } else {
            this.wand = ItemStack.EMPTY;
        }

        Optional<ItemStackHandler> caps = Optional.ofNullable((ItemStackHandler) wand.getCapability(Capabilities.ItemHandler.ITEM));

        WandDataComponent.WandStat stat = this.wand.get(DataComponentsRegister.WAND_COMPONENT.get());

        caps.ifPresent(itemStackHandler -> {
            if (!pPlayer.level().isClientSide && stat != null) {
                itemStackHandler.deserializeNBT(pPlayer.level().registryAccess(), stat.getInventory());
            }
        });

        caps.ifPresent(handler -> {
            this.wandSlotCount = handler.getSlots();
            for (int i = 0; i < handler.getSlots(); i++) {
                addSlot(new SlotItemHandler(handler, i, 8 + (18 * (i % 9)), 18 + 18 * (i / 9)) {
                    @Override
                    public void setChanged() {
                        ItemStack stack = wand;
                        WandDataComponent.WandStat stat = stack.get(DataComponentsRegister.WAND_COMPONENT.get());
                        if (stat == null) {
                            return;
                        }
                        WandDataComponent.WandStatBuilder builder = new WandDataComponent.WandStatBuilder(stat);

                        if (!pPlayer.isLocalPlayer() && !pPlayer.level().isClientSide) {
                            builder.setInventory(handler.serializeNBT(pPlayer.registryAccess()));
                            stack.set(DataComponentsRegister.WAND_COMPONENT.get(), builder.build());
                        }
                    }
                });
            }
        });

        layoutPlayerInventorySlots(8, 148, caps, pPlayer);
    }

    private int addSlotRange(IItemHandler handler, int index, int x, int y, int amount, int dx, Optional<ItemStackHandler> caps, Player pPlayer) {
        for (int i = 0; i < amount; i++) {
            addSlot(new SlotItemHandler(handler, index, x, y) {
                @Override
                public boolean mayPickup(Player playerIn) {
                    ItemStack slotStack = handler.getStackInSlot(this.getSlotIndex());
                    boolean isOpenWand = wand.getItem() instanceof WandItem && slotStack == wand;
                    return !isOpenWand && super.mayPickup(playerIn);
                }

                @Override
                public void setChanged() {
                    caps.ifPresent(itemStackHandler -> {
                        ItemStack stack = wand;
                        WandDataComponent.WandStat stat = stack.get(DataComponentsRegister.WAND_COMPONENT.get());
                        if (stat == null) {
                            return;
                        }
                        WandDataComponent.WandStatBuilder builder = new WandDataComponent.WandStatBuilder(stat);

                        if (!pPlayer.level().isClientSide) {
                            builder.setInventory(itemStackHandler.serializeNBT(pPlayer.level().registryAccess()));
                            stack.set(DataComponentsRegister.WAND_COMPONENT.get(), builder.build());
                            super.setChanged();
                        }
                    });
                }
            });
            x += dx;
            index++;
        }
        return index;
    }

    private int addSlotBox(IItemHandler handler, int index, int x, int y, int horAmount, int dx, int verAmount, int dy, Optional<ItemStackHandler> caps, Player player) {
        for (int j = 0; j < verAmount; j++) {
            index = addSlotRange(handler, index, x, y, horAmount, dx, caps, player);
            y += dy;
        }
        return index;
    }

    private void layoutPlayerInventorySlots(int leftCol, int topRow, Optional<ItemStackHandler> caps, Player player) {
        // Player inventory
        addSlotBox(playerInventory, 9, leftCol, topRow, 9, 18, 3, 18, caps, player);

        // Hotbar
        topRow += 58;
        addSlotRange(playerInventory, 0, leftCol, topRow, 9, 18, caps, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        WandDataComponent.WandStat stat = wand.get(DataComponentsRegister.WAND_COMPONENT.get());
        if (stat == null || index < 0 || index >= this.slots.size()) {
            return ItemStack.EMPTY;
        }
        int capacity = Math.min(stat.getCapacity(), this.wandSlotCount);
        if (capacity <= 0) {
            return ItemStack.EMPTY;
        }

        ItemStack itemstack = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot != null && slot.hasItem()) {
            ItemStack itemstack1 = slot.getItem();
            itemstack = itemstack1.copy();
            if (index < capacity) {
                if (!this.moveItemStackTo(itemstack1, capacity, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.moveItemStackTo(itemstack1, 0, capacity, false)) {
                return ItemStack.EMPTY;
            }

            if (itemstack1.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
        }

        return itemstack;
    }


    @Override
    public boolean stillValid(Player player) {
        if (!player.isAlive() || wand == null || wand.isEmpty() || !(wand.getItem() instanceof WandItem)) {
            return false;
        }
        if (wand.get(DataComponentsRegister.WAND_COMPONENT.get()) == null) {
            return false;
        }
        if (!player.level().isClientSide) {
            return player.getMainHandItem() == wand || player.getOffhandItem() == wand;
        }
        return player.getMainHandItem().getItem() instanceof WandItem || player.getOffhandItem().getItem() instanceof WandItem;
    }

}