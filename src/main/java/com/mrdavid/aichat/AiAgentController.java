package com.mrdavid.aichat;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.command.argument.EntityAnchorArgumentType;
import net.minecraft.registry.Registries;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.List;

public class AiAgentController {
    private static String currentTask = "NONE"; // NONE, MINE, WALK, JUMP
    private static List<Block> targetBlocks = new ArrayList<>();
    private static BlockPos currentTargetPos = null;
    private static int actionTicks = 0;

    public static void executeCommand(String commandTag) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) return;

        stopAll();

        switch (commandTag.toUpperCase()) {
            case "MINE_DIAMOND":
                targetBlocks = List.of(Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE);
                currentTask = "MINE";
                actionTicks = 1200; // 60 секунд работы
                break;
            case "MINE_IRON":
                targetBlocks = List.of(Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE);
                currentTask = "MINE";
                actionTicks = 1200;
                break;
            case "MINE_GOLD":
                targetBlocks = List.of(Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE, Blocks.NETHER_GOLD_ORE);
                currentTask = "MINE";
                actionTicks = 1200;
                break;
            case "MINE_COAL":
                targetBlocks = List.of(Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE);
                currentTask = "MINE";
                actionTicks = 1200;
                break;
            case "MINE_WOOD":
                targetBlocks = new ArrayList<>();
                for (Block b : Registries.BLOCK) {
                    String id = Registries.BLOCK.getId(b).getPath();
                    if (id.endsWith("_log")) {
                        targetBlocks.add(b);
                    }
                }
                currentTask = "MINE";
                actionTicks = 1200;
                break;
            case "WALK_FORWARD":
                currentTask = "WALK";
                actionTicks = 100; // 5 секунд вперед
                break;
            case "JUMP":
                if (client.player.isOnGround()) {
                    client.player.jump();
                }
                break;
            case "STOP":
            default:
                stopAll();
                break;
        }
    }

    public static void stopAll() {
        currentTask = "NONE";
        currentTargetPos = null;
        actionTicks = 0;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.options != null) {
            KeyBinding.setKeyPressed(client.options.forwardKey.getDefaultKey(), false);
            KeyBinding.setKeyPressed(client.options.jumpKey.getDefaultKey(), false);
            KeyBinding.setKeyPressed(client.options.attackKey.getDefaultKey(), false);
        }
    }

    public static void tick(MinecraftClient client) {
        if (currentTask.equals("NONE") || client.player == null || client.world == null) {
            return;
        }

        if (actionTicks <= 0) {
            stopAll();
            return;
        }
        actionTicks--;

        ClientPlayerEntity player = client.player;

        if (currentTask.equals("WALK")) {
            KeyBinding.setKeyPressed(client.options.forwardKey.getDefaultKey(), true);
            if (player.horizontalCollision && player.isOnGround()) {
                player.jump();
            }
            return;
        }

        if (currentTask.equals("MINE")) {
            // Если старый целевой блок уже сломан или не найден — ищем новый в радиусе 24 блоков
            if (currentTargetPos == null || !targetBlocks.contains(client.world.getBlockState(currentTargetPos).getBlock())) {
                currentTargetPos = findNearestTargetBlock(client, 24);
                if (currentTargetPos == null) {
                    stopAll();
                    return;
                }
            }

            Vec3d targetCenter = Vec3d.ofCenter(currentTargetPos);
            player.lookAt(EntityAnchorArgumentType.EntityAnchor.EYES, targetCenter);

            double distSq = player.getEyePos().squaredDistanceTo(targetCenter);
            if (distSq > 20.0) { // Подходим ближе, если дальше ~4.5 блоков
                KeyBinding.setKeyPressed(client.options.forwardKey.getDefaultKey(), true);
                KeyBinding.setKeyPressed(client.options.attackKey.getDefaultKey(), false);
                if (player.horizontalCollision && player.isOnGround()) {
                    player.jump();
                }
            } else {
                // Достаем до блока — останавливаемся и ломаем
                KeyBinding.setKeyPressed(client.options.forwardKey.getDefaultKey(), false);
                if (client.interactionManager != null) {
                    client.interactionManager.updateBlockBreakingProgress(currentTargetPos, Direction.UP);
                    player.swingHand(Hand.MAIN_HAND);
                }
            }
        }
    }

    private static BlockPos findNearestTargetBlock(MinecraftClient client, int radius) {
        BlockPos pPos = client.player.getBlockPos();
        BlockPos bestPos = null;
        double bestDist = Double.MAX_VALUE;

        for (int x = -radius; x <= radius; x++) {
            for (int y = -radius; y <= radius; y++) {
                for (int z = -radius; z <= radius; z++) {
                    BlockPos check = pPos.add(x, y, z);
                    Block block = client.world.getBlockState(check).getBlock();
                    if (targetBlocks.contains(block)) {
                        double d = pPos.getSquaredDistance(check);
                        if (d < bestDist) {
                            bestDist = d;
                            bestPos = check;
                        }
                    }
                }
            }
        }
        return bestPos;
    }
}
