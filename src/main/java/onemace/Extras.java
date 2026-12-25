package onemace;

import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;

public final class Extras implements Listener {
    private final JavaPlugin plugin;

    public Extras(JavaPlugin plugin) {
        this.plugin = plugin;
        if (!plugin.getConfig().contains("cooldown-seconds")) {
            plugin.getConfig().set("cooldown-seconds", 10);
            plugin.saveConfig();
        }
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : plugin.getServer().getOnlinePlayers()) {
                clean(p.getInventory());
                clean(p.getEnderChest());
            }
        }, 20L, 20L);
    }

    private static void clean(Inventory inv) {
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack item = inv.getItem(i);
            if (item == null) continue;
            if (isStrengthTwo(item)) inv.setItem(i, null);
            else if (cap(item)) inv.setItem(i, item);
        }
    }

    private static boolean isStrengthTwo(ItemStack item) {
        if (item == null || !(item.getItemMeta() instanceof PotionMeta meta)) return false;
        return meta.getBasePotionType() == PotionType.STRONG_STRENGTH
                || meta.getCustomEffects().stream().anyMatch(effect ->
                        effect.getType().equals(PotionEffectType.STRENGTH) && effect.getAmplifier() >= 1);
    }

    private static int max(Enchantment enchant) {
        if (enchant.equals(Enchantment.DENSITY)) return 3;
        if (enchant.equals(Enchantment.SHARPNESS)) return 4;
        return Integer.MAX_VALUE;
    }

    private static boolean cap(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        boolean changed = false;
        for (Enchantment e : new Enchantment[] {Enchantment.DENSITY, Enchantment.SHARPNESS}) {
            if (meta.getEnchantLevel(e) > max(e)) {
                meta.addEnchant(e, max(e), true);
                changed = true;
            }
            if (meta instanceof EnchantmentStorageMeta book && book.getStoredEnchantLevel(e) > max(e)) {
                book.addStoredEnchant(e, max(e), true);
                changed = true;
            }
        }
        if (changed) item.setItemMeta(meta);
        return changed;
    }

    // True for a netherite upgrade of anything except hoes and pickaxes (trims still work)
    private static boolean blockedUpgrade(ItemStack base, ItemStack result) {
        if (base == null || result == null || base.getType() == result.getType()) return false;
        String name = result.getType().name();
        return name.startsWith("NETHERITE_") && !name.endsWith("_HOE") && !name.endsWith("_PICKAXE");
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepareSmithing(PrepareSmithingEvent e) {
        if (blockedUpgrade(e.getInventory().getItem(1), e.getResult())) e.setResult(null);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSmith(SmithItemEvent e) {
        if (blockedUpgrade(e.getInventory().getItem(1), e.getCurrentItem())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBrew(BrewEvent e) {
        for (int i = 0; i < e.getResults().size(); i++) {
            if (isStrengthTwo(e.getResults().get(i))) e.getResults().set(i, new ItemStack(Material.AIR));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDispense(BlockDispenseEvent e) {
        if (isStrengthTwo(e.getItem())) e.setCancelled(true);
    }

    @EventHandler
    public void onOpen(InventoryOpenEvent e) {
        clean(e.getInventory());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAnvil(PrepareAnvilEvent e) {
        ItemStack result = e.getResult();
        if (result == null) return;
        cap(result);
        e.setResult(result);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEnchant(EnchantItemEvent e) {
        e.getEnchantsToAdd().replaceAll((enchant, level) -> Math.min(level, max(enchant)));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (!(e.getDamager() instanceof Player p)) return;
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) return;
        if (p.getInventory().getItemInMainHand().getType() != Material.MACE) return;
        if (p.hasCooldown(Material.MACE)) {
            e.setCancelled(true);
            return;
        }
        p.setCooldown(Material.MACE, plugin.getConfig().getInt("cooldown-seconds") * 20);
    }
}
