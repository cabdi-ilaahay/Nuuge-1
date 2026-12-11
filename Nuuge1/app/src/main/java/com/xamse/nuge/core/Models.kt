package com.xamse.nuge.core

enum class Service(val title: String) { ZAAD("Telesom ZAAD"), EDAHAB("Somtel eDahab") }

/**
 * Qaar shirkadaha marka code-ka la garaaco waxay marka hore soo bandhigaan
 * daaqad lacagta/sarifka sheegaysa oo "9 Next" ku qoran (input ma aha PIN).
 * OPTION_1: PIN-ka ayaa halkaas si toos ah loo geliyaa.
 * OPTION_2: marka hore "9" ayaa la geliyaa, kadibna PIN-ka daaqadda xigta.
 */
enum class MenuOption { OPTION_1, OPTION_2 }

/** Xaaladda hadda ee sariflaha. */
enum class NumberStatus { NEW, SUCCESSFUL, NO_FUNDS, UNWORK }

/** Natiijada hal transaction. PENDING iyo REVIEW weli lama xallin. */
enum class TxStatus { PENDING, SUCCESS, NO_FUNDS, UNWORK, DAILY_LIMIT, CANCELLED, REVIEW }
