package com.mochiv2.item;

import com.mochiv2.MochiMod;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.component.type.ConsumableComponents;
import net.minecraft.component.type.FoodComponent;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.text.Text;
import net.minecraft.util.Rarity;

public final class MochiItems {
    private MochiItems() {}

    // Từ 1.21.2, Item.Settings bắt buộc có registryKey trước khi tạo Item
    public static final RegistryKey<Item> AWAKENED_DOUGH_FRUIT_KEY =
            RegistryKey.of(RegistryKeys.ITEM, MochiMod.id("awakened_dough_fruit"));

    /**
     * Cơ chế ăn: giữ chuột phải ~2.4 giây (animation ăn + âm thanh + hạt vụn như đồ ăn thường).
     * Không cho no bụng (nutrition 0) và ăn được cả khi đầy bụng; thức tỉnh xảy ra khi ăn xong (xem AwakenedDoughFruitItem.finishUsing).
     */
    public static final Item AWAKENED_DOUGH_FRUIT = Registry.register(
            Registries.ITEM,
            AWAKENED_DOUGH_FRUIT_KEY,
            new AwakenedDoughFruitItem(new Item.Settings()
                    .registryKey(AWAKENED_DOUGH_FRUIT_KEY)
                    .maxCount(1)
                    .rarity(Rarity.EPIC)
                    .food(new FoodComponent(0, 0.0f, true),
                            ConsumableComponents.food().consumeSeconds(2.4f).build())));

    public static final RegistryKey<ItemGroup> GROUP_KEY =
            RegistryKey.of(RegistryKeys.ITEM_GROUP, MochiMod.id("main"));

    public static void register() {
        // Tab riêng "Mochi V2" trong kho đồ Creative
        Registry.register(Registries.ITEM_GROUP, GROUP_KEY, FabricItemGroup.builder()
                .icon(() -> new ItemStack(AWAKENED_DOUGH_FRUIT))
                .displayName(Text.translatable("itemGroup.mochi.main"))
                .entries((context, entries) -> entries.add(AWAKENED_DOUGH_FRUIT))
                .build());

        // Đồng thời có mặt trong tab Food & Drink
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.FOOD_AND_DRINK)
                .register(entries -> entries.add(AWAKENED_DOUGH_FRUIT));
    }
}
