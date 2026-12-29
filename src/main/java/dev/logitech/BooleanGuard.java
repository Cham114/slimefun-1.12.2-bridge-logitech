package dev.logitech;

import org.bukkit.Material;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * The boolean values are potion bottles for their distinct look, but they are
 * materials rather than real drinks.  Deny only the item use and keep block
 * interactions (chests, tables, ...) working.
 */
public final class BooleanGuard implements Listener {
    private static final String TRUE_ID = "LOGITECH_TRUE_";
    private static final String FALSE_ID = "LOGITECH_FALSE_";

    public static boolean isProtected(ItemStack stack) {
        if (stack == null || stack.getType() == Material.AIR || !stack.hasItemMeta()) return false;
        ItemMeta meta = stack.getItemMeta();
        if (meta == null) return false;
        String id = meta.getLocalizedName();
        return TRUE_ID.equals(id) || FALSE_ID.equals(id);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        Action action = event.getAction();
        if (action != Action.RIGHT_CLICK_AIR && action != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack item = event.getItem();
        if (item == null || item.getType() == Material.AIR) {
            item = event.getHand() == EquipmentSlot.OFF_HAND
                ? event.getPlayer().getInventory().getItemInOffHand()
                : event.getPlayer().getInventory().getItemInMainHand();
        }
        if (!isProtected(item)) return;
        event.setUseItemInHand(Event.Result.DENY);
        if (action == Action.RIGHT_CLICK_AIR) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onConsume(PlayerItemConsumeEvent event) {
        if (isProtected(event.getItem())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onLaunch(ProjectileLaunchEvent event) {
        if (event.getEntity() instanceof ThrownPotion
            && isProtected(((ThrownPotion) event.getEntity()).getItem())) {
            event.setCancelled(true);
        }
    }
}
