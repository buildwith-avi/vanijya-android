package com.example.core.model

import androidx.compose.runtime.compositionLocalOf
import com.example.core.database.RolePermissionEntity

/**
 * Resolved per-module and cross-cutting permission flags for the currently signed-in local user.
 * Supports built-in roles (OWNER, MANAGER, SALESPERSON, ACCOUNTANT, VIEWER) as well as any custom
 * role name configured in `role_permission`.
 */
data class EffectiveRolePermissions(
    val roleName: String,
    val userName: String,
    val isOwner: Boolean,
    val modules: Map<AppModule, ModulePermission>
) {
    fun canView(module: AppModule): Boolean {
        if (isOwner) return true
        return modules[module]?.canView ?: false
    }

    fun canCreate(module: AppModule): Boolean {
        if (isOwner) return true
        return modules[module]?.canCreate ?: false
    }

    fun canEdit(module: AppModule): Boolean {
        if (isOwner) return true
        return modules[module]?.canEdit ?: false
    }

    fun canDelete(module: AppModule): Boolean {
        if (isOwner) return true
        return modules[module]?.canDelete ?: false
    }

    fun canExport(module: AppModule): Boolean {
        if (isOwner) return true
        return modules[module]?.canExport ?: false
    }

    /**
     * Purchase prices, landed cost, cost valuation, and bill/item profit margins are hidden from
     * Salespeople (and any custom role without PURCHASES view permission).
     */
    val canViewPurchasePriceAndProfit: Boolean
        get() {
            if (isOwner) return true
            if (roleName.equals(AppRole.SALESPERSON.name, ignoreCase = true)) return false
            return canView(AppModule.PURCHASES)
        }

    /**
     * Payroll access is controlled strictly by the STAFF_PAYROLL permission row (no extra PIN prompt
     * inside Staff screens unless the Owner restricts the role).
     */
    val canViewPayroll: Boolean
        get() = isOwner || canView(AppModule.STAFF_PAYROLL)

    val canEditPayroll: Boolean
        get() = isOwner || canEdit(AppModule.STAFF_PAYROLL) || canCreate(AppModule.STAFF_PAYROLL)

    val canAccessSettings: Boolean
        get() = isOwner || canEdit(AppModule.SETTINGS)

    val canAccessBackup: Boolean
        get() = isOwner || canView(AppModule.BACKUP)

    val displayRoleLabel: String
        get() = AppRole.entries.firstOrNull { it.name.equals(roleName, ignoreCase = true) }?.displayName
            ?: roleName.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }

    companion object {
        val FullOwner = RolePermissionEvaluator.evaluate(
            activeRoleName = AppRole.OWNER.name,
            activeUserName = "Owner",
            persistedPermissions = emptyList()
        )
    }
}

object RolePermissionEvaluator {

    fun evaluate(
        activeRoleName: String,
        activeUserName: String,
        persistedPermissions: List<RolePermissionEntity>
    ): EffectiveRolePermissions {
        val normalizedRole = activeRoleName.trim().ifBlank { AppRole.OWNER.name }
        val isOwner = normalizedRole.equals(AppRole.OWNER.name, ignoreCase = true)
        val builtInRole = AppRole.entries.firstOrNull { it.name.equals(normalizedRole, ignoreCase = true) }

        val defaultsByModule: Map<AppModule, ModulePermission> = if (builtInRole != null) {
            RolePermissionDefaults.defaultPermissionsForRole(builtInRole).associateBy { it.module }
        } else {
            // Custom roles default to read-only safe posture until Owner grants module permissions
            AppModule.entries.associateWith { mod ->
                ModulePermission(
                    role = AppRole.VIEWER,
                    module = mod,
                    canView = false,
                    canCreate = false,
                    canEdit = false,
                    canDelete = false,
                    canExport = false
                )
            }
        }

        val matchingRows = persistedPermissions.filter {
            !it.isDeleted && it.role.equals(normalizedRole, ignoreCase = true)
        }.associateBy { it.module.uppercase() }

        val resolved = AppModule.entries.associateWith { mod ->
            if (isOwner) {
                ModulePermission(
                    role = AppRole.OWNER,
                    module = mod,
                    canView = true,
                    canCreate = true,
                    canEdit = true,
                    canDelete = true,
                    canExport = true
                )
            } else {
                val row = matchingRows[mod.name]
                if (row != null) {
                    ModulePermission(
                        role = builtInRole ?: AppRole.VIEWER,
                        module = mod,
                        canView = row.canView,
                        canCreate = row.canCreate && row.canView,
                        canEdit = row.canEdit && row.canView,
                        canDelete = row.canDelete && row.canView,
                        canExport = row.canExport && row.canView
                    )
                } else {
                    defaultsByModule[mod] ?: ModulePermission(
                        role = AppRole.VIEWER,
                        module = mod,
                        canView = false,
                        canCreate = false,
                        canEdit = false,
                        canDelete = false,
                        canExport = false
                    )
                }
            }
        }

        return EffectiveRolePermissions(
            roleName = normalizedRole,
            userName = activeUserName.ifBlank { "Owner" },
            isOwner = isOwner,
            modules = resolved
        )
    }
}

val LocalRolePermissions = compositionLocalOf<EffectiveRolePermissions> {
    EffectiveRolePermissions.FullOwner
}
