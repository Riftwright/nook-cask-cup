package dev.nookcask.drink;

import dev.nookcask.liquid.Liquid;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.LivingEntity;

/**
 * A bottle of a drink: a quarter of a bucket, as Nookworks' bottles are (it pours into and is drawn from tanks, machine
 * gauges, glasses and mugs), drunk as a honey bottle is, the glass bottle left. A glass of it, in what it does
 * ({@link Drinks}).
 */
public class DrinkBottleItem extends Item {
    private final Liquid liquid;

    public DrinkBottleItem(Liquid liquid, Properties properties) {
        super(properties);
        this.liquid = liquid;
    }

    public Liquid liquid() {
        return this.liquid;
    }

    /** Sixteen to a stack, drunk with the glass bottle left, its food from {@link Drinks#of}; always drinkable. */
    public static Properties properties(Properties properties, Liquid liquid) {
        Drinks.Drink drink = Drinks.of(liquid);
        return properties.stacksTo(16).craftRemainder(Items.GLASS_BOTTLE).usingConvertsTo(Items.GLASS_BOTTLE)
                .food(new FoodProperties.Builder().nutrition(drink.nutrition()).saturationModifier(drink.saturation()).alwaysEdible().build(),
                        Consumables.DEFAULT_DRINK);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide()) {
            Drinks.drink(entity, this.liquid);
        }
        return super.finishUsingItem(stack, level, entity);
    }
}
