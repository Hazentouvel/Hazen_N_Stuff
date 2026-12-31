package net.hazen.hazennstuff.Item.Weapons.Generic.Spectrum;

import io.redspace.ironsspellbooks.api.item.weapons.ExtendedSwordItem;
import net.hazen.hazennstuff.Client.HnSClientHelper;
import net.hazen.hazennstuff.HnSUtilities.Item.HnSExtendedWeaponsTiers;
import net.hazen.hazentouvelib.Rarities.HLRarities;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.loading.FMLEnvironment;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.*;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.function.Consumer;

public class SpectrumItem extends ExtendedSwordItem implements GeoItem {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public SpectrumItem() {
        super(
                HnSExtendedWeaponsTiers.SPECTRUM,
                new Item
                        .Properties()
                        .stacksTo(1)
                        .fireResistant()
                        .rarity(HLRarities.RADIANCE_RARITY.getValue())
                        .attributes(ExtendedSwordItem.createAttributes(HnSExtendedWeaponsTiers.SPECTRUM)
                        )
        );
    }

    @Override
    public Component getName(ItemStack stack) {
        Component superName = super.getName(stack);
        if (!FMLEnvironment.dist.isClient()) {
            return superName;
        }

        String baseName = superName.getString();
        MutableComponent rainbowName = Component.empty();
        long ticks = HnSClientHelper.getClientGameTime();

        for (int i = 0; i < baseName.length(); i++) {
            float hue = (((i * 40) + (ticks * 2.25f)) % 360f + 360f) % 360f / 360f;
            if (hue >= 1f) {
                hue = 0f;
            }

            int rgb = Mth.hsvToRgb(hue, 1f, 1f);
            TextColor color = TextColor.fromRgb(rgb);

            rainbowName.append(
                    Component.literal(String.valueOf(baseName.charAt(i)))
                            .withStyle(style -> style.withColor(color))
            );
        }

        return rainbowName;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllerRegistrar) {
        //controllerRegistrar.add(animationController);
    }

    // Animations and stuff
    private static final RawAnimation IDLE_ANIMATION = RawAnimation.begin().thenLoop("idle");

    private final AnimationController<SpectrumItem> animationController = new AnimationController<>(this, "controller", 0, this::predicate);

    // Make your animations in this predicate
    private PlayState predicate(AnimationState<SpectrumItem> event)
    {
        event.getController().setAnimation(IDLE_ANIMATION);

        return PlayState.CONTINUE;
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }

    // Your renderer for items
    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(new GeoRenderProvider() {
            private SpectrumRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getGeoItemRenderer() {
                if (this.renderer == null)
                    this.renderer = new SpectrumRenderer();

                return this.renderer;
            }
        });
    }
}
