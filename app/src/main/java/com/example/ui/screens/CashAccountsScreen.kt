package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.rotate
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.FinancialAccount
import com.example.data.model.FinancialAccountType
import com.example.ui.components.CenteredSelectionPopupDialog
import com.example.ui.components.KeyboardDismissOnBackHandler
import com.example.ui.components.PopupSelectorOption
import com.example.ui.components.SafeFormAlertDialog
import com.example.ui.components.SafeModalDialog
import com.example.ui.components.formatShortDate
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalFinFlowThemePreset
import com.example.ui.theme.OnOutflowSlateContainer
import com.example.ui.theme.OutflowCopper
import com.example.ui.theme.OutflowSlate
import com.example.ui.theme.OutflowSlateContainer
import com.example.ui.theme.isDarkThemeActive
import com.example.ui.viewmodel.CashAccountMovementType
import com.example.ui.viewmodel.CashAccountMovementUiModel
import com.example.ui.viewmodel.CashAccountsSummaryUiModel
import com.example.ui.viewmodel.FinancialAccountUiModel
import com.example.ui.viewmodel.LedgerDashboardData
import com.example.ui.viewmodel.LedgerViewModel.Companion.formatAmount
import com.example.ui.viewmodel.ManualAccountMovementUiModel
import com.example.ui.viewmodel.PaymentPlanUiModel
import com.example.ui.viewmodel.QuickLoanUiModel
import com.example.ui.viewmodel.ReadyPlanForLoanUiModel

