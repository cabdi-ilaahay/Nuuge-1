package com.xamse.nuge.core

enum class Service(val title: String) { ZAAD("Telesom ZAAD"), EDAHAB("Somtel eDahab") }

enum class MenuOption { OPTION_1, OPTION_2 }

enum class NumberStatus { NEW, SUCCESSFUL, NO_FUNDS, UNWORK }

enum class TxStatus { PENDING, SUCCESS, NO_FUNDS, UNWORK, DAILY_LIMIT, CANCELLED, REVIEW, BLOCKED, RETRY }
