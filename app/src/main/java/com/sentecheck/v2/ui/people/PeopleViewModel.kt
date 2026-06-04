package com.sentecheck.v2.ui.people

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sentecheck.v2.data.db.dao.PersonDao
import com.sentecheck.v2.data.db.entity.Person
import com.sentecheck.v2.data.parser.SmsParser
import com.sentecheck.v2.data.repository.TransactionRepository
import com.sentecheck.v2.domain.flags.FeatureFlags
import com.sentecheck.v2.ui.common.PersonUiModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PeopleUiState(
    val people: List<PersonUiModel> = emptyList(),
    val searchQuery: String = "",
    val direction: String? = null,    // "IN" = received from, "OUT" = sent to, null = all
    val showPaywall: Boolean = false,
    val showAddDialog: Boolean = false
) {
    val activeFilterCount: Int get() = listOfNotNull(direction).size
}

class PeopleViewModel(
    private val personDao: PersonDao,
    private val repository: TransactionRepository,
    private val featureFlags: FeatureFlags
) : ViewModel() {

    private val _searchQuery   = MutableStateFlow("")
    private val _direction     = MutableStateFlow<String?>(null)
    private val _showPaywall   = MutableStateFlow(false)
    private val _showAddDialog = MutableStateFlow(false)

    val uiState: StateFlow<PeopleUiState> =
        combine(
            personDao.getAll(),
            _searchQuery,
            _direction,
            _showPaywall,
            _showAddDialog
        ) { values ->
            val people  = @Suppress("UNCHECKED_CAST") (values[0] as List<Person>)
            val query   = values[1] as String
            val dir     = values[2] as String?
            val paywall = values[3] as Boolean
            val addDlg  = values[4] as Boolean

            val filtered = people
                .filter { p -> query.isBlank() || p.name.contains(query, ignoreCase = true) }
                .map { it.toUiModel() }
                .sortedWith(compareByDescending { it.groupName == "SELF" })

            PeopleUiState(
                people        = filtered,
                searchQuery   = query,
                direction     = dir,
                showPaywall   = paywall,
                showAddDialog = addDlg
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PeopleUiState())

    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun clearSearch() { _searchQuery.value = "" }
    fun setDirection(dir: String?) { _direction.value = dir }
    fun clearFilters() { _direction.value = null }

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
            val normalised = phone?.let { SmsParser.normalizeUgandaPhone(it) }
            val person = Person(
                name = name.trim(),
                phoneNumber = normalised,
                groupName = groupName,
                confirmed = true
            )
            val id = personDao.insert(person)
            if (normalised != null) {
                repository.retroLinkTransactions(id, normalised)
            }
            _showAddDialog.value = false
        }
    }

    fun deletePerson(id: Long) {
        viewModelScope.launch { personDao.delete(id) }
    }

    private fun Person.toUiModel(): PersonUiModel = PersonUiModel(
        id            = id,
        name          = name,
        phoneNumber   = phoneNumber,
        groupName     = groupName,
        totalSent     = "",
        totalReceived = ""
    )

    override fun onCleared() {
        super.onCleared()
        _showPaywall.value   = false
        _showAddDialog.value = false
    }
}
