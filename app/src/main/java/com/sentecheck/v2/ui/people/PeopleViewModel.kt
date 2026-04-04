package com.sentecheck.v2.ui.people

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sentecheck.v2.data.db.dao.PersonDao
import com.sentecheck.v2.data.db.entity.Person
import com.sentecheck.v2.data.repository.TransactionRepository
import com.sentecheck.v2.domain.flags.FeatureFlags
import com.sentecheck.v2.ui.common.Formatters
import com.sentecheck.v2.ui.common.PersonUiModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PeopleUiState(
    val people: List<PersonUiModel> = emptyList(),
    val showPaywall: Boolean = false,
    val showAddDialog: Boolean = false
)

class PeopleViewModel(
    private val personDao: PersonDao,
    private val repository: TransactionRepository,
    private val featureFlags: FeatureFlags
) : ViewModel() {

    private val _showPaywall = MutableStateFlow(false)
    private val _showAddDialog = MutableStateFlow(false)

    val uiState: StateFlow<PeopleUiState> =
        combine(
            personDao.getAll(),
            _showPaywall,
            _showAddDialog
        ) { people, paywall, addDialog ->
            PeopleUiState(
                people = people.map { it.toUiModel() },
                showPaywall = paywall,
                showAddDialog = addDialog
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PeopleUiState())

    fun onAddPersonClicked() {
        viewModelScope.launch {
            val count = personDao.count()
            if (!featureFlags.isPremium && count >= featureFlags.maxFreePeople) {
                _showPaywall.value = true
            } else {
                _showAddDialog.value = true
            }
        }
    }

    fun dismissPaywall() { _showPaywall.value = false }
    fun dismissAddDialog() { _showAddDialog.value = false }

    fun addPerson(name: String, phone: String?, groupName: String) {
        viewModelScope.launch {
            val normalised = phone?.let { normalizeUgandaPhone(it) }
            val person = Person(
                name = name.trim(),
                phoneNumber = normalised,
                groupName = groupName
            )
            val id = personDao.insert(person)
            if (normalised != null) {
                repository.getByPersonPaged(id) // trigger auto-link (handled in repo)
            }
            _showAddDialog.value = false
        }
    }

    fun deletePerson(id: Long) {
        viewModelScope.launch { personDao.delete(id) }
    }

    private fun Person.toUiModel(): PersonUiModel = PersonUiModel(
        id = id,
        name = name,
        phoneNumber = phoneNumber,
        groupName = groupName,
        totalSent = "",      // loaded lazily if screen expands
        totalReceived = ""
    )

    override fun onCleared() {
        super.onCleared()
        _showPaywall.value = false
        _showAddDialog.value = false
    }
}

fun normalizeUgandaPhone(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    return when {
        digits.startsWith("256") && digits.length == 12 -> "+$digits"
        digits.startsWith("0")   && digits.length == 10 -> "+256${digits.drop(1)}"
        digits.length == 9                               -> "+256$digits"
        else -> raw
    }
}
