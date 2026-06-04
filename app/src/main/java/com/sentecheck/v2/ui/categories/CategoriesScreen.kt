package com.sentecheck.v2.ui.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavController
import com.sentecheck.v2.data.db.dao.CategoryDao
import com.sentecheck.v2.data.db.entity.Category
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// ── ViewModel ──────────────────────────────────────────────────────────────────

class CategoriesViewModel(private val categoryDao: CategoryDao) : ViewModel() {

    val categories: StateFlow<List<Category>> = categoryDao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun addCategory(name: String, direction: String, colorHex: String) {
        viewModelScope.launch {
            categoryDao.insert(
                Category(
                    name      = name.trim(),
                    direction = direction,
                    colorHex  = colorHex,
                    isSystem  = false,
                    sortOrder = 99
                )
            )
        }
    }

    fun renameCategory(category: Category, newName: String, newColor: String) {
        viewModelScope.launch {
            categoryDao.update(category.copy(name = newName.trim(), colorHex = newColor))
        }
    }

    fun deleteCategory(id: Long) {
        viewModelScope.launch { categoryDao.deleteById(id) }
    }
}

// ── Color palette ──────────────────────────────────────────────────────────────

private val PALETTE = listOf(
    "#E53935", "#E91E63", "#9C27B0", "#673AB7",
    "#3F51B5", "#2196F3", "#03A9F4", "#00BCD4",
    "#009688", "#4CAF50", "#8BC34A", "#CDDC39",
    "#FFC107", "#FF9800", "#FF5722", "#795548",
    "#607D8B", "#9E9E9E", "#546E7A", "#0288D1"
)

private fun parseColor(hex: String): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (_: Exception) {
    Color.Gray
}

// ── Screen ─────────────────────────────────────────────────────────────────────

@Composable
fun CategoriesScreen(navController: NavController, categoryDao: CategoryDao) {
    val vm: CategoriesViewModel = viewModel(
        factory = viewModelFactory { initializer { CategoriesViewModel(categoryDao) } }
    )
    val all by vm.categories.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }
    var deleteTarget by remember { mutableStateOf<Category?>(null) }

    val tabs = listOf("Spending (OUT)", "Income (IN)")
    val dirFilter = if (selectedTab == 0) "OUT" else "IN"
    val visible = all.filter { it.direction == dirFilter || it.direction == "BOTH" }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Add category")
            }
        }
    ) { innerPadding ->

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {

            // ── Top bar ────────────────────────────────────────────────────────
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
                        text       = "Manage categories",
                        style      = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text  = "Tap edit to rename or recolour. System categories can be renamed but not deleted.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // ── Tabs ───────────────────────────────────────────────────────────
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { i, title ->
                    Tab(
                        selected = selectedTab == i,
                        onClick  = { selectedTab = i },
                        text     = { Text(title) }
                    )
                }
            }

            // ── Category list ──────────────────────────────────────────────────
            if (visible.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text  = "No ${tabs[selectedTab].lowercase()} categories yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    contentPadding      = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(visible, key = { it.id }) { category ->
                        CategoryRow(
                            category = category,
                            onEdit   = { editingCategory = category },
                            onDelete = { deleteTarget = category }
                        )
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }
    }

    // ── Add dialog ─────────────────────────────────────────────────────────────
    if (showAddDialog) {
        CategoryEditDialog(
            title       = "Add category",
            initialName = "",
            initialColor = PALETTE[0],
            directionFixed = dirFilter,
            onDismiss   = { showAddDialog = false },
            onConfirm   = { name, color ->
                vm.addCategory(name, dirFilter, color)
                showAddDialog = false
            }
        )
    }

    // ── Edit dialog ────────────────────────────────────────────────────────────
    editingCategory?.let { cat ->
        CategoryEditDialog(
            title        = "Edit category",
            initialName  = cat.name,
            initialColor = cat.colorHex,
            directionFixed = cat.direction,
            onDismiss    = { editingCategory = null },
            onConfirm    = { name, color ->
                vm.renameCategory(cat, name, color)
                editingCategory = null
            }
        )
    }

    // ── Delete confirmation ────────────────────────────────────────────────────
    deleteTarget?.let { cat ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title   = { Text("Delete \"${cat.name}\"?") },
            text    = { Text("Transactions tagged with this category will lose this tag. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = { vm.deleteCategory(cat.id); deleteTarget = null }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }
}

// ── Category row ───────────────────────────────────────────────────────────────

@Composable
private fun CategoryRow(
    category: Category,
    onEdit:   () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(parseColor(category.colorHex))
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text     = category.name,
            style    = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        if (category.isSystem) {
            Text(
                text  = "system",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(4.dp))
        }
        IconButton(onClick = onEdit, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Filled.Edit, contentDescription = "Edit", modifier = Modifier.size(18.dp))
        }
        if (!category.isSystem) {
            IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "Delete",
                    tint               = MaterialTheme.colorScheme.error,
                    modifier           = Modifier.size(18.dp)
                )
            }
        }
    }
}

// ── Edit / Add dialog ──────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryEditDialog(
    title:          String,
    initialName:    String,
    initialColor:   String,
    directionFixed: String,
    onDismiss:      () -> Unit,
    onConfirm:      (name: String, colorHex: String) -> Unit
) {
    var name     by remember { mutableStateOf(initialName) }
    var selected by remember { mutableStateOf(initialColor) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title   = { Text(title) },
        text    = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value         = name,
                    onValueChange = { name = it },
                    label         = { Text("Category name") },
                    singleLine    = true,
                    modifier      = Modifier.fillMaxWidth()
                )
                Text(
                    text  = "Colour",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(PALETTE) { hex ->
                        val isSelected = hex == selected
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(parseColor(hex))
                                .then(
                                    if (isSelected) Modifier.border(
                                        2.dp, MaterialTheme.colorScheme.onSurface, CircleShape
                                    ) else Modifier
                                )
                                .clickable { selected = hex }
                        )
                    }
                }
                Text(
                    text  = "Direction: ${if (directionFixed == "OUT") "Spending" else "Income"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick  = { if (name.isNotBlank()) onConfirm(name, selected) },
                enabled  = name.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
