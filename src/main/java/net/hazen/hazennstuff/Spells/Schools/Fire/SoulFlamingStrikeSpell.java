package net.hazen.hazennstuff.Spells.Schools.Fire;

import io.redspace.ironsspellbooks.api.config.DefaultConfig;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.magic.SpellSelectionManager;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.api.spells.CastSource;
import io.redspace.ironsspellbooks.api.spells.CastType;
import io.redspace.ironsspellbooks.api.spells.SpellAnimations;
import io.redspace.ironsspellbooks.api.spells.SpellRarity;
import io.redspace.ironsspellbooks.api.util.AnimationHolder;
import io.redspace.ironsspellbooks.api.util.Utils;
import io.redspace.ironsspellbooks.capabilities.magic.MagicManager;
import io.redspace.ironsspellbooks.damage.DamageSources;
import io.redspace.ironsspellbooks.damage.SpellDamageSource;
import io.redspace.ironsspellbooks.registries.SoundRegistry;
import io.redspace.ironsspellbooks.util.ParticleHelper;
import net.hazen.hazennstuff.HazenNStuff;
import java.util.List;
import java.util.Optional;
import java.util.ArrayList;
import java.util.Iterator;

import net.hazen.hazennstuff.Particle.SlashParticles.Spells.SoulFlameStrike.SoulFlameStrikeOptions;
import net.hazen.hazentouvelib.Spells.HLSpellDamageSource;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

@EventBusSubscriber(modid = HazenNStuff.MOD_ID)
public class SoulFlamingStrikeSpell extends AbstractSpell {
    private static final int TICKS_BETWEEN_SLASHES = 10;
    private static final List<ScheduledSlash> SCHEDULED_SLASHES = new ArrayList<>();

    private final ResourceLocation spellId = ResourceLocation.fromNamespaceAndPath("hazennstuff", "soul_flaming_strike");
    private final DefaultConfig defaultConfig;

    private record ScheduledSlash(MinecraftServer server, ServerLevel level, LivingEntity caster,
                                  int spellLevel, boolean mirrored, int tick, SoulFlamingStrikeSpell spell) {
    }

    public List<MutableComponent> getUniqueInfo(int spellLevel, LivingEntity caster) {
        return List.of(Component.translatable("ui.irons_spellbooks.damage", new Object[]{this.getDamageText(spellLevel, caster)}));
    }

    public SoulFlamingStrikeSpell() {
        this.defaultConfig = (new DefaultConfig())
                .setMinRarity(SpellRarity.EPIC)
                .setSchoolResource(SchoolRegistry.FIRE_RESOURCE)
                .setMaxLevel(5)
                .setCooldownSeconds((double)15.0F)
                .build();
        this.manaCostPerLevel = 15;
        this.baseSpellPower = 5;
        this.spellPowerPerLevel = 2;
        this.castTime = 10;
        this.baseManaCost = 30;
    }

    public Optional<SoundEvent> getCastStartSound() {
        return Optional.of((SoundEvent)SoundRegistry.FLAMING_STRIKE_UPSWING.get());
    }

    public Optional<SoundEvent> getCastFinishSound() {
        return Optional.of((SoundEvent)SoundRegistry.FLAMING_STRIKE_SWING.get());
    }

    public CastType getCastType() {
        return CastType.LONG;
    }

    public DefaultConfig getDefaultConfig() {
        return this.defaultConfig;
    }

    public ResourceLocation getSpellResource() {
        return this.spellId;
    }

    public boolean canBeInterrupted(@Nullable Player player) {
        return false;
    }

    public int getEffectiveCastTime(int spellLevel, @Nullable LivingEntity entity) {
        return this.getCastTime(spellLevel);
    }

    public void onCast(Level level, int spellLevel, LivingEntity entity, CastSource castSource, MagicData playerMagicData) {
        if (level.isClientSide)
            return;

        boolean mirrored = playerMagicData.getCastingEquipmentSlot().equals(SpellSelectionManager.OFFHAND);
        ServerLevel serverLevel = (ServerLevel) level;

        slash(serverLevel, spellLevel, entity, mirrored);

        MinecraftServer server = serverLevel.getServer();
        SCHEDULED_SLASHES.add(new ScheduledSlash(server, serverLevel, entity, spellLevel, mirrored,
                server.getTickCount() + TICKS_BETWEEN_SLASHES, this));

        super.onCast(level, spellLevel, entity, castSource, playerMagicData);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        int currentTick = event.getServer().getTickCount();
        Iterator<ScheduledSlash> iterator = SCHEDULED_SLASHES.iterator();
        while (iterator.hasNext()) {
            ScheduledSlash scheduled = iterator.next();
            if (scheduled.server() != event.getServer() || currentTick < scheduled.tick()) {
                continue;
            }

            iterator.remove();
            if (scheduled.caster().isAlive() && scheduled.caster().level() == scheduled.level()) {
                scheduled.spell().slash(scheduled.level(), scheduled.spellLevel(), scheduled.caster(),
                        !scheduled.mirrored());
            }
        }
    }


