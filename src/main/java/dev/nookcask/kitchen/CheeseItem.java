package dev.nookcask.kitchen;

import dev.nookcask.drink.Drinks;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A slice of cheese, to go with the wine: for {@code lines} ticks what is drunk on it goes to the head a level less. */
public class CheeseItem extends Item {
    private final int lines;

    public CheeseItem(int lines, Properties properties) {
        super(properties);
        this.lines = lines;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        Drinks.snack(entity, this.lines);
        return super.finishUsingItem(stack, level, entity);
    }
}
