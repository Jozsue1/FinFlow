package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.PointOfSale
import com.example.data.model.ProductionPreset
import com.example.ui.components.ActiveBatchColumn
import com.example.ui.components.ActivePointBatchColumn
import com.example.ui.components.CenteredSelectionPopupDialog
import com.example.ui.components.KeyboardDismissOnBackHandler
import com.example.ui.components.PopupSelectorOption
import com.example.ui.components.ProductionAiScanLaunchTrigger
import com.example.ui.components.ProductionFireTimerManager
import com.example.ui.components.ProductionFireTimerPillOverlay
import com.example.ui.components.ProductionShareWhatsAppDialog
import com.example.ui.components.ProductionTableAppearanceConfig
import com.example.ui.components.ProductionTableAppearanceDialog
import com.example.ui.components.ProductionTimerCircularSelectorModal
import com.example.ui.components.ProductionVariantAiScanCard
import com.example.ui.components.ProductionWhatsAppNumberModule
import com.example.ui.components.SafeModalDialog
import com.example.ui.components.WhatsAppOrdersProductionDialog
import com.example.ui.theme.JetBrainsMonoFamily
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class FullScreenProductionTable {
    NONE,
    BY_POINT,
    BY_BATCH
}

/**
 * Represents a deduplicated active Point of Sale for Production:
 * - [canonicalKey]: unified key (e.g. "COLONIA", "JACO", "JOSUE", "JACOBO", "PEDIDOS", "RUTH")
 * - [selectorCode]: 4-letter selector code ("COLO", "CHEV", "JOSU", "HUAR", "PEDI", "RUTH")
 * - [tableHeaderCode]: 3-letter matrix header ("COL", "CHE", "JOS", "HUA", "PED", "RUT")
 * - [posDisplayName]: full Point of Sale name from the user's active catalog ("Colonia", "Jaco", "Josue", "Jacobo", "Pedidos", "Ruth")
 */
data class ActiveProductionPoint(
    val canonicalKey: String,
    val selectorCode: String,
    val tableHeaderCode: String,
    val posDisplayName: String
)

