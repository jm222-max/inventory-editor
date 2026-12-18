package com.inveditor.server;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;

/**
 * 服务端权限检查：
 * - 单机世界（集成服务器）：始终允许。
 * - 专用服务器：需要 OP 等级 >= 2（GAMEMASTER 权限）。
 *
 * 26.1 权限系统迁移到 PermissionSet，不再有 hasPermissions(int)：
 * 用 player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)。
 */
public final class PermissionHelper {

    private PermissionHelper() {}

    public static boolean canEdit(ServerPlayer player) {
        // level().getServer() 是在 26.1 中访问 MinecraftServer 的正确方式
        // （ServerPlayer.server 字段是 private）
        var server = player.level().getServer();
        if (server == null) return false;

        if (!server.isDedicatedServer()) {
            return true; // 单机始终允许
        }
        // 专用服务器：GAMEMASTER = OP level 2
        return player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }
}
