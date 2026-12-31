package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.EmployeeRecord
import com.example.data.model.InvestmentProduct
import com.example.data.model.LedgerCategory
import com.example.data.model.PointOfSale
import com.example.data.model.TransactionType
import com.example.ui.components.AddCategoryDialog
import com.example.ui.components.AddInvestmentProductDialog
import com.example.ui.components.AddPointOfSaleDialog
import com.example.ui.components.KeyboardDismissOnBackHandler
import com.example.ui.components.translateUnitToSpanish
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.LedgerViewModel

@Composable
fun PointsOfSaleManagementScreen(
    pointsOfSale: List<PointOfSale>,
    onAddPointOfSale: (name: String, sellingPrice: Double, isActive: Boolean, lunchPieces: Long) -> Unit,
    onUpdatePointOfSale: (PointOfSale) -> Unit,
    onDeletePointOfSale: (String) -> Unit,
    onCloseScreen: () -> Unit,
    modifier: Modifier = Modifier,
    employees: List<EmployeeRecord> = emptyList()
) {
    BackHandler { onCloseScreen() }
    KeyboardDismissOnBackHandler()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingPos by remember { mutableStateOf<PointOfSale?>(null) }
    var deletingPos by remember { mutableStateOf<PointOfSale?>(null) }

    val filteredPos = remember(pointsOfSale, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) {
            pointsOfSale
        } else {
            pointsOfSale.filter { it.name.lowercase().contains(q) }
        }
    }

    val activeCount = remember(pointsOfSale) { pointsOfSale.count { it.isActive } }
    val inactiveCount = remember(pointsOfSale) { pointsOfSale.size - activeCount }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("points_of_sale_management_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "pos_header_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Storefront,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Puntos de Venta",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "$activeCount activos • $inactiveCount inactivos",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Button(
                            onClick = { showCreateDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("add_pos_management_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Nuevo Punto", fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Buscar punto de venta...") },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = "Buscar")
                        },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Limpiar")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pos_management_search_input")
                    )
                }
            }
        }

        if (filteredPos.isEmpty()) {
            item(key = "pos_empty_state") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Storefront,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (searchQuery.isNotBlank()) {
                                "No se encontraron puntos de venta para \"$searchQuery\""
                            } else {
                                "Sin puntos de venta registrados"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        } else {
            items(filteredPos, key = { it.id }) { pos ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pos_management_item_${pos.id}")
                        .clickable { editingPos = pos },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (pos.isActive) {
                            MaterialTheme.colorScheme.surface
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        }
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (pos.isActive) MaterialTheme.colorScheme.outlineVariant
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    if (pos.isActive) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Storefront,
                                contentDescription = null,
                                tint = if (pos.isActive) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = pos.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (pos.isActive) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    }
                                ) {
                                    Text(
                                        text = if (pos.isActive) "Activo" else "Inactivo",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (pos.isActive) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = buildString {
                                    append("Precio: $${LedgerViewModel.formatAmount(pos.sellingPrice)} / gordita")
                                    if (pos.lunchPieces > 0L) {
                                        append(" • Almuerzo: ${pos.lunchPieces} pz")
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            val linkedManager = remember(pos.name, employees) {
                                EmployeeRecord.findManagerForPointOfSale(pos.name, employees)
                            }
                            if (linkedManager != null) {
                                val waNum = linkedManager.resolvedWhatsAppPhone()
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    if (waNum.isNotBlank()) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_whatsapp),
                                            contentDescription = "WhatsApp del encargado",
                                            tint = Color.Unspecified,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                    Text(
                                        text = if (waNum.isNotBlank()) {
                                            "Encargado: ${linkedManager.name} • $waNum"
                                        } else {
                                            "Encargado: ${linkedManager.name} • Sin WhatsApp"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (waNum.isNotBlank()) {
                                            if (isDarkThemeActive) Color(0xFF4ADE80) else Color(0xFF15803D)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else if (employees.isNotEmpty()) {
                                Text(
                                    text = "Sin encargado asignado (asígnalo en Empleados)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Switch(
                            checked = pos.isActive,
                            onCheckedChange = { checked ->
                                onUpdatePointOfSale(pos.copy(isActive = checked))
                            },
                            modifier = Modifier.testTag("pos_status_switch_${pos.id}")
                        )

                        IconButton(
                            onClick = { editingPos = pos },
                            modifier = Modifier.testTag("pos_edit_button_${pos.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Editar punto de venta",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        IconButton(
                            onClick = { deletingPos = pos },
                            modifier = Modifier.testTag("pos_delete_button_${pos.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Eliminar punto de venta",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AddPointOfSaleDialog(
            initialPos = null,
            onDismiss = { showCreateDialog = false },
            onConfirmFull = { name, price, isActive, lunchPieces ->
                onAddPointOfSale(name, price, isActive, lunchPieces)
            }
        )
    }

    if (editingPos != null) {
        val targetPos = editingPos!!
        AddPointOfSaleDialog(
            initialPos = targetPos,
            onDismiss = { editingPos = null },
            onConfirmFull = { name, price, isActive, lunchPieces ->
                onUpdatePointOfSale(
                    targetPos.copy(
                        name = name,
                        sellingPrice = price,
                        lunchPieces = lunchPieces,
                        isActive = isActive
                    )
                )
            },
            onDelete = { posId ->
                onDeletePointOfSale(posId)
            }
        )
    }

    if (deletingPos != null) {
        val targetPos = deletingPos!!
        AlertDialog(
            onDismissRequest = { deletingPos = null },
            title = { Text("Eliminar Punto de Venta") },
            text = {
                Text("¿Deseas eliminar el punto de venta \"${targetPos.name}\"? El cambio se aplicará al instante.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePointOfSale(targetPos.id)
                        deletingPos = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingPos = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
fun CategoriesProductsManagementScreen(
    customCategories: List<LedgerCategory>,
    investmentProducts: List<InvestmentProduct>,
    onAddCategory: (name: String) -> Unit,
    onUpdateCategory: (LedgerCategory, oldName: String) -> Unit,
    onDeleteCategory: (LedgerCategory) -> Unit,
    onAddProduct: (name: String, unit: String, pricePerUnit: Double, category: String) -> Unit,
    onUpdateProduct: (InvestmentProduct) -> Unit,
    onDeleteProduct: (String) -> Unit,
    onCloseScreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategoryName by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler {
        if (selectedCategoryName != null) {
            selectedCategoryName = null
        } else {
            onCloseScreen()
        }
    }
    KeyboardDismissOnBackHandler()

    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<LedgerCategory?>(null) }
    var deletingCategory by remember { mutableStateOf<LedgerCategory?>(null) }

    var showAddProductDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<InvestmentProduct?>(null) }
    var deletingProduct by remember { mutableStateOf<InvestmentProduct?>(null) }

    val defaultCategoryNames = remember { listOf("Inversión", "Alimentos", "Transporte", "Vehículo") }
    val expenseUserCategories = remember(customCategories) {
        customCategories.filter { it.type == TransactionType.EXPENSE.name }
    }

    val allCategoryNames = remember(expenseUserCategories, investmentProducts) {
        val fromUser = expenseUserCategories.map { it.name.trim() }
        val fromProducts = investmentProducts.map { it.category.trim().ifBlank { "Inversión" } }
        (defaultCategoryNames + fromUser + fromProducts)
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
    }

    AnimatedContent(
        targetState = selectedCategoryName,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "categories_products_drilldown"
    ) { activeCategory ->
        if (activeCategory == null) {
            // Master View: Expense Categories List
            LazyColumn(
                modifier = modifier
                    .fillMaxSize()
                    .testTag("categories_products_management_screen"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "categories_header_card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Category,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Text(
                                        text = "Categorías y Productos",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Button(
                                    onClick = { showAddCategoryDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("add_category_management_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Categoría", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                items(allCategoryNames, key = { it.lowercase() }) { catName ->
                    val userCategoryObj = expenseUserCategories.firstOrNull {
                        it.name.trim().equals(catName, ignoreCase = true)
                    }
                    val productsInCat = investmentProducts.filter {
                        it.category.trim().ifBlank { "Inversión" }.equals(catName, ignoreCase = true)
                    }
                    val isDefaultCategory = defaultCategoryNames.any { it.equals(catName, ignoreCase = true) }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("category_management_card_$catName")
                            .clickable { selectedCategoryName = catName },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Category,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = catName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                    ) {
                                        Text(
                                            text = "${productsInCat.size} ${if (productsInCat.size == 1) "producto" else "productos"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (productsInCat.isNotEmpty()) {
                                    Text(
                                        text = productsInCat.joinToString(", ") { it.name },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (userCategoryObj != null) {
                                IconButton(
                                    onClick = { editingCategory = userCategoryObj },
                                    modifier = Modifier.testTag("category_edit_button_${userCategoryObj.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Editar categoría",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                if (!isDefaultCategory) {
                                    IconButton(
                                        onClick = { deletingCategory = userCategoryObj },
                                        modifier = Modifier.testTag("category_delete_button_${userCategoryObj.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Eliminar categoría",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Ver productos de $catName",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            // Detail View: Products belonging to `activeCategory`
            val productsInCategory = remember(investmentProducts, activeCategory) {
                investmentProducts.filter {
                    it.category.trim().ifBlank { "Inversión" }.equals(activeCategory, ignoreCase = true)
                }
            }

            LazyColumn(
                modifier = modifier
                    .fillMaxSize()
                    .testTag("category_products_detail_screen"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "category_detail_header") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    IconButton(
                                        onClick = { selectedCategoryName = null },
                                        modifier = Modifier.testTag("back_to_categories_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "Volver a categorías"
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = activeCategory,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${productsInCategory.size} ${if (productsInCategory.size == 1) "producto registrado" else "productos registrados"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Button(
                                    onClick = { showAddProductDialog = true },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("add_product_in_category_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Nuevo Producto", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                if (productsInCategory.isEmpty()) {
                    item(key = "empty_products_in_category") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Inventory2,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(36.dp)
                                )
                                Text(
                                    text = "No hay productos en $activeCategory",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Presiona \"Nuevo Producto\" para agregar artículos con su unidad de medida y precio.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(productsInCategory, key = { it.id }) { product ->
                        val isFreeSale = product.isFreeSale
                        val unitLabel = if (isFreeSale) {
                            "Venta libre"
                        } else {
                            translateUnitToSpanish(product.unit, 1.0)
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("product_management_card_${product.id}")
                                .clickable { editingProduct = product },
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Inventory2,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = product.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (isFreeSale) {
                                                MaterialTheme.colorScheme.tertiaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            }
                                        ) {
                                            Text(
                                                text = unitLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isFreeSale) {
                                                    MaterialTheme.colorScheme.onTertiaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                },
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = if (isFreeSale) {
                                            "Categoría: ${product.category} • Solo monto pagado al registrar gasto"
                                        } else {
                                            "Categoría: ${product.category} • $${LedgerViewModel.formatAmount(product.pricePerUnit)} por $unitLabel"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                IconButton(
                                    onClick = { editingProduct = product },
                                    modifier = Modifier.testTag("product_edit_button_${product.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Editar producto",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                IconButton(
                                    onClick = { deletingProduct = product },
                                    modifier = Modifier.testTag("product_delete_button_${product.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Eliminar producto",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddCategoryDialog) {
        AddCategoryDialog(
            transactionType = TransactionType.EXPENSE,
            initialCategory = null,
            onDismiss = { showAddCategoryDialog = false },
            onConfirm = { name ->
                onAddCategory(name)
            }
        )
    }

    if (editingCategory != null) {
        val targetCat = editingCategory!!
        AddCategoryDialog(
            transactionType = TransactionType.EXPENSE,
            initialCategory = targetCat,
            onDismiss = { editingCategory = null },
            onConfirm = { newName ->
                onUpdateCategory(targetCat.copy(name = newName), targetCat.name)
            },
            onDelete = {
                onDeleteCategory(targetCat)
            }
        )
    }

    if (deletingCategory != null) {
        val targetCat = deletingCategory!!
        AlertDialog(
            onDismissRequest = { deletingCategory = null },
            title = { Text("Eliminar Categoría") },
            text = {
                Text("¿Deseas eliminar la categoría \"${targetCat.name}\"?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCategory(targetCat)
                        deletingCategory = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingCategory = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showAddProductDialog) {
        AddInvestmentProductDialog(
            initialProduct = null,
            initialCategory = selectedCategoryName ?: "Inversión",
            availableCategories = allCategoryNames,
            onOpenAddCategory = {
                showAddProductDialog = false
                showAddCategoryDialog = true
            },
            onDismiss = { showAddProductDialog = false },
            onConfirmWithCategory = { name, unit, pricePerUnit, category ->
                onAddProduct(name, unit, pricePerUnit, category)
            }
        )
    }

    if (editingProduct != null) {
        val targetProduct = editingProduct!!
        AddInvestmentProductDialog(
            initialProduct = targetProduct,
            initialCategory = targetProduct.category.ifBlank { selectedCategoryName ?: "Inversión" },
            availableCategories = allCategoryNames,
            onOpenAddCategory = {
                editingProduct = null
                showAddCategoryDialog = true
            },
            onDismiss = { editingProduct = null },
            onConfirmWithCategory = { name, unit, pricePerUnit, category ->
                onUpdateProduct(
                    targetProduct.copy(
                        name = name,
                        unit = unit,
                        pricePerUnit = pricePerUnit,
                        category = category
                    )
                )
            },
            onDelete = { prodId ->
                onDeleteProduct(prodId)
            }
        )
    }

    if (deletingProduct != null) {
        val targetProd = deletingProduct!!
        AlertDialog(
            onDismissRequest = { deletingProduct = null },
            title = { Text("Eliminar Producto") },
            text = {
                Text("¿Deseas eliminar el producto \"${targetProd.name}\"? El cambio se reflejará al instante.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProduct(targetProd.id)
                        deletingProduct = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingProduct = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}
