package com.orca.mobmorphing;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.*;
import net.minecraft.entity.passive.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.FireballEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class MobMorphing implements ModInitializer {
    public static final String MOD_ID = "mob-morphing";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final Item SOUL_ORB = new SoulOrbItem(new Item.Settings().maxCount(16));

    public static final Map<UUID, MorphData> morphedPlayers = new HashMap<>();

    public static class MorphData {
        public String mobType;
        public int ticksRemaining;
        public boolean wasFlying;

        public MorphData(String mobType) {
            this.mobType = mobType;
            this.ticksRemaining = 1200;
            this.wasFlying = false;
        }
    }

    @Override
    public void onInitialize() {
        LOGGER.info("Mob Morphing initialized!");

        Registry.register(Registries.ITEM, Identifier.of(MOD_ID, "soul_orb"), SOUL_ORB);

        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {
            if (entity.getWorld().isClient()) return;
            if (entity instanceof PlayerEntity) return;

            Entity attacker = damageSource.getAttacker();
            if (attacker instanceof PlayerEntity) {
                String mobType = getMobType(entity);
                if (mobType != null) {
                    dropSoulOrb(entity, mobType);
                }
            }
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                UUID playerId = player.getUuid();

                if (morphedPlayers.containsKey(playerId)) {
                    MorphData data = morphedPlayers.get(playerId);
                    data.ticksRemaining--;

                    applyMorphAbilities(player, data);

                    if (data.ticksRemaining <= 0) {
                        revertMorph(player, "Transformation expired!");
                    } else if (data.ticksRemaining % 200 == 0) {
                        int seconds = data.ticksRemaining / 20;
                        player.sendMessage(Text.literal("Morph time remaining: " + seconds + "s"), true);
                    }
                }
            }
        });
    }

    private String getMobType(LivingEntity entity) {
        if (entity instanceof CreeperEntity) return "creeper";
        if (entity instanceof GhastEntity) return "ghast";
        if (entity instanceof EndermanEntity) return "enderman";
        if (entity instanceof ChickenEntity) return "chicken";
        if (entity instanceof ZombieEntity) return "zombie";
        if (entity instanceof SkeletonEntity) return "skeleton";
        if (entity instanceof SpiderEntity) return "spider";
        if (entity instanceof PigEntity) return "pig";
        if (entity instanceof CowEntity) return "cow";
        if (entity instanceof SheepEntity) return "sheep";
        if (entity instanceof WolfEntity) return "wolf";
        if (entity instanceof BlazeEntity) return "blaze";
        if (entity instanceof WitherSkeletonEntity) return "wither_skeleton";
        if (entity instanceof PhantomEntity) return "phantom";
        return "generic";
    }

    private void dropSoulOrb(LivingEntity entity, String mobType) {
        ItemStack orbStack = new ItemStack(SOUL_ORB);
        NbtCompound nbt = new NbtCompound();
        nbt.putString("MobType", mobType);
        orbStack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));

        ItemEntity itemEntity = new ItemEntity(
            entity.getWorld(),
            entity.getX(),
            entity.getY() + 0.5,
            entity.getZ(),
            orbStack
        );
        entity.getWorld().spawnEntity(itemEntity);
    }

    public static void morphPlayer(ServerPlayerEntity player, String mobType) {
        UUID playerId = player.getUuid();

        if (morphedPlayers.containsKey(playerId)) {
            revertMorph(player, "Previous morph cancelled!");
        }

        MorphData data = new MorphData(mobType);
        data.wasFlying = player.getAbilities().flying;
        morphedPlayers.put(playerId, data);

        player.sendMessage(Text.literal("You transformed into a " + mobType + "!"), false);
        player.sendMessage(Text.literal("Press DROP key (Q) to revert. Abilities active for 60 seconds."), false);

        switch (mobType) {
            case "creeper" -> player.sendMessage(Text.literal("Sneak to explode!"), false);
            case "ghast" -> {
                player.sendMessage(Text.literal("You can fly! Sneak to shoot fireballs!"), false);
                player.getAbilities().allowFlying = true;
                player.getAbilities().flying = true;
                player.sendAbilitiesUpdate();
            }
            case "enderman" -> player.sendMessage(Text.literal("Sneak to teleport where you're looking!"), false);
            case "chicken" -> player.sendMessage(Text.literal("You float down slowly!"), false);
            case "blaze" -> {
                player.sendMessage(Text.literal("You are immune to fire and can fly!"), false);
                player.getAbilities().allowFlying = true;
                player.sendAbilitiesUpdate();
            }
            case "phantom" -> {
                player.sendMessage(Text.literal("You can fly!"), false);
                player.getAbilities().allowFlying = true;
                player.sendAbilitiesUpdate();
            }
        }
    }

    public static void revertMorph(ServerPlayerEntity player, String message) {
        UUID playerId = player.getUuid();
        MorphData data = morphedPlayers.remove(playerId);

        if (data != null) {
            if (!player.isCreative()) {
                player.getAbilities().allowFlying = false;
                player.getAbilities().flying = false;
            } else {
                player.getAbilities().flying = data.wasFlying;
            }
            player.sendAbilitiesUpdate();
        }

        player.sendMessage(Text.literal(message + " Reverted to human form."), false);
    }

    private void applyMorphAbilities(ServerPlayerEntity player, MorphData data) {
        switch (data.mobType) {
            case "chicken" -> {
                if (player.fallDistance > 0 && !player.isOnGround()) {
                    Vec3d velocity = player.getVelocity();
                    if (velocity.y < -0.1) {
                        player.setVelocity(velocity.x, -0.1, velocity.z);
                        player.fallDistance = 0;
                        player.velocityModified = true;
                    }
                }
            }
            case "blaze" -> {
                player.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 40, 0, false, false));
            }
        }
    }

    public static void handleSneakAbility(ServerPlayerEntity player) {
        UUID playerId = player.getUuid();
        if (!morphedPlayers.containsKey(playerId)) return;

        MorphData data = morphedPlayers.get(playerId);

        switch (data.mobType) {
            case "creeper" -> {
                ServerWorld world = player.getServerWorld();
                world.createExplosion(player, player.getX(), player.getY(), player.getZ(),
                    3.0f, World.ExplosionSourceType.MOB);
                revertMorph(player, "You exploded!");
            }
            case "ghast" -> {
                Vec3d look = player.getRotationVector();
                FireballEntity fireball = new FireballEntity(
                    player.getServerWorld(), player,
                    look, 1
                );
                fireball.setPosition(
                    player.getX() + look.x * 2,
                    player.getEyeY() + look.y * 2,
                    player.getZ() + look.z * 2
                );
                player.getServerWorld().spawnEntity(fireball);
            }
            case "enderman" -> {
                Vec3d look = player.getRotationVector();
                Vec3d start = player.getEyePos();

                for (int i = 1; i <= 50; i++) {
                    Vec3d pos = start.add(look.multiply(i));
                    if (!player.getServerWorld().getBlockState(
                            new net.minecraft.util.math.BlockPos((int)pos.x, (int)pos.y, (int)pos.z))
                            .isAir()) {
                        Vec3d teleportPos = start.add(look.multiply(i - 1));
                        player.teleport(player.getServerWorld(), teleportPos.x, teleportPos.y, teleportPos.z, player.getYaw(), player.getPitch());
                        player.getServerWorld().playSound(null, player.getX(), player.getY(), player.getZ(),
                            net.minecraft.sound.SoundEvents.ENTITY_ENDERMAN_TELEPORT,
                            net.minecraft.sound.SoundCategory.PLAYERS, 1.0f, 1.0f);
                        break;
                    }
                    if (i == 50) {
                        Vec3d teleportPos = start.add(look.multiply(50));
                        player.teleport(player.getServerWorld(), teleportPos.x, teleportPos.y, teleportPos.z, player.getYaw(), player.getPitch());
                        player.getServerWorld().playSound(null, player.getX(), player.getY(), player.getZ(),
                            net.minecraft.sound.SoundEvents.ENTITY_ENDERMAN_TELEPORT,
                            net.minecraft.sound.SoundCategory.PLAYERS, 1.0f, 1.0f);
                    }
                }
            }
        }
    }

    public static boolean isMorphed(UUID playerId) {
        return morphedPlayers.containsKey(playerId);
    }
}
