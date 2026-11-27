package net.hazen.hazennstuff.Entity.Mobs.Mobs.VoidWanderer;

import net.hazen.hazennstuff.Entity.Mobs.HnSEntityUtils.HnSGoals;

public class VoidWandererCastGoal extends HnSGoals.HnSFlyingWizardAttackGoal {
    private final VoidWanderer wanderer;

    public VoidWandererCastGoal(VoidWanderer mob, double speed, int minInterval, int maxInterval) {
        super(mob, speed, minInterval, maxInterval);
        this.wanderer = mob;
    }

    @Override
    public boolean canUse() {
        return wanderer.isCastPhase() && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return wanderer.isCastPhase() && super.canContinueToUse();
    }
}