package com.bookkeeping.app.presentation.navigation

object Routes {
    const val LOGIN = "login"
    const val REGISTER = "register"
    const val BILLS = "bills"
    const val BILL_CREATE = "bills/create"
    const val BILL_DETAIL = "bills/{billId}"
    const val BILL_EDIT = "bills/{billId}/edit"
    const val STATISTICS = "statistics"
    const val CATEGORIES = "categories"
    const val LEDGERS = "ledgers"
    const val TRASH = "trash"
    const val SETTINGS = "settings"

    fun billDetail(billId: Long) = "bills/$billId"
    fun billEdit(billId: Long) = "bills/$billId/edit"
}
