package onemace;

import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.enchantment.EnchantItemEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.PrepareAnvilEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

public final class Extras implements Listener {
    private final JavaPlugin plugin;

    public Extras(JavaPlugin plugin) {
        this.plugin = plugin;
        if (!plugin.getConfig().contains("cooldown-seconds")) {
            plugin.getConfig().set("cooldown-seconds", 10);
            plugin.saveConfig();
        }
        // Catches commands, loot and trades
        plugin.getServer().getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : plugin.getServer().getOnlinePlayers()) {
                for (ItemStack item : p.getInventory().getContents()) cap(item);
            }
        }, 20L, 20L);
    }

    private static void cap(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return;
        ItemMeta meta = item.getItemMeta();
        boolean changed = false;
        if (meta.getEnchantLevel(Enchantment.DENSITY) > 3) {
            meta.addEnchant(Enchantment.DENSITY, 3, true);
            changed = true;
        }
        if (meta instanceof EnchantmentStorageMeta book
                && book.getStoredEnchantLevel(Enchantment.DENSITY) > 3) {
            book.addStoredEnchant(Enchantment.DENSITY, 3, true);
            changed = true;
        }
        if (changed) item.setItemMeta(meta);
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
        e.getEnchantsToAdd().computeIfPresent(Enchantment.DENSITY, (k, v) -> Math.min(v, 3));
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
