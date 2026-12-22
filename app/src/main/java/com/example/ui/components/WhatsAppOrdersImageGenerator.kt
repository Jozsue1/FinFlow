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

/**
 * Generates a high-contrast, kitchen-grade bagging sheet PNG (1080px wide) engineered for rapid
 * scanning on a phone screen while packing hot gorditas:
 * - Clean daylight off-white canvas + crisp white per-person cards with emerald left accent bars
 * - Oversized, unmistakable customer names, bag piece-count badges, and bold vertical item rows
 *   (large quantity box + large guiso label + clean checkbox cue — no cramped horizontal chips)
 * - Optional applied-replacements callout strip (e.g. "Barbacoa -> Requeson")
 * - Bold 2-column grand production summary grid at the bottom.
 */
fun renderOrganizedOrdersBitmap(
    orders: List<ParsedCustomerOrder>,
    totalsByComida: Map<String, Long>,
    batchLabel: String,
    sortAlphabetically: Boolean = true,
    timestampMillis: Long = System.currentTimeMillis(),
    headerTitle: String = "LISTA PARA EMBOLSAR",
    appliedReplacements: List<Pair<String, String>> = emptyList()
): Bitmap {
    val width = 1080
    val outerPadding = 34f
    val contentWidth = width - outerPadding * 2f

    val displayOrders = if (sortAlphabetically) {
        orders.sortedBy { it.customerName.lowercase(Locale.getDefault()) }
    } else {
        orders
    }
    val grandTotal = totalsByComida.values.sum()
    val dateStr = SimpleDateFormat("dd MMM yyyy • HH:mm", Locale("es", "MX"))
        .format(Date(timestampMillis))
        .replace(".", "")
        .replaceFirstChar { it.uppercase() }

    // Palette — High-Contrast Daylight Ticket
    val canvasBgColor = AndroidColor.parseColor("#EEF2F6")
    val cardWhiteColor = AndroidColor.parseColor("#FFFFFF")
    val cardBorderColor = AndroidColor.parseColor("#CBD5E1")
    val zebraTintColor = AndroidColor.parseColor("#F8FAFC")
    val emeraldDark = AndroidColor.parseColor("#065F46")
    val emeraldPrimary = AndroidColor.parseColor("#059669")
    val emeraldMintBg = AndroidColor.parseColor("#D1FAE5")
    val emeraldSoftBg = AndroidColor.parseColor("#ECFDF5")
    val inkPrimary = AndroidColor.parseColor("#0F172A")
    val inkSecondary = AndroidColor.parseColor("#475569")
    val inkMuted = AndroidColor.parseColor("#64748B")
    val dividerColor = AndroidColor.parseColor("#E2E8F0")
    val amberBg = AndroidColor.parseColor("#FEF3C7")
    val amberBorder = AndroidColor.parseColor("#F59E0B")
    val amberInk = AndroidColor.parseColor("#92400E")

    // Typography Paints (large, crisp, phone-screen-first sizing for 1080px canvas)
    val headerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 46f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val headerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#D1FAE5")
        textSize = 27f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
    val headerStatBigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = emeraldDark
        textSize = 31f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val headerStatSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 25f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val replacementTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = amberInk
        textSize = 25f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val sectionLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkSecondary
        textSize = 24f
        letterSpacing = 0.08f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val indexTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 31f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val customerNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkPrimary
        textSize = 41f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val customerTotalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = emeraldDark
        textSize = 33f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val itemQtyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = emeraldDark
        textSize = 37f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val itemNamePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkPrimary
        textSize = 35f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val noteTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = amberInk
        textSize = 26f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val summaryHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = emeraldDark
        textSize = 31f
        letterSpacing = 0.04f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val summaryComidaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkPrimary
        textSize = 30f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val summaryQtyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = emeraldPrimary
        textSize = 39f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
    }
    val grandLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 32f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val grandValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 40f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
    }
    val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = inkMuted
        textSize = 22f
        textAlign = Paint.Align.CENTER
    }

    // Geometry constants
    val headerHeight = 186f
    val replacementsBannerHeight = if (appliedReplacements.isNotEmpty()) 68f else 0f
    val replacementsTopGap = if (appliedReplacements.isNotEmpty()) 20f else 0f
    val sectionHeaderHeight = 40f
    val cardGap = 20f
    val cardHeaderHeight = 86f
    val itemRowHeight = 66f
    val cardBottomPadding = 16f
    val noteBandHeight = 52f

    // Exact per-card height measurement
    val cardHeights = displayOrders.map { order ->
        val rowsH = order.items.size.coerceAtLeast(1) * itemRowHeight
        val noteH = if (order.note.isNotBlank()) noteBandHeight + 10f else 0f
        cardHeaderHeight + 2f + rowsH + noteH + cardBottomPadding
    }
    val cardsTotalHeight = cardHeights.sum() + (displayOrders.size - 1).coerceAtLeast(0) * cardGap

    val summaryEntries = totalsByComida.entries.filter { it.value > 0L }.toList()
    val summaryCols = 2
    val summaryRowCount = ceil(summaryEntries.size.toDouble() / summaryCols).toInt().coerceAtLeast(1)
    val summaryRowHeight = 76f
    val summaryRowGap = 14f
    val summaryGridHeight = summaryRowCount * summaryRowHeight + (summaryRowCount - 1).coerceAtLeast(0) * summaryRowGap
    val summaryCardHeight = 28f + 46f + 22f + summaryGridHeight + 24f + 86f + 28f

    val totalHeight = (
        headerHeight +
            replacementsTopGap +
            replacementsBannerHeight +
            26f +
            sectionHeaderHeight +
            14f +
            cardsTotalHeight +
            32f +
            summaryCardHeight +
            62f
        ).toInt().coerceAtLeast(760)

    val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    // 1. Clean Light Canvas Background
    canvas.drawColor(canvasBgColor)

    // 2. Crisp Forest-Emerald Header Banner
    val headerBgPaint = Paint().apply {
        shader = LinearGradient(
            0f, 0f, width.toFloat(), headerHeight,
            AndroidColor.parseColor("#064E3B"),
            AndroidColor.parseColor("#047857"),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, width.toFloat(), headerHeight, headerBgPaint)

    val topStripePaint = Paint().apply { color = AndroidColor.parseColor("#34D399") }
    canvas.drawRect(0f, 0f, width.toFloat(), 10f, topStripePaint)

    val titleY = 84f
    val cleanTitle = ellipsizeText(headerTitle.uppercase(Locale.getDefault()), headerTitlePaint, contentWidth - 290f)
    canvas.drawText(cleanTitle, outerPadding, titleY, headerTitlePaint)
    val batchTag = if (batchLabel.isNotBlank()) "  •  $batchLabel" else ""
    canvas.drawText("$dateStr$batchTag", outerPadding, 132f, headerSubPaint)

    // Right Header Stat Pills (Total Pieces + Customers Count)
    val totalPillText = "$grandTotal PZ"
    val totalPillW = maxOf(196f, headerStatBigPaint.measureText(totalPillText) + 48f)
    val totalPillRect = RectF(width - outerPadding - totalPillW, 40f, width - outerPadding, 98f)
    val whitePillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.WHITE }
    canvas.drawRoundRect(totalPillRect, 29f, 29f, whitePillPaint)
    drawTextVerticallyCentered(canvas, totalPillText, totalPillRect.centerX(), totalPillRect.centerY(), headerStatBigPaint)

    val countPillText = "${displayOrders.size} ${if (displayOrders.size == 1) "PERSONA" else "PERSONAS"}"
    val countPillW = maxOf(196f, headerStatSubPaint.measureText(countPillText) + 40f)
    val countPillRect = RectF(width - outerPadding - countPillW, 110f, width - outerPadding, 156f)
    val glassPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#1AFFFFFF") }
    val glassPillBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = AndroidColor.parseColor("#80D1FAE5")
    }
    canvas.drawRoundRect(countPillRect, 23f, 23f, glassPillPaint)
    canvas.drawRoundRect(countPillRect, 23f, 23f, glassPillBorder)
    drawTextVerticallyCentered(canvas, countPillText, countPillRect.centerX(), countPillRect.centerY(), headerStatSubPaint)

    var cursorY = headerHeight

    // 3. Optional Applied Replacements Banner (e.g. Barbacoa -> Requesón)
    if (appliedReplacements.isNotEmpty()) {
        cursorY += replacementsTopGap
        val bannerRect = RectF(outerPadding, cursorY, width - outerPadding, cursorY + replacementsBannerHeight)
        val bannerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = amberBg }
        val bannerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.4f
            color = amberBorder
        }
        canvas.drawRoundRect(bannerRect, 18f, 18f, bannerBg)
        canvas.drawRoundRect(bannerRect, 18f, 18f, bannerBorder)
        val replacementSummary = appliedReplacements.joinToString("  •  ") { (from, to) -> "$from → $to" }
        val bannerText = ellipsizeText("Reemplazo aplicado: $replacementSummary", replacementTextPaint, contentWidth - 44f)
        drawTextVerticallyCentered(canvas, bannerText, bannerRect.left + 22f, bannerRect.centerY(), replacementTextPaint)
        cursorY += replacementsBannerHeight
    }

    // 4. Section Label
    cursorY += 26f
    val orderLabel = if (sortAlphabetically) "PEDIDOS POR PERSONA (A–Z)" else "PEDIDOS POR PERSONA"
    canvas.drawText(orderLabel, outerPadding + 4f, cursorY + 28f, sectionLabelPaint)
    cursorY += sectionHeaderHeight + 14f

    // 5. High-Contrast Per-Person Packing Cards
    val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardWhiteColor }
    val cardStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.2f
        color = cardBorderColor
    }
    val accentStripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldPrimary }
    val indexCirclePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldPrimary }
    val totalBadgeFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldMintBg }
    val dividerPaint = Paint().apply {
        color = dividerColor
        strokeWidth = 2f
    }
    val zebraBgPaint = Paint().apply { color = zebraTintColor }
    val qtyBoxFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldSoftBg }
    val qtyBoxBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.4f
        color = emeraldPrimary
    }
    val checkboxBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.6f
        color = AndroidColor.parseColor("#CBD5E1")
    }
    val noteBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = amberBg }

    val cardRadius = 22f
    val stripeWidth = 12f

    displayOrders.forEachIndexed { idx, order ->
        val cardH = cardHeights[idx]
        val cardRect = RectF(outerPadding, cursorY, width - outerPadding, cursorY + cardH)

        // Card container
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardFillPaint)

        // Left emerald accent bar clipped cleanly inside card
        canvas.save()
        val clipPath = android.graphics.Path().apply {
            addRoundRect(cardRect, cardRadius, cardRadius, android.graphics.Path.Direction.CW)
        }
        canvas.clipPath(clipPath)
        canvas.drawRect(cardRect.left, cardRect.top, cardRect.left + stripeWidth, cardRect.bottom, accentStripePaint)

        // Card Header (Bag #, HUGE Name, Total Pieces Badge)
        val headerCenterY = cardRect.top + cardHeaderHeight / 2f
        val leftContentX = cardRect.left + stripeWidth + 24f

        val badgeSize = 54f
        val badgeRect = RectF(
            leftContentX,
            headerCenterY - badgeSize / 2f,
            leftContentX + badgeSize,
            headerCenterY + badgeSize / 2f
        )
        canvas.drawRoundRect(badgeRect, 15f, 15f, indexCirclePaint)
        drawTextVerticallyCentered(canvas, "${idx + 1}", badgeRect.centerX(), badgeRect.centerY(), indexTextPaint)

        // Right-aligned total badge
        val cTotalText = "${order.totalPieces} pz"
        val cTotalW = maxOf(128f, customerTotalPaint.measureText(cTotalText) + 38f)
        val cTotalRect = RectF(
            cardRect.right - 24f - cTotalW,
            headerCenterY - 27f,
            cardRect.right - 24f,
            headerCenterY + 27f
        )
        canvas.drawRoundRect(cTotalRect, 16f, 16f, totalBadgeFillPaint)
        drawTextVerticallyCentered(canvas, cTotalText, cTotalRect.centerX(), cTotalRect.centerY(), customerTotalPaint)

        // Customer Name
        val nameX = badgeRect.right + 20f
        val maxNameW = (cTotalRect.left - 18f - nameX).coerceAtLeast(120f)
        val clippedName = ellipsizeText(order.customerName, customerNamePaint, maxNameW)
        drawTextVerticallyCentered(canvas, clippedName, nameX, headerCenterY, customerNamePaint)

        // Divider under customer header
        val divY = cardRect.top + cardHeaderHeight
        canvas.drawLine(cardRect.left + stripeWidth, divY, cardRect.right, divY, dividerPaint)

        // Clean Vertical Item Rows (1 guiso per row for instant scanning while bagging)
        var rowTop = divY + 2f
        order.items.forEachIndexed { rowIdx, item ->
            val rowBottom = rowTop + itemRowHeight
            if (rowIdx % 2 == 1) {
                canvas.drawRect(cardRect.left + stripeWidth, rowTop, cardRect.right, rowBottom, zebraBgPaint)
            }
            val rowCenterY = (rowTop + rowBottom) / 2f

            // Bold Quantity Box on Left
            val qtyStr = "${item.quantity}"
            val qtyBoxW = maxOf(80f, itemQtyPaint.measureText(qtyStr) + 30f)
            val qtyBoxH = 50f
            val qtyRect = RectF(
                leftContentX,
                rowCenterY - qtyBoxH / 2f,
                leftContentX + qtyBoxW,
                rowCenterY + qtyBoxH / 2f
            )
            canvas.drawRoundRect(qtyRect, 13f, 13f, qtyBoxFillPaint)
            canvas.drawRoundRect(qtyRect, 13f, 13f, qtyBoxBorderPaint)
            drawTextVerticallyCentered(canvas, qtyStr, qtyRect.centerX(), qtyRect.centerY(), itemQtyPaint)

            // Subtle Empty Check Box on Far Right
            val checkSize = 32f
            val checkRect = RectF(
                cardRect.right - 28f - checkSize,
                rowCenterY - checkSize / 2f,
                cardRect.right - 28f,
                rowCenterY + checkSize / 2f
            )
            canvas.drawRoundRect(checkRect, 8f, 8f, checkboxBorderPaint)

            // Large, Bold Guiso Name
            val labelX = qtyRect.right + 22f
            val maxLabelW = (checkRect.left - 18f - labelX).coerceAtLeast(120f)
            val clippedComida = ellipsizeText(item.comidaName, itemNamePaint, maxLabelW)
            drawTextVerticallyCentered(canvas, clippedComida, labelX, rowCenterY, itemNamePaint)

            // Subtle thin row separator between items
            if (rowIdx < order.items.lastIndex) {
                canvas.drawLine(leftContentX, rowBottom, cardRect.right - 24f, rowBottom, dividerPaint)
            }

            rowTop = rowBottom
        }

        // Optional Note Pill
        if (order.note.isNotBlank()) {
            val noteTop = rowTop + 8f
            val noteRect = RectF(leftContentX, noteTop, cardRect.right - 24f, noteTop + noteBandHeight)
            canvas.drawRoundRect(noteRect, 12f, 12f, noteBgPaint)
            val clippedNote = ellipsizeText("Nota: ${order.note}", noteTextPaint, noteRect.width() - 28f)
            drawTextVerticallyCentered(canvas, clippedNote, noteRect.left + 14f, noteRect.centerY(), noteTextPaint)
        }

        canvas.restore()

        // Outer border drawn cleanly on top
        canvas.drawRoundRect(cardRect, cardRadius, cardRadius, cardStrokePaint)

        cursorY += cardH + cardGap
    }

    // 6. Grand Production Summary Card (High-Contrast White + Bold Emerald Totals)
    cursorY += 12f
    val summaryRect = RectF(outerPadding, cursorY, width - outerPadding, cursorY + summaryCardHeight)
    val summaryBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3.2f
        color = emeraldPrimary
    }
    canvas.drawRoundRect(summaryRect, 24f, 24f, cardFillPaint)
    canvas.drawRoundRect(summaryRect, 24f, 24f, summaryBorderPaint)

    canvas.drawText(
        "RESUMEN TOTAL PARA PRODUCCIÓN",
        summaryRect.left + 28f,
        summaryRect.top + 60f,
        summaryHeaderPaint
    )

    val sumGridTop = summaryRect.top + 92f
    val gridInnerWidth = summaryRect.width() - 56f
    val colGap = 16f
    val colWidth = (gridInnerWidth - colGap) / 2f
    val tileBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = zebraTintColor }
    val tileBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f
        color = cardBorderColor
    }

    summaryEntries.forEachIndexed { idx, (comida, qty) ->
        val rowIdx = idx / 2
        val colIdx = idx % 2
        val left = summaryRect.left + 28f + colIdx * (colWidth + colGap)
        val top = sumGridTop + rowIdx * (summaryRowHeight + summaryRowGap)
        val tileRect = RectF(left, top, left + colWidth, top + summaryRowHeight)
        canvas.drawRoundRect(tileRect, 16f, 16f, tileBgPaint)
        canvas.drawRoundRect(tileRect, 16f, 16f, tileBorderPaint)

        val qtyStr = "$qty"
        val qtyReserve = summaryQtyPaint.measureText(qtyStr) + 32f
        val label = ellipsizeText(comida, summaryComidaPaint, (colWidth - 22f - qtyReserve).coerceAtLeast(80f))
        drawTextVerticallyCentered(canvas, label, tileRect.left + 20f, tileRect.centerY(), summaryComidaPaint)
        drawTextVerticallyCentered(canvas, qtyStr, tileRect.right - 20f, tileRect.centerY(), summaryQtyPaint)
    }

    // Full-Width Bold Emerald Grand Total Bar
    val grandBarTop = sumGridTop + summaryGridHeight + 24f
    val grandBarRect = RectF(summaryRect.left + 28f, grandBarTop, summaryRect.right - 28f, grandBarTop + 86f)
    val grandBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldPrimary }
    canvas.drawRoundRect(grandBarRect, 18f, 18f, grandBarPaint)

    drawTextVerticallyCentered(canvas, "TOTAL GENERAL", grandBarRect.left + 26f, grandBarRect.centerY(), grandLabelPaint)
    drawTextVerticallyCentered(canvas, "$grandTotal PIEZAS", grandBarRect.right - 26f, grandBarRect.centerY(), grandValuePaint)

    // Clean Footer
    canvas.drawText(
        "Lista para embolsar • ${displayOrders.size} ${if (displayOrders.size == 1) "persona" else "personas"} • $grandTotal piezas",
        width / 2f,
        totalHeight - 22f,
        footerPaint
    )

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
