package com.sentecheck.v2.data.db

object TransactionTypes {

    val IN = listOf(
        "RECEIVED",
        "LOAN_RECEIVED",
        "SAVINGS_WITHDRAWAL"
    )

    val OUT = listOf(
        "SENT",
        "MERCHANT_PAYMENT",
        "AIRTIME",
        "DATA_BUNDLE",
        "VOICE_BUNDLE",
        "COMBO_BUNDLE",
        "WITHDRAWAL",
        "LOAN_REPAYMENT",
        "FEE",
        "SAVINGS_DEPOSIT"
    )

    // Categorisable spending — used for category breakdown and insights
    val SPENDING = listOf(
        "MERCHANT_PAYMENT",
        "SENT",
        "WITHDRAWAL",
        "AIRTIME",
        "DATA_BUNDLE",
        "VOICE_BUNDLE",
        "COMBO_BUNDLE"
    )

    val BUNDLE = listOf(
        "DATA_BUNDLE",
        "VOICE_BUNDLE",
        "COMBO_BUNDLE",
        "AIRTIME"
    )

    val ALL_VALID = IN + OUT + listOf("UNKNOWN")
}
