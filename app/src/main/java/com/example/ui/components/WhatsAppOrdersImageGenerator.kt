package com.example.ui.components

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.assistant.ParsedCustomerOrder
import com.example.data.model.ProductionPreset
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

private data class SheetDensityProfile(
    val columns: Int,
    val outerPad: Float,
    val colGap: Float,
    val cardGap: Float,
    val headerH: Float,
    val headerTitleSize: Float,
    val headerSubSize: Float,
    val headerPillSize: Float,
    val cardRadius: Float,
    val stripeW: Float,
    val cardHeaderH: Float,
    val itemRowH: Float,
    val cardBottomPad: Float,
    val noteBandH: Float,
    val indexBoxSize: Float,
    val indexTextSize: Float,
    val nameTextSize: Float,
    val totalBadgeTextSize: Float,
    val qtyBoxW: Float,
    val qtyBoxH: Float,
    val qtyTextSize: Float,
    val itemTextSize: Float,
    val noteTextSize: Float,
    val showCheckbox: Boolean,
    val checkboxSize: Float,
    val summaryBarH: Float,
    val summaryRowH: Float,
    val summaryRowGap: Float,
    val summaryLabelSize: Float,
    val summaryQtySize: Float
)

private data class PlacedOrderCard(
    val orderIndex: Int,
    val order: ParsedCustomerOrder,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

/**
 * Generates an ultra-compact, executive-grade kitchen bagging sheet PNG (1080px wide) engineered
 * to fit 100% of orders AND production totals on a single smartphone screen with zero scrolling:
 * - Adaptive 1 / 2 / 3-column balanced masonry grid targeting <= 1920px height (9:16 screen fit)
 * - Crisp daylight paper palette (#EDF2F7 canvas, pure white cards, emerald left accent bars)
 * - High-contrast tabular item rows (monospace emerald quantity box + bold guiso name)
 * - Optional applied-replacements callout strip (e.g. "Barbacoa -> Requeson")
 * - Compact dark-slate + emerald executive production summary grid at the bottom.
 */
fun renderOrganizedOrdersBitmap(
    orders: List<ParsedCustomerOrder>,
    totalsByComida: Map<String, Long>,
    batchLabel: String,
    sortAlphabetically: Boolean = true,
    timestampMillis: Long = System.currentTimeMillis(),
    headerTitle: String = "PEDIDOS PARA EMBOLSAR",
    appliedReplacements: List<Pair<String, String>> = emptyList()
): Bitmap {
    val width = 1080
    val displayOrders = if (sortAlphabetically) {
        orders.sortedBy { it.customerName.lowercase(Locale.getDefault()) }
    } else {
        orders
    }
    val grandTotal = totalsByComida.values.sum()
    val summaryEntries = totalsByComida.entries.filter { it.value > 0L }.toList()
    val dateStr = SimpleDateFormat("dd MMM • HH:mm", Locale("es", "MX"))
        .format(Date(timestampMillis))
        .replace(".", "")
        .replaceFirstChar { it.uppercase() }

    val comfortSingle = SheetDensityProfile(
        columns = 1,
        outerPad = 28f,
        colGap = 0f,
        cardGap = 14f,
        headerH = 92f,
        headerTitleSize = 33f,
        headerSubSize = 20f,
        headerPillSize = 25f,
        cardRadius = 16f,
        stripeW = 8f,
        cardHeaderH = 60f,
        itemRowH = 46f,
        cardBottomPad = 10f,
        noteBandH = 38f,
        indexBoxSize = 38f,
        indexTextSize = 22f,
        nameTextSize = 33f,
        totalBadgeTextSize = 24f,
        qtyBoxW = 58f,
        qtyBoxH = 34f,
        qtyTextSize = 28f,
        itemTextSize = 28f,
        noteTextSize = 21f,
        showCheckbox = true,
        checkboxSize = 24f,
        summaryBarH = 50f,
        summaryRowH = 48f,
        summaryRowGap = 10f,
        summaryLabelSize = 24f,
        summaryQtySize = 29f
    )

    val twoColComfort = SheetDensityProfile(
        columns = 2,
        outerPad = 24f,
        colGap = 14f,
        cardGap = 12f,
        headerH = 86f,
        headerTitleSize = 31f,
        headerSubSize = 19f,
        headerPillSize = 24f,
        cardRadius = 14f,
        stripeW = 7f,
        cardHeaderH = 50f,
        itemRowH = 39f,
        cardBottomPad = 8f,
        noteBandH = 32f,
        indexBoxSize = 32f,
        indexTextSize = 19f,
        nameTextSize = 27f,
        totalBadgeTextSize = 21f,
        qtyBoxW = 48f,
        qtyBoxH = 29f,
        qtyTextSize = 25f,
        itemTextSize = 24f,
        noteTextSize = 18f,
        showCheckbox = true,
        checkboxSize = 20f,
        summaryBarH = 46f,
        summaryRowH = 44f,
        summaryRowGap = 8f,
        summaryLabelSize = 22f,
        summaryQtySize = 27f
    )

    val twoColCompact = SheetDensityProfile(
        columns = 2,
        outerPad = 22f,
        colGap = 12f,
        cardGap = 9f,
        headerH = 78f,
        headerTitleSize = 29f,
        headerSubSize = 18f,
        headerPillSize = 22f,
        cardRadius = 12f,
        stripeW = 6f,
        cardHeaderH = 42f,
        itemRowH = 32f,
        cardBottomPad = 6f,
        noteBandH = 28f,
        indexBoxSize = 28f,
        indexTextSize = 17f,
        nameTextSize = 24f,
        totalBadgeTextSize = 19f,
        qtyBoxW = 44f,
        qtyBoxH = 25f,
        qtyTextSize = 22f,
        itemTextSize = 21.5f,
        noteTextSize = 17f,
        showCheckbox = true,
        checkboxSize = 17f,
        summaryBarH = 42f,
        summaryRowH = 40f,
        summaryRowGap = 8f,
        summaryLabelSize = 21f,
        summaryQtySize = 25f
    )

    val threeColUltra = SheetDensityProfile(
        columns = 3,
        outerPad = 18f,
        colGap = 10f,
        cardGap = 8f,
        headerH = 72f,
        headerTitleSize = 27f,
        headerSubSize = 17f,
        headerPillSize = 21f,
        cardRadius = 11f,
        stripeW = 5f,
        cardHeaderH = 38f,
        itemRowH = 28f,
        cardBottomPad = 5f,
        noteBandH = 24f,
        indexBoxSize = 24f,
        indexTextSize = 15f,
        nameTextSize = 20.5f,
        totalBadgeTextSize = 16.5f,
        qtyBoxW = 36f,
        qtyBoxH = 22f,
        qtyTextSize = 19.5f,
        itemTextSize = 19f,
        noteTextSize = 15f,
        showCheckbox = false,
        checkboxSize = 0f,
        summaryBarH = 40f,
        summaryRowH = 38f,
        summaryRowGap = 7f,
        summaryLabelSize = 19f,
        summaryQtySize = 23f
    )

    fun measureLayout(profile: SheetDensityProfile): Triple<List<PlacedOrderCard>, Float, Float> {
        val contentW = width - profile.outerPad * 2f
        val colW = if (profile.columns == 1) {
            contentW
        } else {
            (contentW - profile.colGap * (profile.columns - 1)) / profile.columns
        }
        val repBannerH = if (appliedReplacements.isNotEmpty()) 40f else 0f
        val repTopGap = if (appliedReplacements.isNotEmpty()) 10f else 0f
        val cardsStartY = profile.headerH + repTopGap + repBannerH + 14f

        val colHeights = FloatArray(profile.columns) { cardsStartY }
        val placed = ArrayList<PlacedOrderCard>(displayOrders.size)

        displayOrders.forEachIndexed { idx, order ->
            val rowsH = order.items.size.coerceAtLeast(1) * profile.itemRowH
            val noteH = if (order.note.isNotBlank()) profile.noteBandH + 6f else 0f
            val cardH = profile.cardHeaderH + 1.5f + rowsH + noteH + profile.cardBottomPad

            // Pick shortest column (ties broken left-to-right for natural reading rhythm)
            var bestCol = 0
            for (c in 1 until profile.columns) {
                if (colHeights[c] < colHeights[bestCol] - 1f) {
                    bestCol = c
                }
            }
            val left = profile.outerPad + bestCol * (colW + profile.colGap)
            val top = colHeights[bestCol]
            placed.add(
                PlacedOrderCard(
                    orderIndex = idx,
                    order = order,
                    left = left,
                    top = top,
                    right = left + colW,
                    bottom = top + cardH
                )
            )
            colHeights[bestCol] = top + cardH + profile.cardGap
        }

        val cardsEndY = (colHeights.maxOrNull() ?: cardsStartY) - if (displayOrders.isNotEmpty()) profile.cardGap else 0f
        val summaryCols = when {
            summaryEntries.size <= 4 -> 2
            summaryEntries.size <= 9 -> 3
            else -> 4
        }
        val summaryRows = ceil(summaryEntries.size.toDouble() / summaryCols).toInt().coerceAtLeast(1)
        val summaryGridH = summaryRows * profile.summaryRowH + (summaryRows - 1).coerceAtLeast(0) * profile.summaryRowGap
        val summaryCardH = profile.summaryBarH + 12f + summaryGridH + 14f
        val totalH = cardsEndY + 14f + summaryCardH + 20f
        return Triple(placed, cardsEndY, totalH)
    }

    // Automatically select the most legible profile that fits cleanly inside a single phone screen (~1920px)
    val selectedProfile = when {
        displayOrders.size <= 1 -> comfortSingle
        else -> {
            val hComfort = measureLayout(twoColComfort).third
            if (hComfort <= 1680f) {
                twoColComfort
            } else {
                val hCompact = measureLayout(twoColCompact).third
                if (hCompact <= 1920f || displayOrders.size < 9) {
                    twoColCompact
                } else {
                    threeColUltra
                }
            }
        }
    }

    val (placedCards, cardsEndY, measuredTotalH) = measureLayout(selectedProfile)
    val totalHeight = measuredTotalH.toInt().coerceAtLeast(420)
    val contentWidth = width - selectedProfile.outerPad * 2f

    // Palette — Crisp Daylight Commercial Dispatch Sheet
    val canvasBgColor = AndroidColor.parseColor("#EDF2F7")
    val cardWhiteColor = AndroidColor.parseColor("#FFFFFF")
    val cardHeaderTint = AndroidColor.parseColor("#F1F5F9")
    val cardBorderColor = AndroidColor.parseColor("#CBD5E1")
    val cardShadowColor = AndroidColor.parseColor("#140F172A")
    val zebraTintColor = AndroidColor.parseColor("#F8FAFC")
    val emeraldDark = AndroidColor.parseColor("#065F46")
    val emeraldPrimary = AndroidColor.parseColor("#059669")
    val emeraldBright = AndroidColor.parseColor("#10B981")
    val emeraldMintBg = AndroidColor.parseColor("#D1FAE5")
    val emeraldSoftBg = AndroidColor.parseColor("#ECFDF5")
    val slateDark = AndroidColor.parseColor("#0F172A")
    val inkPrimary = AndroidColor.parseColor("#0F172A")
    val dividerColor = AndroidColor.parseColor("#E2E8F0")
    val amberBg = AndroidColor.parseColor("#FEF3C7")
    val amberBorder = AndroidColor.parseColor("#F59E0B")
    val amberInk = AndroidColor.parseColor("#92400E")

    // Paints
    val headerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = selectedProfile.headerTitleSize
        letterSpacing = 0.02f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val headerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#A7F3D0")
        textSize = selectedProfile.headerSubSize
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
    val headerStatDarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = emeraldDark
        textSize = selectedProfile.headerPillSize
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val headerStatLightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = selectedProfile.headerPillSize - 3f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val replacementTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = amberInk
        textSize = 20f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val indexTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = selectedProfile.indexTextSize
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val customerNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkPrimary
        textSize = selectedProfile.nameTextSize
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val customerTotalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = emeraldDark
        textSize = selectedProfile.totalBadgeTextSize
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val itemQtyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = emeraldDark
        textSize = selectedProfile.qtyTextSize
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val itemNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkPrimary
        textSize = selectedProfile.itemTextSize
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val noteTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = amberInk
        textSize = selectedProfile.noteTextSize
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val summaryBarTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 22f
        letterSpacing = 0.06f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val summaryBarTotalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 24f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val summaryComidaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkPrimary
        textSize = selectedProfile.summaryLabelSize
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val summaryQtyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = emeraldPrimary
        textSize = selectedProfile.summaryQtySize
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
    }

    val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    // 1. Clean Daylight Paper Canvas
    canvas.drawColor(canvasBgColor)

    // 2. Compact Executive Header Bar
    val headerBgPaint = Paint().apply {
        shader = LinearGradient(
            0f, 0f, width.toFloat(), selectedProfile.headerH,
            AndroidColor.parseColor("#0B2922"),
            AndroidColor.parseColor("#065F46"),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, width.toFloat(), selectedProfile.headerH, headerBgPaint)

    val topStripePaint = Paint().apply { color = AndroidColor.parseColor("#34D399") }
    canvas.drawRect(0f, 0f, width.toFloat(), 6f, topStripePaint)

    // Right-Side Inline KPI Pills (Persons + Total PZ side-by-side)
    val pillH = (selectedProfile.headerH * 0.54f).coerceIn(38f, 46f)
    val pillCenterY = (selectedProfile.headerH + 6f) / 2f

    val totalPillText = "$grandTotal PZ"
    val totalPillW = maxOf(122f, headerStatDarkPaint.measureText(totalPillText) + 32f)
    val totalPillRect = RectF(
        width - selectedProfile.outerPad - totalPillW,
        pillCenterY - pillH / 2f,
        width - selectedProfile.outerPad,
        pillCenterY + pillH / 2f
    )
    val whitePillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE }
    canvas.drawRoundRect(totalPillRect, pillH / 2f, pillH / 2f, whitePillPaint)
    drawTextVerticallyCentered(canvas, totalPillText, totalPillRect.centerX(), totalPillRect.centerY(), headerStatDarkPaint)

    val countPillText = "${displayOrders.size} ${if (displayOrders.size == 1) "PERS." else "PERS."}"
    val countPillW = maxOf(110f, headerStatLightPaint.measureText(countPillText) + 28f)
    val countPillRect = RectF(
        totalPillRect.left - 10f - countPillW,
        pillCenterY - pillH / 2f,
        totalPillRect.left - 10f,
        pillCenterY + pillH / 2f
    )
    val glassPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#24FFFFFF") }
    val glassPillBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
        color = AndroidColor.parseColor("#70A7F3D0")
    }
    canvas.drawRoundRect(countPillRect, pillH / 2f, pillH / 2f, glassPillPaint)
    canvas.drawRoundRect(countPillRect, pillH / 2f, pillH / 2f, glassPillBorder)
    drawTextVerticallyCentered(canvas, countPillText, countPillRect.centerX(), countPillRect.centerY(), headerStatLightPaint)

    // Left Header Title & Meta Subtitle
    val maxHeaderTextW = (countPillRect.left - 16f - selectedProfile.outerPad).coerceAtLeast(240f)
    val cleanTitle = ellipsizeText(headerTitle.uppercase(Locale.getDefault()), headerTitlePaint, maxHeaderTextW)
    drawTextVerticallyCentered(
        canvas,
        cleanTitle,
        selectedProfile.outerPad,
        selectedProfile.headerH * 0.38f + 3f,
        headerTitlePaint
    )
    val batchTag = if (batchLabel.isNotBlank()) " • $batchLabel" else ""
    val sortTag = if (sortAlphabetically) " • A–Z" else ""
    val subLine = ellipsizeText("$dateStr$batchTag$sortTag", headerSubPaint, maxHeaderTextW)
    drawTextVerticallyCentered(
        canvas,
        subLine,
        selectedProfile.outerPad,
        selectedProfile.headerH * 0.74f + 2f,
        headerSubPaint
    )

    // 3. Optional Compact Applied Replacements Strip
    if (appliedReplacements.isNotEmpty()) {
        val repTop = selectedProfile.headerH + 10f
        val repRect = RectF(selectedProfile.outerPad, repTop, width - selectedProfile.outerPad, repTop + 40f)
        val bannerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = amberBg }
        val bannerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.8f
            color = amberBorder
        }
        canvas.drawRoundRect(repRect, 11f, 11f, bannerBg)
        canvas.drawRoundRect(repRect, 11f, 11f, bannerBorder)
        val replacementSummary = appliedReplacements.joinToString("  •  ") { (from, to) -> "$from → $to" }
        val bannerText = ellipsizeText("Reemplazo aplicado: $replacementSummary", replacementTextPaint, contentWidth - 32f)
        drawTextVerticallyCentered(canvas, bannerText, repRect.left + 16f, repRect.centerY(), replacementTextPaint)
    }

    // 4. Compact High-Contrast Multi-Column Customer Bagging Cards
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardShadowColor }
    val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardWhiteColor }
    val cardHeaderBgPaint = Paint().apply { color = cardHeaderTint }
    val cardStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
        color = cardBorderColor
    }
    val accentStripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldPrimary }
    val indexBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldPrimary }
    val totalBadgeFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldMintBg }
    val dividerPaint = Paint().apply {
        color = dividerColor
        strokeWidth = 1.4f
    }
    val zebraBgPaint = Paint().apply { color = zebraTintColor }
    val qtyBoxFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldSoftBg }
    val qtyBoxBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f
        color = emeraldBright
    }
    val checkboxBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = cardBorderColor
    }
    val noteBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = amberBg }

    placedCards.forEach { placed ->
        val cardRect = RectF(placed.left, placed.top, placed.right, placed.bottom)
        val shadowRect = RectF(placed.left, placed.top + 2.5f, placed.right, placed.bottom + 2.5f)
        canvas.drawRoundRect(shadowRect, selectedProfile.cardRadius, selectedProfile.cardRadius, shadowPaint)
        canvas.drawRoundRect(cardRect, selectedProfile.cardRadius, selectedProfile.cardRadius, cardFillPaint)

        canvas.save()
        val clipPath = Path().apply {
            addRoundRect(cardRect, selectedProfile.cardRadius, selectedProfile.cardRadius, Path.Direction.CW)
        }
        canvas.clipPath(clipPath)

        // Subtle tinted header band inside card
        canvas.drawRect(
            cardRect.left + selectedProfile.stripeW,
            cardRect.top,
            cardRect.right,
            cardRect.top + selectedProfile.cardHeaderH,
            cardHeaderBgPaint
        )
        // Left emerald accent stripe
        canvas.drawRect(
            cardRect.left,
            cardRect.top,
            cardRect.left + selectedProfile.stripeW,
            cardRect.bottom,
            accentStripePaint
        )

        val innerPadL = if (selectedProfile.columns >= 3) 9f else 12f
        val innerPadR = if (selectedProfile.columns >= 3) 9f else 12f
        val leftX = cardRect.left + selectedProfile.stripeW + innerPadL
        val headerCenterY = cardRect.top + selectedProfile.cardHeaderH / 2f

        // Numbered Index Badge
        val idxRect = RectF(
            leftX,
            headerCenterY - selectedProfile.indexBoxSize / 2f,
            leftX + selectedProfile.indexBoxSize,
            headerCenterY + selectedProfile.indexBoxSize / 2f
        )
        canvas.drawRoundRect(idxRect, 8f, 8f, indexBoxPaint)
        drawTextVerticallyCentered(canvas, "${placed.orderIndex + 1}", idxRect.centerX(), idxRect.centerY(), indexTextPaint)

        // Right-aligned customer total pieces pill
        val cTotalText = "${placed.order.totalPieces} pz"
        val cTotalPad = if (selectedProfile.columns >= 3) 14f else 20f
        val cTotalW = maxOf(
            if (selectedProfile.columns >= 3) 56f else 74f,
            customerTotalPaint.measureText(cTotalText) + cTotalPad
        )
        val cTotalH = selectedProfile.indexBoxSize
        val cTotalRect = RectF(
            cardRect.right - innerPadR - cTotalW,
            headerCenterY - cTotalH / 2f,
            cardRect.right - innerPadR,
            headerCenterY + cTotalH / 2f
        )
        canvas.drawRoundRect(cTotalRect, 9f, 9f, totalBadgeFillPaint)
        drawTextVerticallyCentered(canvas, cTotalText, cTotalRect.centerX(), cTotalRect.centerY(), customerTotalPaint)

        // Customer Name
        val nameX = idxRect.right + if (selectedProfile.columns >= 3) 7f else 10f
        val maxNameW = (cTotalRect.left - 8f - nameX).coerceAtLeast(60f)
        val clippedName = ellipsizeText(placed.order.customerName, customerNamePaint, maxNameW)
        drawTextVerticallyCentered(canvas, clippedName, nameX, headerCenterY, customerNamePaint)

        // Header bottom hairline
        val divY = cardRect.top + selectedProfile.cardHeaderH
        canvas.drawLine(cardRect.left + selectedProfile.stripeW, divY, cardRect.right, divY, dividerPaint)

        // Compact High-Contrast Item Rows
        var rowTop = divY + 1.5f
        placed.order.items.forEachIndexed { rowIdx, item ->
            val rowBottom = rowTop + selectedProfile.itemRowH
            if (rowIdx % 2 == 1) {
                canvas.drawRect(cardRect.left + selectedProfile.stripeW, rowTop, cardRect.right, rowBottom, zebraBgPaint)
            }
            val rowCenterY = (rowTop + rowBottom) / 2f

            // Bold Emerald Quantity Pill
            val qtyStr = "${item.quantity}"
            val qtyW = maxOf(selectedProfile.qtyBoxW, itemQtyPaint.measureText(qtyStr) + 16f)
            val qtyRect = RectF(
                leftX,
                rowCenterY - selectedProfile.qtyBoxH / 2f,
                leftX + qtyW,
                rowCenterY + selectedProfile.qtyBoxH / 2f
            )
            canvas.drawRoundRect(qtyRect, 7f, 7f, qtyBoxFillPaint)
            canvas.drawRoundRect(qtyRect, 7f, 7f, qtyBoxBorderPaint)
            drawTextVerticallyCentered(canvas, qtyStr, qtyRect.centerX(), qtyRect.centerY(), itemQtyPaint)

            // Optional subtle bagging check box on far right
            val labelRightLimit = if (selectedProfile.showCheckbox) {
                val chk = selectedProfile.checkboxSize
                val chkRect = RectF(
                    cardRect.right - innerPadR - chk,
                    rowCenterY - chk / 2f,
                    cardRect.right - innerPadR,
                    rowCenterY + chk / 2f
                )
                canvas.drawRoundRect(chkRect, 5f, 5f, checkboxBorderPaint)
                chkRect.left - 8f
            } else {
                cardRect.right - innerPadR
            }

            // Crisp Guiso Name
            val labelX = qtyRect.right + if (selectedProfile.columns >= 3) 8f else 11f
            val maxLabelW = (labelRightLimit - labelX).coerceAtLeast(50f)
            val clippedComida = ellipsizeText(item.comidaName, itemNamePaint, maxLabelW)
            drawTextVerticallyCentered(canvas, clippedComida, labelX, rowCenterY, itemNamePaint)

            if (rowIdx < placed.order.items.lastIndex) {
                canvas.drawLine(leftX, rowBottom, cardRect.right - innerPadR, rowBottom, dividerPaint)
            }
            rowTop = rowBottom
        }

        // Optional Note Band
        if (placed.order.note.isNotBlank()) {
            val noteTop = rowTop + 4f
            val noteRect = RectF(leftX, noteTop, cardRect.right - innerPadR, noteTop + selectedProfile.noteBandH)
            canvas.drawRoundRect(noteRect, 7f, 7f, noteBgPaint)
            val clippedNote = ellipsizeText("Nota: ${placed.order.note}", noteTextPaint, noteRect.width() - 16f)
            drawTextVerticallyCentered(canvas, clippedNote, noteRect.left + 8f, noteRect.centerY(), noteTextPaint)
        }

        canvas.restore()
        canvas.drawRoundRect(cardRect, selectedProfile.cardRadius, selectedProfile.cardRadius, cardStrokePaint)
    }

    // 5. Compact Executive Production Summary Matrix (Single-Band Dark Header + 2/3/4-Col KPI Grid)
    val summaryTop = cardsEndY + 14f
    val summaryCols = when {
        summaryEntries.size <= 4 -> 2
        summaryEntries.size <= 9 -> 3
        else -> 4
    }
    val summaryRows = ceil(summaryEntries.size.toDouble() / summaryCols).toInt().coerceAtLeast(1)
    val summaryGridH = summaryRows * selectedProfile.summaryRowH +
        (summaryRows - 1).coerceAtLeast(0) * selectedProfile.summaryRowGap
    val summaryCardH = selectedProfile.summaryBarH + 12f + summaryGridH + 14f
    val summaryRect = RectF(
        selectedProfile.outerPad,
        summaryTop,
        width - selectedProfile.outerPad,
        summaryTop + summaryCardH
    )
    val summaryRadius = 16f

    canvas.drawRoundRect(
        RectF(summaryRect.left, summaryRect.top + 2.5f, summaryRect.right, summaryRect.bottom + 2.5f),
        summaryRadius,
        summaryRadius,
        shadowPaint
    )
    canvas.drawRoundRect(summaryRect, summaryRadius, summaryRadius, cardFillPaint)

    canvas.save()
    val sumClip = Path().apply {
        addRoundRect(summaryRect, summaryRadius, summaryRadius, Path.Direction.CW)
    }
    canvas.clipPath(sumClip)

    // Dark Slate Executive Summary Bar (Title Left + Bright Emerald Total Badge Right)
    val darkBarPaint = Paint().apply { color = slateDark }
    canvas.drawRect(
        summaryRect.left,
        summaryRect.top,
        summaryRect.right,
        summaryRect.top + selectedProfile.summaryBarH,
        darkBarPaint
    )
    val barCenterY = summaryRect.top + selectedProfile.summaryBarH / 2f

    val grandBadgeText = "TOTAL: $grandTotal PZ"
    val grandBadgeW = maxOf(170f, summaryBarTotalPaint.measureText(grandBadgeText) + 34f)
    val grandBadgeH = (selectedProfile.summaryBarH - 12f).coerceAtLeast(28f)
    val grandBadgeRect = RectF(
        summaryRect.right - 12f - grandBadgeW,
        barCenterY - grandBadgeH / 2f,
        summaryRect.right - 12f,
        barCenterY + grandBadgeH / 2f
    )
    val grandBadgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldBright }
    canvas.drawRoundRect(grandBadgeRect, grandBadgeH / 2f, grandBadgeH / 2f, grandBadgePaint)
    drawTextVerticallyCentered(canvas, grandBadgeText, grandBadgeRect.centerX(), grandBadgeRect.centerY(), summaryBarTotalPaint)

    val sumTitleMaxW = (grandBadgeRect.left - 16f - (summaryRect.left + 18f)).coerceAtLeast(140f)
    val sumTitle = ellipsizeText("RESUMEN DE PRODUCCIÓN", summaryBarTitlePaint, sumTitleMaxW)
    drawTextVerticallyCentered(canvas, sumTitle, summaryRect.left + 18f, barCenterY, summaryBarTitlePaint)

    // Compact Multi-Column KPI Summary Tiles
    val gridPadH = 14f
    val gridTop = summaryRect.top + selectedProfile.summaryBarH + 12f
    val tileColGap = 10f
    val tileW = (summaryRect.width() - gridPadH * 2f - tileColGap * (summaryCols - 1)) / summaryCols
    val tileBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = zebraTintColor }
    val tileBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.4f
        color = cardBorderColor
    }

    summaryEntries.forEachIndexed { idx, (comida, qty) ->
        val rowIdx = idx / summaryCols
        val colIdx = idx % summaryCols
        val left = summaryRect.left + gridPadH + colIdx * (tileW + tileColGap)
        val top = gridTop + rowIdx * (selectedProfile.summaryRowH + selectedProfile.summaryRowGap)
        val tileRect = RectF(left, top, left + tileW, top + selectedProfile.summaryRowH)
        canvas.drawRoundRect(tileRect, 10f, 10f, tileBgPaint)
        canvas.drawRoundRect(tileRect, 10f, 10f, tileBorderPaint)

        val qtyStr = "$qty"
        val qtyReserve = summaryQtyPaint.measureText(qtyStr) + 20f
        val padIn = 12f
        val label = ellipsizeText(comida, summaryComidaPaint, (tileW - padIn * 2f - qtyReserve + 8f).coerceAtLeast(48f))
        drawTextVerticallyCentered(canvas, label, tileRect.left + padIn, tileRect.centerY(), summaryComidaPaint)
        drawTextVerticallyCentered(canvas, qtyStr, tileRect.right - padIn, tileRect.centerY(), summaryQtyPaint)
    }

    canvas.restore()

    val summaryBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.2f
        color = emeraldPrimary
    }
    canvas.drawRoundRect(summaryRect, summaryRadius, summaryRadius, summaryBorderPaint)

    return bitmap
}

