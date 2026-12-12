package com.mrdavid.aichat;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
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
import java.util.*;

public class AiAgentController {
    private static final Queue<String> queue = new LinkedList<>();
    private static String task = "NONE", taskArg = "";
    private static int ticks = 0, shieldTicks = 0, sneakTicks = 0, jumpTicks = 0, sprintTicks = 0;

    public static void executeCommand(String raw) {
        String up = raw.toUpperCase().trim();
        if (up.equals("STOP")) {
            queue.clear(); task = "NONE"; ticks = shieldTicks = sneakTicks = jumpTicks = sprintTicks = 0;
            MinecraftClient c = MinecraftClient.getInstance();
            if (c.player != null) stop(c);
            return;
        }
        // Параллельные действия (работают одновременно с любыми другими!)
        if (up.startsWith("SHIELD")) { shieldTicks = parseTicks(raw, 60); return; }
        if (up.startsWith("SNEAK")) { sneakTicks = parseTicks(raw, 60); return; }
        if (up.startsWith("JUMP_LOOP")) { jumpTicks = parseTicks(raw, 100); return; }
        if (up.startsWith("SPRINT")) { sprintTicks = parseTicks(raw, 100); return; }

        queue.add(raw);
        if (task.equals("NONE")) nextTask();
    }

    private static int parseTicks(String raw, int def) {
        int s = raw.indexOf(':');
        if (s < 0) return def;
        try { return Math.max(1, Math.min(2400, Integer.parseInt(raw.substring(s + 1).trim()))); } catch (Exception e) { return def; }
    }