    private void slash(ServerLevel level, int spellLevel, LivingEntity entity, boolean mirrored) {

        float radius = 3.25F;
        float distance = 1.9F;

        Vec3 forward = entity.getLookAngle();
        Vec3 horizontalForward = new Vec3(forward.x, 0, forward.z).normalize();

        entity.setDeltaMovement(entity.getDeltaMovement().add(horizontalForward.scale(0.65)));
        entity.hurtMarked = true;

        forward = entity.getLookAngle();

        Vec3 hitLocation = entity.position()
                .add(0, entity.getBbHeight() * 0.3F, 0)
                .add(forward.scale(distance));

        AABB hitbox = AABB.ofSize(hitLocation, radius * 2.0F, radius, radius * 2.0F);

        SpellDamageSource damageSource = this.getDamageSource(null, entity);

        for (Entity targetEntity : level.getEntities(entity, hitbox)) {
            if (targetEntity instanceof LivingEntity target && target.isAlive() && target.isPickable() && target.position().subtract(entity.getEyePosition()).dot(forward) >= 0 && entity.distanceToSqr(target) < radius * radius && Utils.hasLineOfSight(level, entity.getEyePosition(), target.getBoundingBox().getCenter(), true)) {
                if (DamageSources.applyDamage(target, this.getDamage(spellLevel, entity), damageSource)) {
                    MagicManager.spawnParticles(level, ParticleHelper.SOUL_FIRE, target.getX(), target.getY() + target.getBbHeight() * 0.5F, target.getZ(), 30, target.getBbWidth() * 0.5F, target.getBbHeight() * 0.5F, target.getBbWidth() * 0.5F, 0.03, false);
                    EnchantmentHelper.doPostAttackEffects(level, target, damageSource);
                }
            }
        }

        MagicManager.spawnParticles(level, new SoulFlameStrikeOptions((float) forward.x, (float) forward.y, (float) forward.z, mirrored, false, 1.0F), hitLocation.x, hitLocation.y + 0.5, hitLocation.z, 1, 0, 0, 0, 0, true);
    }



    public HLSpellDamageSource getDamageSource(@Nullable Entity projectile, Entity attacker) {
        return HLSpellDamageSource.source(projectile == null ? attacker : projectile, attacker, this).setSoulFireTicks(60);
    }

    private float getDamage(int spellLevel, LivingEntity entity) {
        return this.getSpellPower(spellLevel, entity) + this.getAdditionalDamage(entity);
    }

    private float getAdditionalDamage(LivingEntity entity) {
        if (entity == null) {
            return 0.0F;
        } else {
            float weaponDamage = Utils.getWeaponDamage(entity);
            ItemStack weaponItem = entity.getWeaponItem();
            if (!weaponItem.isEmpty() && weaponItem.has(DataComponents.ENCHANTMENTS)) {
                weaponDamage += (float)Utils.getEnchantmentLevel(entity.level, Enchantments.FIRE_ASPECT, (ItemEnchantments)weaponItem.get(DataComponents.ENCHANTMENTS));
            }

            return weaponDamage;
        }
    }

    private String getDamageText(int spellLevel, LivingEntity entity) {
        if (entity != null) {
            float weaponDamage = Utils.getWeaponDamage(entity);
            String plus = "";
            if (weaponDamage > 0.0F) {
                plus = String.format(" (+%s)", Utils.stringTruncation((double)weaponDamage, 1));
            }

            String damage = Utils.stringTruncation((double)this.getDamage(spellLevel, entity), 1);
            return damage + plus;
        } else {
            float var10000 = this.getSpellPower(spellLevel, entity);
            return "" + var10000;
        }
    }

    public AnimationHolder getCastStartAnimation() {
        return SpellAnimations.ONE_HANDED_HORIZONTAL_SWING_ANIMATION;
    }

    public AnimationHolder getCastFinishAnimation() {
        return AnimationHolder.pass();
    }
}
