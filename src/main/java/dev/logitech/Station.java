package dev.logitech;

import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import java.util.Arrays;
import me.mrCookieSlime.CSCoreLibPlugin.CSCoreLib;
import me.mrCookieSlime.CSCoreLibPlugin.Configuration.Config;
import me.mrCookieSlime.CSCoreLibPlugin.general.Inventory.ChestMenu;
import me.mrCookieSlime.CSCoreLibPlugin.general.Inventory.ClickAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import me.mrCookieSlime.Slimefun.Misc.compatibles.ProtectionUtils;
import me.mrCookieSlime.Slimefun.Objects.SlimefunBlockHandler;
import me.mrCookieSlime.Slimefun.Objects.SlimefunItem.UnregisterReason;
import me.mrCookieSlime.Slimefun.Objects.handlers.BlockTicker;
import me.mrCookieSlime.Slimefun.api.BlockStorage;
import me.mrCookieSlime.Slimefun.api.energy.ChargableBlock;
import me.mrCookieSlime.Slimefun.api.energy.EnergyNet;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenuPreset;
import me.mrCookieSlime.Slimefun.api.item_transport.ItemTransportFlow;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** No global location map: both the menu and the pending operation are owned by BlockStorage. */
abstract class Station extends BlockTicker {
    final LogiTech plugin;
    final int[] inputs, outputs;
    private final int size, indicator, capacity, power, ticks;

    Station(LogiTech plugin, int size, int indicator, int[] inputs, int[] outputs, int capacity, int power, int ticks) {
        this.plugin = plugin;
        this.size = size;
        this.indicator = indicator;
        this.inputs = inputs;
        this.outputs = outputs;
        this.capacity = capacity;
        this.power = power;
        this.ticks = ticks;
    }

    final void bind(final SlimefunItem entry) {
        String id = entry.getId();
        entry.addItemHandler(this);
        bindEnergy(entry);
        new BlockMenuPreset(id, entry.getItemName()) {
            @Override public void init() {
                // BlockMenuPreset.clone overwrites the last slot if setSize is used.
                for (int slot = 0; slot < Station.this.size; slot++) {
                    if (contains(inputs, slot) || contains(outputs, slot)) continue;
                    addItem(slot, pane(15, " "));
                    addMenuClickHandler(slot, (p, i, stack, action) -> false);
                }
                for (int slot : outputs) addMenuClickHandler(slot, new ChestMenu.AdvancedMenuClickHandler() {
                    @Override public boolean onClick(Player p, int i, ItemStack stack, ClickAction click) { return false; }
                    @Override public boolean onClick(InventoryClickEvent event, Player p, int i, ItemStack cursor, ClickAction click) {
                        return empty(cursor) && event.getHotbarButton() == -1;
                    }
                });
                decorate(this);
            }
            @Override public void newInstance(BlockMenu menu, Block b) { Station.this.setup(menu, b); }
            @Override public boolean canOpen(Block b, Player p) {
                return entry.canUse(p, true) && (p.hasPermission("slimefun.inventory.bypass") ||
                    CSCoreLib.getLib().getProtectionManager().canAccessChest(p.getUniqueId(), b, true))
                    && ProtectionUtils.canAccessItem(p, b);
            }
            @Override public int[] getSlotsAccessedByItemTransport(ItemTransportFlow flow) {
                return flow == ItemTransportFlow.INSERT ? inputs.clone() : outputs.clone();
            }
            @Override public int[] getSlotsAccessedByItemTransport(BlockMenu menu, ItemTransportFlow flow, ItemStack stack) {
                return flow == ItemTransportFlow.INSERT ? insertSlots(stack) : outputs.clone();
            }
        };
        me.mrCookieSlime.Slimefun.Objects.SlimefunItem.SlimefunItem.registerBlockHandler(id, new SlimefunBlockHandler() {
            @Override public void onPlace(Player player, Block b, me.mrCookieSlime.Slimefun.Objects.SlimefunItem.SlimefunItem item) {}
            @Override public boolean onBreak(Player player, Block b, me.mrCookieSlime.Slimefun.Objects.SlimefunItem.SlimefunItem item, UnregisterReason reason) {
                BlockMenu menu = BlockStorage.getInventory(b);
                if (menu != null) {
                    menu.close();
                    for (int[] slots : new int[][] {inputs, outputs}) for (int slot : slots) {
                        ItemStack stack = menu.getItemInSlot(slot);
                        if (!empty(stack)) {
                            b.getWorld().dropItemNaturally(b.getLocation(), stack.clone());
                            menu.replaceExistingItem(slot, null);
                        }
                    }
                }
                return true;
            }
        });
    }

    private static boolean contains(int[] slots, int slot) {
        for (int i : slots) if (i == slot) return true;
        return false;
    }

    static ItemStack pane(int color, String name, String... lines) {
        ItemStack icon = new ItemStack(Material.STAINED_GLASS_PANE, 1, (short)color);
        ItemMeta meta = icon.getItemMeta();
        meta.setDisplayName(name);
        if (lines.length != 0) meta.setLore(Arrays.asList(lines));
        icon.setItemMeta(meta);
        return icon;
    }