@Composable
fun ProductionScreen(
    presets: List<ProductionPreset>,
    pointsOfSale: List<PointOfSale>,
    onSavePreset: (ProductionPreset) -> Unit,
    onDeletePreset: (String) -> Unit,
    onCloseScreen: () -> Unit,
    onLoadProductionAsPendingIncomes: (List<Pair<String, Long>>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler { onCloseScreen() }
    KeyboardDismissOnBackHandler()

    val context = LocalContext.current
    var showGeneratorSelectorDialog by rememberSaveable { mutableStateOf(false) }
    var showDatabaseDialog by rememberSaveable { mutableStateOf(false) }
    var showShareWhatsAppDialog by rememberSaveable { mutableStateOf(false) }
    var showWhatsAppOrdersDialog by rememberSaveable { mutableStateOf(false) }
    var showAppearanceDialog by rememberSaveable { mutableStateOf(false) }
    var editingPreset by remember { mutableStateOf<ProductionPreset?>(null) }
    var cloningPreset by remember { mutableStateOf<ProductionPreset?>(null) }
    var showCreatePresetDialog by rememberSaveable { mutableStateOf(false) }
    var presetDefaultPosCode by rememberSaveable { mutableStateOf<String?>(null) }
    var presetAiAutoTrigger by remember { mutableStateOf(ProductionAiScanLaunchTrigger.NONE) }
    var fullScreenTable by rememberSaveable { mutableStateOf(FullScreenProductionTable.NONE) }

    // Extract strictly from registered active Points of Sale, deduplicated via canonicalPosKey
    // (CHEV = Jaco, COLO = Colonia, HUAR = Jacobo, JOSU = Josue, PEDI = Pedidos, RUTH = Ruth)
    val activeProductionPoints = remember(pointsOfSale) {
        val activeCatalog = pointsOfSale.filter { it.isActive && it.name.isNotBlank() }
        val rawNames = if (activeCatalog.isNotEmpty()) {
            activeCatalog.map { it.name.trim() }
        } else {
            listOf("Colonia", "Jaco", "Josue", "Jacobo", "Pedidos", "Ruth")
        }

        val seenCanonicalKeys = linkedSetOf<String>()
        val result = mutableListOf<ActiveProductionPoint>()
        for (rawName in rawNames) {
            val cKey = ProductionPreset.canonicalPosKey(rawName)
            if (cKey.isNotBlank() && seenCanonicalKeys.add(cKey)) {
                result.add(
                    ActiveProductionPoint(
                        canonicalKey = cKey,
                        selectorCode = ProductionPreset.selectorCodeForPoint(rawName),
                        tableHeaderCode = ProductionPreset.tableHeaderCodeForPoint(rawName),
                        posDisplayName = ProductionPreset.displayPosNameForPoint(rawName, activeCatalog)
                    )
                )
            }
        }
        result
    }

    // Separate the cloud-synced board configuration preset from food distribution presets
    val boardConfigPreset = remember(presets) {
        presets.firstOrNull { ProductionPreset.isBoardConfigPreset(it) }
    }
    val realFoodPresets = remember(presets) {
        presets.filterNot { ProductionPreset.isBoardConfigPreset(it) }
    }

    // Deduplicated presets so that if both "COLO" and "Colonia" exist with the same presentation,
    // we don't show duplicate entries in dropdowns
    val deduplicatedPresets = remember(realFoodPresets) {
        realFoodPresets.distinctBy { preset ->
            "${ProductionPreset.canonicalPosKey(preset.pointOfSale)}_${preset.presentation.trim().uppercase(Locale.ROOT)}"
        }
    }

    val resolvedUserId = remember(presets) {
        presets.firstOrNull { it.userId.isNotBlank() }?.userId ?: "default_user"
    }
    val boardPrefs = remember(context) {
        context.getSharedPreferences("production_board_selections_prefs", android.content.Context.MODE_PRIVATE)
    }

    // Persistent maps of canonicalKey -> presetId? for Horneadas H1..H6
    // Never resets on recomposition or preset list refreshes; synced with Firestore + SharedPreferences.
    val h1Selections = remember { mutableStateMapOf<String, String?>() }
    val h2Selections = remember { mutableStateMapOf<String, String?>() }
    val h3Selections = remember { mutableStateMapOf<String, String?>() }
    val h4Selections = remember { mutableStateMapOf<String, String?>() }
    val h5Selections = remember { mutableStateMapOf<String, String?>() }
    val h6Selections = remember { mutableStateMapOf<String, String?>() }
    val batchSelectionMaps: Map<Int, SnapshotStateMap<String, String?>> = remember {
        linkedMapOf(
            1 to h1Selections,
            2 to h2Selections,
            3 to h3Selections,
            4 to h4Selections,
            5 to h5Selections,
            6 to h6Selections
        )
    }

    var lastAppliedBoardJson by rememberSaveable { mutableStateOf("") }
    var productionWhatsAppName by rememberSaveable(resolvedUserId) {
        mutableStateOf(
            boardPrefs.getString("board_wa_name_$resolvedUserId", null)?.takeIf { it.isNotBlank() }
                ?: ProductionPreset.DEFAULT_PRODUCTION_WA_NAME
        )
    }
    var productionWhatsAppPhone by rememberSaveable(resolvedUserId) {
        mutableStateOf(
            boardPrefs.getString("board_wa_phone_$resolvedUserId", null)?.takeIf { it.isNotBlank() }
                ?: ProductionPreset.DEFAULT_PRODUCTION_WA_PHONE
        )
    }
    var tableAppearanceEncoded by rememberSaveable(resolvedUserId) {
        mutableStateOf(
            boardPrefs.getString("board_table_style_$resolvedUserId", null)?.takeIf { it.isNotBlank() }
                ?: ProductionTableAppearanceConfig().encode()
        )
    }
    var hiddenComidasCsv by rememberSaveable(resolvedUserId) {
        mutableStateOf(
            boardPrefs.getString("board_hidden_comidas_$resolvedUserId", null).orEmpty()
        )
    }
    var customComidasCsv by rememberSaveable(resolvedUserId) {
        mutableStateOf(
            boardPrefs.getString("board_custom_comidas_$resolvedUserId", null).orEmpty()
        )
    }
    val hiddenComidasList = remember(hiddenComidasCsv) {
        hiddenComidasCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
            .distinctBy { normalizeComidaCatalogKey(it) }
    }
    val customComidasList = remember(customComidasCsv) {
        customComidasCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
            .distinctBy { normalizeComidaCatalogKey(it) }
    }
    val tableAppearanceConfig = remember(tableAppearanceEncoded) {
        ProductionTableAppearanceConfig.decode(tableAppearanceEncoded)
    }

    // Synchronize H1..H6 selections, WhatsApp contact, Table Appearance, and Comida catalog from Firestore (or local cache on cold start),
    // falling back to the initial default ONLY when no saved configuration exists yet.
    LaunchedEffect(boardConfigPreset?.distributionJson, deduplicatedPresets, resolvedUserId) {
        if (deduplicatedPresets.isEmpty()) return@LaunchedEffect
        val cloudJson = boardConfigPreset?.distributionJson?.takeIf { it.isNotBlank() }
        val cachedJson = boardPrefs.getString("board_json_$resolvedUserId", null)?.takeIf { it.isNotBlank() }
        val effectiveJson = cloudJson ?: cachedJson

        val allBatchesEmpty = batchSelectionMaps.values.all { it.isEmpty() }

        if (effectiveJson != null) {
            val decodedName = ProductionPreset.decodeBoardWhatsAppName(effectiveJson)
            if (decodedName.isNotBlank() && decodedName != productionWhatsAppName) {
                productionWhatsAppName = decodedName
                boardPrefs.edit().putString("board_wa_name_$resolvedUserId", decodedName).apply()
            }
            val decodedPhone = ProductionPreset.decodeBoardWhatsAppPhone(effectiveJson)
            if (decodedPhone.isNotBlank() && decodedPhone != productionWhatsAppPhone) {
                productionWhatsAppPhone = decodedPhone
                boardPrefs.edit().putString("board_wa_phone_$resolvedUserId", decodedPhone).apply()
            }
            val decodedStyle = ProductionPreset.decodeBoardTableStyle(effectiveJson)
            if (decodedStyle.isNotBlank() && decodedStyle != tableAppearanceEncoded) {
                tableAppearanceEncoded = decodedStyle
                boardPrefs.edit().putString("board_table_style_$resolvedUserId", decodedStyle).apply()
            }
            if (effectiveJson.contains("|HC:") || effectiveJson != lastAppliedBoardJson) {
                val decodedHidden = ProductionPreset.decodeBoardHiddenComidas(effectiveJson).joinToString(",")
                if (effectiveJson.contains("|HC:") && decodedHidden != hiddenComidasCsv) {
                    hiddenComidasCsv = decodedHidden
                    boardPrefs.edit().putString("board_hidden_comidas_$resolvedUserId", decodedHidden).apply()
                }
            }
            if (effectiveJson.contains("|CC:") || effectiveJson != lastAppliedBoardJson) {
                val decodedCustom = ProductionPreset.decodeBoardCustomComidas(effectiveJson).joinToString(",")
                if (effectiveJson.contains("|CC:") && decodedCustom != customComidasCsv) {
                    customComidasCsv = decodedCustom
                    boardPrefs.edit().putString("board_custom_comidas_$resolvedUserId", decodedCustom).apply()
                }
            }
            val decodedBatches = ProductionPreset.decodeBoardBatchSelections(effectiveJson, deduplicatedPresets)
            if (decodedBatches != null && (effectiveJson != lastAppliedBoardJson || allBatchesEmpty)) {
                batchSelectionMaps.forEach { (batchNum, stateMap) ->
                    stateMap.clear()
                    decodedBatches[batchNum]?.let { stateMap.putAll(it) }
                }
                boardPrefs.edit().putString("board_json_$resolvedUserId", effectiveJson).apply()
                lastAppliedBoardJson = effectiveJson
            }
        } else if (lastAppliedBoardJson.isEmpty() && allBatchesEmpty) {
            val hasColoniaActive = activeProductionPoints.any { it.canonicalKey == "COLONIA" }
            if (hasColoniaActive) {
                val coloPreset = deduplicatedPresets.firstOrNull {
                    ProductionPreset.canonicalPosKey(it.pointOfSale) == "COLONIA" && it.presentation == "64"
                } ?: deduplicatedPresets.firstOrNull {
                    ProductionPreset.canonicalPosKey(it.pointOfSale) == "COLONIA"
                }
                if (coloPreset != null) h1Selections["COLONIA"] = coloPreset.id
            }

            val hasJacoActive = activeProductionPoints.any { it.canonicalKey == "JACO" }
            if (hasJacoActive) {
                val chevPreset = deduplicatedPresets.firstOrNull {
                    ProductionPreset.canonicalPosKey(it.pointOfSale) == "JACO" && it.presentation == "48"
                } ?: deduplicatedPresets.firstOrNull {
                    ProductionPreset.canonicalPosKey(it.pointOfSale) == "JACO"
                }
                if (chevPreset != null) h2Selections["JACO"] = chevPreset.id
            }

            val hasJosueActive = activeProductionPoints.any { it.canonicalKey == "JOSUE" }
            if (hasJosueActive) {
                val josuPreset = deduplicatedPresets.firstOrNull {
                    ProductionPreset.canonicalPosKey(it.pointOfSale) == "JOSUE" && it.presentation == "64"
                } ?: deduplicatedPresets.firstOrNull {
                    ProductionPreset.canonicalPosKey(it.pointOfSale) == "JOSUE"
                }
                if (josuPreset != null) h2Selections["JOSUE"] = josuPreset.id
            }
            lastAppliedBoardJson = "__INITIAL_DEFAULT__"
        }
    }

    val persistFullBoardConfig: (
        whatsappPhone: String,
        whatsappName: String,
        styleEncoded: String,
        hiddenComidas: List<String>,
        customComidas: List<String>
    ) -> Unit = { waPhone, waName, styleEnc, hiddenList, customList ->
        val presetById = deduplicatedPresets.associateBy { it.id }
        val encoded = ProductionPreset.encodeBoardBatchSelections(
            batches = batchSelectionMaps.mapValues { it.value.toMap() },
            presetsById = presetById,
            whatsappPhone = waPhone,
            whatsappName = waName,
            styleEncoded = styleEnc,
            hiddenComidas = hiddenList,
            customComidas = customList
        )
        lastAppliedBoardJson = encoded
        boardPrefs.edit()
            .putString("board_json_$resolvedUserId", encoded)
            .putString("board_hidden_comidas_$resolvedUserId", hiddenList.joinToString(","))
            .putString("board_custom_comidas_$resolvedUserId", customList.joinToString(","))
            .apply()
        onSavePreset(
            ProductionPreset.createBoardConfigPreset(
                userId = resolvedUserId,
                encodedSelectionsJson = encoded
            )
        )
    }

    val persistBoardSelections: () -> Unit = {
        persistFullBoardConfig(
            productionWhatsAppPhone,
            productionWhatsAppName,
            tableAppearanceEncoded,
            hiddenComidasList,
            customComidasList
        )
    }

    val saveProductionWhatsAppContact: (String, String) -> Unit = { newName, newPhone ->
        val cleanedName = newName.trim().ifBlank { ProductionPreset.DEFAULT_PRODUCTION_WA_NAME }
        val cleanedPhone = newPhone.filter { it.isDigit() }.ifBlank { ProductionPreset.DEFAULT_PRODUCTION_WA_PHONE }
        productionWhatsAppName = cleanedName
        productionWhatsAppPhone = cleanedPhone
        boardPrefs.edit()
            .putString("board_wa_name_$resolvedUserId", cleanedName)
            .putString("board_wa_phone_$resolvedUserId", cleanedPhone)
            .apply()
        persistFullBoardConfig(
            cleanedPhone,
            cleanedName,
            tableAppearanceEncoded,
            hiddenComidasList,
            customComidasList
        )
    }

    val saveTableAppearanceConfig: (ProductionTableAppearanceConfig) -> Unit = { newConfig ->
        val encodedStyle = newConfig.encode()
        tableAppearanceEncoded = encodedStyle
        boardPrefs.edit().putString("board_table_style_$resolvedUserId", encodedStyle).apply()
        persistFullBoardConfig(
            productionWhatsAppPhone,
            productionWhatsAppName,
            encodedStyle,
            hiddenComidasList,
            customComidasList
        )
    }

    // Delete a presentation/guiso globally: strips it from ALL saved presets + removes from catalog & tables
    val onDeleteComida: (String) -> Unit = { comidaName ->
        val trimmed = comidaName.trim()
        val targetNorm = normalizeComidaCatalogKey(trimmed)
        if (targetNorm.isNotBlank()) {
            // 1. Clean every existing preset in Firestore that contains this presentation
            realFoodPresets.forEach { preset ->
                val hasKey = preset.distribution.keys.any { normalizeComidaCatalogKey(it) == targetNorm }
                if (hasKey) {
                    val cleanedDist = preset.distribution.filterKeys { normalizeComidaCatalogKey(it) != targetNorm }
                    val updatedPreset = preset.copy(
                        distribution = cleanedDist,
                        totalPieces = cleanedDist.values.sum(),
                        distributionJson = ProductionPreset.encodeDistributionLong(cleanedDist)
                    )
                    onSavePreset(updatedPreset)
                }
            }
            // 2. Remove from customComidas and add to hiddenComidas so it stays deleted everywhere
            val nextCustom = customComidasList.filterNot { normalizeComidaCatalogKey(it) == targetNorm }
            val nextHidden = (hiddenComidasList + trimmed).distinctBy { normalizeComidaCatalogKey(it) }
            customComidasCsv = nextCustom.joinToString(",")
            hiddenComidasCsv = nextHidden.joinToString(",")
            persistFullBoardConfig(
                productionWhatsAppPhone,
                productionWhatsAppName,
                tableAppearanceEncoded,
                nextHidden,
                nextCustom
            )
            Toast.makeText(context, "Presentación \"$trimmed\" eliminada", Toast.LENGTH_SHORT).show()
        }
    }

    // Add a new presentation/guiso to the catalog (also un-hides it if it was previously deleted)
    val onAddComida: (String) -> Unit = { rawName ->
        val trimmed = rawName.trim()
        val norm = normalizeComidaCatalogKey(trimmed)
        if (norm.isNotBlank()) {
            val isDefault = ProductionPreset.DEFAULT_COMIDAS.any { normalizeComidaCatalogKey(it) == norm }
            val nextHidden = hiddenComidasList.filterNot { normalizeComidaCatalogKey(it) == norm }
            val nextCustom = if (isDefault) {
                customComidasList
            } else {
                (customComidasList + trimmed).distinctBy { normalizeComidaCatalogKey(it) }
            }
            hiddenComidasCsv = nextHidden.joinToString(",")
            customComidasCsv = nextCustom.joinToString(",")
            persistFullBoardConfig(
                productionWhatsAppPhone,
                productionWhatsAppName,
                tableAppearanceEncoded,
                nextHidden,
                nextCustom
            )
        }
    }

    val onRestoreComida: (String) -> Unit = { comidaName ->
        val norm = normalizeComidaCatalogKey(comidaName)
        if (norm.isNotBlank()) {
            val nextHidden = hiddenComidasList.filterNot { normalizeComidaCatalogKey(it) == norm }
            hiddenComidasCsv = nextHidden.joinToString(",")
            persistFullBoardConfig(
                productionWhatsAppPhone,
                productionWhatsAppName,
                tableAppearanceEncoded,
                nextHidden,
                customComidasList
            )
            Toast.makeText(context, "Presentación \"$comidaName\" restaurada", Toast.LENGTH_SHORT).show()
        }
    }

    val hiddenDefaultComidas = remember(hiddenComidasList) {
        val hiddenKeys = hiddenComidasList.map { normalizeComidaCatalogKey(it) }.toSet()
        ProductionPreset.DEFAULT_COMIDAS.filter { normalizeComidaCatalogKey(it) in hiddenKeys }
    }

    // Ordered list of active comidas (active defaults + custom comidas, excluding any deleted ones)
    val orderedComidas = remember(deduplicatedPresets, hiddenComidasList, customComidasList) {
        val hiddenKeys = hiddenComidasList.map { normalizeComidaCatalogKey(it) }.toSet()
        val activeDefaults = ProductionPreset.DEFAULT_COMIDAS.filter {
            normalizeComidaCatalogKey(it) !in hiddenKeys
        }
        val presetCustomKeys = deduplicatedPresets
            .flatMap { it.distribution.keys }
            .map { it.trim() }
            .filter { it.isNotBlank() }
        val customKeys = (customComidasList + presetCustomKeys)
            .filter { key ->
                val norm = normalizeComidaCatalogKey(key)
                norm !in hiddenKeys &&
                    ProductionPreset.DEFAULT_COMIDAS.none { normalizeComidaCatalogKey(it) == norm }
            }
            .distinctBy { normalizeComidaCatalogKey(it) }
        activeDefaults + customKeys
    }

    val h1Snapshot = h1Selections.toMap()
    val h2Snapshot = h2Selections.toMap()
    val h3Snapshot = h3Selections.toMap()
    val h4Snapshot = h4Selections.toMap()
    val h5Snapshot = h5Selections.toMap()
    val h6Snapshot = h6Selections.toMap()

    // Compute active columns for Table 1 (Matriz Puntos de Venta) separated per Horneada (H1..H6)
    // so repeated points across batches (e.g. Josue 64 in H1, Josue 48 in H2) stay distinct
    val activePointColumns: List<ActivePointBatchColumn> = remember(
        activeProductionPoints,
        deduplicatedPresets,
        orderedComidas,
        h1Snapshot,
        h2Snapshot,
        h3Snapshot,
        h4Snapshot,
        h5Snapshot,
        h6Snapshot
    ) {
        val presetById = deduplicatedPresets.associateBy { it.id }
        val allBatchSnapshots = listOf(
            1 to h1Snapshot,
            2 to h2Snapshot,
            3 to h3Snapshot,
            4 to h4Snapshot,
            5 to h5Snapshot,
            6 to h6Snapshot
        )
        buildList {
            allBatchSnapshots.forEach { (batchNum, batchMap) ->
                activeProductionPoints.forEach { point ->
                    val selectedPreset = batchMap[point.canonicalKey]?.let { presetById[it] }
                    if (selectedPreset != null) {
                        val dist = orderedComidas.associateWith { comida ->
                            selectedPreset.distribution[comida] ?: 0L
                        }
                        add(
                            ActivePointBatchColumn(
                                batchNumber = batchNum,
                                batchLabel = "H$batchNum",
                                posDisplayName = point.posDisplayName,
                                shortHeader = point.tableHeaderCode,
                                distribution = dist
                            )
                        )
                    }
                }
            }
        }
    }

    // Compute Table 2 (Suma por Horneada): ONLY include horneadas (H1, H2, H3, H4, H5, H6) that have production (totalPieces > 0)
    val activeBatchColumns: List<ActiveBatchColumn> = remember(
        deduplicatedPresets,
        orderedComidas,
        h1Snapshot,
        h2Snapshot,
        h3Snapshot,
        h4Snapshot,
        h5Snapshot,
        h6Snapshot
    ) {
        val presetById = deduplicatedPresets.associateBy { it.id }
        val allBatchSnapshots = listOf(
            1 to h1Snapshot,
            2 to h2Snapshot,
            3 to h3Snapshot,
            4 to h4Snapshot,
            5 to h5Snapshot,
            6 to h6Snapshot
        )
        val nonZeroBatches = allBatchSnapshots.mapNotNull { (batchNum, batchMap) ->
            val selectedPresets = batchMap.values.mapNotNull { id -> id?.let { presetById[it] } }
            val quantitiesByComida = orderedComidas.associateWith { comida ->
                selectedPresets.sumOf { it.distribution[comida] ?: 0L }
            }
            val totalPieces = quantitiesByComida.values.sum()
            if (totalPieces > 0L) {
                ActiveBatchColumn(
                    batchNumber = batchNum,
                    headerLabel = "H$batchNum",
                    quantitiesByComida = quantitiesByComida,
                    totalPieces = totalPieces
                )
            } else {
                null
            }
        }

        nonZeroBatches.ifEmpty {
            listOf(
                ActiveBatchColumn(
                    batchNumber = 1,
                    headerLabel = "H1",
                    quantitiesByComida = orderedComidas.associateWith { 0L },
                    totalPieces = 0L
                )
            )
        }
    }

    // Full-screen HD table dialog when user clicks on either table.
    if (fullScreenTable != FullScreenProductionTable.NONE) {
        Dialog(
            onDismissRequest = { fullScreenTable = FullScreenProductionTable.NONE },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("production_fullscreen_table_dialog")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { fullScreenTable = FullScreenProductionTable.NONE }
                        .padding(
                            start = 14.dp,
                            end = 14.dp,
                            top = if (ProductionFireTimerManager.isTimerActive) 74.dp else 20.dp,
                            bottom = 20.dp
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 640.dp)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        val title = if (fullScreenTable == FullScreenProductionTable.BY_POINT) {
                            "MATRIZ PUNTOS DE VENTA HD (TOCA PARA CERRAR)"
                        } else {
                            "SUMA POR HORNEADA HD (TOCA PARA CERRAR)"
                        }
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (fullScreenTable == FullScreenProductionTable.BY_POINT) {
                            ProductionMatrixByPointTable(
                                comidas = orderedComidas,
                                pointColumns = activePointColumns,
                                appearanceConfig = tableAppearanceConfig,
                                isFullScreen = true,
                                onClick = { fullScreenTable = FullScreenProductionTable.NONE }
                            )
                        } else {
                            ProductionSumByBatchTable(
                                comidas = orderedComidas,
                                activeBatchColumns = activeBatchColumns,
                                appearanceConfig = tableAppearanceConfig,
                                isFullScreen = true,
                                onClick = { fullScreenTable = FullScreenProductionTable.NONE }
                            )
                        }
                    }
                }
            }
        }
    }

    // "Generar Producción" Selector Dialog (supports H1..H6 horneadas without duplicates)
    if (showGeneratorSelectorDialog) {
        ProductionSelectorModal(
            activePoints = activeProductionPoints,
            presets = deduplicatedPresets,
            batchSelectionMaps = batchSelectionMaps,
            onPersistSelections = persistBoardSelections,
            onDismiss = {
                persistBoardSelections()
                showGeneratorSelectorDialog = false
            },
            onOpenDatabase = {
                persistBoardSelections()
                showGeneratorSelectorDialog = false
                showDatabaseDialog = true
            }
        )
    }

    // Database Management Modal ("Icono de Base de Datos")
    if (showDatabaseDialog) {
        ProductionDatabaseModal(
            presets = deduplicatedPresets,
            activePoints = activeProductionPoints,
            orderedComidas = orderedComidas,
            hiddenDefaultComidas = hiddenDefaultComidas,
            onDismiss = { showDatabaseDialog = false },
            onAddPresetForPoint = { posCode ->
                editingPreset = null
                cloningPreset = null
                presetAiAutoTrigger = ProductionAiScanLaunchTrigger.NONE
                presetDefaultPosCode = posCode
                showCreatePresetDialog = true
            },
            onAddPresetFromAiScan = { posCode, trigger ->
                editingPreset = null
                cloningPreset = null
                presetDefaultPosCode = posCode
                presetAiAutoTrigger = trigger
                showCreatePresetDialog = true
            },
            onDuplicatePreset = { sourcePreset ->
                editingPreset = null
                cloningPreset = sourcePreset
                presetAiAutoTrigger = ProductionAiScanLaunchTrigger.NONE
                presetDefaultPosCode = ProductionPreset.selectorCodeForPoint(sourcePreset.pointOfSale)
                showCreatePresetDialog = true
            },
            onEditPreset = { preset ->
                cloningPreset = null
                presetAiAutoTrigger = ProductionAiScanLaunchTrigger.NONE
                editingPreset = preset
            },
            onDeletePreset = onDeletePreset,
            onAddComida = onAddComida,
            onDeleteComida = onDeleteComida,
            onRestoreComida = onRestoreComida
        )
    }

    if (showCreatePresetDialog || editingPreset != null || cloningPreset != null) {
        ProductionPresetEditorDialog(
            initialPreset = editingPreset,
            cloneSourcePreset = cloningPreset,
            initialPointCode = presetDefaultPosCode,
            initialAiAutoTrigger = presetAiAutoTrigger,
            onAiAutoTriggerConsumed = { presetAiAutoTrigger = ProductionAiScanLaunchTrigger.NONE },
            activePoints = activeProductionPoints,
            orderedComidas = orderedComidas,
            whatsappPhone = productionWhatsAppPhone,
            onDeleteComidaFromCatalog = onDeleteComida,
            onAddComidaToCatalog = onAddComida,
            onDismiss = {
                showCreatePresetDialog = false
                editingPreset = null
                cloningPreset = null
                presetDefaultPosCode = null
                presetAiAutoTrigger = ProductionAiScanLaunchTrigger.NONE
            },
            onSave = { updated ->
                onSavePreset(updated)
                showCreatePresetDialog = false
                editingPreset = null
                cloningPreset = null
                presetDefaultPosCode = null
                presetAiAutoTrigger = ProductionAiScanLaunchTrigger.NONE
            },
            onDelete = { id ->
                onDeletePreset(id)
                showCreatePresetDialog = false
                editingPreset = null
                cloningPreset = null
                presetDefaultPosCode = null
                presetAiAutoTrigger = ProductionAiScanLaunchTrigger.NONE
            }
        )
    }

    if (showWhatsAppOrdersDialog) {
        val existingPediTotalsByBatch = remember(batchSelectionMaps, deduplicatedPresets) {
            val byId = deduplicatedPresets.associateBy { it.id }
            (1..6).associateWith { batchNum ->
                val pediId = batchSelectionMaps[batchNum]?.get("PEDIDOS")
                pediId?.let { byId[it]?.distribution?.values?.sum() } ?: 0L
            }
        }
        WhatsAppOrdersProductionDialog(
            orderedComidas = orderedComidas,
            whatsappPhone = productionWhatsAppPhone,
            existingPediTotalsByBatch = existingPediTotalsByBatch,
            onApplyToProduction = { targetBatch, totalsByComida, mergeWithExistingPedi, ordersCount, _ ->
                val byId = deduplicatedPresets.associateBy { it.id }
                val targetMap = batchSelectionMaps[targetBatch]
                val existingPreset = targetMap?.get("PEDIDOS")?.let { byId[it] }

                val mergedDistribution = linkedMapOf<String, Long>()
                if (mergeWithExistingPedi && existingPreset != null) {
                    existingPreset.distribution.forEach { (k, v) ->
                        if (v > 0L) mergedDistribution[k] = (mergedDistribution[k] ?: 0L) + v
                    }
                }
                totalsByComida.forEach { (k, v) ->
                    if (v > 0L) mergedDistribution[k] = (mergedDistribution[k] ?: 0L) + v
                }

                val totalPieces = mergedDistribution.values.sum()
                val dateTag = SimpleDateFormat("dd/MM", Locale("es", "MX")).format(Date())
                val presentationLabel = if (mergeWithExistingPedi && existingPreset != null) {
                    "WA $dateTag + $ordersCount ($totalPieces pz)".take(78)
                } else {
                    "WA $dateTag ($ordersCount ped)".take(78)
                }

                val newPreset = ProductionPreset(
                    id = UUID.randomUUID().toString(),
                    userId = resolvedUserId,
                    pointOfSale = "PEDI",
                    pointName = "PEDI",
                    presentationLabel = presentationLabel,
                    presentation = presentationLabel,
                    totalPieces = totalPieces,
                    distribution = mergedDistribution,
                    distributionJson = ProductionPreset.encodeDistributionLong(mergedDistribution)
                ).normalized()

                onSavePreset(newPreset)

                // Immediately assign the new PEDI preset to the selected horneada and sync board config
                if (targetMap != null) {
                    targetMap["PEDIDOS"] = newPreset.id
                }
                val presetByIdWithNew = byId + (newPreset.id to newPreset)
                val encoded = ProductionPreset.encodeBoardBatchSelections(
                    batches = batchSelectionMaps.mapValues { it.value.toMap() },
                    presetsById = presetByIdWithNew,
                    whatsappPhone = productionWhatsAppPhone,
                    whatsappName = productionWhatsAppName,
                    styleEncoded = tableAppearanceEncoded
                )
                lastAppliedBoardJson = encoded
                boardPrefs.edit().putString("board_json_$resolvedUserId", encoded).apply()
                onSavePreset(
                    ProductionPreset.createBoardConfigPreset(
                        userId = resolvedUserId,
                        encodedSelectionsJson = encoded
                    )
                )

                Toast.makeText(
                    context,
                    "Pedidos sumados a H$targetBatch ($totalPieces pz)",
                    Toast.LENGTH_SHORT
                ).show()
                showWhatsAppOrdersDialog = false
            },
            onDismiss = { showWhatsAppOrdersDialog = false }
        )
    }

    if (showShareWhatsAppDialog) {
        ProductionShareWhatsAppDialog(
            whatsappName = productionWhatsAppName,
            whatsappPhone = productionWhatsAppPhone,
            onSaveWhatsAppContact = saveProductionWhatsAppContact,
            comidas = orderedComidas,
            pointColumns = activePointColumns,
            activeBatchColumns = activeBatchColumns,
            appearanceConfig = tableAppearanceConfig,
            onDismiss = { showShareWhatsAppDialog = false }
        )
    }

    if (showAppearanceDialog) {
        ProductionTableAppearanceDialog(
            initialConfig = tableAppearanceConfig,
            onSaveConfig = saveTableAppearanceConfig,
            onDismiss = { showAppearanceDialog = false }
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("production_screen_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Top Control Bar with "Generar Producción", "Configuración", "Base", "Compartir" and WhatsApp Module
            item(key = "production_top_controls") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Tablas de Producción",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Table Appearance Settings Button ("Botón de Configuración")
                                FilledTonalIconButton(
                                    onClick = { showAppearanceDialog = true },
                                    modifier = Modifier
                                        .size(46.dp)
                                        .testTag("production_table_settings_icon_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Settings,
                                        contentDescription = "Configurar apariencia de tablas"
                                    )
                                }

                                // Database Button (Icono de Base de Datos)
                                FilledTonalIconButton(
                                    onClick = { showDatabaseDialog = true },
                                    modifier = Modifier
                                        .size(46.dp)
                                        .testTag("production_database_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Storage,
                                        contentDescription = "Base de datos de presentaciones y puntos de venta"
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { showGeneratorSelectorDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF2E7D32),
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("open_production_selector_button")
                            ) {
                                Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Generar Tabla",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            FilledTonalButton(
                                onClick = { showWhatsAppOrdersDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = Color(0xFF25D366).copy(alpha = 0.18f),
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("open_whatsapp_orders_parser_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color(0xFF16A34A),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Pedidos WA",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // WhatsApp Contact Registration Module + "Compartir" Action Button
                        ProductionWhatsAppNumberModule(
                            whatsappName = productionWhatsAppName,
                            whatsappPhone = productionWhatsAppPhone,
                            onSaveWhatsAppContact = saveProductionWhatsAppContact,
                            onClickShareTables = { showShareWhatsAppDialog = true }
                        )
                    }
                }
            }

            // 2. Table 1: MATRIZ PUNTOS DE VENTA (Click to open Full-Screen)
            item(key = "production_table_by_points") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("production_by_point_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0A0A0A)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { fullScreenTable = FullScreenProductionTable.BY_POINT },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "MATRIZ PUNTOS DE VENTA",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Default.Fullscreen,
                                contentDescription = "Pantalla completa",
                                tint = tableAppearanceConfig.colorTheme.accentColor,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        ProductionMatrixByPointTable(
                            comidas = orderedComidas,
                            pointColumns = activePointColumns,
                            appearanceConfig = tableAppearanceConfig,
                            isFullScreen = false,
                            onClick = { fullScreenTable = FullScreenProductionTable.BY_POINT }
                        )
                    }
                }
            }

            // 3. Table 2: SUMA POR HORNEADA (Click to open Full-Screen)
            item(key = "production_table_by_batch") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("production_by_batch_card"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0A0A0A)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { fullScreenTable = FullScreenProductionTable.BY_BATCH },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "SUMA POR HORNEADA",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Default.Fullscreen,
                                contentDescription = "Pantalla completa",
                                tint = tableAppearanceConfig.colorTheme.accentColor,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        ProductionSumByBatchTable(
                            comidas = orderedComidas,
                            activeBatchColumns = activeBatchColumns,
                            appearanceConfig = tableAppearanceConfig,
                            isFullScreen = false,
                            onClick = { fullScreenTable = FullScreenProductionTable.BY_BATCH }
                        )
                    }
                }
            }
        }

        // Bottom Floating Action Buttons: Auto-load Pending Incomes per Point + Stopwatch-Timer
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExtendedFloatingActionButton(
                onClick = {
                    val entriesByBatchPoint = activePointColumns.mapNotNull { col ->
                        val totalPieces = col.distribution.values.sum()
                        if (totalPieces > 0L) col.posDisplayName to totalPieces else null
                    }
                    onLoadProductionAsPendingIncomes(entriesByBatchPoint)
                },
                icon = {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                        contentDescription = "Cargar producción como ingresos pendientes"
                    )
                },
                text = {
                    Text(
                        text = "Cargar Ingresos",
                        fontWeight = FontWeight.ExtraBold
                    )
                },
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.testTag("production_load_pending_incomes_fab")
            )

            // Isolated in its own leaf Composable so timer state never recomposes ProductionScreen
            ProductionFireTimerFab(
                modifier = Modifier.testTag("production_fire_timer_fab")
            )
        }
    }
}