@Composable
fun CashAccountsScreen(
    data: LedgerDashboardData,
    onSaveAccount: (
        accountId: String,
        name: String,
        accountType: FinancialAccountType,
        initialBalance: Double,
        isPreset: Boolean,
        sortOrder: Long,
        isExistingInFirestore: Boolean
    ) -> Unit,
    onDeleteAccount: (FinancialAccountUiModel) -> Unit,
    onTransferFunds: (
        fromAccount: FinancialAccount,
        toAccount: FinancialAccount,
        amount: Double,
        note: String
    ) -> Unit,
    onDeleteTransfer: (String) -> Unit,
    onCreateQuickLoan: (
        planUi: PaymentPlanUiModel,
        reason: String,
        amount: Double
    ) -> Unit = { _, _, _ -> },
    onReturnQuickLoan: (QuickLoanUiModel) -> Unit = {},
    onAddManualMovement: (
        account: FinancialAccount,
        amount: Double,
        isIncome: Boolean,
        concept: String
    ) -> Unit = { _, _, _, _ -> },
    onUpdatePlanWalletFolderSlot: (
        planUi: PaymentPlanUiModel,
        folderSlot: String
    ) -> Unit = { _, _ -> },
    onUpdatePlansWalletFolderSlot: (
        plans: List<PaymentPlanUiModel>,
        folderSlot: String,
        groupLabel: String
    ) -> Unit = { plans, slot, _ ->
        plans.forEach { onUpdatePlanWalletFolderSlot(it, slot) }
    },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val summary = data.cashAccountsSummary
    val accounts = summary.accounts
    val customReadyGroups by remember(context) {
        ReadyAccountGroupStore.observeCustomGroups(context)
    }.collectAsStateWithLifecycle()

    var selectedAccountIdForDetail by rememberSaveable { mutableStateOf<String?>(null) }
    var showAddAccountDialog by rememberSaveable { mutableStateOf(false) }
    var editingAccountUi by remember { mutableStateOf<FinancialAccountUiModel?>(null) }
    var showTransferDialog by rememberSaveable { mutableStateOf(false) }
    var transferPreselectedFromId by rememberSaveable { mutableStateOf<String?>(null) }

    // 0 = "Planes Completados", 1 = "Ingresos Manuales"
    var selectedSectionTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedPlanForQuickLoan by remember { mutableStateOf<ReadyPlanForLoanUiModel?>(null) }
    var folderSlotPickerTarget by remember { mutableStateOf<FolderSlotPickerTarget?>(null) }
    var showWalletNotebookQuickView by rememberSaveable { mutableStateOf(false) }
    var loanPendingReturnConfirmation by remember { mutableStateOf<QuickLoanUiModel?>(null) }
    var showManualMovementDialog by rememberSaveable { mutableStateOf(false) }

    // Local verification checklist state for counting physical cash in the organizer
    var checkedReadyPlanIds by remember {
        mutableStateOf(CashCountChecklistStore.loadCheckedPlanIds(context))
    }

    val orderedReadyEntries = remember(summary.readyPlansForLoan, customReadyGroups) {
        buildOrderedReadyAccountEntries(
            readyPlans = summary.readyPlansForLoan,
            customGroupLabels = customReadyGroups
        )
    }

    val activeReadyPlanIds = remember(summary.readyPlansForLoan) {
        summary.readyPlansForLoan.map { it.planUi.plan.id }.toSet()
    }
    val verifiedReadyPlans = remember(summary.readyPlansForLoan, checkedReadyPlanIds, activeReadyPlanIds) {
        val validChecked = checkedReadyPlanIds.intersect(activeReadyPlanIds)
        summary.readyPlansForLoan.filter { it.planUi.plan.id in validChecked }
    }
    val verifiedCashCountAmount = remember(verifiedReadyPlans) {
        verifiedReadyPlans.sumOf { it.availableToLoan }
    }
    val totalReadyPlansCashAmount = remember(summary.readyPlansForLoan) {
        summary.readyPlansForLoan.sumOf { it.availableToLoan }
    }
    val assignedFolderCount = remember(orderedReadyEntries) {
        orderedReadyEntries.count { it.sortFolderIndex != Int.MAX_VALUE }
    }

    val selectedAccountUi = remember(selectedAccountIdForDetail, accounts) {
        selectedAccountIdForDetail?.let { id -> accounts.find { it.account.id == id } }
    }

    folderSlotPickerTarget?.let { target ->
        WalletFolderSlotPickerDialog(
            target = target,
            allReadyPlans = summary.readyPlansForLoan,
            customGroupLabels = customReadyGroups,
            onSelectSlot = { slot ->
                when (target) {
                    is FolderSlotPickerTarget.SinglePlan -> {
                        onUpdatePlanWalletFolderSlot(target.item.planUi, slot)
                    }
                    is FolderSlotPickerTarget.GroupedAccounts -> {
                        onUpdatePlansWalletFolderSlot(
                            target.group.items.map { it.planUi },
                            slot,
                            target.group.groupLabel
                        )
                    }
                    is FolderSlotPickerTarget.ContributionPlanTarget -> Unit
                }
                folderSlotPickerTarget = null
            },
            onDismiss = { folderSlotPickerTarget = null }
        )
    }

    if (showWalletNotebookQuickView) {
        WalletNotebookQuickViewDialog(
            orderedEntries = orderedReadyEntries,
            onAssignFolderForEntry = { entry ->
                folderSlotPickerTarget = when (entry) {
                    is ReadyAccountListEntry.SinglePlan -> FolderSlotPickerTarget.SinglePlan(entry.item)
                    is ReadyAccountListEntry.GroupedAccounts -> FolderSlotPickerTarget.GroupedAccounts(entry)
                }
            },
            onDismiss = { showWalletNotebookQuickView = false }
        )
    }

    if (showAddAccountDialog) {
        AddOrEditFinancialAccountDialog(
            initialAccountUi = null,
            nextSortOrder = (accounts.maxOfOrNull { it.account.sortOrder } ?: 6L) + 1L,
            onDismiss = { showAddAccountDialog = false },
            onConfirm = { accId, name, type, initBal, isPreset, sortOrder, isExisting ->
                onSaveAccount(accId, name, type, initBal, isPreset, sortOrder, isExisting)
                showAddAccountDialog = false
            }
        )
    }

    editingAccountUi?.let { accUi ->
        AddOrEditFinancialAccountDialog(
            initialAccountUi = accUi,
            nextSortOrder = accUi.account.sortOrder,
            onDismiss = { editingAccountUi = null },
            onConfirm = { accId, name, type, initBal, isPreset, sortOrder, isExisting ->
                onSaveAccount(accId, name, type, initBal, isPreset, sortOrder, isExisting)
                editingAccountUi = null
            },
            onDelete = if (!accUi.account.isPreset && accUi.isPersistedInFirestore) {
                {
                    onDeleteAccount(accUi)
                    editingAccountUi = null
                    if (selectedAccountIdForDetail == accUi.account.id) {
                        selectedAccountIdForDetail = null
                    }
                }
            } else {
                null
            }
        )
    }

    if (showTransferDialog && accounts.size >= 2) {
        TransferBetweenAccountsDialog(
            accounts = accounts,
            initialFromAccountId = transferPreselectedFromId,
            onDismiss = {
                showTransferDialog = false
                transferPreselectedFromId = null
            },
            onConfirmTransfer = { fromAcc, toAcc, amount, note ->
                onTransferFunds(fromAcc, toAcc, amount, note)
                showTransferDialog = false
                transferPreselectedFromId = null
            }
        )
    }

    selectedAccountUi?.let { accountUi ->
        AccountDetailModal(
            accountUi = accountUi,
            onDismiss = { selectedAccountIdForDetail = null },
            onEditAccount = {
                editingAccountUi = accountUi
            },
            onOpenTransferFromThisAccount = {
                transferPreselectedFromId = accountUi.account.id
                showTransferDialog = true
            },
            onDeleteTransfer = onDeleteTransfer
        )
    }

    selectedPlanForQuickLoan?.let { readyPlan ->
        QuickLoanDialog(
            readyPlan = readyPlan,
            onDismiss = { selectedPlanForQuickLoan = null },
            onConfirmLoan = { reason, amount ->
                onCreateQuickLoan(readyPlan.planUi, reason, amount)
                selectedPlanForQuickLoan = null
            }
        )
    }

    loanPendingReturnConfirmation?.let { loan ->
        AlertDialog(
            onDismissRequest = { loanPendingReturnConfirmation = null },
            title = {
                Text(
                    text = "Confirmar devolución",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "¿Deseas devolver $${formatAmount(loan.amount)} a la cuenta '${loan.planLabel}'?",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = "Motivo: Devolver dinero (Préstamo: ${loan.reason})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReturnQuickLoan(loan)
                        loanPendingReturnConfirmation = null
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF10B981),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_return_quick_loan_button")
                ) {
                    Text("Sí, devolver dinero", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { loanPendingReturnConfirmation = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (showManualMovementDialog && accounts.isNotEmpty()) {
        ManualAccountMovementDialog(
            accounts = accounts,
            onDismiss = { showManualMovementDialog = false },
            onConfirm = { acc, amount, isIncome, concept ->
                onAddManualMovement(acc, amount, isIncome, concept)
                showManualMovementDialog = false
            }
        )
    }

    val accountPairs = remember(accounts) {
        accounts.chunked(2)
    }

    var isWhereIsMoneyExpanded by rememberSaveable { mutableStateOf(false) }
    val whereIsMoneyChevronRotation by animateFloatAsState(
        targetValue = if (isWhereIsMoneyExpanded) 180f else 0f,
        label = "whereIsMoneyChevronRotation"
    )
    val totalInListedAccounts = remember(accounts) {
        accounts.sumOf { it.availableBalance }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("cash_accounts_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 104.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Top Green Hero Card ("DINERO FÍSICO/VIRTUAL TOTAL") + 2 Sub-Cards ("De Aportaciones" | "Ingresos Manuales")
            item(key = "cash_accounts_summary_card") {
                IncomingFundsSummaryCard(
                    summary = summary
                )
            }

            // 2. Collapsible "¿Dónde está el dinero?" Dropdown Card (collapsed by default to keep screen compact)
            item(key = "where_is_the_money_collapsible") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("where_is_the_money_card"),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isWhereIsMoneyExpanded) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.40f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f)
                        }
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (isWhereIsMoneyExpanded) 3.dp else 1.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .clickable { isWhereIsMoneyExpanded = !isWhereIsMoneyExpanded }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("where_is_the_money_toggle"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.AccountBalanceWallet,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "¿Dónde está el dinero?",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("where_is_the_money_title")
                                    )
                                    Text(
                                        text = "${accounts.size} ${if (accounts.size == 1) "cuenta" else "cuentas"} • $${formatAmount(totalInListedAccounts)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                ) {
                                    Text(
                                        text = if (isWhereIsMoneyExpanded) "Ocultar" else "Ver",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ExpandMore,
                                    contentDescription = if (isWhereIsMoneyExpanded) {
                                        "Ocultar cuentas"
                                    } else {
                                        "Mostrar dónde está el dinero"
                                    },
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .rotate(whereIsMoneyChevronRotation)
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = isWhereIsMoneyExpanded,
                            enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(),
                            exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 12.dp, bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilledTonalButton(
                                        onClick = {
                                            transferPreselectedFromId = null
                                            showTransferDialog = true
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("open_transfer_dialog_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SwapHoriz,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Transferir",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { showAddAccountDialog = true },
                                        shape = RoundedCornerShape(12.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .testTag("header_add_account_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Nueva Cuenta",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                accountPairs.forEach { rowAccounts ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        rowAccounts.forEach { accountUi ->
                                            AccountMiniCard(
                                                accountUi = accountUi,
                                                onClick = { selectedAccountIdForDetail = accountUi.account.id },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (rowAccounts.size == 1) {
                                            AddAccountMiniCard(
                                                onClick = { showAddAccountDialog = true },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Two-Tab Selector: "Planes Completados" | "Ingresos Manuales"
            item(key = "accounts_two_tabs_selector") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isDarkThemeActive) Color(0xFF1E293B) else Color(0xFFE2E8F0).copy(alpha = 0.7f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val tabs = listOf("Planes Completados", "Ingresos Manuales")
                        tabs.forEachIndexed { idx, label ->
                            val selected = selectedSectionTab == idx
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { selectedSectionTab = idx }
                                    .testTag(if (idx == 0) "tab_planes_completados" else "tab_ingresos_manuales"),
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                shadowElevation = if (selected) 2.dp else 0.dp
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp, horizontal = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (selected) {
                                            Color(0xFF4F46E5)
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (selectedSectionTab == 0) {
                // TAB 0: "Planes Completados"
                // Metric Row: Hide "Dinero Prestado" completely when $0; show full-width "Pagos Entregados (Mes)" instead
                item(key = "loaned_and_delivered_summary_row") {
                    val hasLoanedMoney = summary.totalLoanedMoney > 0.009
                    if (hasLoanedMoney) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Card(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.35f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Dinero Prestado",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "$${formatAmount(summary.totalLoanedMoney)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = Color(0xFFEF4444),
                                        modifier = Modifier.testTag("total_loaned_money_text")
                                    )
                                }
                            }

                            Card(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Pagos Entregados (Mes)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "$${formatAmount(summary.deliveredPaymentsThisMonth)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.testTag("delivered_payments_this_month_text")
                                    )
                                }
                            }
                        }
                    } else {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Payments,
                                        contentDescription = null,
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Pagos Entregados (Mes)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "$${formatAmount(summary.deliveredPaymentsThisMonth)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = JetBrainsMonoFamily,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("delivered_payments_this_month_text")
                                )
                            }
                        }
                    }
                }

                // Section Header: "CUENTAS LISTAS" + Notebook Quick-View Icon Button
                item(key = "cuentas_listas_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "CUENTAS LISTAS",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp,
                                color = if (isDarkThemeActive) Color(0xFFCBD5E1) else Color(0xFF334155)
                            )
                            Text(
                                text = "Toca para prestar • Marca ✓ para contar caja",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        val notebookAccent = if (isDarkThemeActive) Color(0xFF6366F1) else Color(0xFF4338CA)
                        FilledTonalButton(
                            onClick = { showWalletNotebookQuickView = true },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (isDarkThemeActive) Color(0xFF312E81) else Color(0xFFEEF2FF),
                                contentColor = if (isDarkThemeActive) Color(0xFFE0E7FF) else notebookAccent
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .semantics {
                                    contentDescription = "Abrir vista rápida de hojas de la libreta"
                                }
                                .testTag("open_wallet_notebook_quick_view_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Libreta",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }

                if (summary.readyPlansForLoan.isEmpty()) {
                    item(key = "empty_ready_plans_for_loan") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Aún no hay cuentas con aportaciones resguardadas",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Cuando abones a tus planes de pago, aparecerán aquí con su barra de progreso para tomar préstamos rápidos si lo necesitas.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    // Conteo de Caja activates ONLY once the user starts ticking checkboxes
                    item(key = "cash_count_summary_banner") {
                        AnimatedVisibility(
                            visible = verifiedReadyPlans.isNotEmpty(),
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            CashCountProgressSummaryCard(
                                checkedCount = verifiedReadyPlans.size,
                                totalCount = summary.readyPlansForLoan.size,
                                verifiedAmount = verifiedCashCountAmount,
                                unverifiedAmount = (totalReadyPlansCashAmount - verifiedCashCountAmount).coerceAtLeast(0.0),
                                assignedFolderCount = assignedFolderCount,
                                onResetChecklist = {
                                    checkedReadyPlanIds = emptySet()
                                    CashCountChecklistStore.saveCheckedPlanIds(context, emptySet())
                                }
                            )
                        }
                    }

                    items(
                        items = orderedReadyEntries,
                        key = { entry ->
                            when (entry) {
                                is ReadyAccountListEntry.SinglePlan -> "ready_loan_${entry.item.planUi.plan.id}"
                                is ReadyAccountListEntry.GroupedAccounts -> "ready_grouped_${entry.groupKey}"
                            }
                        }
                    ) { entry ->
                        when (entry) {
                            is ReadyAccountListEntry.SinglePlan -> {
                                val readyItem = entry.item
                                val planId = readyItem.planUi.plan.id
                                val isVerified = planId in checkedReadyPlanIds
                                ReadyPlanForLoanCard(
                                    item = readyItem,
                                    isChecked = isVerified,
                                    onCheckedChange = { checked ->
                                        val nextSet = if (checked) {
                                            checkedReadyPlanIds + planId
                                        } else {
                                            checkedReadyPlanIds - planId
                                        }
                                        checkedReadyPlanIds = nextSet
                                        CashCountChecklistStore.saveCheckedPlanIds(context, nextSet)
                                    },
                                    onFolderSlotClick = {
                                        folderSlotPickerTarget = FolderSlotPickerTarget.SinglePlan(readyItem)
                                    },
                                    onClick = { selectedPlanForQuickLoan = readyItem }
                                )
                            }

                            is ReadyAccountListEntry.GroupedAccounts -> {
                                GroupedReadyAccountsCard(
                                    group = entry,
                                    checkedPlanIds = checkedReadyPlanIds,
                                    onToggleAllChecked = { checked ->
                                        val groupIds = entry.items.map { it.planUi.plan.id }.toSet()
                                        val nextSet = if (checked) {
                                            checkedReadyPlanIds + groupIds
                                        } else {
                                            checkedReadyPlanIds - groupIds
                                        }
                                        checkedReadyPlanIds = nextSet
                                        CashCountChecklistStore.saveCheckedPlanIds(context, nextSet)
                                    },
                                    onToggleItemChecked = { planId, checked ->
                                        val nextSet = if (checked) {
                                            checkedReadyPlanIds + planId
                                        } else {
                                            checkedReadyPlanIds - planId
                                        }
                                        checkedReadyPlanIds = nextSet
                                        CashCountChecklistStore.saveCheckedPlanIds(context, nextSet)
                                    },
                                    onFolderSlotClick = {
                                        folderSlotPickerTarget = FolderSlotPickerTarget.GroupedAccounts(entry)
                                    },
                                    onSelectItemForQuickLoan = { subItem ->
                                        selectedPlanForQuickLoan = subItem
                                    },
                                    onUngroupCustomGroup = if (entry.isCustomGroup) {
                                        { ReadyAccountGroupStore.removeCustomGroup(context, entry.groupLabel) }
                                    } else {
                                        null
                                    }
                                )
                            }
                        }
                    }
                }

                // Section Header: "PRÉSTAMOS ACTIVOS" (shown only when there are active loans)
                if (summary.activeQuickLoans.isNotEmpty()) {
                    item(key = "prestamos_activos_header") {
                        Text(
                            text = "PRÉSTAMOS ACTIVOS",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            color = Color(0xFFEF4444),
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }

                    items(
                        items = summary.activeQuickLoans,
                        key = { "active_loan_${it.transferId}" }
                    ) { loan ->
                        ActiveQuickLoanCard(
                            loan = loan,
                            onReturnClick = { loanPendingReturnConfirmation = loan }
                        )
                    }
                }
            } else {
                // TAB 1: "Ingresos Manuales"
                item(key = "manual_movements_header_action") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "HISTORIAL DE INGRESOS Y SALIDAS MANUALES",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkThemeActive) Color(0xFF94A3B8) else Color(0xFF64748B)
                        )
                        FilledTonalButton(
                            onClick = { showManualMovementDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("add_manual_movement_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Registrar", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (summary.manualAccountMovements.isEmpty()) {
                    item(key = "empty_manual_movements") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Sin movimientos manuales registrados",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Usa el botón 'Registrar' para agregar un ingreso o retiro manual directamente a cualquiera de tus cuentas.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = summary.manualAccountMovements,
                        key = { "manual_mov_${it.transferId}" }
                    ) { mov ->
                        ManualMovementRowCard(
                            movement = mov,
                            onDelete = { onDeleteTransfer(mov.transferId) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IncomingFundsSummaryCard(
    summary: CashAccountsSummaryUiModel
) {
    val themePreset = LocalFinFlowThemePreset.current
    val greenGradient = Brush.verticalGradient(
        colors = themePreset.incomeHeroGradient
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("cash_accounts_summary_card"),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(greenGradient)
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "DINERO FÍSICO/VIRTUAL TOTAL",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = Color.White.copy(alpha = 0.9f)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "$${formatAmount(summary.totalAvailableAcrossAccounts)}",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 38.sp,
                        letterSpacing = (-0.5).sp
                    ),
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    modifier = Modifier.testTag("total_available_across_accounts_text")
                )
            }
        }

        // Two Summary Sub-Cards: "De Aportaciones" | "Ingresos Manuales"
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "De Aportaciones",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$${formatAmount(summary.netContributionsAvailable)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF10B981),
                        modifier = Modifier.testTag("net_contributions_available_text")
                    )
                }
            }

            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Ingresos Manuales",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$${formatAmount(summary.manualIncomesTotal)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF2563EB),
                        modifier = Modifier.testTag("manual_incomes_total_text")
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountMiniCard(
    accountUi: FinancialAccountUiModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val acc = accountUi.account
    val (icon, accentColor, _) = rememberAccountVisualStyle(acc)

    Card(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .testTag("account_mini_card_${acc.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = acc.name,
                    tint = accentColor,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = acc.name,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = "$${formatAmount(accountUi.availableBalance)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = if (accountUi.availableBalance >= 0.0) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    Color(0xFFEF4444)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("account_balance_${acc.id}")
            )
        }
    }
}

@Composable
private fun AddAccountMiniCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .testTag("mini_card_add_account"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Agregar cuenta",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Agregar cuenta",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun ReadyPlanForLoanCard(
    item: ReadyPlanForLoanUiModel,
    isChecked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onFolderSlotClick: () -> Unit,
    onClick: () -> Unit
) {
    val plan = item.planUi.plan
    val isDark = isDarkThemeActive
    val folderSlot = plan.normalizedWalletFolderSlot
    val accentEmerald = Color(0xFF10B981)
    val missingAmount = (item.targetAmount - item.savedAmount).coerceAtLeast(0.0)
    val progressPercent = Math.round(item.progressFraction * 100f).coerceIn(0, 100)
    val cardContainerColor = if (isChecked) {
        if (isDark) Color(0xFF064E3B).copy(alpha = 0.28f) else Color(0xFFF0FDF4)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val cardBorderColor = if (isChecked) {
        accentEmerald.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("ready_plan_loan_card_${plan.id}"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
        border = BorderStroke(if (isChecked) 1.5.dp else 1.dp, cardBorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 14.dp, top = 10.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Top Row: Checkbox + Enlarged Account Name + Highlighted Folder Sheet Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = isChecked,
                    onCheckedChange = onCheckedChange,
                    colors = CheckboxDefaults.colors(
                        checkedColor = accentEmerald,
                        checkmarkColor = Color.White,
                        uncheckedColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .semantics {
                            contentDescription = if (isChecked) {
                                "Desmarcar verificación de efectivo para ${plan.displayLabel}"
                            } else {
                                "Confirmar que el monto de ${plan.displayLabel} coincide en caja"
                            }
                        }
                        .testTag("ready_plan_checkbox_${plan.id}")
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = plan.displayLabel.replace(" & [", " ["),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 17.sp
                        ),
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isChecked) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = accentEmerald,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Confirmado en caja",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isDark) Color(0xFF6EE7B7) else Color(0xFF047857)
                            )
                        }
                    }
                }

                WalletFolderSlotBadgeButton(
                    folderSlot = folderSlot,
                    planId = plan.id,
                    onClick = onFolderSlotClick
                )
            }

            // 2. Reordered Metrics Strip: Current Cash Amount vs Missing Amount
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.32f else 0.48f),
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "En caja actualmente",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "$${formatAmount(item.availableToLoan)}",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = JetBrainsMonoFamily,
                                color = accentEmerald
                            )
                            if (item.loanedAmount > 0.009) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isDark) Color(0xFF7F1D1D).copy(alpha = 0.55f) else Color(0xFFFEE2E2)
                                ) {
                                    Text(
                                        text = "-$${formatAmount(item.loanedAmount)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = JetBrainsMonoFamily,
                                        color = if (isDark) Color(0xFFFCA5A5) else Color(0xFFDC2626),
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = if (missingAmount > 0.009) "Faltante" else "Estado",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (missingAmount > 0.009) {
                            Text(
                                text = "$${formatAmount(missingAmount)}",
                                style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = JetBrainsMonoFamily,
                                color = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = accentEmerald,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Completa",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accentEmerald
                                )
                            }
                        }
                    }
                }
            }

            // 3. Progress Bar + Percentage + Meta Footer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { item.progressFraction },
                        modifier = Modifier
                            .weight(1f)
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = accentEmerald,
                        trackColor = if (isDark) Color(0xFF1E293B) else Color(0xFFE2E8F0)
                    )
                    Text(
                        text = "$progressPercent%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = JetBrainsMonoFamily,
                        color = if (progressPercent >= 100) accentEmerald else MaterialTheme.colorScheme.onSurface
                    )
                }

                val hasPartialDelivered = item.planUi.pagadoAmount > 0.009
                Text(
                    text = if (hasPartialDelivered) {
                        "Meta: $${formatAmount(item.targetAmount)} • Pagado: $${formatAmount(item.planUi.pagadoAmount)}"
                    } else {
                        "Meta: $${formatAmount(item.targetAmount)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ActiveQuickLoanCard(
    loan: QuickLoanUiModel,
    onReturnClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onReturnClick() }
            .testTag("active_quick_loan_card_${loan.transferId}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, Color(0xFFFECACA)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = loan.reason,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = OutflowCopper
                )
                Text(
                    text = "De: ${loan.planLabel} • ${formatShortDate(loan.dateMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$${formatAmount(loan.amount)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFDCFCE7),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onReturnClick() }
                    .testTag("return_quick_loan_btn_${loan.transferId}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Devolver Dinero",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF15803D)
                    )
                    Icon(
                        imageVector = Icons.Default.Replay,
                        contentDescription = "Devolver dinero",
                        tint = Color(0xFF15803D),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ManualMovementRowCard(
    movement: ManualAccountMovementUiModel,
    onDelete: () -> Unit
) {
    val positiveColor = Color(0xFF10B981)
    val negativeColor = OutflowSlate
    val accent = if (movement.isIncome) positiveColor else negativeColor

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = movement.concept,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Cuenta: ${movement.accountName} • ${formatShortDate(movement.dateMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = (if (movement.isIncome) "+" else "-") + "$${formatAmount(movement.amount)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent
                )
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Eliminar movimiento manual",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickLoanDialog(
    readyPlan: ReadyPlanForLoanUiModel,
    onDismiss: () -> Unit,
    onConfirmLoan: (reason: String, amount: Double) -> Unit
) {
    var reason by rememberSaveable { mutableStateOf("") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 460.dp,
        horizontalMargin = 16.dp,
        verticalMargin = 14.dp
    ) { maxAvailableHeight ->
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight)
                .testTag("quick_loan_dialog"),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Préstamo Rápido",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "Tomar dinero resguardado de '${readyPlan.planUi.plan.displayLabel.replace(" & [", " [")}' (Disponible: $${formatAmount(readyPlan.availableToLoan)})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = reason,
                    onValueChange = {
                        reason = it
                        errorMessage = null
                    },
                    label = { Text("Motivo del préstamo") },
                    placeholder = { Text("Ej. Pago de luz, tortillas, cambio") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_loan_reason_input")
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorMessage = null
                    },
                    label = { Text("Monto a tomar ($)") },
                    placeholder = { Text("0.00") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_loan_amount_input")
                )

                errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cancelar", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            val parsed = amountText.replace(",", "").trim().toDoubleOrNull()
                            when {
                                reason.trim().isBlank() -> {
                                    errorMessage = "Ingresa el motivo del préstamo"
                                }
                                parsed == null || parsed <= 0.0 -> {
                                    errorMessage = "Ingresa un monto válido mayor a 0"
                                }
                                parsed > readyPlan.availableToLoan + 0.009 -> {
                                    errorMessage = "El monto supera el disponible ($${formatAmount(readyPlan.availableToLoan)})"
                                }
                                else -> {
                                    onConfirmLoan(reason.trim(), parsed)
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("confirm_quick_loan_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Prestar", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualAccountMovementDialog(
    accounts: List<FinancialAccountUiModel>,
    onDismiss: () -> Unit,
    onConfirm: (account: FinancialAccount, amount: Double, isIncome: Boolean, concept: String) -> Unit
) {
    var selectedAccount by remember { mutableStateOf(accounts.first().account) }
    var accountDropdownExpanded by remember { mutableStateOf(false) }
    var isIncome by rememberSaveable { mutableStateOf(true) }
    var concept by rememberSaveable { mutableStateOf("") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 460.dp,
        horizontalMargin = 16.dp,
        verticalMargin = 14.dp
    ) { maxAvailableHeight ->
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Movimiento Manual en Cuenta",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { isIncome = true },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (isIncome) Color(0xFFDCFCE7) else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (isIncome) Color(0xFF15803D) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Text("Ingreso (+)", fontWeight = FontWeight.Bold)
                    }
                    FilledTonalButton(
                        onClick = { isIncome = false },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (!isIncome) OutflowSlateContainer else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (!isIncome) OnOutflowSlateContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    ) {
                        Text("Salida (-)", fontWeight = FontWeight.Bold)
                    }
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = selectedAccount.name,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Cuenta") },
                        trailingIcon = {
                            Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = null)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clickable { accountDropdownExpanded = true }
                    )
                }

                if (accountDropdownExpanded) {
                    CenteredSelectionPopupDialog(
                        title = "Seleccionar Cuenta",
                        subtitle = "Cuenta afectada por el movimiento",
                        headerIcon = Icons.Default.AccountBalanceWallet,
                        accentColor = MaterialTheme.colorScheme.primary,
                        options = accounts.map { accUi ->
                            PopupSelectorOption(
                                value = accUi.account,
                                label = accUi.account.name,
                                badgeText = "$${formatAmount(accUi.availableBalance)}",
                                icon = when (accUi.account.accountType) {
                                    FinancialAccountType.BANK.name -> Icons.Default.AccountBalance
                                    FinancialAccountType.CASH.name -> Icons.Default.Payments
                                    else -> Icons.Default.CreditCard
                                },
                                isSelected = accUi.account.id == selectedAccount.id
                            )
                        },
                        onSelectOption = { account ->
                            selectedAccount = account
                            accountDropdownExpanded = false
                        },
                        onDismiss = { accountDropdownExpanded = false },
                        testTag = "manual_movement_account_popup"
                    )
                }

                OutlinedTextField(
                    value = concept,
                    onValueChange = {
                        concept = it
                        errorMessage = null
                    },
                    label = { Text("Concepto o motivo") },
                    placeholder = { Text(if (isIncome) "Ej. Depósito extra, fondo" else "Ej. Retiro de caja") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it
                        errorMessage = null
                    },
                    label = { Text("Monto ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                errorMessage?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cancelar", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            val parsed = amountText.replace(",", "").trim().toDoubleOrNull()
                            if (parsed == null || parsed <= 0.0) {
                                errorMessage = "Ingresa un monto válido"
                            } else {
                                onConfirm(
                                    selectedAccount,
                                    parsed,
                                    isIncome,
                                    concept.trim().ifBlank { if (isIncome) "Ingreso manual" else "Salida manual" }
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Guardar", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountDetailModal(
    accountUi: FinancialAccountUiModel,
    onDismiss: () -> Unit,
    onEditAccount: () -> Unit,
    onOpenTransferFromThisAccount: () -> Unit,
    onDeleteTransfer: (String) -> Unit
) {
    val acc = accountUi.account
    val (icon, accentColor, containerBg) = rememberAccountVisualStyle(acc)
    var isBreakdownExpanded by rememberSaveable { mutableStateOf(false) }

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 600.dp
    ) { maxAvailableHeight ->
        KeyboardDismissOnBackHandler()
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight)
                .testTag("account_detail_modal_${acc.id}"),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(containerBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = acc.name,
                                tint = accentColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = acc.name,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = accountTypeSpanishLabel(acc.accountType),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onEditAccount,
                            modifier = Modifier.testTag("edit_account_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Configurar cuenta y saldo base",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_account_detail_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar"
                            )
                        }
                    }
                }

                // Balance Banner + Transfer Action + Collapsible Interconnected Breakdown
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = containerBg,
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "Saldo Disponible",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = accentColor
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "$${formatAmount(accountUi.availableBalance)}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentColor,
                                modifier = Modifier.testTag("detail_account_available_balance")
                            )
                        }

                        // Optimized Transfer Funds Button
                        FilledTonalButton(
                            onClick = onOpenTransferFromThisAccount,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .testTag("detail_transfer_from_account_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = accentColor,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Transferir fondos",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // Collapsed Interconnected Breakdown to save space
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { isBreakdownExpanded = !isBreakdownExpanded }
                                .testTag("toggle_interconnected_breakdown"),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Desglose Interconectado",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = if (isBreakdownExpanded) "Ocultar" else "Ver detalle",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accentColor,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Icon(
                                            imageVector = if (isBreakdownExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = if (isBreakdownExpanded) "Contraer desglose" else "Expandir desglose",
                                            tint = accentColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                AnimatedVisibility(visible = isBreakdownExpanded) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                        BreakdownLine("Saldo base inicial:", "$${formatAmount(accountUi.initialBalance)}")
                                        BreakdownLine("Aportes recibidos (+):", "+$${formatAmount(accountUi.contributionsIn)}")
                                        BreakdownLine("Planes pagados (-):", "-$${formatAmount(accountUi.paidPlansOut)}")
                                        BreakdownLine("Transferencias recibidas (+):", "+$${formatAmount(accountUi.transfersIn)}")
                                        BreakdownLine("Transferencias enviadas (-):", "-$${formatAmount(accountUi.transfersOut)}")
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Account Movements / Transaction History
                Text(
                    text = "Historial de Movimientos (${accountUi.movements.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (accountUi.movements.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    ) {
                        Text(
                            text = "No hay movimientos registrados en ${acc.name} todavía.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_movements_list"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        accountUi.movements.forEach { mov ->
                            AccountMovementRowCard(
                                movement = mov,
                                showAccountBadge = false,
                                onDeleteTransfer = if (mov.relatedTransferId.isNotBlank()) {
                                    { onDeleteTransfer(mov.relatedTransferId) }
                                } else {
                                    null
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BreakdownLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun AccountMovementRowCard(
    movement: CashAccountMovementUiModel,
    showAccountBadge: Boolean,
    onDeleteTransfer: (() -> Unit)? = null
) {
    val positiveColor = if (isDarkThemeActive) Color(0xFF52B793) else Color(0xFF16A34A)
    val tint = if (movement.isPositive) positiveColor else OutflowSlate
    val dateText = if (movement.dateMillis > 0L) formatShortDate(movement.dateMillis) else ""

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("account_movement_${movement.id}"),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(tint)
                )
                Text(
                    text = movement.title,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (dateText.isNotBlank()) {
                    Text(
                        text = "• $dateText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${if (movement.isPositive) "+" else "-"}$${formatAmount(movement.amount)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold,
                    color = tint
                )
                if (onDeleteTransfer != null) {
                    IconButton(
                        onClick = onDeleteTransfer,
                        modifier = Modifier
                            .size(28.dp)
                            .testTag("delete_transfer_${movement.relatedTransferId}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Revertir transferencia",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TransferBetweenAccountsDialog(
    accounts: List<FinancialAccountUiModel>,
    initialFromAccountId: String?,
    onDismiss: () -> Unit,
    onConfirmTransfer: (
        fromAccount: FinancialAccount,
        toAccount: FinancialAccount,
        amount: Double,
        note: String
    ) -> Unit
) {
    val defaultFrom = accounts.find { it.account.id == initialFromAccountId }?.account
        ?: accounts.firstOrNull()?.account
    val defaultTo = accounts.firstOrNull { it.account.id != defaultFrom?.id }?.account

    var fromAccountId by remember { mutableStateOf(defaultFrom?.id.orEmpty()) }
    var toAccountId by remember { mutableStateOf(defaultTo?.id.orEmpty()) }
    var fromDropdownExpanded by remember { mutableStateOf(false) }
    var toDropdownExpanded by remember { mutableStateOf(false) }
    var amountText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }

    val fromAccountUi = accounts.find { it.account.id == fromAccountId }
    val toAccountUi = accounts.find { it.account.id == toAccountId }
    val parsedAmount = amountText.toDoubleOrNull() ?: 0.0
    val isValid = fromAccountUi != null &&
        toAccountUi != null &&
        fromAccountUi.account.id != toAccountUi.account.id &&
        parsedAmount > 0.0

    SafeFormAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.SwapHoriz,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Transferir entre cuentas",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "El monto se descontará de la cuenta de origen y se sumará a la cuenta de destino sin duplicar tu saldo total.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Source Account Dropdown (Full-element tappable)
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = fromAccountUi?.let {
                            "${it.account.name} (Disp: $${formatAmount(it.availableBalance)})"
                        } ?: "Seleccionar origen",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Desde cuenta (Origen)") },
                        trailingIcon = {
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Desplegar cuenta origen")
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { fromDropdownExpanded = true }
                            .testTag("transfer_from_account_dropdown")
                    )
                }

                if (fromDropdownExpanded) {
                    CenteredSelectionPopupDialog(
                        title = "Cuenta de Origen",
                        subtitle = "Selecciona de dónde sale el monto",
                        headerIcon = Icons.Default.SwapHoriz,
                        accentColor = MaterialTheme.colorScheme.primary,
                        options = accounts.map { accUi ->
                            PopupSelectorOption(
                                value = accUi.account.id,
                                label = accUi.account.name,
                                badgeText = "$${formatAmount(accUi.availableBalance)}",
                                icon = Icons.Default.AccountBalanceWallet,
                                isSelected = accUi.account.id == fromAccountId,
                                testTag = "transfer_from_option_${accUi.account.id}"
                            )
                        },
                        onSelectOption = { accId ->
                            fromAccountId = accId
                            if (toAccountId == accId) {
                                toAccountId = accounts.firstOrNull { it.account.id != accId }?.account?.id.orEmpty()
                            }
                            fromDropdownExpanded = false
                        },
                        onDismiss = { fromDropdownExpanded = false },
                        testTag = "transfer_from_popup_dialog"
                    )
                }

                // Destination Account Dropdown (Full-element tappable)
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = toAccountUi?.let {
                            "${it.account.name} (Disp: $${formatAmount(it.availableBalance)})"
                        } ?: "Seleccionar destino",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Hacia cuenta (Destino)") },
                        trailingIcon = {
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Desplegar cuenta destino")
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { toDropdownExpanded = true }
                            .testTag("transfer_to_account_dropdown")
                    )
                }

                if (toDropdownExpanded) {
                    CenteredSelectionPopupDialog(
                        title = "Cuenta de Destino",
                        subtitle = "Selecciona a qué cuenta entra el monto",
                        headerIcon = Icons.Default.AccountBalance,
                        accentColor = MaterialTheme.colorScheme.primary,
                        options = accounts.filter { it.account.id != fromAccountId }.map { accUi ->
                            PopupSelectorOption(
                                value = accUi.account.id,
                                label = accUi.account.name,
                                badgeText = "$${formatAmount(accUi.availableBalance)}",
                                icon = Icons.Default.AccountBalanceWallet,
                                isSelected = accUi.account.id == toAccountId,
                                testTag = "transfer_to_option_${accUi.account.id}"
                            )
                        },
                        onSelectOption = { accId ->
                            toAccountId = accId
                            toDropdownExpanded = false
                        },
                        onDismiss = { toDropdownExpanded = false },
                        testTag = "transfer_to_popup_dialog"
                    )
                }

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Monto a transferir ($)") },
                    placeholder = { Text("ej. 500.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transfer_amount_input")
                )

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Nota o concepto (Opcional)") },
                    placeholder = { Text("ej. Depósito a tarjeta BBVA") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transfer_note_input")
                )

                if (isValid && fromAccountUi != null && toAccountUi != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Vista previa tras la transferencia:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "• ${fromAccountUi.account.name}: $${formatAmount(fromAccountUi.availableBalance - parsedAmount)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "• ${toAccountUi.account.name}: $${formatAmount(toAccountUi.availableBalance + parsedAmount)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isValid && fromAccountUi != null && toAccountUi != null) {
                        onConfirmTransfer(
                            fromAccountUi.account,
                            toAccountUi.account,
                            parsedAmount,
                            noteText.trim()
                        )
                    }
                },
                enabled = isValid,
                modifier = Modifier.testTag("confirm_transfer_button")
            ) {
                Text("Transferir")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun AddOrEditFinancialAccountDialog(
    initialAccountUi: FinancialAccountUiModel?,
    nextSortOrder: Long,
    onDismiss: () -> Unit,
    onConfirm: (
        accountId: String,
        name: String,
        accountType: FinancialAccountType,
        initialBalance: Double,
        isPreset: Boolean,
        sortOrder: Long,
        isExistingInFirestore: Boolean
    ) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val existingAcc = initialAccountUi?.account
    val isEditing = existingAcc != null
    var name by remember { mutableStateOf(existingAcc?.name.orEmpty()) }
    var selectedType by remember {
        mutableStateOf(
            existingAcc?.accountType?.let {
                runCatching { FinancialAccountType.valueOf(it) }.getOrNull()
            } ?: FinancialAccountType.BANK
        )
    }
    var typeDropdownExpanded by remember { mutableStateOf(false) }
    var initialBalanceText by remember {
        mutableStateOf(
            existingAcc?.let {
                if (it.initialBalance == 0.0) ""
                else if (it.initialBalance % 1.0 == 0.0) it.initialBalance.toLong().toString()
                else it.initialBalance.toString()
            }.orEmpty()
        )
    }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val parsedInitialBalance = initialBalanceText.toDoubleOrNull() ?: 0.0

    SafeFormAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEditing) "Configurar Cuenta" else "Agregar Nueva Cuenta",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre de la cuenta") },
                    placeholder = { Text("ej. Banorte, Caja Fuerte, Billetera Digital") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_account_name_input")
                )

                // Full-element tappable account type dropdown
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = selectedType.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Tipo de cuenta") },
                        trailingIcon = {
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Desplegar tipos de cuenta")
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { typeDropdownExpanded = true }
                            .testTag("dialog_account_type_dropdown")
                    )
                }

                if (typeDropdownExpanded) {
                    CenteredSelectionPopupDialog(
                        title = "Tipo de Cuenta",
                        subtitle = "Clasificación de la caja o banco",
                        headerIcon = Icons.Default.AccountBalanceWallet,
                        accentColor = MaterialTheme.colorScheme.primary,
                        options = FinancialAccountType.entries.map { accType ->
                            PopupSelectorOption(
                                value = accType,
                                label = accType.label,
                                icon = when (accType) {
                                    FinancialAccountType.BANK -> Icons.Default.AccountBalance
                                    FinancialAccountType.CASH -> Icons.Default.Payments
                                    else -> Icons.Default.CreditCard
                                },
                                isSelected = selectedType == accType
                            )
                        },
                        onSelectOption = { accType ->
                            selectedType = accType
                            typeDropdownExpanded = false
                        },
                        onDismiss = { typeDropdownExpanded = false },
                        testTag = "account_type_popup_dialog"
                    )
                }

                OutlinedTextField(
                    value = initialBalanceText,
                    onValueChange = { initialBalanceText = it },
                    label = { Text("Saldo base inicial ($) (Opcional)") },
                    placeholder = { Text("0.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_account_initial_balance_input")
                )

                if (showDeleteConfirm && onDelete != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "¿Seguro que deseas eliminar la cuenta \"$name\"?",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { showDeleteConfirm = false }) {
                                    Text("No")
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Button(
                                    onClick = onDelete,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    )
                                ) {
                                    Text("Sí, eliminar")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isEditing && onDelete != null && !showDeleteConfirm) {
                    TextButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Text("Eliminar")
                    }
                }
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onConfirm(
                                existingAcc?.id.orEmpty(),
                                name.trim(),
                                selectedType,
                                parsedInitialBalance,
                                existingAcc?.isPreset ?: false,
                                existingAcc?.sortOrder ?: nextSortOrder,
                                initialAccountUi?.isPersistedInFirestore ?: false
                            )
                        }
                    },
                    enabled = name.isNotBlank(),
                    modifier = Modifier.testTag("dialog_account_save_button")
                ) {
                    Text(if (isEditing) "Actualizar" else "Guardar")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun rememberAccountVisualStyle(account: FinancialAccount): Triple<ImageVector, Color, Color> {
    val isDark = isDarkThemeActive
    val lowerName = account.name.lowercase()
    return when {
        lowerName.contains("bbva") -> Triple(
            Icons.Default.AccountBalance,
            if (isDark) Color(0xFF64B5F6) else Color(0xFF004481),
            if (isDark) Color(0xFF1A2C42) else Color(0xFFE3F2FD)
        )
        lowerName == "nu" || lowerName.contains("nu ") || account.id == "acc_nu" -> Triple(
            Icons.Default.CreditCard,
            if (isDark) Color(0xFFCE93D8) else Color(0xFF820AD1),
            if (isDark) Color(0xFF321E3D) else Color(0xFFF3E5F5)
        )
        lowerName.contains("mercado pago") || account.id == "acc_mercado_pago" -> Triple(
            Icons.Default.CreditCard,
            if (isDark) Color(0xFF4FC3F7) else Color(0xFF009EE3),
            if (isDark) Color(0xFF163242) else Color(0xFFE1F5FE)
        )
        account.accountType == FinancialAccountType.CASH.name || lowerName.contains("efectivo") -> Triple(
            Icons.Default.Payments,
            if (isDark) Color(0xFF66BB6A) else Color(0xFF15803D),
            if (isDark) Color(0xFF1B3324) else Color(0xFFDCFCE7)
        )
        account.accountType == FinancialAccountType.WALLET.name || lowerName.contains("cartera") -> Triple(
            Icons.Default.AccountBalanceWallet,
            if (isDark) Color(0xFFFFB74D) else Color(0xFFB45309),
            if (isDark) Color(0xFF3B2A1A) else Color(0xFFFEF3C7)
        )
        account.accountType == FinancialAccountType.PETTY_CASH.name || lowerName.contains("caja chica") -> Triple(
            Icons.Default.Savings,
            if (isDark) Color(0xFF4DD0E1) else Color(0xFF0E7490),
            if (isDark) Color(0xFF18343B) else Color(0xFFCFFAFE)
        )
        account.accountType == FinancialAccountType.BANK.name -> Triple(
            Icons.Default.AccountBalance,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primaryContainer
        )
        else -> Triple(
            Icons.Default.AccountBalanceWallet,
            MaterialTheme.colorScheme.secondary,
            MaterialTheme.colorScheme.secondaryContainer
        )
    }
}

private fun accountTypeSpanishLabel(rawType: String): String {
    return runCatching { FinancialAccountType.valueOf(rawType).label }
        .getOrDefault("Cuenta")
}
