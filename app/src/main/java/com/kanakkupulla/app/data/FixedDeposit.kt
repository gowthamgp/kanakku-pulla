package com.kanakkupulla.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "fixed_deposits")
data class FixedDeposit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val bankName: String,
    val branchName: String = "",
    val referenceNumber: String = "",
    val principalAmount: Double,
    val annualRate: Double,
    val openingDate: String,
    val maturityDate: String,
    val maturityAmount: Double? = null,
    val payoutFrequency: String,
    val form121Status: String = "Pending",
    val notes: String = "",
    val status: String = "Active"
) {
    // Monthly equivalent is an estimate; the bank's actual payout may differ.
    val estimatedMonthlyInterest: Double
        get() = principalAmount * annualRate / 1200.0
}
