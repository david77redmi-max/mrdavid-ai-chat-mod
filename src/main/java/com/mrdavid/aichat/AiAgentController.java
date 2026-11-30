package com.mrdavid.aichat;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import java.util.Comparator;

public class AiAgentController {
    private static String task = "NONE", taskArg = "";
    private static int ticks = 0;

    public static void executeCommand(String raw) {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || c.world == null) return;
        int sep = raw.indexOf(':');
        String act = (sep >= 0 ? raw.substring(0, sep) : raw).toUpperCase().trim();
        String arg = sep >= 0 ? raw.substring(sep + 1).trim() : "";

        switch (act) {
            case "STOP" -> { task = "NONE"; ticks = 0; stop(c); }
            case "JUMP" -> { if (c.player.isOnGround()) c.player.jump(); }
            case "LOOK_UP" -> c.player.setPitch(-90f);
            case "LOOK_DOWN" -> c.player.setPitch(90f);
            case "TURN_LEFT" -> c.player.setYaw(c.player.getYaw() - 90f);
            case "TURN_RIGHT" -> c.player.setYaw(c.player.getYaw() + 90f);
            case "TURN_AROUND" -> c.player.setYaw(c.player.getYaw() + 180f);
            case "SLOT" -> { try { int s = Integer.parseInt(arg) - 1; if (s >= 0 && s <= 8) c.player.getInventory().selectedSlot = s; } catch (Exception ignored) {} }
            case "DROP" -> c.player.dropSelectedItem(arg.equalsIgnoreCase("ALL"));
            case "CHAT" -> { if (!arg.isEmpty() && c.getNetworkHandler() != null) { if (arg.startsWith("/")) c.getNetworkHandler().sendChatCommand(arg.substring(1)); else c.getNetworkHandler().sendChatMessage(arg); } }
            case "ATTACK" -> hitNearest(c, false);
            case "USE" -> {
                if (c.interactionManager != null) {
                    if (c.crosshairTarget instanceof BlockHitResult b) c.interactionManager.interactBlock(c.player, Hand.MAIN_HAND, b);
                    c.interactionManager.interactItem(c.player, Hand.MAIN_HAND);
                    c.player.swingHand(Hand.MAIN_HAND);
                }
            }
            case "TAKE" -> { task = "TAKE"; taskArg = arg.toLowerCase(); ticks = 45; }
            case "PLACE" -> { task = "PLACE"; try { ticks = Math.max(1, Math.min(20, Integer.parseInt(arg))) * 4; } catch (Exception e) { ticks = 4; } }
            case "TOWER" -> { task = "TOWER"; try { ticks = Math.max(1, Math.min(15, Integer.parseInt(arg))) * 6; } catch (Exception e) { ticks = 18; } }
            case "SHIELD", "EAT", "PVP", "FOLLOW", "MINE_DOWN", "BREAK_FRONT", "WALK_FORWARD", "WALK_BACK", "WALK_LEFT", "WALK_RIGHT", "SPRINT", "SNEAK", "MINE_DIAMOND", "MINE_IRON", "MINE_GOLD", "MINE_COAL", "MINE_WOOD" -> {
                task = act; taskArg = arg;
                try { ticks = (act.equals("PVP") || act.equals("FOLLOW")) && arg.isEmpty() ? 300 : (arg.isEmpty() ? 100 : Math.max(1, Math.min(600, Integer.parseInt(arg)))); } catch (Exception e) { ticks = 200; }
            }
        }
    }
        public static void tick(MinecraftClient c) {
        if (c.player == null || c.world == null || task.equals("NONE")) return;
        if (ticks-- <= 0) { task = "NONE"; stop(c); return; }

        switch (task) {
            case "WALK_FORWARD" -> c.options.forwardKey.setPressed(true);
            case "WALK_BACK" -> c.options.backKey.setPressed(true);
            case "WALK_LEFT" -> c.options.leftKey.setPressed(true);
            case "WALK_RIGHT" -> c.options.rightKey.setPressed(true);
            case "SNEAK" -> c.options.sneakKey.setPressed(true);
            case "SPRINT" -> { c.options.forwardKey.setPressed(true); c.player.setSprinting(true); if (c.player.horizontalCollision && c.player.isOnGround()) c.player.jump(); }
            case "SHIELD" -> {
                if (c.player.getOffHandStack().getItem() == Items.SHIELD || c.player.getMainHandStack().getItem() == Items.SHIELD) c.options.useKey.setPressed(true);
            }
            case "EAT" -> { c.options.useKey.setPressed(true); }
            case "PLACE" -> { if (ticks % 4 == 0) executeCommand("USE"); }
            case "TOWER" -> {
                c.player.setPitch(90f);
                if (c.player.isOnGround()) c.player.jump();
                if (ticks % 6 == 0) executeCommand("USE");
            }
            case "PVP" -> {
                Entity target = c.world.getOtherEntities(c.player, c.player.getBoundingBox().expand(18), e -> e instanceof LivingEntity && e.isAlive())
                        .stream().min(Comparator.comparingDouble(e -> (e instanceof PlayerEntity ? -1000 : 0) + e.squaredDistanceTo(c.player))).orElse(null);
                if (target != null) {
                    lookAt(c, target.getEyePos());
                    double dist = c.player.distanceTo(target);
                    c.options.forwardKey.setPressed(dist > 2.8);
                    c.options.backKey.setPressed(dist < 1.8);
                    c.options.leftKey.setPressed((ticks / 15) % 2 == 0);
                    c.options.rightKey.setPressed((ticks / 15) % 2 == 1);
                    c.player.setSprinting(true);
                    if (c.player.isOnGround() && (c.player.horizontalCollision || dist < 4.5)) c.player.jump();
                    if (dist <= 3.8 && c.player.getAttackCooldownProgress(0.5f) >= 0.9f && c.interactionManager != null) {
                        c.interactionManager.attackEntity(c.player, target);
                        c.player.swingHand(Hand.MAIN_HAND);
                    }
                } else { stop(c); }
            }
            case "FOLLOW" -> {
                Entity target = c.world.getOtherEntities(c.player, c.player.getBoundingBox().expand(25), e -> e instanceof PlayerEntity && e.isAlive())
                        .stream().min(Comparator.comparingDouble(e -> e.squaredDistanceTo(c.player))).orElse(null);
                if (target != null) {
                    lookAt(c, target.getEyePos());
                    c.options.forwardKey.setPressed(c.player.distanceTo(target) > 2.5);
                    if (c.player.horizontalCollision && c.player.isOnGround()) c.player.jump();
                } else { stop(c); }
            }
            case "TAKE" -> {
                if (c.player.currentScreenHandler instanceof GenericContainerScreenHandler chest && c.interactionManager != null) {
                    int slots = chest.getRows() * 9;
                    for (int i = 0; i < slots; i++) {
                        ItemStack st = chest.getSlot(i).getStack();
                        if (!st.isEmpty() && (taskArg.isEmpty() || taskArg.equals("all") || st.getName().getString().toLowerCase().contains(taskArg) || st.getItem().toString().toLowerCase().contains(taskArg))) {
                            c.interactionManager.clickSlot(chest.syncId, i, 0, SlotActionType.QUICK_MOVE, c.player); break;
                        }
                    }
                    if (ticks == 1) c.player.closeHandledScreen();
                } else if (ticks == 44) executeCommand("USE");
            }
            case "MINE_DOWN" -> { BlockPos d = c.player.getBlockPos().down(); c.player.setPitch(90f); if (c.interactionManager != null && !c.world.getBlockState(d).isAir()) { c.interactionManager.updateBlockBreakingProgress(d, Direction.UP); c.player.swingHand(Hand.MAIN_HAND); } else task = "NONE"; }
            case "BREAK_FRONT" -> { if (c.crosshairTarget instanceof BlockHitResult b && c.interactionManager != null && !c.world.getBlockState(b.getBlockPos()).isAir()) { c.interactionManager.updateBlockBreakingProgress(b.getBlockPos(), b.getSide()); c.player.swingHand(Hand.MAIN_HAND); } else task = "NONE"; }
            case "MINE_DIAMOND" -> mine(c, Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE);
            case "MINE_IRON" -> mine(c, Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE);
            case "MINE_GOLD" -> mine(c, Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE);
            case "MINE_COAL" -> mine(c, Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE);
            case "MINE_WOOD" -> mine(c, Blocks.OAK_LOG, Blocks.BIRCH_LOG, Blocks.SPRUCE_LOG, Blocks.DARK_OAK_LOG);
        }
    }

    private static void hitNearest(MinecraftClient c, boolean onlyPlayers) {
        c.world.getOtherEntities(c.player, c.player.getBoundingBox().expand(4.5), e -> e instanceof LivingEntity && e.isAlive() && (!onlyPlayers || e instanceof PlayerEntity))
                .stream().min(Comparator.comparingDouble(e -> e.squaredDistanceTo(c.player))).ifPresent(t -> {
                    lookAt(c, t.getEyePos());
                    if (c.interactionManager != null) { c.interactionManager.attackEntity(c.player, t); c.player.swingHand(Hand.MAIN_HAND); }
                });
    }

    private static void mine(MinecraftClient c, Block... targets) {
        BlockPos p = c.player.getBlockPos(), best = null; double min = 9999;
        for (int x = -8; x <= 8; x++) for (int y = -4; y <= 5; y++) for (int z = -8; z <= 8; z++) {
            BlockPos pos = p.add(x, y, z); Block b = c.world.getBlockState(pos).getBlock();
            for (Block t : targets) if (b == t && pos.getSquaredDistance(p) < min) { min = pos.getSquaredDistance(p); best = pos; }
        }
        if (best != null) {
            lookAt(c, Vec3d.ofCenter(best));
            if (min > 16) { c.options.forwardKey.setPressed(true); if (c.player.horizontalCollision && c.player.isOnGround()) c.player.jump(); }
            else { c.options.forwardKey.setPressed(false); if (c.interactionManager != null) { c.interactionManager.updateBlockBreakingProgress(best, Direction.UP); c.player.swingHand(Hand.MAIN_HAND); } }
        } else { task = "NONE"; stop(c); }
    }

    private static void lookAt(MinecraftClient c, Vec3d t) {
        Vec3d e = c.player.getEyePos(); double dx = t.x - e.x, dy = t.y - e.y, dz = t.z - e.z;
        c.player.setYaw((float) (Math.toDegrees(Math.atan2(dz, dx)) - 90));
        c.player.setPitch((float) (-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)))));
    }

    private static void stop(MinecraftClient c) {
        c.options.forwardKey.setPressed(false); c.options.backKey.setPressed(false); c.options.leftKey.setPressed(false);
        c.options.rightKey.setPressed(false); c.options.sneakKey.setPressed(false); c.options.useKey.setPressed(false); c.player.setSprinting(false);
    }
}
