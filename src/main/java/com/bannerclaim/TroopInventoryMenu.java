package com.bannerclaim;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;

/** Exactly five slots per row; no invisible or inaccessible chest slots. */
public final class TroopInventoryMenu extends AbstractContainerMenu {
    public static final DeferredRegister<MenuType<?>> TYPES = DeferredRegister.create(net.minecraft.core.registries.Registries.MENU, BannerClaim.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<TroopInventoryMenu>> GARRISON = TYPES.register("holding_garrison", () -> IMenuTypeExtension.create((id, inv, buf) -> new TroopInventoryMenu(id, inv, new SimpleContainer(5), 5)));

    private final Container troops;
    private final int troopSlots;
    public int rows() { return troopSlots / 5; }
    public int windowHeight() { return 114 + rows() * 18; }

    public TroopInventoryMenu(int id, Inventory playerInventory, Container troops, int troopSlots) {
        this(id,playerInventory,troops,troopSlots,slot->false);
    }
    TroopInventoryMenu(int id, Inventory playerInventory, Container troops, int troopSlots,java.util.function.IntPredicate locked) {
        super(GARRISON.get(), id);
        if (troopSlots != 5) throw new IllegalArgumentException("Only holding garrison storage uses this menu");
        if (troops.getContainerSize() != troopSlots) throw new IllegalArgumentException("Roster container size mismatch");
        this.troops = troops;
        this.troopSlots = troopSlots;
        troops.startOpen(playerInventory.player);
        int firstY = 18;
        for (int i = 0; i < troopSlots; i++) addSlot(new Slot(troops, i, 316 + (i % 5) * 18, firstY + (i / 5) * 18) {
            @Override public boolean mayPlace(ItemStack stack) { return !locked.test(getSlotIndex())&&troops.canPlaceItem(getSlotIndex(), stack); }
            @Override public boolean mayPickup(Player player){return !locked.test(getSlotIndex());}
            @Override public int getMaxStackSize() { return 1; }
        });
        int invY = 18 + rows() * 18 + 14;
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(playerInventory, c + (r + 1) * 9, 280 + c * 18, invY + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(playerInventory, c, 280 + c * 18, invY + 58));
    }
    @Override public boolean stillValid(Player player) { return troops.stillValid(player); }
    @Override public void removed(Player player) { super.removed(player); troops.stopOpen(player); }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if(!slot.mayPickup(player))return ItemStack.EMPTY;
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack current = slot.getItem();
        ItemStack original = current.copy();
        if (index < troopSlots) {
            if (!moveItemStackTo(current, troopSlots, slots.size(), true)) return ItemStack.EMPTY;
        } else {
            // Check the scroll restriction before attempting to move into troop slots.
            if (!troops.canPlaceItem(0, current) || !moveItemStackTo(current, 0, troopSlots, false)) return ItemStack.EMPTY;
        }
        if (current.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
        else slot.setChanged();
        return original;
    }
}
