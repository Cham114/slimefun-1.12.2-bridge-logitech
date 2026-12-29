package dev.logitech;

import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import java.util.Arrays;
import me.mrCookieSlime.Slimefun.api.BlockStorage;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenu;
import me.mrCookieSlime.Slimefun.api.inventory.BlockMenuPreset;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionType;

/** All keys are the actual AddItem IDs before AddUtils.idDecorator. */
final class Production {
    private static final RecipeType TABLE = RecipeType.ENHANCED_CRAFTING_TABLE;
    private final LogiTech plugin;
    Production(LogiTech plugin) { this.plugin = plugin; }

    void register() {
        plugin.define("LOGIGATE", Material.REDSTONE_COMPARATOR, "&d逻辑门", "&7逻辑反应堆的消耗品");
        plugin.define("BOOL_GENERATOR", Material.OBSERVER, "&b布尔生成器", "&75 J/粘液刻 · 6 刻 · 100 J", "&7四角放同种物品 → 3 True", "&7四角放四种不同物品 → 3 False", "&c每格消耗最多 53 个！中列取出产物");
        plugin.definePotion("TRUE_", Material.POTION, PotionType.WATER, Color.fromRGB(85, 255, 85), true,
            "&aTrue ", "&7布尔生成器：四格全同，每次产出 3 个");
        plugin.definePotion("FALSE_", Material.SPLASH_POTION, PotionType.MUNDANE, Color.fromRGB(255, 85, 85), false,
            "&cFalse ", "&7布尔生成器：四格两两不同，每次产出 3 个");
        plugin.define("LOGIC_REACTOR", Material.SEA_LANTERN, "&b逻辑反应堆", "&7400 J/粘液刻 · 3 刻 · 4000 J", "&7上下两排各 4 格放布尔值", "&7中间空位放逻辑门，右侧取出产物", "&7点击开关启动", "&c开始加工会清空八个布尔槽！");
        plugin.define("LOGIC", Material.STRING, "&d逻辑", "&7逻辑反应堆：四对布尔值全部相同");
        plugin.define("NOLOGIC", Material.STRING, "&5反逻辑", "&7逻辑反应堆：四对布尔值全部相反");
        plugin.define("UNIQUE", Material.MAGMA_CREAM, "&d唯一性", "&7逻辑反应堆：仅一对布尔值相反");
        plugin.define("EXISTE", Material.SLIME_BALL, "&d存在性", "&7逻辑反应堆：两对或三对布尔值相反");
        plugin.define("ABSTRACT_INGOT", Material.IRON_INGOT, "&d抽象锭");
        plugin.define("CHIP_INGOT", Material.BAKED_POTATO, "&d薯片合金");
        plugin.define("LPLATE", Material.PAPER, "&d薯片合金板");
        plugin.define("REDSTONE_ENGINE", Material.REDSTONE_BLOCK, "&d赤石源力引擎");

        plugin.register("LOGIGATE", TABLE, plugin.recipe("SILVER_INGOT REDSTONE_TORCH_ON SILVER_INGOT REDSTONE - REDSTONE SILVER_INGOT REDSTONE_TORCH_ON SILVER_INGOT"), 3, null);
        String connection = SlimefunItem.getById("ENERGY_CONNECTOR") == null ? "BATTERY" : "ENERGY_CONNECTOR";
        plugin.register("BOOL_GENERATOR", TABLE, plugin.recipe("OBSERVER REDSTONE OBSERVER REDSTONE_TORCH_ON SILICON REDSTONE_TORCH_ON FERROSILICON " + connection + " FERROSILICON"), 1, new Generator(plugin));
        RecipeType bool = new RecipeType(new NamespacedKey(plugin, "bool"), plugin.copy("BOOL_GENERATOR"));
        plugin.register("TRUE_", bool, plugin.recipe("STONE - STONE - - - STONE - STONE"), 3, null);
        plugin.register("FALSE_", bool, plugin.recipe("STONE - DIRT - - - COBBLESTONE - SAND"), 3, null);
        plugin.register("LOGIC_REACTOR", TABLE, plugin.recipe("@LOGIGATE REDSTONE_COMPARATOR @LOGIGATE HEATING_COIL - HEATING_COIL IRON_INGOT SMALL_CAPACITOR IRON_INGOT"), 1, new Reactor(plugin));
        RecipeType reactor = new RecipeType(new NamespacedKey(plugin, "logic"), plugin.copy("LOGIC_REACTOR"));
        for (int n : new int[]{0, 1, 2, 4}) {
            ItemStack[] demo = new ItemStack[9];
            for (int i = 0; i < 4; i++) {
                demo[i] = plugin.copy("TRUE_");
                demo[i + 5] = plugin.copy(i < n ? "FALSE_" : "TRUE_");
            }
            demo[4] = plugin.copy("LOGIGATE");
            plugin.register(Reactor.result(n), reactor, demo, 1, null);
        }
        plugin.register("ABSTRACT_INGOT", RecipeType.SMELTERY, plugin.recipe("@TRUE_ @EXISTE @LOGIC @NOLOGIC @UNIQUE @FALSE_"), 4, null);
        plugin.register("CHIP_INGOT", RecipeType.SMELTERY, plugin.recipe("2SILVER_INGOT 2REINFORCED_ALLOY_INGOT 4IRON_INGOT 4COPPER_INGOT 2SILICON 4ALUMINUM_INGOT"), 1, null);
        plugin.register("LPLATE", RecipeType.SMELTERY, plugin.recipe("2@ABSTRACT_INGOT BATTERY POTATO_ITEM @CHIP_INGOT"), 1, null);
        plugin.register("REDSTONE_ENGINE", TABLE, plugin.recipe("TNT SLIME_BLOCK ANVIL OBSERVER PISTON_STICKY_BASE PISTON_STICKY_BASE REDSTONE_TORCH_ON @LOGIGATE DIODE"), 1, null);
    }