    static boolean empty(ItemStack item) { return item == null || item.getType() == Material.AIR || item.getAmount() <= 0; }
    static boolean matches(ItemStack actual, ItemStack expected) {
        if (empty(expected)) return empty(actual);
        if (empty(actual) || actual.getAmount() < expected.getAmount()) return false;
        // On 1.12 a Slimefun item's inventory copy can gain a TileEntity/Unspecific meta
        // representation (e.g. REDSTONE_COMPARATOR), making ItemStack.isSimilar disagree
        // with the pristine SlimefunItemStack template. Match Slimefun entries by their
        // stable id instead; legacy isItemSimiliar is the same rule used by recipes.
        me.mrCookieSlime.Slimefun.Objects.SlimefunItem.SlimefunItem a =
            me.mrCookieSlime.Slimefun.Objects.SlimefunItem.SlimefunItem.getByItem(actual);
        me.mrCookieSlime.Slimefun.Objects.SlimefunItem.SlimefunItem e =
            me.mrCookieSlime.Slimefun.Objects.SlimefunItem.SlimefunItem.getByItem(expected);
        if (a != null || e != null) return a != null && e != null && a.getID().equals(e.getID());
        return actual.isSimilar(expected);
    }
    static void take(BlockMenu menu, int slot, int amount) {
        ItemStack item = menu.getItemInSlot(slot).clone();
        if (item.getAmount() <= amount) menu.replaceExistingItem(slot, null);
        else {
            item.setAmount(item.getAmount() - amount);
            menu.replaceExistingItem(slot, item);
        }
    }

    void bindEnergy(SlimefunItem entry) {
        ChargableBlock.registerChargableBlock(entry.getId(), capacity, true);
        EnergyNet.registerComponent(entry.getId(), EnergyNet.NetworkComponent.CONSUMER);
    }

    void decorate(BlockMenuPreset preset) {}
    void setup(BlockMenu menu, Block b) {}
    int[] insertSlots(ItemStack item) { return inputs.clone(); }
    boolean running(Block block) { return true; }
    abstract String match(BlockMenu menu);
    abstract void consume(BlockMenu menu, String key);
    int amount(String key) { return 1; }

    @Override public final boolean isSynchronized() { return true; }

    private int outputSlot(BlockMenu menu, ItemStack product) {
        int free = -1;
        for (int slot : outputs) {
            ItemStack current = menu.getItemInSlot(slot);
            if (empty(current)) { if (free < 0) free = slot; }
            else if (current.isSimilar(product) && current.getAmount() + product.getAmount() <= product.getMaxStackSize()) return slot;
        }
        return free;
    }

    /** Kept for subclasses that only need to know whether output does not fit. */
    boolean canOutput(BlockMenu menu, ItemStack... products) {
        return io.github.thebusybiscuit.slimefun4.utils.InventoryUtils.canFit(menu, outputs, products);
    }

    /** Splits a logical batch into stacks the inventory can actually hold (potions stack to 1). */
    static ItemStack[] outputStacks(ItemStack template, int amount) {
        int max = Math.max(1, template.getMaxStackSize());
        int count = (Math.max(1, amount) + max - 1) / max;
        ItemStack[] products = new ItemStack[count];
        int left = Math.max(1, amount);
        for (int i = 0; i < count; i++) {
            products[i] = template.clone();
            products[i].setAmount(Math.min(max, left));
            left -= products[i].getAmount();
        }
        return products;
    }

    void status(BlockMenu menu, int color, String text) {
        ItemStack old = menu.getItemInSlot(indicator);
        if (old == null || !old.hasItemMeta() || !text.equals(old.getItemMeta().getDisplayName()))
            menu.replaceExistingItem(indicator, pane(color, text, "§7耗电 " + power + " J/粘液刻 · 缓存 " + capacity + " J"));
    }

    @Override public final void tick(Block b, SlimefunItem item, Config data) {
        if (!plugin.isEnabled() || !item.getId().equals(BlockStorage.checkID(b))) return;
        BlockMenu menu = BlockStorage.getInventory(b);
        if (menu == null || !running(b)) return;
        String state = BlockStorage.getLocationInfo(b.getLocation(), "lt-job");
        int step = 0;
        String key;
        if (state == null || state.equals("-")) {
            key = match(menu);
            if (key == null) { status(menu, 7, "§7等待有效输入"); return; }
        } else {
            int split = state.indexOf(':');
            key = state.substring(0, split);
            step = Integer.parseInt(state.substring(split + 1));
        }
        ItemStack result = plugin.copy(key);
        result.setAmount(amount(key));
        ItemStack[] outputsStacks = outputStacks(result, amount(key));
        int slot = outputSlot(menu, outputsStacks[0]);
        if (slot < 0 || !canOutput(menu, outputsStacks)) { status(menu, 1, "§6请腾出输出槽"); return; }
        int stored = ChargableBlock.getCharge(b);
        if (stored < power) { status(menu, 14, "§c电力不足 · 需要 " + power + " J"); return; }
        if (step == 0) consume(menu, key);
        if (power > 0) ChargableBlock.setCharge(b, stored - power);
        if (++step < ticks) {
            BlockStorage.addBlockInfo(b, "lt-job", key + ":" + step, false);
            status(menu, 4, "§e加工中 " + step + "/" + ticks);
        } else {
            if (!canOutput(menu, outputsStacks)) { status(menu, 1, "§6请腾出输出槽"); return; }
            io.github.thebusybiscuit.slimefun4.utils.InventoryUtils.push(menu, outputs, outputsStacks);
            BlockStorage.addBlockInfo(b, "lt-job", "-", false);
            status(menu, 5, "§a已完成");
        }
    }
}
