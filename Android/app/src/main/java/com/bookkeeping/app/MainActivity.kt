package com.bookkeeping.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.bookkeeping.app.presentation.components.AppDrawer
import com.bookkeeping.app.presentation.navigation.AppNavGraph
import com.bookkeeping.app.presentation.navigation.Routes
import com.bookkeeping.app.presentation.theme.BookkeepingTheme
import com.bookkeeping.app.util.TokenManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var tokenManager: TokenManager

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BookkeepingTheme {
                val navController = rememberNavController()
                val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
                val scope = rememberCoroutineScope()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                val isLoggedIn = tokenManager.isLoggedIn()
                val startDestination = if (isLoggedIn) Routes.BILLS else Routes.LOGIN
                val authRoutes = listOf(Routes.LOGIN, Routes.REGISTER)
                val showDrawer = currentRoute !in authRoutes

                if (showDrawer) {
                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        drawerContent = {
                            AppDrawer(
                                currentRoute = currentRoute,
                                username = "用户",
                                onNavigate = { route ->
                                    scope.launch { drawerState.close() }
                                    if (route != currentRoute) {
                                        navController.navigate(route) {
                                            popUpTo(Routes.BILLS) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
                                },
                                onLogout = {
                                    tokenManager.clearTokens()
                                    navController.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }
                                }
                            )
                        }
                    ) {
                        Scaffold(
                            topBar = {
                                TopAppBar(
                                    title = { Text(getTitle(currentRoute)) },
                                    navigationIcon = {
                                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                            Icon(Icons.Default.Menu, contentDescription = "菜单")
                                        }
                                    }
                                )
                            }
                        ) { padding ->
                            Box(modifier = Modifier.padding(padding)) {
                                AppNavGraph(navController = navController, startDestination = startDestination)
                            }
                        }
                    }
                } else {
                    AppNavGraph(navController = navController, startDestination = startDestination)
                }
            }
        }
    }

    private fun getTitle(route: String?): String = when (route) {
        Routes.BILLS -> "账单"
        Routes.BILL_CREATE -> "记一笔"
        Routes.STATISTICS -> "统计"
        Routes.CATEGORIES -> "分类管理"
        Routes.LEDGERS -> "账本管理"
        Routes.TRASH -> "回收站"
        Routes.SETTINGS -> "设置"
        else -> "记账本"
    }
}