@Composable
private fun ProductionFireTimerFab(
    modifier: Modifier = Modifier
) {
    val isTimerActive = ProductionFireTimerManager.isTimerActive
    val elapsedStr = if (isTimerActive) {
        ProductionFireTimerManager.formatStopwatchSeconds(ProductionFireTimerManager.elapsedSeconds)
    } else {
        ""
    }
    ExtendedFloatingActionButton(
        onClick = { ProductionFireTimerManager.openSelectorModal() },
        icon = {
            Icon(
                imageVector = if (isTimerActive) Icons.Default.LocalFireDepartment else Icons.Default.Timer,
                contentDescription = "Temporizador de producción"
            )
        },
        text = {
            Text(
                text = if (isTimerActive) "Cronómetro $elapsedStr" else "Cronómetro",
                fontFamily = if (isTimerActive) JetBrainsMonoFamily else null,
                fontWeight = FontWeight.ExtraBold
            )
        },
        containerColor = if (isTimerActive) Color(0xFFEA580C) else MaterialTheme.colorScheme.primary,
        contentColor = if (isTimerActive) Color.White else MaterialTheme.colorScheme.onPrimary,
        modifier = modifier
    )
}

/**
 * Renders Table 1: MATRIZ PUNTOS DE VENTA honoring the user's [appearanceConfig]
 * (typography, font size, italic, bold, uppercase, underline headers, row density, and color theme).
 */