    private static final class Generator extends Station {
        Generator(LogiTech plugin) { super(plugin, 27, 12, new int[]{1,19,7,25}, new int[]{4,13,22}, 100, 5, 6); }
        @Override void decorate(BlockMenuPreset p) {
            p.addItem(9, pane(5, "§a逻辑工艺 · 版本与说明", "§7点击寻找 BUG"));
            p.addMenuClickHandler(9, (player, i, item, action) -> {
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (player.isOnline()) Bench.openInfo(plugin, player);
                });
                return false;
            });
            for (int i : new int[]{0,2,6,8,18,20,24,26}) p.addItem(i, pane(11, "§b四角输入", "§7全同 → 3 True；四种不同 → 3 False", "§c每格消耗 1 至 53 个"));
            for (int i : new int[]{3,5,14,21,23}) p.addItem(i, pane(4, "§e中列输出"));
        }
        @Override String match(BlockMenu menu) {
            int equal = 0;
            for (int i = 0; i < 4; i++) {
                ItemStack a = menu.getItemInSlot(inputs[i]);
                if (empty(a)) return null;
                for (int j = 0; j < i; j++) if (a.isSimilar(menu.getItemInSlot(inputs[j]))) equal++;
            }
            return equal == 6 ? "TRUE_" : equal == 0 ? "FALSE_" : null;
        }
        @Override void consume(BlockMenu menu, String key) { for (int slot : inputs) take(menu, slot, 53); }
        @Override int amount(String key) { return 3; }
    }

    private static final class Reactor extends Station {
        private final ItemStack yes, no, gate;
        Reactor(LogiTech plugin) {
            super(plugin, 45, 22, new int[]{1,3,5,7,37,39,41,43,20}, new int[]{24}, 4000, 400, 3);
            yes = plugin.copy("TRUE_"); no = plugin.copy("FALSE_"); gate = plugin.copy("LOGIGATE");
        }
        @Override void decorate(BlockMenuPreset p) {
            // These are decorative gaps, never input slots. The actual inputs are the empty
            // slots in the top and bottom rows, so keep the hints on the gaps around them.
            for (int i : new int[]{10,12,14,16,28,30,32,34}) p.addItem(i, pane(i < 20 ? 5 : 11, " "));
            for (int i : new int[]{0,2,4,6,8}) p.addItem(i, pane(3, "§b布尔输入", "§7放进紧邻的上排空位", "§c加工时会清空整叠"));
            for (int i : new int[]{36,38,40,42,44}) p.addItem(i, pane(3, "§b布尔输入", "§7放进紧邻的下排空位", "§c加工时会清空整叠"));
            p.addItem(19, pane(4, "§b逻辑门", "§7放进中间空位"));
            p.addItem(21, pane(4, "§b逻辑门", "§7放进中间空位"));
            p.addItem(23, pane(4, "§e产物", "§7从右侧空位取出"));
            p.addItem(25, pane(4, "§e产物", "§7从右侧空位取出"));
        }
        @Override boolean running(Block b) { return "on".equals(BlockStorage.getLocationInfo(b.getLocation(), "lt-switch")); }
        private void draw(BlockMenu menu, boolean on) {
            menu.replaceExistingItem(13, pane(on ? 5 : 14, on ? "§a运行中 · 点击关闭" : "§c已关闭 · 点击启动", "§c关闭将丢失当前进度与已消耗的材料"));
        }
        @Override void setup(BlockMenu menu, Block b) {
            draw(menu, running(b));
            menu.addMenuClickHandler(13, (p, slot, stack, action) -> {
                boolean on = !running(b);
                BlockStorage.addBlockInfo(b, "lt-switch", on ? "on" : "off", false);
                if (!on) {
                    BlockStorage.addBlockInfo(b, "lt-job", "-", false);
                    status(menu, 7, "§7已停止");
                }
                draw(menu, on);
                return false;
            });
        }
        @Override int[] insertSlots(ItemStack stack) {
            if (matches(stack, gate)) return new int[]{20};
            if (matches(stack, yes) || matches(stack, no)) return Arrays.copyOf(inputs, 8);
            return new int[0];
        }
        static String result(int differences) {
            return differences == 0 ? "LOGIC" : differences == 4 ? "NOLOGIC" : differences == 1 ? "UNIQUE" : "EXISTE";
        }
        @Override String match(BlockMenu menu) {
            if (!matches(menu.getItemInSlot(20), gate)) return null;
            int differences = 0;
            for (int i = 0; i < 4; i++) {
                ItemStack top = menu.getItemInSlot(inputs[i]), bottom = menu.getItemInSlot(inputs[i+4]);
                if ((!matches(top, yes) && !matches(top, no)) || (!matches(bottom, yes) && !matches(bottom, no))) return null;
                if (!top.isSimilar(bottom)) differences++;
            }
            return result(differences);
        }
        @Override void consume(BlockMenu menu, String key) {
            for (int i = 0; i < 8; i++) menu.replaceExistingItem(inputs[i], null);
            take(menu, 20, 1);
        }
    }
}
