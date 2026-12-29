package dev.logitech;

import io.github.thebusybiscuit.slimefun4.api.SlimefunAddon;
import io.github.thebusybiscuit.slimefun4.api.items.ItemGroup;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItem;
import io.github.thebusybiscuit.slimefun4.api.items.SlimefunItemStack;
import io.github.thebusybiscuit.slimefun4.api.recipes.RecipeType;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionData;
import org.bukkit.potion.PotionType;

/** LogiTech (51ee3a5), legacy Slimefun bridge. */
public final class LogiTech extends JavaPlugin implements SlimefunAddon {
    private final Map<String, SlimefunItemStack> items = new LinkedHashMap<>();
    private ItemGroup materials, machines;

    @Override public JavaPlugin getJavaPlugin() { return this; }
    @Override public String getBugTrackerURL() { return "https://github.com/m1919810/LogiTech/issues"; }

    @Override public void onEnable() {
        materials = group("materials", Material.REDSTONE_COMPARATOR, "基础材料");
        machines = group("basic", Material.OBSERVER, "基础机器");
        new Production(this).register();
        new Bench(this).register();
        getServer().getPluginManager().registerEvents(new BooleanGuard(), this);
        getLogger().info("逻辑工艺：已定义 " + items.size() + " 个条目");
    }

    private ItemGroup group(String id, Material material, String label) {
        ItemStack icon = new ItemStack(material);
        ItemMeta meta = icon.getItemMeta();
        meta.setDisplayName("§d逻辑工艺 §6" + label);
        icon.setItemMeta(meta);
        return new ItemGroup(new NamespacedKey(this, id), icon, 3);
    }

    SlimefunItemStack define(String key, Material material, String name, String... lore) {
        SlimefunItemStack stack = new SlimefunItemStack("LOGITECH_" + key, material, name, lore);
        if (items.put(key, stack) != null) throw new IllegalStateException(key);
        return stack;
    }

    SlimefunItemStack definePotion(String key, Material material, PotionType base, Color color,
                                   boolean glow, String name, String... lore) {
        String fullId = "LOGITECH_" + key;
        SlimefunItemStack stack = new SlimefunItemStack(fullId, material, meta -> {
            meta.setDisplayName(ChatColor.translateAlternateColorCodes('&', name));
            if (lore != null && lore.length > 0) {
                List<String> lines = new ArrayList<>();
                for (String line : lore) lines.add(ChatColor.translateAlternateColorCodes('&', line == null ? "" : line));
                meta.setLore(lines);
            }
            if (meta instanceof PotionMeta) {
                PotionMeta potion = (PotionMeta) meta;
                potion.setBasePotionData(new PotionData(base));
                if (color != null) potion.setColor(color);
            }
            // Potion lore lines are not useful for logic values; hide them just like a
            // modern custom item while still keeping the coloured bottle model.
            meta.addItemFlags(ItemFlag.HIDE_POTION_EFFECTS);
            if (glow) {
                meta.addEnchant(Enchantment.LUCK, 1, true);
                meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            }
        });
        if (items.put(key, stack) != null) throw new IllegalStateException(key);
        return stack;
    }

    ItemStack copy(String key) { return items.get(key).clone(); }

    ItemStack ingredient(String token) {
        if (token.equals("-")) return null;
        int i = 0;
        while (i < token.length() && Character.isDigit(token.charAt(i))) i++;
        int count = i == 0 ? 1 : Integer.parseInt(token.substring(0, i));
        String id = token.substring(i);
        ItemStack stack;
        if (id.startsWith("@")) stack = copy(id.substring(1));
        else {
            SlimefunItem sf = SlimefunItem.getById(id);
            if (sf != null) stack = sf.getItem().clone();
            else {
                Material mat = Material.getMaterial(id);
                if (mat == null) throw new IllegalArgumentException("缺少材料 " + id);
                stack = new ItemStack(mat);
            }
        }
        stack.setAmount(count);
        return stack;
    }

    ItemStack[] recipe(String text) {
        String[] ids = text.trim().split("\\s+");
        ItemStack[] parts = new ItemStack[ids.length];
        for (int i = 0; i < ids.length; i++) parts[i] = ingredient(ids[i]);
        return parts;
    }

    void register(String key, RecipeType type, ItemStack[] recipe, int count, Station station) {
        ItemStack output = copy(key);
        output.setAmount(count);
        SlimefunItem entry = new SlimefunItem(station == null ? materials : machines, items.get(key), type, recipe, output);
        if (station != null) station.bind(entry);
        entry.register(this);
    }
}
