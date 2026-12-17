package ru.eclipsion.cleaner;

import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.entity.ExperienceOrb;
import net.neoforged.neoforge.common.Tags;

/** Решает, что можно удалять, а что трогать нельзя. */
public final class EntityFilter {
    public enum Kind { NONE, HOSTILE, JUNK }

    private EntityFilter() {
    }

    public static Kind classify(Entity entity) {
        if (entity instanceof Player) {
            return Kind.NONE;
        }
        if (entity instanceof ItemEntity item) {
            if (!CleanerConfig.CLEAR_ITEMS.get()) return Kind.NONE;
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item.getItem().getItem());
            return matches(id, CleanerConfig.ITEM_WHITELIST.get()) ? Kind.NONE : Kind.JUNK;
        }
        if (entity instanceof ExperienceOrb) {
            return CleanerConfig.CLEAR_XP.get() ? Kind.JUNK : Kind.NONE;
        }
        if (entity instanceof AbstractArrow arrow) {
            if (arrow instanceof ThrownTrident) return Kind.NONE;
            return CleanerConfig.CLEAR_ARROWS.get() ? Kind.JUNK : Kind.NONE;
        }
        if (entity instanceof Mob mob && CleanerConfig.CLEAR_HOSTILE.get() && isRemovableHostile(mob)) {
            return Kind.HOSTILE;
        }
        return Kind.NONE;
    }

    private static boolean isRemovableHostile(Mob mob) {
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        boolean forced = matches(id, CleanerConfig.ENTITY_BLACKLIST.get());

        // --- Защита, которая работает всегда, даже для чёрного списка ---
        if (matches(id, CleanerConfig.ENTITY_WHITELIST.get())) return false;
        if (mob instanceof OwnableEntity owned && owned.getOwnerUUID() != null) return false; // питомцы и компаньоны
        if (CleanerConfig.PROTECT_NAMED.get() && mob.hasCustomName()) return false;
        if (mob.isLeashed()) return false;
        if (mob.isPassenger() || mob.isVehicle()) return false; // ездовые и наездники
        if (isBoss(mob)) return false;

        if (forced) return true;

        // --- Дальше только «естественные» злые мобы ---
        if (mob instanceof Animal || mob instanceof AbstractVillager) return false;
        if (mob instanceof Raider raider && raider.hasActiveRaid()) return false;
        if (CleanerConfig.PROTECT_PERSISTENT.get() && mob.isPersistenceRequired()) return false;

        return mob instanceof Enemy || mob.getType().getCategory() == MobCategory.MONSTER;
    }

    private static boolean isBoss(LivingEntity entity) {
        if (entity instanceof EnderDragon || entity instanceof WitherBoss) return true;
        if (entity.getType().is(Tags.EntityTypes.BOSSES)) return true;
        double threshold = CleanerConfig.BOSS_HEALTH_THRESHOLD.get();
        return threshold > 0 && entity.getMaxHealth() >= threshold;
    }

    static boolean matches(ResourceLocation id, List<? extends String> patterns) {
        if (id == null) return false;
        String full = id.toString();
        String modWildcard = id.getNamespace() + ":*";
        for (String p : patterns) {
            String s = p.trim();
            if (s.equals(full) || s.equals(modWildcard)) return true;
        }
        return false;
    }
}
