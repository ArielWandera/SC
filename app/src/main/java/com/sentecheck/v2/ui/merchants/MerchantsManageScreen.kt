package com.sentecheck.v2.ui.merchants

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavController
import com.sentecheck.v2.data.db.dao.CategoryDao
import com.sentecheck.v2.data.db.dao.MerchantDao
import com.sentecheck.v2.data.db.entity.Merchant
import com.sentecheck.v2.ui.theme.categoryColor
import com.sentecheck.v2.ui.theme.categoryLabel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MerchantsManageViewModel(
    private val merchantDao: MerchantDao,
    private val categoryDao: CategoryDao
) : ViewModel() {

    val merchants: StateFlow<List<Merchant>> = merchantDao.getAll()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    fun updateCategory(merchantId: Long, newCategory: String) {
        viewModelScope.launch {
            val m = merchantDao.getById(merchantId) ?: return@launch
            val oldCatId = categoryDao.findIdByUpperName(m.category)
            merchantDao.update(m.copy(category = newCategory, confirmed = true))
            val newCatId = categoryDao.findIdByUpperName(newCategory) ?: return@launch
            // Only remove the old auto-seeded category, leaving manual overrides untouched
            if (oldCatId != null) {
                categoryDao.removeSpecificCategoryForMerchantTransactions(merchantId, oldCatId)
            }
            // Seed new category only for transactions that now have no category
            categoryDao.setCategoryForUncategorizedMerchantTransactions(merchantId, newCatId)
        }
    }
}

private val CATEGORY_OPTIONS = listOf(
    "BETTING", "FOOD", "TRANSPORT", "UTILITIES",
    "SHOPPING", "ENTERTAINMENT", "BUSINESS", "OTHER"
)

@Composable
fun MerchantsManageScreen(navController: NavController, merchantDao: MerchantDao, categoryDao: CategoryDao) {
    val vm: MerchantsManageViewModel = viewModel(
        factory = viewModelFactory { initializer { MerchantsManageViewModel(merchantDao, categoryDao) } }
    )
    val merchants by vm.merchants.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<Merchant?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {

        // ── Top bar ────────────────────────────────────────────────────────────
        Row(
            modifier          = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { navController.popBackStack() }) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
            }
            Column {
                Text(
                    text       = "Merchant categories",
                    style      = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text  = "Tap a merchant to change its category",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (merchants.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("No merchants yet.", style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text("They appear here as transactions arrive.", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(
                contentPadding      = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(merchants, key = { it.id }) { merchant ->
                    MerchantCategoryRow(merchant = merchant, onClick = { editing = merchant })
                }
            }
        }
    }

    editing?.let { merchant ->
        CategoryPickerDialog(
            merchant  = merchant,
            onDismiss = { editing = null },
            onConfirm = { newCategory -> vm.updateCategory(merchant.id, newCategory); editing = null }
        )
    }
}

@Composable
private fun MerchantCategoryRow(merchant: Merchant, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = merchant.displayName, style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium, maxLines = 1)
            Text(text = merchant.rawSender, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        CategoryPill(merchant.category)
    }
}

@Composable
fun CategoryPill(category: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(categoryColor(category).copy(alpha = 0.18f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text       = categoryLabel(category),
            style      = MaterialTheme.typography.labelSmall,
            color      = categoryColor(category),
            fontWeight = FontWeight.SemiBold
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryPickerDialog(
    merchant:  Merchant,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var selected by remember { mutableStateOf(merchant.category) }
    var expanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title   = { Text("Change category") },
        text    = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(text = merchant.displayName, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = !expanded }
                ) {
                    OutlinedTextField(
                        value         = categoryLabel(selected),
                        onValueChange = {},
                        readOnly      = true,
                        label         = { Text("Category") },
                        trailingIcon  = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                        modifier      = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false }
                    ) {
                        CATEGORY_OPTIONS.forEach { cat ->
                            DropdownMenuItem(
                                text    = { Text(categoryLabel(cat)) },
                                onClick = { selected = cat; expanded = false }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(selected) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
