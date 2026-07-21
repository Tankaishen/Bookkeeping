package com.bookkeeping.app.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

data class DrawerItem(val label: String, val icon: ImageVector, val route: String)

val drawerItems = listOf(
    DrawerItem("账单", Icons.Default.Receipt, "bills"),
    DrawerItem("记一笔", Icons.Default.AddCircle, "bills/create"),
    DrawerItem("统计", Icons.Default.BarChart, "statistics"),
    DrawerItem("分类管理", Icons.Default.Category, "categories"),
    DrawerItem("账本管理", Icons.Default.MenuBook, "ledgers"),
    DrawerItem("回收站", Icons.Default.Delete, "trash"),
    DrawerItem("设置", Icons.Default.Settings, "settings")
)

@Composable
fun AppDrawer(
    currentRoute: String?,
    username: String,
    currentLedgerName: String?,
    onLedgerClick: () -> Unit,
    onNavigate: (String) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    ModalDrawerSheet(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(64.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text(text = username.take(1).uppercase(), style = MaterialTheme.typography.headlineMedium)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = username, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            // Ledger selector
            AssistChip(
                onClick = onLedgerClick,
                label = { Text(currentLedgerName ?: "选择账本") },
                trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) }
            )
        }
        HorizontalDivider()
        Spacer(modifier = Modifier.height(8.dp))
        drawerItems.forEach { item ->
            NavigationDrawerItem(
                label = { Text(item.label) },
                icon = { Icon(item.icon, contentDescription = item.label) },
                selected = currentRoute == item.route,
                onClick = { onNavigate(item.route) },
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        HorizontalDivider()
        NavigationDrawerItem(
            label = { Text("退出登录") },
            icon = { Icon(Icons.Default.Logout, contentDescription = "退出登录") },
            selected = false,
            onClick = onLogout,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}
