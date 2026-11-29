package com.unismart.service;

import com.unismart.db.Database;
import com.unismart.model.ModuleDefinition;
import com.unismart.model.ModulePermission;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** بيقرأ صلاحيات الأدوار من SQLite عشان نفس السياسة تتطبق على الشاشة والخدمة. */
public class PermissionService {
    private final Database database;

    /** بيربط خدمة الصلاحيات بقاعدة البيانات الحالية. */
    public PermissionService(Database database) {
        this.database = database;
    }

    /** بيرجع الوحدات اللي الدور مسموحله يشوفها في القائمة الجانبية. */
    public List<ModuleDefinition> visibleModules(String roleCode) throws SQLException {
        List<ModuleDefinition> modules = new ArrayList<>();
        String sql = "SELECT module_code FROM role_permissions WHERE role_code = ? AND can_view = 1";
        try (Connection connection = database.getConnection();
             PreparedStatement query = connection.prepareStatement(sql)) {
            query.setString(1, roleCode);
            try (ResultSet result = query.executeQuery()) {
                while (result.next()) {
                    ModuleDefinition module = ModuleCatalog.find(result.getString(1));
                    if (module != null) modules.add(module);
                }
            }
        }
        return modules;
    }

    /** بيجيب صلاحيات العرض والإضافة والتعديل والمسح للوحدة المطلوبة. */
    public ModulePermission permission(String roleCode, String moduleCode) throws SQLException {
        String sql = "SELECT can_view, can_add, can_edit, can_delete FROM role_permissions "
                + "WHERE role_code = ? AND module_code = ?";
        try (Connection connection = database.getConnection();
             PreparedStatement query = connection.prepareStatement(sql)) {
            query.setString(1, roleCode);
            query.setString(2, moduleCode);
            try (ResultSet result = query.executeQuery()) {
                if (!result.next()) return new ModulePermission(false, false, false, false);
                return new ModulePermission(result.getInt(1) == 1, result.getInt(2) == 1,
                        result.getInt(3) == 1, result.getInt(4) == 1);
            }
        }
    }

    /** بيوقف العملية برسالة واضحة لو المستخدم ما عندوش الصلاحية المطلوبة. */
    public void require(String roleCode, String moduleCode, String action) throws SQLException {
        ModulePermission permission = permission(roleCode, moduleCode);
        boolean allowed = switch (action) {
            case "view" -> permission.canView();
            case "add" -> permission.canAdd();
            case "edit" -> permission.canEdit();
            case "delete" -> permission.canDelete();
            default -> false;
        };
        if (!allowed) throw new IllegalArgumentException("مش مسموحلك تعمل العملية دي");
    }
}
