package onemace;

import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BundleMeta;
import org.bukkit.plugin.java.JavaPlugin;

public final class OneMace extends JavaPlugin implements Listener {

    @Override
    public void onEnable() {
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getPluginManager().registerEvents(new Extras(this), this);
    }

    private boolean crafted() { return getConfig().getBoolean("crafted"); }

    private void setCrafted(boolean value) {
        getConfig().set("crafted", value);
        saveConfig();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length != 1 || !(args[0].equals("lock") || args[0].equals("reset"))) return false;
        setCrafted(args[0].equals("lock"));
        sender.sendMessage(crafted() ? "Mace crafting locked." : "One mace can be crafted again.");
        return true;
    }

    private static boolean isMace(ItemStack item) {
        return item != null && item.getType() == Material.MACE;
    }

    // A mace, or a bundle with a mace somewhere inside
    private static boolean hasMace(ItemStack item) {
        if (item == null) return false;
        if (isMace(item)) return true;
        return item.getItemMeta() instanceof BundleMeta bundle
                && bundle.getItems().stream().anyMatch(OneMace::hasMace);
    }

    private static boolean isBundle(ItemStack item) {
        return item != null && item.getItemMeta() instanceof BundleMeta;
    }

    // ---- Crafting ----

    @EventHandler
    public void onPrepare(PrepareItemCraftEvent e) {
        if (crafted() && isMace(e.getInventory().getResult())) e.getInventory().setResult(null);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCraft(CraftItemEvent e) {
        if (!isMace(e.getRecipe().getResult())) return;
        ItemStack cursor = e.getCursor();
        boolean plainClick = (e.getClick() == ClickType.LEFT || e.getClick() == ClickType.RIGHT)
                && (cursor == null || cursor.getType().isAir());
        if (crafted() || !plainClick) {
            e.setCancelled(true);
            e.getWhoClicked().sendMessage(crafted()
                    ? "The mace has already been crafted."
                    : "Click the mace once with an empty cursor to craft it.");
            return;
        }
        setCrafted(true);
        getServer().broadcastMessage(e.getWhoClicked().getName() + " has crafted the only mace!");
    }

    @EventHandler(ignoreCancelled = true)
    public void onCrafter(CrafterCraftEvent e) {
        if (isMace(e.getResult())) e.setCancelled(true);
    }

    // ---- Storage ----

    private static boolean safe(InventoryType type) {
        return switch (type) {
            case CRAFTING, CREATIVE, WORKBENCH, ANVIL, ENCHANTING, GRINDSTONE -> true;
            default -> false;
        };
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onClick(InventoryClickEvent e) {
        ItemStack current = e.getCurrentItem();
        ItemStack cursor = e.getCursor();
        ItemStack swap = null;
        if (e.getHotbarButton() >= 0) swap = e.getWhoClicked().getInventory().getItem(e.getHotbarButton());
        if (e.getClick() == ClickType.SWAP_OFFHAND) swap = e.getWhoClicked().getInventory().getItemInOffHand();

        boolean intoBundle = (isBundle(current) && (hasMace(cursor) || hasMace(swap)))
                || (isBundle(cursor) && hasMace(current));
        boolean intoStorage = !safe(e.getView().getTopInventory().getType())
                && (hasMace(current) || hasMace(cursor) || hasMace(swap));
        if (intoBundle || intoStorage) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrag(InventoryDragEvent e) {
        if (!hasMace(e.getOldCursor()) || safe(e.getView().getTopInventory().getType())) return;
        int topSize = e.getView().getTopInventory().getSize();
        if (e.getRawSlots().stream().anyMatch(slot -> slot < topSize)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onHopperPickup(InventoryPickupItemEvent e) {
        if (hasMace(e.getItem().getItemStack())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(InventoryMoveItemEvent e) {
        if (hasMace(e.getItem())) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onMobPickup(EntityPickupItemEvent e) {
        if (!(e.getEntity() instanceof Player) && hasMace(e.getItem().getItemStack())) e.setCancelled(true);
    }

    // Item frames, allays and other entities that can take an item
    @EventHandler(ignoreCancelled = true)
    public void onUseEntity(PlayerInteractEntityEvent e) {
        if (hasMace(e.getPlayer().getInventory().getItem(e.getHand()))) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onArmorStand(PlayerArmorStandManipulateEvent e) {
        if (hasMace(e.getPlayerItem())) e.setCancelled(true);
    }

    // Shelves can swap the whole hotbar; decorated pots take the held item
    @EventHandler
    public void onUseBlock(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getClickedBlock() == null) return;
        Material block = e.getClickedBlock().getType();
        if (!block.name().endsWith("_SHELF") && block != Material.DECORATED_POT) return;
        for (ItemStack item : e.getPlayer().getInventory().getContents()) {
            if (hasMace(item)) {
                e.setCancelled(true);
                return;
            }
        }
    }
}
