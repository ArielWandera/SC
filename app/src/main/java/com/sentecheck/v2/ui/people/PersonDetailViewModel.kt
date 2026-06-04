package com.sentecheck.v2.ui.people

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.sentecheck.v2.data.db.dao.CategoryDao
import com.sentecheck.v2.data.db.dao.PersonDao
import com.sentecheck.v2.data.db.dao.SimProfileDao
import com.sentecheck.v2.data.db.dao.TransactionWithName
import com.sentecheck.v2.data.db.entity.Category
import com.sentecheck.v2.data.db.entity.PersonCategory
import com.sentecheck.v2.data.db.entity.Transaction
import com.sentecheck.v2.data.repository.FilterParams
import com.sentecheck.v2.data.repository.SortOrder
import com.sentecheck.v2.data.repository.TransactionRepository
import com.sentecheck.v2.ui.common.Formatters
import com.sentecheck.v2.ui.common.TransactionUiModel
import com.sentecheck.v2.ui.transactions.toUiModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PersonDetailUiState(
    val isLoading: Boolean = true,
    val name: String = "",
    val phone: String? = null,
    val groupName: String = "",
    val isSelf: Boolean = false,
    val totalSentFormatted: String = "",
    val totalReceivedFormatted: String = "",
    val assignedCategories: List<Category> = emptyList(),
    val allCategories: List<Category> = emptyList(),
    val showCategoryPicker: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class PersonDetailViewModel(
    val personId: Long,
    private val personDao: PersonDao,
    private val repository: TransactionRepository,
    private val simProfileDao: SimProfileDao,
    private val categoryDao: CategoryDao
) : ViewModel() {

    private val _baseState = MutableStateFlow(PersonDetailUiState())
    private val _showCategoryPicker = MutableStateFlow(false)

    val uiState: StateFlow<PersonDetailUiState> = combine(
        _baseState,
        categoryDao.getCategoriesForPerson(personId),
        categoryDao.getAll(),
        _showCategoryPicker
    ) { base, assigned, all, showPicker ->
        base.copy(
            assignedCategories  = assigned,
            allCategories       = all,
            showCategoryPicker  = showPicker
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PersonDetailUiState())

    val simLabels: StateFlow<Map<Int, String>> = simProfileDao.getAll()
        .map { profiles -> profiles.associate { it.slot to it.label } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    // Filter state
    val direction   = MutableStateFlow<String?>(null)
    val simSlot     = MutableStateFlow<Int?>(null)
    val amountQuery = MutableStateFlow("")

    private data class PersonFilter(
        val labels: Map<Int, String>,
        val direction: String?,
        val simSlot: Int?,
        val amountText: String
    )

    val transactions: Flow<PagingData<TransactionUiModel>> =
        combine(
            simLabels,
            direction,
            simSlot,
            amountQuery.debounce(300).distinctUntilChanged()
        ) { labels, dir, slot, amt -> PersonFilter(labels, dir, slot, amt) }
        .flatMapLatest { f ->
            val params = FilterParams(
                personId    = personId,
                direction   = f.direction,
                simSlot     = f.simSlot,
                amountExact = f.amountText.trim().toLongOrNull(),
                sortOrder   = SortOrder.NEWEST
            )
            repository.getFilteredPaged(params)
                .map { pagingData -> pagingData.map { it.toUiModel(f.labels) } }
        }
        .cachedIn(viewModelScope)

    // Only populated for the "Me" person — SENT legs of each SIM transfer pair.
    val internalTransfers: Flow<List<TransactionUiModel>> =
        simLabels.flatMapLatest { labels ->
            repository.getInternalTransfersByPerson(personId)
                .map { list ->
                    list.filter { it.type == "SENT" || it.type == "INTERNAL_TRANSFER" }
                        .map { TransactionWithName(it, null, null, null).toUiModel(labels) }
                }
        }

    init {
        load()
    }

    private fun load() {
        viewModelScope.launch {
            coroutineScope {
                val personD   = async { personDao.getById(personId) }
                val sentD     = async { repository.sumSentToPerson(personId) }
                val receivedD = async { repository.sumReceivedFromPerson(personId) }
                val person = personD.await() ?: return@coroutineScope
                _baseState.value = PersonDetailUiState(
                    isLoading              = false,
                    name                   = person.name,
                    phone                  = person.phoneNumber,
                    groupName              = person.groupName,
                    isSelf                 = person.groupName == "SELF",
                    totalSentFormatted     = Formatters.formatAmount(sentD.await()),
                    totalReceivedFormatted = Formatters.formatAmount(receivedD.await())
                )
            }
        }
    }

    fun openCategoryPicker() { _showCategoryPicker.value = true }
    fun closeCategoryPicker() { _showCategoryPicker.value = false }

    fun addCategory(categoryId: Long) {
        viewModelScope.launch {
            categoryDao.addCategoryToPerson(PersonCategory(personId, categoryId))
            _showCategoryPicker.value = false
        }
    }

    fun removeCategory(categoryId: Long) {
        viewModelScope.launch {
            categoryDao.removeCategoryFromPerson(personId, categoryId)
        }
    }

    override fun onCleared() {
        super.onCleared()
        _baseState.value = PersonDetailUiState()
    }
}
