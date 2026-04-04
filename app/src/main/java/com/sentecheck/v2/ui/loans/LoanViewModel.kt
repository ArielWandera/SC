package com.sentecheck.v2.ui.loans

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sentecheck.v2.data.db.dao.LoanDao
import com.sentecheck.v2.data.db.entity.Loan
import com.sentecheck.v2.data.db.entity.LoanPayment
import com.sentecheck.v2.domain.loan.AmortisationRow
import com.sentecheck.v2.domain.loan.LoanCalculator
import com.sentecheck.v2.domain.loan.LoanSchedule
import com.sentecheck.v2.ui.common.Formatters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// ---- UI models ----

data class LoanUiModel(
    val id: Long,
    val label: String,
    val principal: String,
    val rateType: String,
    val rateLabel: String,
    val termLabel: String,
    val monthlyPayment: String,
    val totalRepayable: String,
    val totalInterest: String,
    val totalPaid: String,
    val remainingBalance: String,
    val progressFraction: Float,   // 0f–1f
    val schedule: LoanSchedule
)

data class LoanListUiState(
    val loans: List<LoanUiModel> = emptyList(),
    val showAddDialog: Boolean = false
)

// ---- Draft input (owned by the Add dialog) ----

data class LoanDraft(
    val label: String = "",
    val principalRaw: String = "",
    val ratePercent: String = "",
    val rateType: String = "REDUCING",
    val termMonths: String = ""
) {
    val isValid: Boolean
        get() = label.isNotBlank()
                && principalRaw.filter { it.isDigit() }.toLongOrNull() != null
                && (principalRaw.filter { it.isDigit() }.toLong() > 0)
                && ratePercent.toDoubleOrNull() != null
                && (ratePercent.toDouble() in 0.0..200.0)
                && termMonths.toIntOrNull() != null
                && (termMonths.toInt() in 1..600)
}

class LoanViewModel(private val dao: LoanDao) : ViewModel() {

    private val _showAddDialog = MutableStateFlow(false)

    val uiState: StateFlow<LoanListUiState> =
        combine(dao.getAllLoans(), _showAddDialog) { loans, showAdd ->
            LoanListUiState(
                loans = loans.map { buildUiModel(it) },
                showAddDialog = showAdd
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoanListUiState())

    fun onAddClicked() { _showAddDialog.value = true }
    fun dismissAddDialog() { _showAddDialog.value = false }

    fun addLoan(draft: LoanDraft) {
        if (!draft.isValid) return
        viewModelScope.launch {
            val principal = draft.principalRaw.filter { it.isDigit() }.toLong()
            val rate = draft.ratePercent.toDouble() / 100.0
            val term = draft.termMonths.toInt()
            dao.insertLoan(
                Loan(
                    label = draft.label.trim(),
                    principal = principal,
                    rate = rate,
                    rateType = draft.rateType,
                    termMonths = term,
                    startDate = System.currentTimeMillis(),
                    createdAt = System.currentTimeMillis()
                )
            )
            _showAddDialog.value = false
        }
    }

    fun deleteLoan(id: Long) {
        viewModelScope.launch { dao.deleteLoan(id) }
    }

    fun markPayment(loanId: Long, amount: Long, note: String?) {
        viewModelScope.launch {
            dao.insertPayment(
                LoanPayment(
                    loanId = loanId,
                    amountPaid = amount,
                    paymentDate = System.currentTimeMillis(),
                    note = note,
                    createdAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun getPaymentsForLoan(loanId: Long): Flow<List<LoanPayment>> =
        dao.getPaymentsForLoan(loanId)

    // -----------------------------------------------------------------------
    // Build display model from entity
    // -----------------------------------------------------------------------

    private fun buildUiModel(loan: Loan): LoanUiModel {
        val schedule = when (loan.rateType) {
            "FLAT" -> LoanCalculator.flat(loan.principal, loan.rate, loan.termMonths)
            else   -> LoanCalculator.reducing(loan.principal, loan.rate, loan.termMonths)
        }

        // totalPaid is computed lazily — show "—" until payments are loaded
        // The detail dialog/section handles live payment totals via its own flow
        val ratePercent = "%.1f%%".format(loan.rate * 100)
        val termLabel = if (loan.termMonths % 12 == 0)
            "${loan.termMonths / 12} yr${if (loan.termMonths >= 24) "s" else ""}"
        else
            "${loan.termMonths} mo"

        return LoanUiModel(
            id = loan.id,
            label = loan.label,
            principal = Formatters.formatAmount(loan.principal),
            rateType = loan.rateType.lowercase().replaceFirstChar { it.uppercase() },
            rateLabel = ratePercent,
            termLabel = termLabel,
            monthlyPayment = Formatters.formatAmount(schedule.monthlyPayment),
            totalRepayable = Formatters.formatAmount(schedule.totalRepayable),
            totalInterest = Formatters.formatAmount(schedule.totalInterest),
            totalPaid = "—",
            remainingBalance = "—",
            progressFraction = 0f,
            schedule = schedule
        )
    }
}
