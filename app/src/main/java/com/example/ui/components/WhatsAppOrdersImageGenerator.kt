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
 * Generates a crisp, high-resolution, WhatsApp-ready PNG image displaying all parsed customer
 * orders cleanly organized with per-customer subtotals and a bold grand production summary grid.
 */
fun renderOrganizedOrdersBitmap(
    orders: List<ParsedCustomerOrder>,
    totalsByComida: Map<String, Long>,
    batchLabel: String,
    sortAlphabetically: Boolean = true,
    timestampMillis: Long = System.currentTimeMillis()
): Bitmap {
    val width = 1080
    val outerPadding = 40f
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

    // Paints
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.WHITE
        textSize = 44f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#CBD5E1")
        textSize = 24f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }
    val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#052E16")
        textSize = 23f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val indexPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#34D399")
        textSize = 24f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val customerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#F8FAFC")
        textSize = 31f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val customerTotalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#6EE7B7")
        textSize = 27f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val itemChipTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#E2E8F0")
        textSize = 24f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val itemQtyTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#34D399")
        textSize = 24f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#94A3B8")
        textSize = 21f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
    }
    val sectionLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#94A3B8")
        textSize = 21f
        letterSpacing = 0.08f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val summaryComidaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#F1F5F9")
        textSize = 25f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val summaryQtyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#34D399")
        textSize = 29f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
    }
    val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#64748B")
        textSize = 20f
        textAlign = Paint.Align.CENTER
    }

    // Measure wrapped rows for each customer so height is exact with zero clipping
    data class MeasuredOrderCard(
        val order: ParsedCustomerOrder,
        val chipRows: List<List<Pair<String, Long>>>,
        val heightPx: Float
    )

    val cardInnerPadX = 24f
    val chipHorizontalGap = 12f
    val chipVerticalGap = 10f
    val chipHeight = 42f
    val chipPadX = 16f
    val availableChipsWidth = contentWidth - cardInnerPadX * 2f - 66f

    val measuredCards = displayOrders.map { order ->
        val rows = mutableListOf<MutableList<Pair<String, Long>>>()
        var currentRow = mutableListOf<Pair<String, Long>>()
        var currentRowW = 0f

        order.items.forEach { item ->
            val label = item.comidaName
            val qtyStr = "${item.quantity}"
            val chipW = itemQtyTextPaint.measureText(qtyStr) + 10f + itemChipTextPaint.measureText(label) + chipPadX * 2f
            if (currentRow.isNotEmpty() && currentRowW + chipHorizontalGap + chipW > availableChipsWidth) {
                rows.add(currentRow)
                currentRow = mutableListOf()
                currentRowW = 0f
            }
            if (currentRow.isNotEmpty()) {
                currentRowW += chipHorizontalGap
            }
            currentRow.add(label to item.quantity)
            currentRowW += chipW
        }
        if (currentRow.isNotEmpty()) rows.add(currentRow)

        val rowsHeight = if (rows.isEmpty()) 0f else rows.size * chipHeight + (rows.size - 1) * chipVerticalGap
        val noteHeight = if (order.note.isNotBlank()) 34f else 0f
        val totalCardHeight = 22f + 46f + 14f + rowsHeight + noteHeight + 22f
        MeasuredOrderCard(order, rows, totalCardHeight)
    }

    val headerHeight = 196f
    val sectionHeaderHeight = 42f
    val cardGap = 14f
    val cardsTotalHeight = measuredCards.sumOf { it.heightPx.toDouble() }.toFloat() +
        (measuredCards.size - 1).coerceAtLeast(0) * cardGap

    val summaryEntries = totalsByComida.entries.filter { it.value > 0L }.toList()
    val summaryCols = 2
    val summaryRowCount = ceil(summaryEntries.size.toDouble() / summaryCols).toInt().coerceAtLeast(1)
    val summaryRowHeight = 62f
    val summaryRowGap = 12f
    val summaryGridHeight = summaryRowCount * summaryRowHeight + (summaryRowCount - 1).coerceAtLeast(0) * summaryRowGap
    val summaryCardHeight = 26f + 46f + 18f + summaryGridHeight + 22f + 74f + 26f

    val totalHeight = (
        headerHeight +
            26f +
            sectionHeaderHeight +
            10f +
            cardsTotalHeight +
            30f +
            summaryCardHeight +
            56f
        ).toInt().coerceAtLeast(720)

    val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    // Background Gradient
    val bgPaint = Paint().apply {
        shader = LinearGradient(
            0f, 0f, 0f, totalHeight.toFloat(),
            AndroidColor.parseColor("#0B1120"),
            AndroidColor.parseColor("#0F172A"),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(0f, 0f, width.toFloat(), totalHeight.toFloat(), bgPaint)

    // Header Card
    val headerRect = RectF(0f, 0f, width.toFloat(), headerHeight)
    val headerBgPaint = Paint().apply {
        shader = LinearGradient(
            0f, 0f, width.toFloat(), headerHeight,
            AndroidColor.parseColor("#064E3B"),
            AndroidColor.parseColor("#0F172A"),
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(headerRect, headerBgPaint)

    // Top Accent Bar
    val accentBarPaint = Paint().apply { color = AndroidColor.parseColor("#10B981") }
    canvas.drawRect(0f, 0f, width.toFloat(), 8f, accentBarPaint)

    canvas.drawText("PEDIDOS DEL DÍA", outerPadding, 82f, titlePaint)
    val batchTag = if (batchLabel.isNotBlank()) " • $batchLabel" else ""
    canvas.drawText("$dateStr$batchTag", outerPadding, 120f, subtitlePaint)

    // Header Stats Pills
    val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#34D399") }
    val countPillText = "${displayOrders.size} ${if (displayOrders.size == 1) "cliente" else "clientes"}"
    val totalPillText = "$grandTotal pz total"

    val totalPillW = pillTextPaint.measureText(totalPillText) + 40f
    val totalPillRect = RectF(width - outerPadding - totalPillW, 50f, width - outerPadding, 98f)
    canvas.drawRoundRect(totalPillRect, 24f, 24f, pillPaint)
    canvas.drawText(totalPillText, totalPillRect.centerX(), totalPillRect.centerY() + 8f, pillTextPaint)

    val countPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#1E293B")
    }
    val countBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = AndroidColor.parseColor("#34D399")
    }
    val countTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#E2E8F0")
        textSize = 21f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val countPillW = countTextPaint.measureText(countPillText) + 34f
    val countPillRect = RectF(width - outerPadding - countPillW, 112f, width - outerPadding, 152f)
    canvas.drawRoundRect(countPillRect, 20f, 20f, countPillPaint)
    canvas.drawRoundRect(countPillRect, 20f, 20f, countBorderPaint)
    canvas.drawText(countPillText, countPillRect.centerX(), countPillRect.centerY() + 7f, countTextPaint)

    // Section Label
    var cursorY = headerHeight + 26f
    val orderLabel = if (sortAlphabetically) "LISTA ORDENADA (A–Z)" else "LISTA DE PEDIDOS"
    canvas.drawText(orderLabel, outerPadding, cursorY + 26f, sectionLabelPaint)
    cursorY += sectionHeaderHeight + 10f

    // Customer Order Cards
    val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#162033") }
    val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f
        color = AndroidColor.parseColor("#29374E")
    }
    val idxBadgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#0C3B2E") }
    val totalBadgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#0C3B2E") }
    val chipBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#1E293B") }
    val chipBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.4f
        color = AndroidColor.parseColor("#334155")
    }

    measuredCards.forEachIndexed { idx, measured ->
        val order = measured.order
        val rect = RectF(outerPadding, cursorY, width - outerPadding, cursorY + measured.heightPx)
        canvas.drawRoundRect(rect, 22f, 22f, cardBgPaint)
        canvas.drawRoundRect(rect, 22f, 22f, cardBorderPaint)

        // Number Badge
        val badgeRect = RectF(rect.left + cardInnerPadX, rect.top + 22f, rect.left + cardInnerPadX + 48f, rect.top + 68f)
        canvas.drawRoundRect(badgeRect, 13f, 13f, idxBadgeBg)
        canvas.drawText((idx + 1).toString().padStart(2, '0'), badgeRect.centerX(), badgeRect.centerY() + 8f, indexPaint)

        // Customer Name
        val nameX = badgeRect.right + 18f
        val maxNameWidth = rect.right - cardInnerPadX - 130f - nameX
        val clippedName = ellipsizeText(order.customerName, customerPaint, maxNameWidth)
        canvas.drawText(clippedName, nameX, badgeRect.centerY() + 10f, customerPaint)

        // Customer Total Pill
        val cTotalText = "${order.totalPieces} pz"
        val cTotalW = maxOf(88f, customerTotalPaint.measureText(cTotalText) + 28f)
        val cTotalRect = RectF(rect.right - cardInnerPadX - cTotalW, rect.top + 24f, rect.right - cardInnerPadX, rect.top + 66f)
        canvas.drawRoundRect(cTotalRect, 21f, 21f, totalBadgeBg)
        canvas.drawText(cTotalText, cTotalRect.centerX(), cTotalRect.centerY() + 9f, customerTotalPaint)

        // Item Chips
        var chipY = badgeRect.bottom + 14f
        measured.chipRows.forEach { row ->
            var chipX = nameX
            row.forEach { (comida, qty) ->
                val qtyStr = qty.toString()
                val qtyW = itemQtyTextPaint.measureText(qtyStr)
                val labelW = itemChipTextPaint.measureText(comida)
                val chipW = qtyW + 10f + labelW + chipPadX * 2f
                val chipRect = RectF(chipX, chipY, chipX + chipW, chipY + chipHeight)
                canvas.drawRoundRect(chipRect, 12f, 12f, chipBgPaint)
                canvas.drawRoundRect(chipRect, 12f, 12f, chipBorderPaint)
                canvas.drawText(qtyStr, chipRect.left + chipPadX, chipRect.centerY() + 8f, itemQtyTextPaint)
                canvas.drawText(comida, chipRect.left + chipPadX + qtyW + 10f, chipRect.centerY() + 8f, itemChipTextPaint)
                chipX += chipW + chipHorizontalGap
            }
            chipY += chipHeight + chipVerticalGap
        }

        if (order.note.isNotBlank()) {
            val clippedNote = ellipsizeText("Nota: ${order.note}", notePaint, availableChipsWidth)
            canvas.drawText(clippedNote, nameX, chipY + 20f, notePaint)
        }

        cursorY += measured.heightPx + cardGap
    }

    // Grand Production Summary Card
    cursorY += 16f
    val summaryRect = RectF(outerPadding, cursorY, width - outerPadding, cursorY + summaryCardHeight)
    val summaryBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#0D1B2A") }
    val summaryBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.4f
        color = AndroidColor.parseColor("#10B981")
    }
    canvas.drawRoundRect(summaryRect, 26f, 26f, summaryBgPaint)
    canvas.drawRoundRect(summaryRect, 26f, 26f, summaryBorderPaint)

    val sumTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#34D399")
        textSize = 26f
        letterSpacing = 0.06f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText("RESUMEN TOTAL PARA PRODUCCIÓN", summaryRect.left + 26f, summaryRect.top + 56f, sumTitlePaint)

    val sumGridTop = summaryRect.top + 90f
    val gridInnerWidth = summaryRect.width() - 52f
    val colGap = 14f
    val colWidth = (gridInnerWidth - colGap) / 2f
    val tileBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#17263C") }

    summaryEntries.forEachIndexed { idx, (comida, qty) ->
        val rowIdx = idx / 2
        val colIdx = idx % 2
        val left = summaryRect.left + 26f + colIdx * (colWidth + colGap)
        val top = sumGridTop + rowIdx * (summaryRowHeight + summaryRowGap)
        val tileRect = RectF(left, top, left + colWidth, top + summaryRowHeight)
        canvas.drawRoundRect(tileRect, 14f, 14f, tileBgPaint)
        val label = ellipsizeText(comida, summaryComidaPaint, colWidth - 110f)
        canvas.drawText(label, tileRect.left + 18f, tileRect.centerY() + 8f, summaryComidaPaint)
        canvas.drawText("$qty", tileRect.right - 18f, tileRect.centerY() + 10f, summaryQtyPaint)
    }

    // Grand Total Bar inside Summary
    val grandBarTop = sumGridTop + summaryGridHeight + 22f
    val grandBarRect = RectF(summaryRect.left + 26f, grandBarTop, summaryRect.right - 26f, grandBarTop + 74f)
    val grandBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.parseColor("#10B981") }
    canvas.drawRoundRect(grandBarRect, 18f, 18f, grandBarPaint)

    val grandLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#052E16")
        textSize = 28f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val grandValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = AndroidColor.parseColor("#052E16")
        textSize = 34f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
    }
    canvas.drawText("TOTAL GENERAL", grandBarRect.left + 24f, grandBarRect.centerY() + 10f, grandLabelPaint)
    canvas.drawText("$grandTotal PZ", grandBarRect.right - 24f, grandBarRect.centerY() + 12f, grandValPaint)

    // Subtle Footer
    canvas.drawText(
        "Pedidos organizados • ${displayOrders.size} clientes • $grandTotal piezas",
        width / 2f,
        totalHeight - 22f,
        footerPaint
    )

    return bitmap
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
                context.startActivity(Intent.createChooser(buildIntent(null), "Compartir Pedidos Ordenados"))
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
        val fileName = "Pedidos_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.png"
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