    private static void nextTask() {
        MinecraftClient c = MinecraftClient.getInstance();
        if (c.player == null || c.world == null || queue.isEmpty()) {
            task = "NONE"; if (c.player != null) stop(c); return;
        }
        String raw = queue.poll();
        int sep = raw.indexOf(':');
        String act = (sep >= 0 ? raw.substring(0, sep) : raw).toUpperCase().trim();
        String arg = sep >= 0 ? raw.substring(sep + 1).trim() : "";

        switch (act) {
            case "JUMP" -> { if (c.player.isOnGround()) c.player.jump(); nextTask(); }
            case "INVENTORY" -> { c.setScreen(new InventoryScreen(c.player)); nextTask(); }
            case "CLOSE" -> { c.setScreen(null); nextTask(); }
            case "LOOK_UP" -> { c.player.setPitch(-90f); nextTask(); }
            case "LOOK_DOWN" -> { c.player.setPitch(90f); nextTask(); }
            case "TURN_LEFT" -> { c.player.setYaw(c.player.getYaw() - 90f); nextTask(); }
            case "TURN_RIGHT" -> { c.player.setYaw(c.player.getYaw() + 90f); nextTask(); }
            case "TURN_AROUND" -> { c.player.setYaw(c.player.getYaw() + 180f); nextTask(); }
            case "LOOK_PLAYER" -> {
                c.world.getPlayers().stream().filter(p -> p != c.player).min(Comparator.comparingDouble(p -> p.squaredDistanceTo(c.player))).ifPresent(p -> lookAt(c, p.getEyePos()));
                nextTask();
            }
                            case "SLOT" -> { try { int s = Integer.parseInt(arg) - 1; if (s >= 0 && s <= 8) c.player.getInventory().setSelectedSlot(s); } catch (Exception ignored) {} nextTask(); }
            case "SWAP_HAND" -> {
            if (c.interactionManager != null) c.interactionManager.clickSlot(c.player.playerScreenHandler.syncId, 36 + c.player.getInventory().getSelectedSlot(), 40, SlotActionType.SWAP, c.player);
                
                nextTask();
            }
            case "DROP" -> { c.player.dropSelectedItem(arg.equalsIgnoreCase("ALL")); nextTask(); }
            case "CHAT" -> {
                if (!arg.isEmpty() && c.getNetworkHandler() != null) {
                    c.setScreen(null);
                    if (arg.startsWith("/")) c.getNetworkHandler().sendChatCommand(arg.substring(1));
                    else c.getNetworkHandler().sendChatMessage(arg);
                }
                task = "WAIT"; ticks = 15;
            }
            case "ATTACK" -> { hitNearest(c); nextTask(); }
            case "USE" -> {
                if (c.interactionManager != null) {
                    if (c.crosshairTarget instanceof BlockHitResult b) c.interactionManager.interactBlock(c.player, Hand.MAIN_HAND, b);
                    c.interactionManager.interactItem(c.player, Hand.MAIN_HAND);
                    c.player.swingHand(Hand.MAIN_HAND);
                }
                nextTask();
            }
            case "CLICK" -> { task = "CLICK"; taskArg = arg.toLowerCase(); ticks = 35; }
            case "TAKE" -> { task = "TAKE"; taskArg = arg.toLowerCase(); ticks = 45; }
            case "PLACE" -> { task = "PLACE"; try { ticks = Math.max(1, Math.min(30, Integer.parseInt(arg))) * 4; } catch (Exception e) { ticks = 4; } }
            case "TOWER" -> { task = "TOWER"; try { ticks = Math.max(1, Math.min(20, Integer.parseInt(arg))) * 6; } catch (Exception e) { ticks = 18; } }
            default -> {
                task = act; taskArg = arg;
                int def = (act.equals("PVP") || act.equals("FOLLOW") || act.startsWith("MINE_")) ? 300 : 40;
                ticks = parseTicks(raw, def);
            }
        }
    }
        public static void tick(MinecraftClient c) {
        if (c.player == null || c.world == null) return;

        // Параллельные действия (работают одновременно с любыми задачами!)
        if (shieldTicks > 0) {
            shieldTicks--;
            if (c.player.getOffHandStack().getItem() == Items.SHIELD || c.player.getMainHandStack().getItem() == Items.SHIELD)
                c.options.useKey.setPressed(true);
            if (shieldTicks == 0) c.options.useKey.setPressed(false);
        }
        if (sneakTicks > 0) {
            sneakTicks--;
            c.options.sneakKey.setPressed(sneakTicks > 0);
        }
        if (jumpTicks > 0) {
            jumpTicks--;
            if (c.player.isOnGround()) c.player.jump();
        }
        if (sprintTicks > 0) {
            sprintTicks--;
            c.options.forwardKey.setPressed(sprintTicks > 0);
            c.player.setSprinting(sprintTicks > 0);
            if (sprintTicks > 0 && c.player.horizontalCollision && c.player.isOnGround()) c.player.jump();
        }

        if (task.equals("NONE")) return;
        if (ticks-- <= 0) { stopMain(c); nextTask(); return; }

        switch (task) {
            case "WAIT" -> {}
            case "WALK_FORWARD" -> c.options.forwardKey.setPressed(true);
            case "WALK_BACK" -> c.options.backKey.setPressed(true);
            case "WALK_LEFT" -> c.options.leftKey.setPressed(true);
            case "WALK_RIGHT" -> c.options.rightKey.setPressed(true);
            case "DIG_FORWARD" -> {
                c.options.forwardKey.setPressed(true);
                if (c.crosshairTarget instanceof BlockHitResult b && c.interactionManager != null && !c.world.getBlockState(b.getBlockPos()).isAir()) {
                    c.interactionManager.updateBlockBreakingProgress(b.getBlockPos(), b.getSide());
                    c.player.swingHand(Hand.MAIN_HAND);
                }
            }
            case "EAT" -> c.options.useKey.setPressed(true);
            case "PLACE" -> { if (ticks % 4 == 0 && c.interactionManager != null) { if (c.crosshairTarget instanceof BlockHitResult b) c.interactionManager.interactBlock(c.player, Hand.MAIN_HAND, b); c.player.swingHand(Hand.MAIN_HAND); } }
            case "TOWER" -> {
                c.player.setPitch(90f); if (c.player.isOnGround()) c.player.jump();
                if (ticks % 6 == 0 && c.interactionManager != null) { if (c.crosshairTarget instanceof BlockHitResult b) c.interactionManager.interactBlock(c.player, Hand.MAIN_HAND, b); c.player.swingHand(Hand.MAIN_HAND); }
            }
            case "PVP" -> {
                Entity target = c.world.getOtherEntities(c.player, c.player.getBoundingBox().expand(18), e -> e instanceof LivingEntity && e.isAlive())
                        .stream().min(Comparator.comparingDouble(e -> (e instanceof PlayerEntity ? -1000 : 0) + e.squaredDistanceTo(c.player))).orElse(null);
                if (target != null) {
                    lookAt(c, target.getEyePos());
                    double dist = c.player.distanceTo(target);
                    c.options.forwardKey.setPressed(dist > 2.8); c.options.backKey.setPressed(dist < 1.8);
                    c.options.leftKey.setPressed((ticks / 15) % 2 == 0); c.options.rightKey.setPressed((ticks / 15) % 2 == 1);
                    c.player.setSprinting(true);
                    if (c.player.isOnGround() && (c.player.horizontalCollision || dist < 4.5)) c.player.jump();
                    if (dist <= 3.8 && c.player.getAttackCooldownProgress(0.5f) >= 0.9f && c.interactionManager != null) {
                        c.interactionManager.attackEntity(c.player, target); c.player.swingHand(Hand.MAIN_HAND);
                    }
                } else ticks = 0;
            }
            case "FOLLOW" -> {
                Entity target = c.world.getOtherEntities(c.player, c.player.getBoundingBox().expand(25), e -> e instanceof PlayerEntity && e.isAlive())
                        .stream().min(Comparator.comparingDouble(e -> e.squaredDistanceTo(c.player))).orElse(null);
                if (target != null) {
                    lookAt(c, target.getEyePos()); c.options.forwardKey.setPressed(c.player.distanceTo(target) > 2.5);
                    if (c.player.horizontalCollision && c.player.isOnGround()) c.player.jump();
                } else ticks = 0;
            }
            case "CLICK" -> {
                if (c.player.currentScreenHandler instanceof GenericContainerScreenHandler menu && c.interactionManager != null) {
                    for (int i = 0; i < menu.getRows() * 9; i++) {
                        ItemStack st = menu.getSlot(i).getStack();
                        if (!st.isEmpty() && st.getName().getString().toLowerCase().contains(taskArg)) {
                            c.interactionManager.clickSlot(menu.syncId, i, 0, SlotActionType.PICKUP, c.player);
                            ticks = 0; break;
                        }
                    }
                }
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
                } else if (ticks == 44 && c.interactionManager != null && c.crosshairTarget instanceof BlockHitResult b) {
                    c.interactionManager.interactBlock(c.player, Hand.MAIN_HAND, b); c.player.swingHand(Hand.MAIN_HAND);
                }
            }
            case "MINE_DOWN" -> { BlockPos d = c.player.getBlockPos().down(); c.player.setPitch(90f); if (c.interactionManager != null && !c.world.getBlockState(d).isAir()) { c.interactionManager.updateBlockBreakingProgress(d, Direction.UP); c.player.swingHand(Hand.MAIN_HAND); } else ticks = 0; }
            case "BREAK_FRONT" -> { if (c.crosshairTarget instanceof BlockHitResult b && c.interactionManager != null && !c.world.getBlockState(b.getBlockPos()).isAir()) { c.interactionManager.updateBlockBreakingProgress(b.getBlockPos(), b.getSide()); c.player.swingHand(Hand.MAIN_HAND); } else ticks = 0; }
            case "MINE_DIAMOND" -> mine(c, Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE);
            case "MINE_IRON" -> mine(c, Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE);
            case "MINE_GOLD" -> mine(c, Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE);
            case "MINE_COAL" -> mine(c, Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE);
            case "MINE_WOOD" -> mine(c, Blocks.OAK_LOG, Blocks.BIRCH_LOG, Blocks.SPRUCE_LOG, Blocks.DARK_OAK_LOG, Blocks.ACACIA_LOG, Blocks.JUNGLE_LOG);
        }
    }

    private static void hitNearest(MinecraftClient c) {
        c.world.getOtherEntities(c.player, c.player.getBoundingBox().expand(4.5), e -> e instanceof LivingEntity && e.isAlive())
                .stream().min(Comparator.comparingDouble(e -> e.squaredDistanceTo(c.player))).ifPresent(t -> {
                    lookAt(c, t.getEyePos());
                    if (c.interactionManager != null) { c.interactionManager.attackEntity(c.player, t); c.player.swingHand(Hand.MAIN_HAND); }
                });
    }

    private static void mine(MinecraftClient c, Block... targets) {
        BlockPos p = c.player.getBlockPos(), best = null; double min = 9999;
        for (int x = -12; x <= 12; x++) for (int y = -5; y <= 7; y++) for (int z = -12; z <= 12; z++) {
            BlockPos pos = p.add(x, y, z); Block b = c.world.getBlockState(pos).getBlock();
            for (Block t : targets) if (b == t && pos.getSquaredDistance(p) < min) { min = pos.getSquaredDistance(p); best = pos; }
        }
        if (best != null) {
            lookAt(c, Vec3d.ofCenter(best));
            if (min > 16) { c.options.forwardKey.setPressed(true); if (c.player.horizontalCollision && c.player.isOnGround()) c.player.jump(); }
            else { c.options.forwardKey.setPressed(false); if (c.interactionManager != null) { c.interactionManager.updateBlockBreakingProgress(best, Direction.UP); c.player.swingHand(Hand.MAIN_HAND); } }
        } else ticks = 0;
    }

    private static void lookAt(MinecraftClient c, Vec3d t) {
        Vec3d e = c.player.getEyePos(); double dx = t.x - e.x, dy = t.y - e.y, dz = t.z - e.z;
        c.player.setYaw((float) (Math.toDegrees(Math.atan2(dz, dx)) - 90));
        c.player.setPitch((float) (-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)))));
    }

    private static void stopMain(MinecraftClient c) {
        if (sprintTicks == 0) c.options.forwardKey.setPressed(false);
        c.options.backKey.setPressed(false); c.options.leftKey.setPressed(false); c.options.rightKey.setPressed(false);
        if (shieldTicks == 0) c.options.useKey.setPressed(false);
        if (sprintTicks == 0) c.player.setSprinting(false);
    }

    private static void stop(MinecraftClient c) { stopMain(c); c.options.sneakKey.setPressed(false); }
}
