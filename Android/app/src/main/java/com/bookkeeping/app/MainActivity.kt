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
import com.bookkeeping.app.presentation.components.LedgerPickerSheet
import com.bookkeeping.app.presentation.navigation.AppNavGraph
import com.bookkeeping.app.presentation.navigation.Routes
import com.bookkeeping.app.presentation.theme.BookkeepingTheme
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.usecase.ledger.GetLedgersUseCase
import com.bookkeeping.app.domain.repository.AuthRepository
import com.bookkeeping.app.util.AuthEventManager
import com.bookkeeping.app.util.LedgerManager
import com.bookkeeping.app.util.TokenManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var tokenManager: TokenManager
    @Inject lateinit var ledgerManager: LedgerManager
    @Inject lateinit var getLedgersUseCase: GetLedgersUseCase
    @Inject lateinit var authRepository: AuthRepository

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

                val ledgerName by ledgerManager.currentLedgerName.collectAsState()
                var showLedgerPicker by remember { mutableStateOf(false) }
                val ledgers by ledgerManager.cachedLedgers.collectAsState()
                val currentLedgerId by ledgerManager.currentLedgerId.collectAsState()

                val startDestination = if (tokenManager.isLoggedIn()) Routes.BILLS else Routes.LOGIN

                var username by remember { mutableStateOf("用户") }
                LaunchedEffect(tokenManager.isLoggedIn()) {
                    if (tokenManager.isLoggedIn()) {
                        when (val result = authRepository.getCurrentUser()) {
                            is Result.Success -> username = result.data.username
                            else -> {}
                        }
                    }
                }

                // The drawer is only available on the main tab screens, never on
                // login/register or on detail/form screens pushed on top of them.
                val mainRoutes = listOf(
                    Routes.BILLS,
                    Routes.STATISTICS,
                    Routes.CATEGORIES,
                    Routes.LEDGERS,
                    Routes.TRASH,
                    Routes.SETTINGS
                )
                val showDrawer = currentRoute in mainRoutes

                // Forced logout (e.g. refresh token rejected by the server).
                LaunchedEffect(Unit) {
                    AuthEventManager.logoutEvents.collect {
                        ledgerManager.clear()
                        tokenManager.clearTokens()
                        navController.navigate(Routes.LOGIN) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                }

                // Initialize ledger state on startup when logged in.
                LaunchedEffect(tokenManager.isLoggedIn()) {
                    if (tokenManager.isLoggedIn()) {
                        when (val result = getLedgersUseCase()) {
                            is Result.Success -> {
                                ledgerManager.updateLedgerCache(result.data)
                                val remembered = ledgerManager.currentLedgerId.value
                                val target = result.data.find { it.id == remembered } ?: result.data.firstOrNull()
                                if (target != null) ledgerManager.setCurrentLedger(target.id, target.name)
                            }
                            else -> {}
                        }
                    }
                }

                // A single ModalNavigationDrawer + Scaffold + NavHost is always mounted.
                // Only the drawer chrome is toggled via gesturesEnabled/drawerContent so the
                // NavHost (and its NavController association) is never disposed/recreated.
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    gesturesEnabled = showDrawer,
                    drawerContent = {
                        if (showDrawer) {
                            AppDrawer(
                                currentRoute = currentRoute,
                                username = username,
                                currentLedgerName = ledgerName,
                                onLedgerClick = {
                                    showLedgerPicker = true
                                    scope.launch { drawerState.close() }
                                },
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
                                    scope.launch {
                                        ledgerManager.clear()
                                        tokenManager.clearTokens()
                                        navController.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }
                                    }
                                }
                            )
                        }
                    }
                ) {
                    Scaffold(
                        topBar = {
                            if (showDrawer) {
                                TopAppBar(
                                    title = { Text(getTitle(currentRoute)) },
                                    navigationIcon = {
                                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                            Icon(Icons.Default.Menu, contentDescription = "菜单")
                                        }
                                    }
                                )
                            }
                        }
                    ) { padding ->
                        Box(modifier = Modifier.padding(padding)) {
                            AppNavGraph(navController = navController, startDestination = startDestination)
                        }
                    }
                }

                if (showLedgerPicker) {
                    LedgerPickerSheet(
                        ledgers = ledgers,
                        currentLedgerId = currentLedgerId,
                        onSelect = { ledger ->
                            scope.launch { ledgerManager.setCurrentLedger(ledger.id, ledger.name) }
                            showLedgerPicker = false
                        },
                        onManage = {
                            showLedgerPicker = false
                            navController.navigate(Routes.LEDGERS) {
                                popUpTo(Routes.BILLS) { saveState = true }
                                launchSingleTop = true
                            }
                        },
                        onDismiss = { showLedgerPicker = false }
                    )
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
