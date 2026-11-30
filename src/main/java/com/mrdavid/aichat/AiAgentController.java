package com.mrdavid.aichat;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import java.util.Comparator;

public class AiAgentController {
    private static String task = "NONE";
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
            case "LOOK" -> {
                int comma = arg.indexOf(',');
                if (comma > 0) try {
                    float yaw = Float.parseFloat(arg.substring(0, comma).trim());
                    float pitch = Float.parseFloat(arg.substring(comma + 1).trim());
                    c.player.setYaw(c.player.getYaw() + yaw);
                    c.player.setPitch(Math.max(-90f, Math.min(90f, c.player.getPitch() + pitch)));
                } catch (Exception ignored) {}
            }
            case "SLOT" -> {
                try { int s = Integer.parseInt(arg) - 1; if (s >= 0 && s <= 8) c.player.getInventory().selectedSlot = s; } catch (Exception ignored) {}
            }
            case "DROP" -> c.player.dropSelectedItem(arg.equalsIgnoreCase("ALL"));
            case "CHAT" -> {
                if (!arg.isEmpty() && c.getNetworkHandler() != null) {
                    if (arg.startsWith("/")) c.getNetworkHandler().sendChatCommand(arg.substring(1));
                    else c.getNetworkHandler().sendChatMessage(arg);
                }
            }
            case "ATTACK" -> c.world.getOtherEntities(c.player, c.player.getBoundingBox().expand(4.5), e -> e instanceof LivingEntity && e.isAlive())
                    .stream().min(Comparator.comparingDouble(e -> e.squaredDistanceTo(c.player))).ifPresent(t -> {
                        lookAt(c, t.getEyePos());
                        if (c.interactionManager != null) { c.interactionManager.attackEntity(c.player, t); c.player.swingHand(Hand.MAIN_HAND); }
                    });
            case "USE" -> {
                if (c.interactionManager != null) {
                    if (c.crosshairTarget instanceof BlockHitResult b) c.interactionManager.interactBlock(c.player, Hand.MAIN_HAND, b);
                    c.interactionManager.interactItem(c.player, Hand.MAIN_HAND);
                    c.player.swingHand(Hand.MAIN_HAND);
                }
            }
            case "MINE_DOWN", "BREAK_FRONT", "WALK_FORWARD", "WALK_BACK", "WALK_LEFT", "WALK_RIGHT", "SPRINT", "SNEAK", "KILLAURA", "MINE_DIAMOND", "MINE_IRON", "MINE_GOLD", "MINE_COAL", "MINE_WOOD" -> {
                task = act;
                try { ticks = arg.isEmpty() ? 100 : Math.max(1, Math.min(600, Integer.parseInt(arg))); } catch (Exception e) { ticks = 100; }
            }
        }
    }

    public static void onTick(MinecraftClient c) {
        if (c.player == null || c.world == null || task.equals("NONE")) return;
        if (ticks-- <= 0) { task = "NONE"; stop(c); return; }

        switch (task) {
            case "WALK_FORWARD" -> c.options.forwardKey.setPressed(true);
            case "WALK_BACK" -> c.options.backKey.setPressed(true);
            case "WALK_LEFT" -> c.options.leftKey.setPressed(true);
            case "WALK_RIGHT" -> c.options.rightKey.setPressed(true);
            case "SNEAK" -> c.options.sneakKey.setPressed(true);
            case "SPRINT" -> { c.options.forwardKey.setPressed(true); c.player.setSprinting(true); if (c.player.horizontalCollision && c.player.isOnGround()) c.player.jump(); }
            case "MINE_DOWN" -> {
                BlockPos d = c.player.getBlockPos().down(); c.player.setPitch(90f);
                if (c.interactionManager != null && !c.world.getBlockState(d).isAir()) { c.interactionManager.updateBlockBreakingProgress(d, Direction.UP); c.player.swingHand(Hand.MAIN_HAND); } else task = "NONE";
            }
            case "BREAK_FRONT" -> {
                if (c.crosshairTarget instanceof BlockHitResult b && c.interactionManager != null && !c.world.getBlockState(b.getBlockPos()).isAir()) { c.interactionManager.updateBlockBreakingProgress(b.getBlockPos(), b.getSide()); c.player.swingHand(Hand.MAIN_HAND); } else task = "NONE";
            }
            case "KILLAURA" -> { if (ticks % 10 == 0) executeCommand("ATTACK"); }
            case "MINE_DIAMOND" -> mine(c, Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE);
            case "MINE_IRON" -> mine(c, Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE);
            case "MINE_GOLD" -> mine(c, Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE);
            case "MINE_COAL" -> mine(c, Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE);
            case "MINE_WOOD" -> mine(c, Blocks.OAK_LOG, Blocks.BIRCH_LOG, Blocks.SPRUCE_LOG, Blocks.DARK_OAK_LOG);
        }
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
        c.options.rightKey.setPressed(false); c.options.sneakKey.setPressed(false); c.player.setSprinting(false);
    }
}
