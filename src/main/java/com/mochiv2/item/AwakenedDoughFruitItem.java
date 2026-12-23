package com.mochiv2.item;

import com.mochiv2.skill.MochiAbility;
import com.mochiv2.skill.MochiState;
import com.mochiv2.util.MochiUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

/**
 * Trái Mochi V2: giữ chuột phải để ĂN (có animation), ăn xong thì thức tỉnh năng lực (lưu vĩnh viễn theo người chơi).
 * Việc ăn do component "consumable" của vanilla lo (animation, âm thanh, hạt, trừ item); lớp này chỉ chặn ăn khi đã
 * có năng lực và kích hoạt năng lực lúc ăn xong.
 */
public class AwakenedDoughFruitItem extends Item {
    public AwakenedDoughFruitItem(Settings settings) {
        super(settings);
    }

    @Override
    public ActionResult use(World world, PlayerEntity user, Hand hand) {
        if (user instanceof ServerPlayerEntity player && MochiState.get(player).active) {
            MochiUtil.actionBar(player, Text.translatable("message.mochi.already_awakened"));
            return ActionResult.FAIL; // đã có năng lực thì không bắt đầu ăn
        }
        return super.use(world, user, hand);
    }

    @Override
    public ItemStack finishUsing(ItemStack stack, World world, LivingEntity user) {
        if (user instanceof ServerPlayerEntity player && !MochiState.get(player).active) {
            MochiAbility.awaken(player);
        }
        return super.finishUsing(stack, world, user); // trừ 1 trái (trừ khi Creative) + âm thanh ăn xong
    }
}
