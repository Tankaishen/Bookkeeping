package com.bookkeeping.app.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.bookkeeping.app.presentation.auth.LoginScreen
import com.bookkeeping.app.presentation.auth.RegisterScreen
import com.bookkeeping.app.presentation.bills.BillListScreen
import com.bookkeeping.app.presentation.bills.BillDetailScreen
import com.bookkeeping.app.presentation.bills.BillFormScreen
import com.bookkeeping.app.presentation.statistics.StatisticsScreen
import com.bookkeeping.app.presentation.categories.CategoryScreen
import com.bookkeeping.app.presentation.ledgers.LedgerScreen
import com.bookkeeping.app.presentation.trash.TrashScreen
import com.bookkeeping.app.presentation.settings.SettingsScreen

@Composable
fun AppNavGraph(navController: NavHostController, startDestination: String) {
    NavHost(navController = navController, startDestination = startDestination) {
        composable(Routes.LOGIN) {
            LoginScreen(
                onLoginSuccess = { navController.navigate(Routes.BILLS) { popUpTo(Routes.LOGIN) { inclusive = true } } },
                onNavigateToRegister = { navController.navigate(Routes.REGISTER) }
            )
        }
        composable(Routes.REGISTER) {
            RegisterScreen(
                onRegisterSuccess = { navController.navigate(Routes.BILLS) { popUpTo(Routes.LOGIN) { inclusive = true } } },
                onNavigateToLogin = { navController.popBackStack() }
            )
        }
        composable(Routes.BILLS) {
            BillListScreen(
                onBillClick = { billId -> navController.navigate(Routes.billDetail(billId)) },
                onCreateBill = { navController.navigate(Routes.BILL_CREATE) }
            )
        }
        composable(Routes.BILL_CREATE) {
            BillFormScreen(billId = null, onSaved = { navController.popBackStack() }, onCancel = { navController.popBackStack() })
        }
        composable(Routes.BILL_DETAIL, arguments = listOf(navArgument("billId") { type = NavType.LongType })) { entry ->
            val billId = entry.arguments?.getLong("billId") ?: 0L
            BillDetailScreen(billId = billId, onEdit = { navController.navigate(Routes.billEdit(billId)) }, onBack = { navController.popBackStack() })
        }
        composable(Routes.BILL_EDIT, arguments = listOf(navArgument("billId") { type = NavType.LongType })) { entry ->
            val billId = entry.arguments?.getLong("billId") ?: 0L
            BillFormScreen(billId = billId, onSaved = { navController.popBackStack() }, onCancel = { navController.popBackStack() })
        }
        composable(Routes.STATISTICS) { StatisticsScreen() }
        composable(Routes.CATEGORIES) { CategoryScreen() }
        composable(Routes.LEDGERS) { LedgerScreen() }
        composable(Routes.TRASH) { TrashScreen() }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onLogout = { navController.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } } }
            )
        }
    }
}
