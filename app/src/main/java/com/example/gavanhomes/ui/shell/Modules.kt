package com.example.gavanhomes.ui.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.gavanhomes.data.User

/**
 * One entry per website module (the same list as the web menu). Modules with [native] = true have a screen in
 * this app (ui/<module>/); the rest open the website page in the in-app browser.
 */
class Module(val key: String, val label: String, val glyph: String, val path: String, val native: Boolean)

/** The modules this user can see, in the website's menu order. */
fun modulesFor(user: User): List<Module> {
    val admin = user.roles.any { it.equals("superAdmin", true) || it.equals("admin", true) }
    val superAdmin = user.roles.any { it.equals("superAdmin", true) }
    return buildList {
        add(Module("dashboard", "Dashboards", "⌂", "/admin/dashboard", native = true))
        if (user.can("view projects")) add(Module("projects", "Projects", "▦", "/admin/projects", native = true))
        if (superAdmin || user.can("view users")) add(Module("users", "Users", "◎", "/admin/roles", native = true))
        if (superAdmin || user.can("view contractors")) add(Module("contractors", "Contractors", "▤", "/admin/contractors", native = true))
        if (superAdmin || user.can("view suppliers")) add(Module("suppliers", "Suppliers", "▥", "/admin/suppliers", native = true))
        if (superAdmin) add(Module("professionals", "Professionals", "✦", "/admin/professionals/dashboard", native = true))
        if (superAdmin || user.can("view cp")) add(Module("cp", "Channel partners", "◈", "/admin/cp", native = true))
        if (admin || user.can("view hr")) add(Module("hr", "HR & Admin", "✚", "/admin/hr", native = true))
        if (superAdmin || user.can("view assets") || user.can("view hr")) add(Module("assetreg", "Assets register", "▣", "/admin/assets/register", native = true))
        if (superAdmin || user.can("view departments") || user.can("view notification-templates") || user.can("account settings")) add(Module("settings", "Settings", "⚙", "/admin/departments", native = true))
        if (superAdmin || user.can("create departments") || user.can("create suppliers") || user.can("create materials") || user.can("create workers") || user.can("create assets")) add(Module("imports", "Imports", "⤒", "/admin/departments", native = true))
        if (superAdmin || user.can("view staff-loans")) add(Module("loans", "Bank loans", "▦", "/admin/loans", native = true))
        if (admin || user.can("view hod dashboard")) add(Module("hod", "HOD Sales", "↗", "/admin/hod", native = true))
        if (admin) add(Module("management", "Management", "◆", "/admin/management", native = true))
        if (superAdmin) add(Module("audit", "Audit Logs", "◈", "/admin/audit-logs", native = true))
        add(Module("account", "Account", "◉", "/admin/pages/account-settings-account", native = true))
    }
}

