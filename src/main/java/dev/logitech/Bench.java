package dev.logitech;

import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;
import me.mrCookieSlime.CSCoreLibPlugin.general.Inventory.ChestMenu;
import me.mrCookieSlime.CSCoreLibPlugin.general.Inventory.Maps;
import me.mrCookieSlime.Slimefun.api.BlockStorage;
import me.mrCookieSlime.Slimefun.api.energy.ChargableBlock;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenuPreset;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/**
 * Modern-style quick workbench: the left 6x6 grid is checked every Slimefun tick,
 * every recipe whose exact 6x6 pattern is present is highlighted on the right, and
 * a click crafts one batch (Shift-click crafts as many batches as materials, power
 * and the output slots allow).  The old bench.txt format, item ids and guide entries
 * are untouched; slot 26 is still the primary output, 52/53 are overflow outputs.
 */
final class Bench extends Station {
    private static final int[] RECIPE_BUTTONS = {6, 7, 8, 15, 16, 17, 33, 34, 35, 42, 43, 44, 51};
    private static final int[] OUTPUTS = {26, 52, 53};
    private static final int INDICATOR = 24, SELECTION = 25, OUTPUT = 26;
    private static final int POWER = 100, TICKS = 7, CAPACITY = 10000;
    private static final int ENERGY_PER_CRAFT = POWER * TICKS;
    private static final String ITEM_ID = "LOGITECH_BUG_CRAFTER";
    private static final String JOB_KEY = "lt-job", SELECTED_KEY = "lt-bench-recipe";

    private final Map<String, ItemStack[]> patterns = new LinkedHashMap<>();
    private final Map<String, Integer> counts = new LinkedHashMap<>();
    private final List<String> order = new ArrayList<>();
    /** Last drawn UI signature per BlockStorage-owned menu; weak so removed machines are collectible. */
    private final Map<BlockMenu, String> drawn = new WeakHashMap<>();

    private static int[] grid() {
        int[] slots = new int[36];
        for (int i = 0; i < slots.length; i++) slots[i] = i / 6 * 9 + i % 6;
        return slots;
    }

    Bench(LogiTech plugin) { super(plugin, 54, INDICATOR, grid(), OUTPUTS, CAPACITY, POWER, TICKS); }

    // In the original this collectible appears on the custom group info page.
    static void openInfo(LogiTech plugin, Player player) {
        ChestMenu info = new ChestMenu("§d逻辑工艺 · 版本与说明");
        for (int i = 0; i < 27; i++) info.addItem(i, pane(15, " "), (p, slot, stack, action) -> false);
        info.addItem(4, pane(5, "§aLogiTech · Build 3", "§7寻找藏在这里的 BUG"));
        int index = ThreadLocalRandom.current().nextInt(9, 27);
        info.addItem(index, pane(0, "§fBUG"), (p, slot, stack, action) -> {
            if (p.getInventory().firstEmpty() < 0) { p.sendMessage("§c请先腾出一个背包格子"); return false; }
            info.addMenuClickHandler(index, (who, i, item, click) -> false);
            info.replaceExistingItem(index, pane(15, " "));
            p.getInventory().addItem(plugin.copy("BUG"));
            return false;
        });
        info.open(player);
    }