@Composable
private fun ProductionMatrixByPointTable(
    comidas: List<String>,
    pointColumns: List<ActivePointBatchColumn>,
    appearanceConfig: ProductionTableAppearanceConfig,
    isFullScreen: Boolean,
    onClick: () -> Unit
) {
    val density = appearanceConfig.rowDensity
    val rowHeight = (if (isFullScreen) density.fullScreenRowHeightDp else density.rowHeightDp).dp
    val baseSp = appearanceConfig.baseFontSizeSp.coerceIn(12, 24)
    val fontSize = (if (isFullScreen) baseSp + 3 else baseSp).sp
    val numberFontSize = (if (isFullScreen) baseSp + 4 else baseSp + 1).sp
    val headerFontSize = (if (isFullScreen) baseSp + 4 else baseSp + 1).sp

    val fontFamily = appearanceConfig.fontOption.composeFontFamily
    val fontStyle = appearanceConfig.composeFontStyle
    val bodyWeight = appearanceConfig.bodyFontWeight
    val headerWeight = appearanceConfig.headerFontWeight
    val headerDecoration = appearanceConfig.headerTextDecoration
    val theme = appearanceConfig.colorTheme
    val borderColor = theme.borderColor
    val batchSeparatorColor = theme.accentColor.copy(alpha = 0.85f)
    val comidaWeight = maxOf(1.95f, pointColumns.size.coerceAtLeast(1) * 0.36f).coerceAtMost(2.85f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderColor.copy(alpha = 0.8f))
            .clickable { onClick() }
            .testTag("matrix_points_table")
    ) {
        // Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight)
                .background(theme.headerBgColor)
        ) {
            TableCell(
                text = appearanceConfig.formatCellText("Comidas"),
                weight = comidaWeight,
                rowHeight = rowHeight,
                backgroundColor = theme.headerBgColor,
                textColor = theme.headerTextColor,
                fontFamily = fontFamily,
                fontSize = headerFontSize,
                fontWeight = headerWeight,
                fontStyle = fontStyle,
                textDecoration = headerDecoration,
                textAlign = TextAlign.Start,
                borderColor = borderColor
            )
            if (pointColumns.isEmpty()) {
                TableCell(
                    text = "SIN PUNTOS",
                    weight = 1f,
                    rowHeight = rowHeight,
                    backgroundColor = theme.headerBgColor,
                    textColor = theme.headerTextColor,
                    fontFamily = fontFamily,
                    fontSize = headerFontSize,
                    fontWeight = headerWeight,
                    fontStyle = fontStyle,
                    textDecoration = headerDecoration,
                    textAlign = TextAlign.Center,
                    borderColor = borderColor
                )
            } else {
                pointColumns.forEachIndexed { cIdx, col ->
                    if (cIdx > 0 && col.batchNumber != pointColumns[cIdx - 1].batchNumber) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(rowHeight)
                                .background(batchSeparatorColor)
                        )
                    }
                    TableCell(
                        text = appearanceConfig.formatCellText(col.shortHeader),
                        weight = 1f,
                        rowHeight = rowHeight,
                        backgroundColor = theme.headerBgColor,
                        textColor = theme.headerTextColor,
                        fontFamily = fontFamily,
                        fontSize = headerFontSize,
                        fontWeight = headerWeight,
                        fontStyle = fontStyle,
                        textDecoration = headerDecoration,
                        textAlign = TextAlign.Center,
                        borderColor = borderColor
                    )
                }
            }
        }

        // Body Rows for each Comida
        comidas.forEachIndexed { idx, comida ->
            val isEven = idx % 2 == 0
            val comidaBg = if (isEven) theme.comidaEvenBgColor else theme.comidaOddBgColor
            val valueBg = if (isEven) theme.valueEvenBgColor else theme.valueOddBgColor

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(rowHeight)
            ) {
                TableCell(
                    text = appearanceConfig.formatCellText(comida),
                    weight = comidaWeight,
                    rowHeight = rowHeight,
                    backgroundColor = comidaBg,
                    textColor = theme.bodyTextColor,
                    fontFamily = fontFamily,
                    fontSize = fontSize,
                    fontWeight = bodyWeight,
                    fontStyle = fontStyle,
                    textDecoration = TextDecoration.None,
                    textAlign = TextAlign.Start,
                    borderColor = borderColor
                )
                if (pointColumns.isEmpty()) {
                    TableCell(
                        text = "0",
                        weight = 1f,
                        rowHeight = rowHeight,
                        backgroundColor = valueBg,
                        textColor = theme.bodyTextColor,
                        fontFamily = fontFamily,
                        fontSize = numberFontSize,
                        fontWeight = bodyWeight,
                        fontStyle = fontStyle,
                        textDecoration = TextDecoration.None,
                        textAlign = TextAlign.Center,
                        borderColor = borderColor
                    )
                } else {
                    pointColumns.forEachIndexed { cIdx, col ->
                        if (cIdx > 0 && col.batchNumber != pointColumns[cIdx - 1].batchNumber) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(rowHeight)
                                    .background(batchSeparatorColor)
                            )
                        }
                        val qty = col.distribution[comida] ?: 0L
                        TableCell(
                            text = qty.toString(),
                            weight = 1f,
                            rowHeight = rowHeight,
                            backgroundColor = valueBg,
                            textColor = theme.bodyTextColor,
                            fontFamily = fontFamily,
                            fontSize = numberFontSize,
                            fontWeight = bodyWeight,
                            fontStyle = fontStyle,
                            textDecoration = TextDecoration.None,
                            textAlign = TextAlign.Center,
                            borderColor = borderColor
                        )
                    }
                }
            }
        }

        // Footer Row: Total per Point of Sale (per Horneada)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight)
                .background(theme.headerBgColor)
        ) {
            TableCell(
                text = appearanceConfig.formatCellText("Total"),
                weight = comidaWeight,
                rowHeight = rowHeight,
                backgroundColor = theme.headerBgColor,
                textColor = theme.headerTextColor,
                fontFamily = fontFamily,
                fontSize = headerFontSize,
                fontWeight = headerWeight,
                fontStyle = fontStyle,
                textDecoration = TextDecoration.None,
                textAlign = TextAlign.Start,
                borderColor = borderColor
            )
            if (pointColumns.isEmpty()) {
                TableCell(
                    text = "0",
                    weight = 1f,
                    rowHeight = rowHeight,
                    backgroundColor = theme.headerBgColor,
                    textColor = theme.headerTextColor,
                    fontFamily = fontFamily,
                    fontSize = headerFontSize,
                    fontWeight = headerWeight,
                    fontStyle = fontStyle,
                    textDecoration = TextDecoration.None,
                    textAlign = TextAlign.Center,
                    borderColor = borderColor
                )
            } else {
                pointColumns.forEachIndexed { cIdx, col ->
                    if (cIdx > 0 && col.batchNumber != pointColumns[cIdx - 1].batchNumber) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(rowHeight)
                                .background(batchSeparatorColor)
                        )
                    }
                    val colTotal = col.distribution.values.sum()
                    TableCell(
                        text = colTotal.toString(),
                        weight = 1f,
                        rowHeight = rowHeight,
                        backgroundColor = theme.headerBgColor,
                        textColor = theme.headerTextColor,
                        fontFamily = fontFamily,
                        fontSize = headerFontSize,
                        fontWeight = headerWeight,
                        fontStyle = fontStyle,
                        textDecoration = TextDecoration.None,
                        textAlign = TextAlign.Center,
                        borderColor = borderColor
                    )
                }
            }
        }
    }
}

/**
 * Renders Table 2: SUMA POR HORNEADA honoring the user's [appearanceConfig]
 * and displaying ONLY the horneadas ([activeBatchColumns]) that have production.
 */