private fun drawTextVerticallyCentered(
    canvas: Canvas,
    text: String,
    x: Float,
    centerY: Float,
    paint: Paint
) {
    val fm = paint.fontMetrics
    val baseline = centerY - (fm.ascent + fm.descent) / 2f
    canvas.drawText(text, x, baseline, paint)
}

private fun ellipsizeText(text: String, paint: Paint, maxWidth: Float): String {
    if (paint.measureText(text) <= maxWidth) return text
    var end = text.length
    while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
        end--
    }
    return text.substring(0, end).trimEnd() + "…"
}

fun shareOrganizedOrdersViaWhatsApp(
    context: Context,
    bitmap: Bitmap,
    rawPhone: String = ""
) {
    try {
        val dir = File(context.cacheDir, "shared_reports").apply { mkdirs() }
        val file = File(dir, "Pedidos_Ordenados_WhatsApp.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val jid = if (rawPhone.isNotBlank()) {
            formatPhoneToWhatsAppJid(rawPhone)
        } else {
            formatPhoneToWhatsAppJid(ProductionPreset.DEFAULT_PRODUCTION_WA_PHONE)
        }

        fun buildIntent(pkg: String?): Intent {
            return Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri("", uri)
                if (jid != null && pkg != null) {
                    putExtra("jid", jid)
                }
                if (pkg != null) {
                    setPackage(pkg)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

        try {
            context.startActivity(buildIntent("com.whatsapp"))
        } catch (_: Exception) {
            try {
                context.startActivity(buildIntent("com.whatsapp.w4b"))
            } catch (_: Exception) {
                context.startActivity(Intent.createChooser(buildIntent(null), "Compartir Lista para Embolsar"))
            }
        }
    } catch (e: Exception) {
        Toast.makeText(
            context,
            "Error al compartir imagen: ${e.localizedMessage}",
            Toast.LENGTH_SHORT
        ).show()
    }
}

/**
 * Saves the organized orders bitmap directly into Pictures/FinFlow using MediaStore (zero
 * storage permission required on Android 10+).
 */
fun saveOrganizedOrdersToGallery(
    context: Context,
    bitmap: Bitmap
): Boolean {
    return try {
        val fileName = "Lista_Embolsar_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.png"
        val resolver = context.contentResolver
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/FinFlow")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            ?: return false
        resolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            contentValues.clear()
            contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, contentValues, null, null)
        }
        Toast.makeText(context, "Imagen guardada en Galería", Toast.LENGTH_SHORT).show()
        true
    } catch (e: Exception) {
        Toast.makeText(
            context,
            "No se pudo guardar la imagen: ${e.localizedMessage}",
            Toast.LENGTH_SHORT
        ).show()
        false
    }
}