    void register() {
        plugin.define("BUG", Material.SULPHUR, "&fBUG", "&7在布尔生成器点击「版本与说明」寻找");
        plugin.define("BUG_CRAFTER", Material.PURPUR_BLOCK, "&bBUG工作台",
            "&7每次合成 " + ENERGY_PER_CRAFT + " J · 容量 " + CAPACITY + " J",
            "&7左侧 6×6 按图摆放；右侧高亮即当前可合成配方",
            "&7右侧左键选择配方 · Shift+左键选择并批量合成",
            "&7中间按钮左键合成 1 次 · 右键/Shift 批量 · 右键配方看配方");
        RecipeType info = new RecipeType(new NamespacedKey(plugin, "info"), pane(0, "§f布尔生成器 · 版本与说明"));
        plugin.register("BUG", info, plugin.recipe("- - - - @BOOL_GENERATOR - - - -"), 1, null);
        RecipeType type = new RecipeType(new NamespacedKey(plugin, "bench"), plugin.copy("BUG_CRAFTER"));
        List<String[]> rows = new ArrayList<>();
        InputStream source = plugin.getResource("bench.txt");
        if (source == null) throw new IllegalStateException("Missing bench.txt");
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(source, StandardCharsets.UTF_8))) {
            for (String line; (line = reader.readLine()) != null;) {
                if (line.isEmpty() || line.startsWith("#")) continue;
                String[] row = line.split("\\|");
                if (row[0].equals("LVOID_GENERATOR")) {
                    plugin.define(row[0], Material.valueOf(row[2]), "&b" + row[1], "&7在 BUG工作台 右键图标查看完整配方", "&7接入调节器 · 每次波动 -180 至 +180 J", "&7缓存 1001 至 1144 J 时清空并产出悖论");
                    plugin.define("PARADOX", Material.PRISMARINE_CRYSTALS, "&d悖论", "&7虚空量子发电机：缓存 1001 至 1144 J");
                } else {
                    plugin.define(row[0], Material.valueOf(row[2]), "&d" + row[1], "&7在 BUG工作台 右键图标查看完整配方");
                }
                rows.add(row);
            }
        } catch (IOException ex) { throw new IllegalStateException(ex); }
        for (String[] row : rows) {
            String key = row[0];
            try {
                ItemStack[] pattern = new ItemStack[36];
                String[] parts = row[4].split(" ");
                for (int i = 0; i < parts.length; i++) pattern[i] = component(parts[i]);
                patterns.put(key, pattern);
                counts.put(key, Integer.valueOf(row[3]));
                order.add(key);
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("跳过 " + key + "：" + e.getMessage());
            }
        }
        if (order.size() > RECIPE_BUTTONS.length) {
            plugin.getLogger().warning("BUG工作台配方数 " + order.size() + " 超过右侧 " + RECIPE_BUTTONS.length + " 个选择槽，超出的配方只能查看/注册而无法点击合成");
        }
        plugin.register("BUG_CRAFTER", RecipeType.ENHANCED_CRAFTING_TABLE, plugin.recipe("@ABSTRACT_INGOT @LOGIGATE @ABSTRACT_INGOT @CHIP_INGOT @BUG @CHIP_INGOT @ABSTRACT_INGOT MEDIUM_CAPACITOR @ABSTRACT_INGOT"), 1, this);
        for (String key : patterns.keySet()) {
            // Do not pass the full grid into the nine-slot legacy guide.
            boolean generator = key.equals("LVOID_GENERATOR");
            plugin.register(key, type, plugin.recipe("- - - - @BUG_CRAFTER - - - -"), amount(key), generator ? new VoidGenerator(plugin) : null);
            if (generator) {
                RecipeType quantum = new RecipeType(new NamespacedKey(plugin, "quantum"), plugin.copy(key));
                plugin.register("PARADOX", quantum, plugin.recipe("- - - - @LVOID_GENERATOR - - - -"), 1, null);
            }
        }
        // Shift-click on a BlockMenu top slot is claimed by the core menu listener before
        // normal click handlers run; this listener runs earlier and implements batch crafting.
        plugin.getServer().getPluginManager().registerEvents(new ShiftCraftListener(), plugin);
    }

    private ItemStack component(String token) {
        switch (token) {
            case "PODZOL": return new ItemStack(Material.DIRT, 1, (short)2);
            case "GRASS_BLOCK": return new ItemStack(Material.GRASS);
            case "MAGMA_BLOCK": return new ItemStack(Material.MAGMA);
            case "CRIMSON_NYLIUM": return new ItemStack(Material.NETHERRACK);
            case "END_STONE": return new ItemStack(Material.ENDER_STONE);
            case "CRAFTING_MOTOR": return plugin.ingredient("ELECTRIC_MOTOR");
            case "ENHANCED_AUTO_CRAFTER": return plugin.ingredient("AUTOMATED_CRAFTING_CHAMBER");
            default: return plugin.ingredient(token);
        }
    }

    @Override void decorate(BlockMenuPreset preset) {
        for (int i = 0; i < order.size() && i < RECIPE_BUTTONS.length; i++) {
            final String key = order.get(i);
            final int slot = RECIPE_BUTTONS[i];
            preset.addItem(slot, recipeButton(key, 0, false));
            preset.addMenuClickHandler(slot, (p, index, stack, action) -> {
                if (action.isRightClicked()) { preview(p, key); return false; }
                BlockMenu menu = menuOf(p);
                if (menu == null) return false;
                if (materialCrafts(menu, patterns.get(key)) <= 0) { tellMissing(p, menu, key); return false; }
                select(menu, key);
                if (action.isShiftClicked()) craft(menu, p, key, true);
                else p.sendMessage("§a已选择配方 " + displayName(key) + " §7· 左键中间按钮合成 1 次，Shift 点击可批量");
                redraw(menu, true);
                return false;
            });
        }
        preset.addItem(SELECTION, pane(4, "§e未选择配方", "§7在右侧左键点击可合成的配方", "§7选中后左键此处合成 1 次", "§7Shift+左键或右键此处：批量合成"));
        preset.addMenuClickHandler(SELECTION, (p, index, stack, action) -> {
            BlockMenu menu = menuOf(p);
            if (menu == null) return false;
            String key = selected(menu);
            if (key == null) { p.sendMessage("§7请先在右侧点击一个可合成的配方"); return false; }
            craft(menu, p, key, action.isRightClicked() || action.isShiftClicked());
            redraw(menu, true);
            return false;
        });
        preset.addMenuOpeningHandler(p -> {
            BlockMenu menu = menuOf(p);
            if (menu != null) redraw(menu, true);
        });
    }

    private void preview(Player p, String key) {
        ChestMenu view = new ChestMenu("§d配方 · " + plugin.copy(key).getItemMeta().getDisplayName());
        view.setEmptySlotsClickable(false);
        for (int i = 0; i < 54; i++) {
            ItemStack stack = i % 9 < 6 ? patterns.get(key)[i / 9 * 6 + i % 9] : pane(15, " ");
            if (i == 26) { stack = plugin.copy(key); stack.setAmount(amount(key)); }
            view.addItem(i, stack == null ? null : stack.clone(), (who, slot, cursor, event) -> false);
        }
        plugin.getServer().getScheduler().runTask(plugin, () -> { if (p.isOnline()) view.open(p); });
    }

    private static BlockMenu menuOf(Player p) {
        Maps maps = Maps.getInstance();
        if (maps == null) return null;
        ChestMenu current = maps.menus.get(p.getUniqueId());
        if (!(current instanceof BlockMenu)) return null;
        BlockMenu menu = (BlockMenu) current;
        return ITEM_ID.equals(BlockStorage.checkID(menu.getLocation())) ? menu : null;
    }

    private String selected(BlockMenu menu) {
        String key = BlockStorage.getLocationInfo(menu.getLocation(), SELECTED_KEY);
        return key != null && patterns.containsKey(key) ? key : null;
    }

    private void select(BlockMenu menu, String key) {
        if (key == null || !patterns.containsKey(key)) return;
        if (key.equals(selected(menu))) return;
        BlockStorage.addBlockInfo(menu.getLocation(), SELECTED_KEY, key, false);
    }

    private String displayName(String key) {
        ItemStack stack = plugin.copy(key);
        ItemMeta meta = stack == null ? null : stack.getItemMeta();
        return meta != null && meta.hasDisplayName() ? meta.getDisplayName() : key;
    }

    private static String itemName(ItemStack stack) {
        ItemMeta meta = stack.getItemMeta();
        return meta != null && meta.hasDisplayName() ? meta.getDisplayName() : stack.getType().name();
    }

    private static String itemSig(ItemStack stack) {
        if (empty(stack)) return "-";
        ItemMeta meta = stack.getItemMeta();
        String name = meta == null ? "" : (meta.hasDisplayName() ? meta.getDisplayName() : "") + "/"
            + (meta.hasLocalizedName() ? meta.getLocalizedName() : "");
        return stack.getType().name() + "," + stack.getDurability() + "," + stack.getAmount() + "," + name;
    }

    private String signature(BlockMenu menu, String selected, int charge) {
        StringBuilder out = new StringBuilder(256);
        out.append(selected).append('|').append(charge).append('|');
        for (int slot : OUTPUTS) out.append(itemSig(menu.getItemInSlot(slot))).append('|');
        for (int slot : inputs) out.append(itemSig(menu.getItemInSlot(slot))).append(';');
        return out.toString();
    }

    /** How many full batches the current 6x6 layout supports, ignoring power and output space. */
    private int materialCrafts(BlockMenu menu, ItemStack[] pattern) {
        if (pattern == null) return 0;
        int crafts = Integer.MAX_VALUE;
        for (int i = 0; i < 36; i++) {
            ItemStack actual = menu.getItemInSlot(inputs[i]);
            ItemStack want = pattern[i];
            if (want == null) {
                if (!empty(actual)) return 0;
                continue;
            }
            if (empty(actual) || !actual.isSimilar(want)) return 0;
            int n = actual.getAmount() / want.getAmount();
            if (n <= 0) return 0;
            if (n < crafts) crafts = n;
        }
        return crafts == Integer.MAX_VALUE ? 0 : crafts;
    }

    private List<String> missingLines(BlockMenu menu, String key) {
        ItemStack[] pattern = patterns.get(key);
        List<String> names = new ArrayList<>();
        List<Integer> amounts = new ArrayList<>();
        boolean misplaced = false;
        for (int i = 0; i < 36; i++) {
            ItemStack actual = menu.getItemInSlot(inputs[i]);
            ItemStack want = pattern[i];
            if (want == null) {
                if (!empty(actual)) misplaced = true;
                continue;
            }
            int deficit;
            if (empty(actual) || !actual.isSimilar(want)) {
                deficit = want.getAmount();
            } else if (actual.getAmount() < want.getAmount()) {
                deficit = want.getAmount() - actual.getAmount();
            } else {
                continue;
            }
            String name = itemName(want);
            int at = names.indexOf(name);
            if (at < 0) { names.add(name); amounts.add(deficit); }
            else amounts.set(at, amounts.get(at) + deficit);
        }
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) lines.add("§f" + names.get(i) + " §c×" + amounts.get(i));
        if (misplaced) lines.add("§c请清空 6×6 中多余或不匹配的物品");
        if (lines.isEmpty()) lines.add("§c材料不足");
        return lines;
    }

    private void tellMissing(Player p, BlockMenu menu, String key) {
        StringBuilder sb = new StringBuilder("§c材料不足或摆放不匹配，无法合成 ").append(displayName(key)).append("§c：");
        List<String> lines = missingLines(menu, key);
        for (int i = 0; i < lines.size() && i < 6; i++) sb.append(' ').append(lines.get(i));
        if (lines.size() > 6) sb.append(" §7……");
        p.sendMessage(sb.toString());
    }

    /**
     * All-or-nothing batch craft: re-validates the current grid, limits the batch by
     * materials, output stack space (26 then 52/53) and stored power, then consumes and
     * produces exactly the number of batches it returns.  Returns 0 without touching
     * anything when a single batch is not possible.
     */
    private int craft(BlockMenu menu, Player p, String key, boolean all) {
        if (key == null || !patterns.containsKey(key)) return 0;
        Location loc = menu.getLocation();
        if (!ITEM_ID.equals(BlockStorage.checkID(loc))) return 0;
        if (legacyJob(loc) != null) { p.sendMessage("§e旧加工任务正在收尾，请稍候再合成"); return 0; }
        int available = materialCrafts(menu, patterns.get(key));
        if (available <= 0) { tellMissing(p, menu, key); return 0; }
        ItemStack product = plugin.copy(key);
        int per = amount(key);
        if (per <= 0) return 0;
        int maxStack = product.getMaxStackSize();
        int space = 0;
        for (int slot : OUTPUTS) {
            ItemStack cur = menu.getItemInSlot(slot);
            if (empty(cur)) space += maxStack;
            else if (cur.isSimilar(product)) space += Math.max(0, maxStack - cur.getAmount());
        }
        int outputLimit = space / per;
        if (outputLimit <= 0) { p.sendMessage("§c输出槽空间不足（每次产出 " + per + " 个），请先取出产物"); return 0; }
        int charge = ChargableBlock.getCharge(loc);
        int energyLimit = charge / ENERGY_PER_CRAFT;
        if (energyLimit <= 0) { p.sendMessage("§c电力不足：每次合成需要 " + ENERGY_PER_CRAFT + " J（当前 " + charge + " J）"); return 0; }
        int desired = all ? available : 1;
        int crafts = Math.min(desired, Math.min(outputLimit, energyLimit));
        if (crafts <= 0) return 0;
        for (int i = 0; i < 36; i++) {
            ItemStack want = patterns.get(key)[i];
            if (want == null) continue;
            ItemStack actual = menu.getItemInSlot(inputs[i]);
            int left = actual.getAmount() - want.getAmount() * crafts;
            if (left <= 0) {
                menu.replaceExistingItem(inputs[i], null);
            } else {
                ItemStack rest = actual.clone();
                rest.setAmount(left);
                menu.replaceExistingItem(inputs[i], rest);
            }
        }
        int remaining = per * crafts;
        for (int slot : OUTPUTS) {
            if (remaining <= 0) break;
            ItemStack cur = menu.getItemInSlot(slot);
            int room;
            if (empty(cur)) room = maxStack;
            else if (cur.isSimilar(product)) room = maxStack - cur.getAmount();
            else room = 0;
            int add = Math.min(room, remaining);
            if (add <= 0) continue;
            ItemStack next = product.clone();
            next.setAmount((empty(cur) ? 0 : cur.getAmount()) + add);
            menu.replaceExistingItem(slot, next);
            remaining -= add;
        }
        if (ENERGY_PER_CRAFT > 0) ChargableBlock.setCharge(loc, charge - ENERGY_PER_CRAFT * crafts);
        StringBuilder msg = new StringBuilder("§a已合成 ").append(displayName(key)).append(" §f×").append(per * crafts)
            .append(" §a(").append(crafts).append(" 次)");
        if (crafts < desired) msg.append(" §7（受电力/输出槽上限限制）");
        p.sendMessage(msg.toString());
        return crafts;
    }

    private ItemStack recipeButton(String key, int available, boolean selected) {
        ItemStack icon = plugin.copy(key);
        ItemMeta meta = icon.getItemMeta();
        List<String> lore = new ArrayList<>();
        lore.add("§7每次产出 §f×" + amount(key));
        if (available > 0) {
            lore.add("§a✔ 当前可合成 §f" + available + " §a次");
            lore.add("§e左键：选择该配方");
            lore.add("§eShift+左键：选择并批量合成");
            meta.addEnchant(Enchantment.DURABILITY, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        } else {
            lore.add("§c✘ 材料不足或 6×6 摆放不匹配");
            lore.add("§7左键会提示缺少的材料，不会扣料");
        }
        if (selected) lore.add("§6▶ 当前已选配方");
        lore.add("§7右键：查看完整配方");
        meta.setLore(lore);
        icon.setItemMeta(meta);
        return icon;
    }

    private static void setIfChanged(BlockMenu menu, int slot, ItemStack item) {
        ItemStack old = menu.getItemInSlot(slot);
        if (old == null && item == null) return;
        if (old != null && item != null && old.isSimilar(item)) return;
        menu.replaceExistingItem(slot, item);
    }

    private void redraw(BlockMenu menu, boolean force) {
        if (menu == null) return;
        Location loc = menu.getLocation();
        if (!ITEM_ID.equals(BlockStorage.checkID(loc))) return;
        if (menu.toInventory() == null || menu.toInventory().getViewers().isEmpty()) return;
        if (legacyJob(loc) != null) return;
        String selected = selected(menu);
        int charge = ChargableBlock.getCharge(loc);
        String sig = signature(menu, selected, charge);
        if (!force && sig.equals(drawn.get(menu))) return;
        drawn.put(menu, sig);
        int craftable = 0;
        for (int i = 0; i < order.size() && i < RECIPE_BUTTONS.length; i++) {
            String key = order.get(i);
            int available = materialCrafts(menu, patterns.get(key));
            if (available > 0) craftable++;
            setIfChanged(menu, RECIPE_BUTTONS[i], recipeButton(key, available, key.equals(selected)));
        }
        List<String> indicatorLore = new ArrayList<>();
        indicatorLore.add("§7左侧 6×6 按图摆放材料");
        indicatorLore.add("§7右侧高亮＝当前可合成配方");
        indicatorLore.add("§7左键选配方 · Shift+左键批量 · 中间按钮合成");
        if (charge < ENERGY_PER_CRAFT) indicatorLore.add("§c电力不足（每次 " + ENERGY_PER_CRAFT + " J）");
        else indicatorLore.add("§7电力 " + charge + " / " + CAPACITY + " J");
        if (selected != null) indicatorLore.add("§e已选 " + displayName(selected));
        setIfChanged(menu, INDICATOR, pane(craftable > 0 ? 5 : 7,
            craftable > 0 ? "§a可做配方 " + craftable + " 种" : "§7等待有效输入", indicatorLore.toArray(new String[0])));
        ItemStack selection;
        if (selected == null) {
            selection = pane(4, "§e未选择配方", "§7在右侧左键点击可合成的配方", "§7选中后左键此处合成 1 次", "§7Shift+左键或右键此处：批量合成");
        } else {
            int available = materialCrafts(menu, patterns.get(selected));
            selection = plugin.copy(selected);
            ItemMeta meta = selection.getItemMeta();
            List<String> lore = new ArrayList<>();
            lore.add("§6▶ 当前已选配方");
            lore.add("§7每次产出 §f×" + amount(selected));
            lore.add(available > 0 ? "§a材料可做 §f" + available + " §a次" : "§c材料不足或摆放不匹配");
            lore.add("§e左键：合成 1 次");
            lore.add("§eShift+左键 或 右键：合成尽可能多组");
            lore.add("§7批量上限 = 材料 / 电力 / 输出槽空间");
            meta.setLore(lore);
            selection.setItemMeta(meta);
        }
        setIfChanged(menu, SELECTION, selection);
    }

    private static String legacyJob(Location loc) {
        String job = BlockStorage.getLocationInfo(loc, JOB_KEY);
        return job == null || job.equals("-") ? null : job;
    }

    private static int buttonIndex(int raw) {
        for (int i = 0; i < RECIPE_BUTTONS.length; i++) if (RECIPE_BUTTONS[i] == raw) return i;
        return -1;
    }

    @Override String match(BlockMenu menu) {
        // New interaction is click-driven.  Returning null keeps Station.tick from
        // starting an automatic job; its status callback is used to refresh the UI.
        return null;
    }

    @Override int amount(String key) { return counts.get(key); }

    /** Only used to finish a job that was already in progress when upgrading from the old ticker. */
    @Override void consume(BlockMenu menu, String key) {
        ItemStack[] recipe = patterns.get(key);
        if (recipe == null) return;
        for (int i = 0; i < 36; i++) if (recipe[i] != null) take(menu, inputs[i], recipe[i].getAmount());
    }

    @Override boolean running(Block b) {
        Location loc = b.getLocation();
        String job = BlockStorage.getLocationInfo(loc, JOB_KEY);
        if (job != null && !job.equals("-")) {
            int split = job.lastIndexOf(':');
            boolean valid = false;
            if (split > 0) {
                try {
                    int step = Integer.parseInt(job.substring(split + 1));
                    // Old ticker jobs saved only steps 1..6 (0 consumes on start, 7 outputs).
                    valid = step >= 1 && step < TICKS && patterns.containsKey(job.substring(0, split));
                } catch (NumberFormatException ignored) {
                    // fall through and drop the corrupt state
                }
            }
            if (!valid) BlockStorage.addBlockInfo(loc, JOB_KEY, "-", false);
        }
        return true;
    }

    @Override void status(BlockMenu menu, int color, String text) {
        if (legacyJob(menu.getLocation()) != null) {
            ItemStack old = menu.getItemInSlot(INDICATOR);
            if (old == null || !old.hasItemMeta() || !text.equals(old.getItemMeta().getDisplayName())) {
                menu.replaceExistingItem(INDICATOR, pane(color, text, "§7耗电 " + POWER + " J/粘液刻 · 缓存 " + CAPACITY + " J"));
            }
            return;
        }
        redraw(menu, false);
    }

    /**
     * The core menu listener runs shift-clicks on BlockMenu top slots before ordinary
     * click handlers, so this listener claims Shift clicks on recipe buttons and the
     * selected-recipe button and performs the batch before the core sees the event.
     */
    private final class ShiftCraftListener implements Listener {
        @EventHandler(priority = EventPriority.HIGH)
        public void onInventoryClick(InventoryClickEvent event) {
            if (event.isCancelled()) return;
            ClickType click = event.getClick();
            if (click != ClickType.SHIFT_LEFT && click != ClickType.SHIFT_RIGHT) return;
            if (!(event.getWhoClicked() instanceof Player)) return;
            Player p = (Player) event.getWhoClicked();
            BlockMenu menu = menuOf(p);
            if (menu == null || !event.getInventory().equals(menu.toInventory())) return;
            if (!Station.empty(event.getCursor())) return;
            int raw = event.getRawSlot();
            String key;
            if (raw == SELECTION) {
                key = selected(menu);
                if (key == null) {
                    event.setCancelled(true);
                    p.sendMessage("§7请先在右侧点击一个可合成的配方");
                    return;
                }
            } else {
                int index = buttonIndex(raw);
                if (index < 0 || index >= order.size()) return;
                key = order.get(index);
            }
            event.setCancelled(true);
            if (materialCrafts(menu, patterns.get(key)) > 0) select(menu, key);
            craft(menu, p, key, true);
            redraw(menu, true);
        }
    }
}