@Composable
private fun ProductionSumByBatchTable(
    comidas: List<String>,
    activeBatchColumns: List<ActiveBatchColumn>,
    appearanceConfig: ProductionTableAppearanceConfig,
    isFullScreen: Boolean,
    onClick: () -> Unit
) {
    val density = appearanceConfig.rowDensity
    val rowHeight = (if (isFullScreen) density.fullScreenRowHeightDp else density.rowHeightDp).dp
    val baseSp = appearanceConfig.baseFontSizeSp.coerceIn(12, 24)
    val fontSize = (if (isFullScreen) baseSp + 3 else baseSp).sp
    val numberFontSize = (if (isFullScreen) baseSp + 4 else baseSp + 1).sp
    val headerFontSize = (if (isFullScreen) baseSp + 4 else baseSp + 1).sp

    val fontFamily = appearanceConfig.fontOption.composeFontFamily
    val fontStyle = appearanceConfig.composeFontStyle
    val bodyWeight = appearanceConfig.bodyFontWeight
    val headerWeight = appearanceConfig.headerFontWeight
    val headerDecoration = appearanceConfig.headerTextDecoration
    val theme = appearanceConfig.colorTheme
    val borderColor = theme.borderColor

    val columnsToRender = remember(activeBatchColumns, comidas) {
        val nonZero = activeBatchColumns.filter { it.totalPieces > 0L }
        nonZero.ifEmpty {
            listOf(
                activeBatchColumns.firstOrNull() ?: ActiveBatchColumn(
                    batchNumber = 1,
                    headerLabel = "H1",
                    quantitiesByComida = comidas.associateWith { 0L },
                    totalPieces = 0L
                )
            )
        }
    }

    fun formatCarteras(totalPieces: Long): String {
        val ratio = totalPieces.toDouble() / 16.0
        return if (totalPieces % 16L == 0L) {
            (totalPieces / 16L).toString()
        } else {
            String.format(Locale.US, "%.1f", ratio)
        }
    }

    val comidaWeight = maxOf(1.95f, columnsToRender.size.coerceAtLeast(1) * 0.42f).coerceAtMost(2.85f)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderColor.copy(alpha = 0.8f))
            .clickable { onClick() }
            .testTag("sum_by_batch_table")
    ) {
        // Header Row (Comidas + ONLY active Horneadas with production)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight)
                .background(theme.headerBgColor)
        ) {
            TableCell(
                text = appearanceConfig.formatCellText("Comidas"),
                weight = comidaWeight,
                rowHeight = rowHeight,
                backgroundColor = theme.headerBgColor,
                textColor = theme.headerTextColor,
                fontFamily = fontFamily,
                fontSize = headerFontSize,
                fontWeight = headerWeight,
                fontStyle = fontStyle,
                textDecoration = headerDecoration,
                textAlign = TextAlign.Start,
                borderColor = borderColor
            )
            columnsToRender.forEach { batchCol ->
                TableCell(
                    text = appearanceConfig.formatCellText(batchCol.headerLabel),
                    weight = 1f,
                    rowHeight = rowHeight,
                    backgroundColor = theme.headerBgColor,
                    textColor = theme.headerTextColor,
                    fontFamily = fontFamily,
                    fontSize = headerFontSize,
                    fontWeight = headerWeight,
                    fontStyle = fontStyle,
                    textDecoration = headerDecoration,
                    textAlign = TextAlign.Center,
                    borderColor = borderColor
                )
            }
        }

        // Body Rows
        comidas.forEachIndexed { idx, comida ->
            val isEven = idx % 2 == 0
            val comidaBg = if (isEven) theme.comidaEvenBgColor else theme.comidaOddBgColor
            val valueBg = if (isEven) theme.valueEvenBgColor else theme.valueOddBgColor

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(rowHeight)
            ) {
                TableCell(
                    text = appearanceConfig.formatCellText(comida),
                    weight = comidaWeight,
                    rowHeight = rowHeight,
                    backgroundColor = comidaBg,
                    textColor = theme.bodyTextColor,
                    fontFamily = fontFamily,
                    fontSize = fontSize,
                    fontWeight = bodyWeight,
                    fontStyle = fontStyle,
                    textDecoration = TextDecoration.None,
                    textAlign = TextAlign.Start,
                    borderColor = borderColor
                )
                columnsToRender.forEach { batchCol ->
                    val qty = batchCol.quantitiesByComida[comida] ?: 0L
                    TableCell(
                        text = qty.toString(),
                        weight = 1f,
                        rowHeight = rowHeight,
                        backgroundColor = valueBg,
                        textColor = theme.bodyTextColor,
                        fontFamily = fontFamily,
                        fontSize = numberFontSize,
                        fontWeight = bodyWeight,
                        fontStyle = fontStyle,
                        textDecoration = TextDecoration.None,
                        textAlign = TextAlign.Center,
                        borderColor = borderColor
                    )
                }
            }
        }

        // Footer Row 1: Pzs Totales
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight)
                .background(theme.headerBgColor)
        ) {
            TableCell(
                text = appearanceConfig.formatCellText("Pzs Totales"),
                weight = comidaWeight,
                rowHeight = rowHeight,
                backgroundColor = theme.headerBgColor,
                textColor = theme.headerTextColor,
                fontFamily = fontFamily,
                fontSize = headerFontSize,
                fontWeight = headerWeight,
                fontStyle = fontStyle,
                textDecoration = TextDecoration.None,
                textAlign = TextAlign.Start,
                borderColor = borderColor
            )
            columnsToRender.forEach { batchCol ->
                TableCell(
                    text = batchCol.totalPieces.toString(),
                    weight = 1f,
                    rowHeight = rowHeight,
                    backgroundColor = theme.headerBgColor,
                    textColor = theme.headerTextColor,
                    fontFamily = fontFamily,
                    fontSize = headerFontSize,
                    fontWeight = headerWeight,
                    fontStyle = fontStyle,
                    textDecoration = TextDecoration.None,
                    textAlign = TextAlign.Center,
                    borderColor = borderColor
                )
            }
        }

        // Footer Row 2: Carteras (16pz)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight)
                .background(theme.headerBgColor)
        ) {
            TableCell(
                text = appearanceConfig.formatCellText("Carteras (16pz)"),
                weight = comidaWeight,
                rowHeight = rowHeight,
                backgroundColor = theme.headerBgColor,
                textColor = theme.accentColor,
                fontFamily = fontFamily,
                fontSize = headerFontSize,
                fontWeight = headerWeight,
                fontStyle = fontStyle,
                textDecoration = TextDecoration.None,
                textAlign = TextAlign.Start,
                borderColor = borderColor
            )
            columnsToRender.forEach { batchCol ->
                TableCell(
                    text = formatCarteras(batchCol.totalPieces),
                    weight = 1f,
                    rowHeight = rowHeight,
                    backgroundColor = theme.headerBgColor,
                    textColor = theme.accentColor,
                    fontFamily = fontFamily,
                    fontSize = headerFontSize,
                    fontWeight = headerWeight,
                    fontStyle = fontStyle,
                    textDecoration = TextDecoration.None,
                    textAlign = TextAlign.Center,
                    borderColor = borderColor
                )
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.TableCell(
    text: String,
    weight: Float,
    rowHeight: Dp,
    backgroundColor: Color,
    textColor: Color,
    fontFamily: FontFamily,
    fontSize: TextUnit,
    fontWeight: FontWeight,
    fontStyle: FontStyle,
    textDecoration: TextDecoration,
    textAlign: TextAlign,
    borderColor: Color
) {
    var fittedFontSize by remember(text, fontSize, weight) { mutableStateOf(fontSize) }

    Box(
        modifier = Modifier
            .weight(weight)
            .height(rowHeight)
            .background(backgroundColor)
            .border(0.5.dp, borderColor)
            .padding(horizontal = if (textAlign == TextAlign.Start) 6.dp else 2.dp),
        contentAlignment = if (textAlign == TextAlign.Start) Alignment.CenterStart else Alignment.Center
    ) {
        Text(
            text = text,
            color = textColor,
            fontFamily = fontFamily,
            fontSize = fittedFontSize,
            fontWeight = fontWeight,
            fontStyle = fontStyle,
            textDecoration = textDecoration,
            textAlign = textAlign,
            softWrap = false,
            maxLines = 1,
            overflow = TextOverflow.Clip,
            onTextLayout = { layoutResult ->
                if ((layoutResult.hasVisualOverflow || layoutResult.didOverflowWidth) && fittedFontSize.value > 8.5f) {
                    fittedFontSize = (fittedFontSize.value - 0.75f).coerceAtLeast(8.5f).sp
                }
            }
        )
    }
}

/**
 * Modal ("Generar Producción" with Punto | H1 | H2 | H3... dropdowns),
 * showing ONLY active registered Points of Sale without duplicates and allowing up to H6 horneadas.
 */
@Composable
private fun ProductionSelectorModal(
    activePoints: List<ActiveProductionPoint>,
    presets: List<ProductionPreset>,
    batchSelectionMaps: Map<Int, SnapshotStateMap<String, String?>>,
    onPersistSelections: () -> Unit,
    onDismiss: () -> Unit,
    onOpenDatabase: () -> Unit
) {
    val highestUsedBatch = remember(batchSelectionMaps) {
        batchSelectionMaps.entries
            .filter { (_, map) -> map.values.any { !it.isNullOrBlank() } }
            .maxOfOrNull { it.key }
            ?.coerceAtLeast(2)
            ?: 2
    }
    var visibleBatchCount by rememberSaveable { mutableIntStateOf(highestUsedBatch.coerceIn(2, 6)) }

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 580.dp
    ) { maxAvailableHeight ->
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxAvailableHeight)
                .testTag("production_selector_modal"),
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF2B2B2B)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                // Pinned Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Generar Producción",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = Color(0xFFEF4444)
                        )
                    }
                }

                HorizontalDivider(color = Color(0xFF3F3F46))

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Controls to add/remove extra Horneadas (H3, H4, H5, H6)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Horneadas: H1–H$visibleBatchCount",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFD1D5DB),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (visibleBatchCount > 2) {
                                OutlinedButton(
                                    onClick = {
                                        batchSelectionMaps[visibleBatchCount]?.clear()
                                        visibleBatchCount = (visibleBatchCount - 1).coerceAtLeast(2)
                                        onPersistSelections()
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, Color(0xFF6B7280)),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Remove,
                                        contentDescription = "Quitar horneada",
                                        tint = Color(0xFFFCA5A5),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "H$visibleBatchCount",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFCA5A5),
                                        maxLines = 1
                                    )
                                }
                            }
                            if (visibleBatchCount < 6) {
                                FilledTonalButton(
                                    onClick = {
                                        visibleBatchCount = (visibleBatchCount + 1).coerceAtMost(6)
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .height(34.dp)
                                        .testTag("add_horneada_column_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Agregar horneada",
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "+ H${visibleBatchCount + 1}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Selector Table Header: Punto | H1 | H2 | H3 | (H4..H6)
                    val horizontalScrollState = rememberScrollState()
                    val needsHorizontalScroll = visibleBatchCount > 3

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, Color(0xFF4B5563), RoundedCornerShape(10.dp))
                            .let { baseMod ->
                                if (needsHorizontalScroll) {
                                    baseMod.horizontalScroll(horizontalScrollState)
                                } else {
                                    baseMod
                                }
                            }
                    ) {
                        val rowModifier = if (needsHorizontalScroll) {
                            Modifier.width((110 + visibleBatchCount * 96).dp)
                        } else {
                            Modifier.fillMaxWidth()
                        }

                        Row(
                            modifier = rowModifier
                                .background(Color(0xFF141414))
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Punto",
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                modifier = Modifier.weight(1.25f),
                                textAlign = TextAlign.Center
                            )
                            for (batchNum in 1..visibleBatchCount) {
                                Text(
                                    text = "H$batchNum",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    modifier = Modifier.weight(1f),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        activePoints.forEach { point ->
                            val pointPresets = presets.filter {
                                ProductionPreset.canonicalPosKey(it.pointOfSale) == point.canonicalKey
                            }.ifEmpty { presets }

                            HorizontalDivider(color = Color(0xFF3F3F46))
                            Row(
                                modifier = rowModifier
                                    .background(Color(0xFF262626))
                                    .padding(vertical = 9.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1.25f),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = point.selectorCode,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        textAlign = TextAlign.Center
                                    )
                                    if (!point.selectorCode.equals(point.posDisplayName, ignoreCase = true)) {
                                        Text(
                                            text = point.posDisplayName,
                                            color = Color(0xFF9CA3AF),
                                            fontSize = 11.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }

                                for (batchNum in 1..visibleBatchCount) {
                                    val batchMap = batchSelectionMaps[batchNum]
                                    BatchDropdownCell(
                                        selectedPresetId = batchMap?.get(point.canonicalKey),
                                        availablePresets = pointPresets,
                                        onSelectPreset = { id ->
                                            if (batchMap != null) {
                                                if (id == null) {
                                                    batchMap.remove(point.canonicalKey)
                                                } else {
                                                    batchMap[point.canonicalKey] = id
                                                }
                                                onPersistSelections()
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = Color(0xFF3F3F46))

                // Pinned Footer
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onOpenDatabase,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                Icons.Default.Storage,
                                contentDescription = null,
                                tint = Color(0xFF93C5FD),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Base de Datos",
                                color = Color(0xFF93C5FD),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        TextButton(
                            onClick = {
                                batchSelectionMaps.values.forEach { it.clear() }
                                onPersistSelections()
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Limpiar",
                                color = Color(0xFFFCA5A5),
                                maxLines = 1
                            )
                        }
                    }

                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF2E7D32),
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("confirm_generate_production_tables_button")
                    ) {
                        Text(
                            text = "Generar Tablas",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BatchDropdownCell(
    selectedPresetId: String?,
    availablePresets: List<ProductionPreset>,
    onSelectPreset: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedPreset = availablePresets.find { it.id == selectedPresetId }

    Box(modifier = modifier) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .clickable { expanded = true },
            shape = RoundedCornerShape(6.dp),
            color = Color(0xFF333333),
            border = BorderStroke(1.dp, if (selectedPreset != null) Color(0xFF4ADE80) else Color(0xFF52525B))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selectedPreset?.presentation ?: "--",
                    color = if (selectedPreset != null) Color.White else Color(0xFF9CA3AF),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = Color(0xFFD1D5DB),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (expanded) {
            CenteredSelectionPopupDialog<String?>(
                title = "Seleccionar Presentación",
                subtitle = "Elige el lote para este punto de venta",
                headerIcon = Icons.Default.TableChart,
                accentColor = MaterialTheme.colorScheme.primary,
                options = buildList {
                    add(
                        PopupSelectorOption(
                            value = null,
                            label = "-- (Sin asignar)",
                            isSelected = selectedPresetId == null
                        )
                    )
                    availablePresets.forEach { preset ->
                        val totalPzs = preset.distribution.values.sum()
                        add(
                            PopupSelectorOption(
                                value = preset.id,
                                label = preset.presentation,
                                badgeText = "$totalPzs pz",
                                isSelected = preset.id == selectedPresetId
                            )
                        )
                    }
                },
                onSelectOption = { presetId ->
                    onSelectPreset(presetId)
                    expanded = false
                },
                onDismiss = { expanded = false },
                testTag = "production_batch_popup_dialog"
            )
        }
    }
}

/**
 * Database Modal with two-level hierarchy:
 * 1) Expandable list of configured Points of Sale (e.g. CHEV (Jaco)) revealing their variants (60 pz, 48 pz...).
 * 2) Clean Variant Detail View with full comida distribution and prominent Edit & Delete actions.
 */
@Composable
private fun ProductionDatabaseModal(
    presets: List<ProductionPreset>,
    activePoints: List<ActiveProductionPoint>,
    orderedComidas: List<String>,
    hiddenDefaultComidas: List<String>,
    onDismiss: () -> Unit,
    onAddPresetForPoint: (String?) -> Unit,
    onAddPresetFromAiScan: (String?, ProductionAiScanLaunchTrigger) -> Unit,
    onDuplicatePreset: (ProductionPreset) -> Unit,
    onEditPreset: (ProductionPreset) -> Unit,
    onDeletePreset: (String) -> Unit,
    onAddComida: (String) -> Unit,
    onDeleteComida: (String) -> Unit,
    onRestoreComida: (String) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Variantes, 1 = Presentaciones
    var selectedPresetIdForDetail by rememberSaveable { mutableStateOf<String?>(null) }
    val expandedPointKeys = remember { mutableStateMapOf<String, Boolean>() }
    var pendingDeletePreset by remember { mutableStateOf<ProductionPreset?>(null) }
    var pendingDeleteComida by remember { mutableStateOf<String?>(null) }
    var newComidaText by rememberSaveable { mutableStateOf("") }
    var showZeroComidasInDetail by rememberSaveable { mutableStateOf(false) }

    val selectedDetailPreset = remember(presets, selectedPresetIdForDetail) {
        presets.firstOrNull { it.id == selectedPresetIdForDetail }
    }

    // Group presets by canonical Point of Sale key, preserving configured Points of Sale order
    val pointGroups = remember(presets, activePoints) {
        val presetsByCanonical = presets.groupBy { ProductionPreset.canonicalPosKey(it.pointOfSale) }
        val result = mutableListOf<Pair<ActiveProductionPoint, List<ProductionPreset>>>()
        val seenKeys = linkedSetOf<String>()

        activePoints.forEach { pt ->
            if (seenKeys.add(pt.canonicalKey)) {
                val list = presetsByCanonical[pt.canonicalKey].orEmpty()
                    .sortedWith(
                        compareByDescending<ProductionPreset> { it.distribution.values.sum() }
                            .thenBy { it.presentation }
                    )
                result.add(pt to list)
            }
        }

        // Include any extra custom POS codes present in presets
        presetsByCanonical.forEach { (cKey, list) ->
            if (seenKeys.add(cKey)) {
                val firstRaw = list.firstOrNull()?.pointOfSale ?: cKey
                val code = ProductionPreset.selectorCodeForPoint(firstRaw)
                val extraPoint = ActiveProductionPoint(
                    canonicalKey = cKey,
                    selectorCode = code,
                    tableHeaderCode = ProductionPreset.tableHeaderCodeForPoint(firstRaw),
                    posDisplayName = firstRaw
                )
                val sorted = list.sortedWith(
                    compareByDescending<ProductionPreset> { it.distribution.values.sum() }
                        .thenBy { it.presentation }
                )
                result.add(extraPoint to sorted)
            }
        }
        result
    }

    if (pendingDeletePreset != null) {
        val target = pendingDeletePreset!!
        AlertDialog(
            onDismissRequest = { pendingDeletePreset = null },
            title = { Text("Eliminar variante", fontWeight = FontWeight.Bold) },
            text = {
                Text("${target.pointOfSale} • ${target.presentation} (${target.distribution.values.sum()} pz)")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePreset(target.id)
                        if (selectedPresetIdForDetail == target.id) {
                            selectedPresetIdForDetail = null
                        }
                        pendingDeletePreset = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Eliminar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePreset = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (pendingDeleteComida != null) {
        val targetComida = pendingDeleteComida!!
        val targetNorm = normalizeComidaCatalogKey(targetComida)
        val affectedPresetsCount = presets.count { preset ->
            preset.distribution.entries.any { (k, v) ->
                normalizeComidaCatalogKey(k) == targetNorm && v > 0L
            }
        }
        AlertDialog(
            onDismissRequest = { pendingDeleteComida = null },
            title = { Text("Eliminar presentación", fontWeight = FontWeight.Bold) },
            text = {
                val impactLine = if (affectedPresetsCount > 0) {
                    "Se quitará de tu catálogo, de las tablas de producción y de $affectedPresetsCount ${if (affectedPresetsCount == 1) "variante" else "variantes"} donde tenía piezas."
                } else {
                    "Se quitará de tu catálogo, de las tablas de producción y de las listas al crear variantes."
                }
                Text("¿Eliminar \"$targetComida\"?\n\n$impactLine")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteComida(targetComida)
                        pendingDeleteComida = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_comida_button")
                ) {
                    Text("Eliminar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteComida = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    SafeModalDialog(
        onDismissRequest = {
            if (selectedDetailPreset != null) {
                selectedPresetIdForDetail = null
            } else {
                onDismiss()
            }
        },
        maxWidth = 600.dp
    ) { maxAvailableHeight ->
        BackHandler(enabled = selectedDetailPreset != null) {
            selectedPresetIdForDetail = null
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(maxAvailableHeight)
                .testTag("production_database_modal"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            AnimatedContent(
                targetState = selectedDetailPreset,
                transitionSpec = {
                    val goingToDetail = targetState != null && initialState == null
                    if (goingToDetail) {
                        (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 3 } +
                            fadeIn(tween(220))) togetherWith
                            (slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 4 } +
                                fadeOut(tween(180)))
                    } else {
                        (slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { -it / 3 } +
                            fadeIn(tween(220))) togetherWith
                            (slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { it / 4 } +
                                fadeOut(tween(180)))
                    }
                },
                label = "production_db_level_transition"
            ) { detailPreset ->
                if (detailPreset == null) {
                    // LEVEL 1: Expandable list of Points of Sale -> Variants
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Pinned Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 10.dp, top = 14.dp, bottom = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Storage,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Base de Producción",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${pointGroups.size} puntos • ${presets.size} variantes",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilledTonalIconButton(
                                    onClick = { onAddPresetFromAiScan(null, ProductionAiScanLaunchTrigger.NONE) },
                                    modifier = Modifier.testTag("add_production_preset_ai_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = "Crear variante escaneando imagen con IA",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                FilledTonalIconButton(
                                    onClick = { onAddPresetForPoint(null) },
                                    modifier = Modifier.testTag("add_production_preset_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Nueva variante",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(onClick = onDismiss) {
                                    Icon(Icons.Default.Close, contentDescription = "Cerrar")
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                        // Segmented Switcher: Variantes (POS) vs Presentaciones (Catalogo de guisos)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                onClick = { selectedTab = 0 },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selectedTab == 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.Transparent
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("production_db_tab_variants")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Storage,
                                        contentDescription = null,
                                        tint = if (selectedTab == 0) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Variantes (${presets.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (selectedTab == 0) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Surface(
                                onClick = { selectedTab = 1 },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selectedTab == 1) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.Transparent
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("production_db_tab_presentations")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.RestaurantMenu,
                                        contentDescription = null,
                                        tint = if (selectedTab == 1) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Presentaciones (${orderedComidas.size})",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (selectedTab == 1) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        if (selectedTab == 1) {
                            // TAB 2: Presentaciones / Guisos Catalog Manager (Add & Delete)
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .testTag("production_presentations_catalog_list"),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                item(key = "add_presentation_row") {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedTextField(
                                                value = newComidaText,
                                                onValueChange = { newComidaText = it },
                                                label = { Text("Nueva presentación / guiso") },
                                                singleLine = true,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("catalog_add_comida_input")
                                            )
                                            FilledTonalButton(
                                                onClick = {
                                                    val trimmed = newComidaText.trim()
                                                    if (trimmed.isNotBlank()) {
                                                        onAddComida(trimmed)
                                                        newComidaText = ""
                                                    }
                                                },
                                                enabled = newComidaText.trim().isNotBlank(),
                                                shape = RoundedCornerShape(12.dp),
                                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("catalog_add_comida_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Add,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Añadir", fontWeight = FontWeight.Bold, maxLines = 1)
                                            }
                                        }
                                    }
                                }

                                item(key = "active_presentations_header") {
                                    Text(
                                        text = "PRESENTACIONES ACTIVAS (${orderedComidas.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 2.dp)
                                    )
                                }

                                items(orderedComidas, key = { "comida_item_$it" }) { comida ->
                                    val norm = normalizeComidaCatalogKey(comida)
                                    val isDefaultComida = ProductionPreset.DEFAULT_COMIDAS.any {
                                        normalizeComidaCatalogKey(it) == norm
                                    }
                                    val usedInCount = presets.count { preset ->
                                        preset.distribution.entries.any { (k, v) ->
                                            normalizeComidaCatalogKey(k) == norm && v > 0L
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isDefaultComida) {
                                                MaterialTheme.colorScheme.outlineVariant
                                            } else {
                                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
                                            }
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("catalog_comida_row_$comida")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(end = 8.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = comida,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = if (isDefaultComida) {
                                                            MaterialTheme.colorScheme.secondaryContainer
                                                        } else {
                                                            MaterialTheme.colorScheme.tertiaryContainer
                                                        }
                                                    ) {
                                                        Text(
                                                            text = if (isDefaultComida) "Base" else "Personalizada",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (isDefaultComida) {
                                                                MaterialTheme.colorScheme.onSecondaryContainer
                                                            } else {
                                                                MaterialTheme.colorScheme.onTertiaryContainer
                                                            },
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = if (usedInCount > 0) {
                                                        "Usada en $usedInCount ${if (usedInCount == 1) "variante" else "variantes"}"
                                                    } else {
                                                        "Sin piezas asignadas en variantes"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }

                                            IconButton(
                                                onClick = { pendingDeleteComida = comida },
                                                modifier = Modifier.testTag("delete_catalog_comida_$comida")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = "Eliminar presentación $comida",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (hiddenDefaultComidas.isNotEmpty()) {
                                    item(key = "hidden_presentations_header") {
                                        Text(
                                            text = "PRESENTACIONES ELIMINADAS (${hiddenDefaultComidas.size})",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 2.dp)
                                        )
                                    }
                                    items(hiddenDefaultComidas, key = { "hidden_comida_$it" }) { hiddenName ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = hiddenName,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    textDecoration = TextDecoration.LineThrough,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                TextButton(
                                                    onClick = { onRestoreComida(hiddenName) },
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("restore_catalog_comida_$hiddenName")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Restore,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text("Restaurar", fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // TAB 1: Expandable Points of Sale List
                            LazyColumn(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(pointGroups, key = { it.first.canonicalKey }) { (point, pointPresets) ->
                                val isExpanded = expandedPointKeys[point.canonicalKey] == true
                                val chevronRotation by animateFloatAsState(
                                    targetValue = if (isExpanded) 180f else 0f,
                                    animationSpec = tween(220, easing = FastOutSlowInEasing),
                                    label = "pos_accordion_chevron"
                                )
                                val displayLabel = if (point.selectorCode.equals(point.posDisplayName, ignoreCase = true)) {
                                    point.selectorCode
                                } else {
                                    "${point.selectorCode} (${point.posDisplayName})"
                                }

                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("production_db_pos_${point.canonicalKey}"),
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isExpanded) {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(
                                        width = if (isExpanded) 1.3.dp else 1.dp,
                                        color = if (isExpanded) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    )
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        // POS Accordion Header
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    expandedPointKeys[point.canonicalKey] = !isExpanded
                                                }
                                                .padding(horizontal = 14.dp, vertical = 14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = if (isExpanded) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.primaryContainer
                                                    }
                                                ) {
                                                    Text(
                                                        text = point.selectorCode,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = if (isExpanded) {
                                                            MaterialTheme.colorScheme.onPrimary
                                                        } else {
                                                            MaterialTheme.colorScheme.onPrimaryContainer
                                                        },
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                        maxLines = 1
                                                    )
                                                }

                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = displayLabel,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = if (pointPresets.size == 1) "1 variante" else "${pointPresets.size} variantes",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1
                                                    )
                                                }
                                            }

                                            Icon(
                                                imageVector = Icons.Default.ExpandMore,
                                                contentDescription = if (isExpanded) "Contraer" else "Desplegar",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .rotate(chevronRotation)
                                            )
                                        }

                                        // Expanded Variants Dropdown List
                                        AnimatedVisibility(
                                            visible = isExpanded,
                                            enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                                            exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                HorizontalDivider(
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                                )

                                                if (pointPresets.isEmpty()) {
                                                    Text(
                                                        text = "Sin variantes configuradas",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
                                                    )
                                                } else {
                                                    pointPresets.forEach { preset ->
                                                        val totalPieces = preset.distribution.values.sum()
                                                        val activeGuisosCount = preset.distribution.values.count { it > 0L }
                                                        val trimmedPres = preset.presentation.trim()
                                                        val primaryVariantLabel = if (trimmedPres == totalPieces.toString()) {
                                                            "$totalPieces pz"
                                                        } else {
                                                            "$trimmedPres ($totalPieces pz)"
                                                        }

                                                        Surface(
                                                            onClick = {
                                                                showZeroComidasInDetail = false
                                                                selectedPresetIdForDetail = preset.id
                                                            },
                                                            shape = RoundedCornerShape(12.dp),
                                                            color = MaterialTheme.colorScheme.surface,
                                                            border = BorderStroke(
                                                                1.dp,
                                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                                            ),
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .testTag("production_db_variant_${preset.id}")
                                                        ) {
                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .padding(horizontal = 12.dp, vertical = 11.dp),
                                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                                verticalAlignment = Alignment.CenterVertically
                                                            ) {
                                                                Row(
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                                    modifier = Modifier.weight(1f)
                                                                ) {
                                                                    Surface(
                                                                        shape = RoundedCornerShape(8.dp),
                                                                        color = MaterialTheme.colorScheme.secondaryContainer
                                                                    ) {
                                                                        Text(
                                                                            text = "$totalPieces pz",
                                                                            fontFamily = JetBrainsMonoFamily,
                                                                            style = MaterialTheme.typography.labelLarge,
                                                                            fontWeight = FontWeight.ExtraBold,
                                                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                                                            maxLines = 1
                                                                        )
                                                                    }

                                                                    Column(modifier = Modifier.weight(1f)) {
                                                                        Text(
                                                                            text = primaryVariantLabel,
                                                                            style = MaterialTheme.typography.titleSmall,
                                                                            fontWeight = FontWeight.Bold,
                                                                            color = MaterialTheme.colorScheme.onSurface,
                                                                            maxLines = 1,
                                                                            overflow = TextOverflow.Ellipsis
                                                                        )
                                                                        Text(
                                                                            text = "$activeGuisosCount guisos",
                                                                            style = MaterialTheme.typography.labelSmall,
                                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                            maxLines = 1
                                                                        )
                                                                    }
                                                                }

                                                                Row(
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                                ) {
                                                                    IconButton(
                                                                        onClick = { onDuplicatePreset(preset) },
                                                                        modifier = Modifier.testTag("duplicate_production_preset_${preset.id}")
                                                                    ) {
                                                                        Icon(
                                                                            imageVector = Icons.Default.ContentCopy,
                                                                            contentDescription = "Duplicar variante ${preset.presentation}",
                                                                            tint = MaterialTheme.colorScheme.primary,
                                                                            modifier = Modifier.size(20.dp)
                                                                        )
                                                                    }
                                                                    Icon(
                                                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                                        contentDescription = "Ver detalle",
                                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                        modifier = Modifier.size(20.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }

                                                // Quick add variant or AI scan for this Point of Sale
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    FilledTonalButton(
                                                        onClick = { onAddPresetForPoint(point.selectorCode) },
                                                        shape = RoundedCornerShape(10.dp),
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(48.dp)
                                                            .testTag("add_variant_for_${point.canonicalKey}")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Add,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(5.dp))
                                                        Text(
                                                            text = "Nueva",
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }

                                                    OutlinedButton(
                                                        onClick = {
                                                            onAddPresetFromAiScan(
                                                                point.selectorCode,
                                                                ProductionAiScanLaunchTrigger.GALLERY
                                                            )
                                                        },
                                                        shape = RoundedCornerShape(10.dp),
                                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .height(48.dp)
                                                            .testTag("scan_variant_for_${point.canonicalKey}")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.AutoAwesome,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(5.dp))
                                                        Text(
                                                            text = "Escanear IA",
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        }
                    }
                } else {
                    // LEVEL 2: Variant Detail View with prominent Edit Icon
                    val cKey = ProductionPreset.canonicalPosKey(detailPreset.pointOfSale)
                    val matchedPoint = activePoints.firstOrNull { it.canonicalKey == cKey }
                    val pointTitle = if (matchedPoint != null && !matchedPoint.selectorCode.equals(matchedPoint.posDisplayName, ignoreCase = true)) {
                        "${matchedPoint.selectorCode} (${matchedPoint.posDisplayName})"
                    } else {
                        matchedPoint?.selectorCode ?: detailPreset.pointOfSale
                    }
                    val totalPieces = detailPreset.distribution.values.sum()

                    // Ordered comida breakdown
                    val orderedEntries = remember(detailPreset, orderedComidas) {
                        val allKeys = linkedSetOf<String>().apply {
                            addAll(orderedComidas)
                            addAll(detailPreset.distribution.keys)
                        }
                        allKeys.map { comida -> comida to (detailPreset.distribution[comida] ?: 0L) }
                    }
                    val activeEntries = remember(orderedEntries) { orderedEntries.filter { it.second > 0L } }
                    val zeroEntries = remember(orderedEntries) { orderedEntries.filter { it.second == 0L } }
                    val maxItemQty = remember(activeEntries) { (activeEntries.maxOfOrNull { it.second } ?: 1L).coerceAtLeast(1L) }

                    Column(modifier = Modifier.fillMaxSize()) {
                        // Pinned Detail Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 6.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                IconButton(
                                    onClick = { selectedPresetIdForDetail = null },
                                    modifier = Modifier.testTag("production_db_detail_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Volver"
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pointTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Variante ${detailPreset.presentation} • $totalPieces pz",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilledTonalIconButton(
                                    onClick = { onDuplicatePreset(detailPreset) },
                                    modifier = Modifier.testTag("duplicate_production_preset_detail_icon_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Duplicar variante",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                FilledTonalIconButton(
                                    onClick = { onEditPreset(detailPreset) },
                                    modifier = Modifier.testTag("edit_production_preset_detail_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Editar",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { pendingDeletePreset = detailPreset }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Eliminar",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                        // Summary Strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "TOTAL",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                    Text(
                                        text = "$totalPieces pz",
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        maxLines = 1
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "GUISOS ACTIVOS",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${activeEntries.size}",
                                        fontFamily = JetBrainsMonoFamily,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Detail Breakdown List
                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (activeEntries.isEmpty()) {
                                item(key = "empty_distribution") {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Sin cantidades asignadas",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(16.dp),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            } else {
                                items(activeEntries, key = { "active_${it.first}" }) { (comida, qty) ->
                                    val ratio = (qty.toFloat() / maxItemQty.toFloat()).coerceIn(0.06f, 1f)
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                        border = BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = comida,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                                ) {
                                                    Text(
                                                        text = "$qty pz",
                                                        fontFamily = JetBrainsMonoFamily,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(4.dp)
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(ratio)
                                                        .height(4.dp)
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(MaterialTheme.colorScheme.primary)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (zeroEntries.isNotEmpty()) {
                                item(key = "zero_toggle") {
                                    TextButton(
                                        onClick = { showZeroComidasInDetail = !showZeroComidasInDetail },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (showZeroComidasInDetail) {
                                                "Ocultar en 0 (${zeroEntries.size})"
                                            } else {
                                                "Ver en 0 (${zeroEntries.size})"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                if (showZeroComidasInDetail) {
                                    items(zeroEntries, key = { "zero_${it.first}" }) { (comida, _) ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = comida,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "0 pz",
                                                fontFamily = JetBrainsMonoFamily,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                        // Pinned Detail Footer
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledTonalButton(
                                onClick = { onDuplicatePreset(detailPreset) },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("duplicate_production_preset_detail_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Duplicar",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Button(
                                onClick = { onEditPreset(detailPreset) },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Editar",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dialog to create or edit a ProductionPreset:
 * Structure: Punto de venta, Presentación, Distribución (list of all comidas with quantities).
 * Pinned header & footer with safe-area insets so action buttons never clip off-screen.
 */
@Composable
private fun ProductionPresetEditorDialog(
    initialPreset: ProductionPreset?,
    cloneSourcePreset: ProductionPreset? = null,
    initialPointCode: String? = null,
    initialAiAutoTrigger: ProductionAiScanLaunchTrigger = ProductionAiScanLaunchTrigger.NONE,
    onAiAutoTriggerConsumed: () -> Unit = {},
    activePoints: List<ActiveProductionPoint>,
    orderedComidas: List<String>,
    whatsappPhone: String = "",
    onDeleteComidaFromCatalog: (String) -> Unit = {},
    onAddComidaToCatalog: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (ProductionPreset) -> Unit,
    onDelete: (String) -> Unit
) {
    val isCloning = initialPreset == null && cloneSourcePreset != null
    val seedPreset = initialPreset ?: cloneSourcePreset
    val sourceTotalPieces = remember(cloneSourcePreset) {
        cloneSourcePreset?.distribution?.values?.sum() ?: 0L
    }

    val defaultCode = initialPointCode?.takeIf { it.isNotBlank() }
        ?: activePoints.firstOrNull()?.selectorCode
        ?: "COLO"
    var pointOfSale by rememberSaveable(initialPreset?.id, cloneSourcePreset?.id, initialPointCode) {
        mutableStateOf(
            seedPreset?.pointOfSale?.let { ProductionPreset.selectorCodeForPoint(it) } ?: defaultCode
        )
    }
    var presentationName by rememberSaveable(initialPreset?.id, cloneSourcePreset?.id) {
        val initialText = when {
            initialPreset != null -> initialPreset.presentation
            cloneSourcePreset != null -> {
                val trimmed = cloneSourcePreset.presentation.trim()
                if (trimmed.isBlank() || trimmed.toLongOrNull() != null) {
                    // Leave empty so the presentation auto-tracks the edited piece total (e.g. 80 -> 90)
                    ""
                } else {
                    "$trimmed (copia)"
                }
            }
            else -> ""
        }
        mutableStateOf(initialText)
    }
    var newComidaInput by rememberSaveable { mutableStateOf("") }
    var isDeleteComidasMode by rememberSaveable { mutableStateOf(false) }
    var pendingDeleteComidaInEditor by remember { mutableStateOf<String?>(null) }

    val quantitiesMap = remember(initialPreset?.id, cloneSourcePreset?.id) {
        mutableStateMapOf<String, String>().apply {
            orderedComidas.forEach { c ->
                val v = seedPreset?.distribution?.get(c) ?: 0L
                put(c, if (v > 0L) v.toString() else "0")
            }
            seedPreset?.distribution?.forEach { (k, v) ->
                put(k, v.toString())
            }
        }
    }
    var lastScannedCustomKeys by remember(initialPreset?.id, cloneSourcePreset?.id) {
        mutableStateOf<Set<String>>(emptySet())
    }

    if (pendingDeleteComidaInEditor != null) {
        val targetComida = pendingDeleteComidaInEditor!!
        AlertDialog(
            onDismissRequest = { pendingDeleteComidaInEditor = null },
            title = { Text("Eliminar presentación", fontWeight = FontWeight.Bold) },
            text = {
                Text("¿Eliminar \"$targetComida\" de tu catálogo? Se quitará de esta variante y de todas las tablas de producción.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val norm = normalizeComidaCatalogKey(targetComida)
                        quantitiesMap.keys.toList()
                            .filter { normalizeComidaCatalogKey(it) == norm }
                            .forEach { quantitiesMap.remove(it) }
                        onDeleteComidaFromCatalog(targetComida)
                        pendingDeleteComidaInEditor = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Eliminar", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteComidaInEditor = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    val totalCalculated = quantitiesMap.values.sumOf { it.toLongOrNull() ?: 0L }

    SafeModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 560.dp
    ) { maxAvailableHeight ->
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(maxAvailableHeight)
                .testTag("production_preset_editor_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // Pinned Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when {
                            initialPreset != null -> "Editar Variante"
                            isCloning -> "Duplicar Variante"
                            else -> "Nueva Variante"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Scrollable Body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Cloning context banner so user clearly knows the original variant remains untouched
                    if (isCloning && cloneSourcePreset != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cloning_source_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ContentCopy,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Base clonada: ${cloneSourcePreset.pointOfSale} • ${cloneSourcePreset.presentation} ($sourceTotalPieces pz)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "Modifica solo las piezas faltantes para crear la nueva variante sin alterar la original.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }
                    }

                    // Ultra-Intelligent AI Image Scanner (WhatsApp screenshots or handwritten paper notes)
                    ProductionVariantAiScanCard(
                        activePoints = activePoints,
                        orderedComidas = orderedComidas,
                        currentPointCode = pointOfSale,
                        whatsappPhone = whatsappPhone,
                        initialAutoTrigger = initialAiAutoTrigger,
                        onAutoTriggerConsumed = onAiAutoTriggerConsumed,
                        onScanSuccess = { scanResult ->
                            scanResult.detectedPointSelectorCode
                                ?.takeIf { it.isNotBlank() }
                                ?.let { detectedCode ->
                                    pointOfSale = detectedCode
                                }

                            if (scanResult.suggestedPresentation.isNotBlank()) {
                                val trimmedPres = scanResult.suggestedPresentation.trim().take(78)
                                // Keep blank when purely equal to detected sum so auto-presentation stays reactive
                                presentationName = if (trimmedPres == scanResult.detectedSumPieces.toString()) {
                                    ""
                                } else {
                                    trimmedPres
                                }
                            } else if (initialPreset == null) {
                                presentationName = ""
                            }

                            // Remove previously scanned custom keys that were reassigned or omitted
                            val catalogKeys = orderedComidas.toSet()
                            val incomingDistKeys = scanResult.distribution.keys
                            lastScannedCustomKeys.forEach { oldCustom ->
                                if (oldCustom !in catalogKeys && oldCustom !in incomingDistKeys) {
                                    quantitiesMap.remove(oldCustom)
                                }
                            }
                            lastScannedCustomKeys = incomingDistKeys.filter { it !in catalogKeys }.toSet()

                            // Reset existing rows to 0 so stale values don't pollute the resolved distribution
                            val existingKeys = quantitiesMap.keys.toList()
                            existingKeys.forEach { key ->
                                quantitiesMap[key] = "0"
                            }
                            scanResult.distribution.forEach { (comida, qty) ->
                                quantitiesMap[comida] = qty.coerceAtLeast(0L).toString()
                            }
                        }
                    )

                    // 1. Punto de Venta
                    OutlinedTextField(
                        value = pointOfSale,
                        onValueChange = { pointOfSale = it.uppercase() },
                        label = { Text("Punto de venta") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("preset_pos_input")
                    )

                    // Deduplicated chips from active points of sale
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activePoints.forEach { pt ->
                            val isSelected = ProductionPreset.canonicalPosKey(pointOfSale) == pt.canonicalKey
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier.clickable { pointOfSale = pt.selectorCode }
                            ) {
                                Text(
                                    text = "${pt.selectorCode} (${pt.posDisplayName})",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }

                    // 2. Presentación
                    OutlinedTextField(
                        value = presentationName,
                        onValueChange = { presentationName = it },
                        label = { Text("Presentación (ej. 60, 48 — auto: $totalCalculated)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("preset_presentation_input")
                    )

                    HorizontalDivider()

                    // 3. Distribución (List of all comidas)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Distribución",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { isDeleteComidasMode = !isDeleteComidasMode },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("editor_toggle_delete_comidas_button")
                        ) {
                            Icon(
                                imageVector = if (isDeleteComidasMode) Icons.Default.Close else Icons.Default.DeleteOutline,
                                contentDescription = null,
                                tint = if (isDeleteComidasMode) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isDeleteComidasMode) "Listo" else "Quitar guiso",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isDeleteComidasMode) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        val deltaSuffix = if (isCloning && totalCalculated != sourceTotalPieces) {
                            val diff = totalCalculated - sourceTotalPieces
                            if (diff > 0) " (+$diff)" else " ($diff)"
                        } else {
                            ""
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "$totalCalculated pz$deltaSuffix",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    quantitiesMap.keys.toList().forEach { comida ->
                        val currentValStr = quantitiesMap[comida] ?: "0"
                        val currentVal = currentValStr.toLongOrNull() ?: 0L
                        val isCustomComida = ProductionPreset.DEFAULT_COMIDAS.none {
                            normalizeComidaCatalogKey(it) == normalizeComidaCatalogKey(comida)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (isDeleteComidasMode) {
                                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.22f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                    },
                                    RoundedCornerShape(10.dp)
                                )
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Text(
                                    text = comida,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (isCustomComida) {
                                    Text(
                                        text = "Personalizada",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        maxLines = 1
                                    )
                                }
                            }

                            if (isDeleteComidasMode) {
                                OutlinedButton(
                                    onClick = { pendingDeleteComidaInEditor = comida },
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("editor_delete_comida_$comida")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Eliminar $comida",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Eliminar", fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    FilledTonalIconButton(
                                        onClick = {
                                            val next = (currentVal - 1L).coerceAtLeast(0L)
                                            quantitiesMap[comida] = next.toString()
                                        }
                                    ) {
                                        Text("-", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                                    }

                                    OutlinedTextField(
                                        value = currentValStr,
                                        onValueChange = { raw ->
                                            val filtered = raw.filter { it.isDigit() }
                                            quantitiesMap[comida] = filtered
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.width(68.dp)
                                    )

                                    FilledTonalIconButton(
                                        onClick = {
                                            val next = currentVal + 1L
                                            quantitiesMap[comida] = next.toString()
                                        }
                                    ) {
                                        Text("+", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                                    }
                                }
                            }
                        }
                    }

                    // Option to add a new custom comida
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newComidaInput,
                            onValueChange = { newComidaInput = it },
                            label = { Text("Agregar guiso") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = {
                                val trimmed = newComidaInput.trim()
                                if (trimmed.isNotBlank() && quantitiesMap.keys.none {
                                        normalizeComidaCatalogKey(it) == normalizeComidaCatalogKey(trimmed)
                                    }
                                ) {
                                    quantitiesMap[trimmed] = "0"
                                    onAddComidaToCatalog(trimmed)
                                    newComidaInput = ""
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Añadir", maxLines = 1)
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Pinned Footer Buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (initialPreset != null) {
                        OutlinedButton(
                            onClick = { onDelete(initialPreset.id) },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text(
                                text = "Eliminar",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text(
                                text = "Cancelar",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val finalDist = quantitiesMap.mapValues { (_, v) ->
                                (v.toLongOrNull() ?: 0L).coerceAtLeast(0L)
                            }
                            val basePresentation = presentationName.trim().ifBlank {
                                finalDist.values.sum().toString()
                            }
                            val normalizedCode = ProductionPreset.selectorCodeForPoint(pointOfSale)
                            val finalPresentation = if (
                                isCloning &&
                                cloneSourcePreset != null &&
                                ProductionPreset.canonicalPosKey(normalizedCode) ==
                                    ProductionPreset.canonicalPosKey(cloneSourcePreset.pointOfSale) &&
                                basePresentation.equals(cloneSourcePreset.presentation.trim(), ignoreCase = true)
                            ) {
                                "$basePresentation (copia)"
                            } else {
                                basePresentation
                            }
                            onSave(
                                ProductionPreset(
                                    id = initialPreset?.id ?: UUID.randomUUID().toString(),
                                    userId = initialPreset?.userId.orEmpty(),
                                    pointOfSale = normalizedCode,
                                    presentation = finalPresentation,
                                    distribution = finalDist
                                )
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("save_production_preset_button")
                    ) {
                        Text(
                            text = if (isCloning) "Guardar copia" else "Guardar",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun normalizeComidaCatalogKey(raw: String): String {
    val decomposed = java.text.Normalizer.normalize(raw.trim().lowercase(Locale.ROOT), java.text.Normalizer.Form.NFD)
    return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .replace(Regex("\\s+"), " ")
        .trim()
}

