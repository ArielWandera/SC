package com.sentecheck.v2.domain.usecase

import com.sentecheck.v2.data.db.dao.BalanceCheckRow
import com.sentecheck.v2.data.db.entity.SimProfile
import com.sentecheck.v2.data.repository.TransactionRepository
import com.sentecheck.v2.domain.model.BalanceGap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val IN_TYPES = setOf("RECEIVED", "LOAN_RECEIVED", "SAVINGS_WITHDRAWAL")

class ConsistencyCheckUseCase(private val repository: TransactionRepository) {

    fun observe(simProfiles: List<SimProfile>): Flow<List<BalanceGap>> =
        repository.getBalanceCheckRows().map { rows -> computeGaps(rows, simProfiles) }

    private fun computeGaps(rows: List<BalanceCheckRow>, simProfiles: List<SimProfile>): List<BalanceGap> {
        val gaps = mutableListOf<BalanceGap>()
        rows.groupBy { it.simSlot }.forEach { (slot, slotRows) ->
            val label = simProfiles.find { it.slot == slot }?.label ?: "SIM ${slot + 1}"
            slotRows.zipWithNext { prev, curr ->
                val expected = if (curr.type in IN_TYPES) {
                    prev.balance + curr.amount
                } else {
                    prev.balance - curr.amount - (curr.feeAndTax ?: 0L)
                }
                val delta = curr.balance - expected
                if (delta != 0L) {
                    gaps.add(
                        BalanceGap(
                            simSlot         = slot,
                            simLabel        = label,
                            afterTimestamp  = prev.timestamp,
                            beforeTimestamp = curr.timestamp,
                            delta           = delta
                        )
                    )
                }
            }
        }
        return gaps
    }
}
