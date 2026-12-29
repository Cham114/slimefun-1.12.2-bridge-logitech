package dev.logitech;

import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import java.util.concurrent.ThreadLocalRandom;
import me.mrCookieSlime.CSCoreLibPlugin.Configuration.Config;
import me.mrCookieSlime.Slimefun.api.energy.ChargableBlock;
import me.mrCookieSlime.Slimefun.api.energy.EnergyTicker;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenuPreset;
import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;

/** Port of TestGenerator: network sampling and the synchronous material tick are distinct. */
final class VoidGenerator extends Station {
    private static final int CAPACITY = 2333;
    private static final int SWING = 180;
    private static final int LOWER = 1000, UPPER = 1145;

    VoidGenerator(LogiTech plugin) {
        super(plugin, 9, 0, new int[0], new int[]{1,2,3,4,5,6,7,8}, CAPACITY, 0, 1);
    }

    @Override void bindEnergy(SlimefunItem entry) {
        ChargableBlock.registerChargableBlock(entry.getId(), CAPACITY, false);
        // The legacy handler registration also marks this as SOURCE. Never add a second CONSUMER.
        entry.toLegacy().addItemHandler(new EnergyTicker() {
            @Override public double generateEnergy(Location location,
                    me.mrCookieSlime.Slimefun.Objects.SlimefunItem.SlimefunItem item, Config data) {
                // The old regulator redistributes (and overwrites) source buffers after each pass.
                int charge = ChargableBlock.getCharge(location);
                if (!plugin.isEnabled()) return charge;
                return charge + ThreadLocalRandom.current().nextInt(-SWING, SWING + 1);
            }
            @Override public boolean explode(Location location) { return false; }
        });
    }

    @Override void decorate(BlockMenuPreset preset) {
        preset.addItem(0, pane(10, "§d虚空量子发电机", "§7连接能源调节器，不需要燃料", "§7缓存为 1001 至 1144 J 时产出悖论"));
    }

    @Override String match(BlockMenu menu) {
        int charge = ChargableBlock.getCharge(menu.getLocation());
        return charge > LOWER && charge < UPPER ? "PARADOX" : null;
    }

    @Override void consume(BlockMenu menu, String key) { ChargableBlock.setCharge(menu.getLocation(), 0); }

    @Override void status(BlockMenu menu, int color, String text) {
        if (menu.toInventory().getViewers().isEmpty()) return;
        int charge = ChargableBlock.getCharge(menu.getLocation());
        String label = "§d量子缓存 §f" + charge + " / " + CAPACITY + " J";
        if (color != 7) label += " · " + text;
        ItemStack old = menu.getItemInSlot(0);
        if (old == null || !old.hasItemMeta() || !label.equals(old.getItemMeta().getDisplayName())) {
            menu.replaceExistingItem(0, pane(color == 7 ? 10 : color, label, "§7随机波动 -180 至 +180 J/电网刻", "§7缓存 1001 至 1144 J → 1 悖论，清空缓存", "§7宜单独接入调节器，过多负载会耗尽缓存"));
        }
    }
}
