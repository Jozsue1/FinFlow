package com.example.ui.components

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.model.EmployeeRecord
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentPlan
import com.example.data.model.PaymentStatus
import com.example.data.model.PointOfSale
import com.example.ui.viewmodel.LedgerViewModel
import java.io.File
import java.io.FileOutputStream
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Single expense item displayed on the POS sales receipt ticket.
 */
data class PosReceiptExpenseLine(
    val concept: String,
    val amount: Double,
    val isDeductedFromDelivery: Boolean
)

/**
 * Fully resolved data snapshot used to render an Ultra HD POS sales receipt ticket.
 */
data class PosReceiptPayload(
    val transaction: LedgerTransaction,
    val posName: String,
    val managerName: String,
    val managerWhatsApp: String,
    val dateMillis: Long,
    val deliveredPieces: Long,
    val lunchPieces: Long,
    val leftoverPieces: Long,
    val soldPieces: Long,
    val unitPrice: Double,
    val grossSalesAmount: Double,
    val deductedExpenseTotal: Double,
    val netAmountToDeliver: Double,
    val relatedExpenses: List<PosReceiptExpenseLine>,
    val notes: String,
    val isPending: Boolean,
    val folio: String
)

private fun normalizeReceiptMatchKey(raw: String): String {
    return Normalizer.normalize(raw.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .replace(Regex("^(?:pv:?\\s*|punto(?:\\s+de\\s+venta)?\\s+|la\\s+|el\\s+)"), "")
        .replace(Regex("\\s+"), " ")
        .trim()
}

/**
 * Resolves all financial, piece-count, manager, and related-expense details for a POS income record.
 */
fun buildPosReceiptPayload(
    transaction: LedgerTransaction,
    pointsOfSale: List<PointOfSale>,
    allExpenseTransactions: List<LedgerTransaction>,
    employees: List<EmployeeRecord>,
    managerOverride: EmployeeRecord? = null,
    whatsAppOverride: String? = null
): PosReceiptPayload {
    val resolvedPosName = transaction.posName.trim().ifBlank {
        transaction.category.trim().ifBlank {
            cleanWhatsAppMarker(transaction.reason)
                .removePrefix("Venta PV:")
                .substringBefore("(")
                .trim()
                .ifBlank { "Punto de Venta" }
        }
    }

    val matchedManager = managerOverride
        ?: EmployeeRecord.findManagerForPointOfSale(resolvedPosName, employees)
    val resolvedManagerName = matchedManager?.name?.trim().orEmpty()
    val resolvedWhatsApp = whatsAppOverride?.trim()?.takeIf { it.isNotBlank() }
        ?: matchedManager?.resolvedWhatsAppPhone().orEmpty()

    val unitPrice = transaction.resolvePosUnitPrice(pointsOfSale)
    val breakdown = transaction.parsePosPieceBreakdown(fallbackUnitPrice = unitPrice)

    val lunchPieces = breakdown.lunchPieces.coerceAtLeast(0L)
    val leftoverPieces = breakdown.leftoverPieces.coerceAtLeast(0L)
    val soldPieces = when {
        breakdown.soldPieces > 0L -> breakdown.soldPieces
        transaction.gorditasSold > 0L -> transaction.gorditasSold
        unitPrice > 0.0 -> ((transaction.grossAmount.takeIf { it > 0.0 } ?: transaction.amount) / unitPrice).roundToInt().toLong().coerceAtLeast(0L)
        else -> 0L
    }
    val deliveredPieces = if (breakdown.deliveredPieces > 0L) {
        breakdown.deliveredPieces
    } else {
        (soldPieces + lunchPieces + leftoverPieces).coerceAtLeast(soldPieces)
    }

    val grossSalesAmount = when {
        transaction.grossAmount > 0.0 -> transaction.grossAmount
        soldPieces > 0L && unitPrice > 0.0 -> soldPieces * unitPrice
        transaction.deductedExpenseAmount > 0.0 -> transaction.amount + transaction.deductedExpenseAmount
        else -> transaction.amount
    }

    val deductedTotal = transaction.deductedExpenseAmount.coerceAtLeast(0.0)
    val netAmountToDeliver = transaction.amount.coerceAtLeast(0.0)

    // Collect expenses related to this POS sale
    val expenseLines = mutableListOf<PosReceiptExpenseLine>()
    val linkedExpenseDoc = transaction.linkedExpenseId.takeIf { it.isNotBlank() }?.let { linkedId ->
        allExpenseTransactions.firstOrNull { it.id == linkedId }
    }

    if (deductedTotal > 0.0) {
        val rawReason = transaction.linkedExpenseReason.trim()
            .ifBlank { linkedExpenseDoc?.let { cleanWhatsAppMarker(it.reason).trim() }.orEmpty() }
            .ifBlank { "Gasto descontado del punto" }
        expenseLines.add(
            PosReceiptExpenseLine(
                concept = rawReason,
                amount = deductedTotal,
                isDeductedFromDelivery = true
            )
        )
    }

    // Also include any other same-day expense explicitly assigned to this Point of Sale
    val txDayStart = PaymentPlan.startOfDayMillis(transaction.dateMillis)
    val posMatchKey = normalizeReceiptMatchKey(resolvedPosName)
    if (posMatchKey.isNotBlank()) {
        val sameDayPosExpenses = allExpenseTransactions.filter { exp ->
            if (exp.id == transaction.linkedExpenseId) return@filter false
            if (PaymentPlan.startOfDayMillis(exp.dateMillis) != txDayStart) return@filter false
            val matchesPosId = transaction.posId.isNotBlank() && exp.posId == transaction.posId
            val expPosKey = normalizeReceiptMatchKey(exp.posName)
            val matchesPosName = expPosKey.isNotBlank() &&
                (expPosKey == posMatchKey || expPosKey.contains(posMatchKey) || posMatchKey.contains(expPosKey))
            if (!matchesPosId && !matchesPosName) return@filter false
            // Avoid duplicating an expense already accounted for in deductedExpenseAmount
            val alreadyCounted = deductedTotal > 0.0 && abs(exp.amount - deductedTotal) < 0.01 &&
                linkedExpenseDoc == null
            !alreadyCounted
        }
        sameDayPosExpenses.forEach { exp ->
            val concept = cleanWhatsAppMarker(exp.reason).trim()
                .ifBlank { exp.category.trim().ifBlank { "Gasto del punto" } }
            expenseLines.add(
                PosReceiptExpenseLine(
                    concept = concept,
                    amount = exp.amount,
                    isDeductedFromDelivery = false
                )
            )
        }
    }

    val cleanNotes = cleanWhatsAppMarker(breakdown.userNotes)
        .replace(Regex("^Venta\\s+PV:[^()]*", RegexOption.IGNORE_CASE), "")
        .trim()
        .trim('-', '•', '|', ':')
        .trim()

    val shortFolio = transaction.id
        .filter { it.isLetterOrDigit() }
        .takeLast(6)
        .uppercase(Locale.US)
        .ifBlank {
            SimpleDateFormat("MMddHH", Locale.US).format(Date(transaction.dateMillis))
        }

    return PosReceiptPayload(
        transaction = transaction,
        posName = resolvedPosName,
        managerName = resolvedManagerName,
        managerWhatsApp = resolvedWhatsApp,
        dateMillis = transaction.dateMillis,
        deliveredPieces = deliveredPieces,
        lunchPieces = lunchPieces,
        leftoverPieces = leftoverPieces,
        soldPieces = soldPieces,
        unitPrice = unitPrice,
        grossSalesAmount = grossSalesAmount,
        deductedExpenseTotal = deductedTotal,
        netAmountToDeliver = netAmountToDeliver,
        relatedExpenses = expenseLines,
        notes = cleanNotes,
        isPending = transaction.paymentStatus == PaymentStatus.PENDING.name,
        folio = shortFolio
    )
}

/**
 * Generates a clean, mobile-first high-DPI (1080px wide) ticket-style receipt Bitmap
 * with large, effortlessly readable typography and only essential POS data:
 * Punto de Venta, Fecha, Surtidas, Quedaron, Almuerzo, deducted expenses (if any), and Total.
 */
fun generatePosSalesReceiptBitmap(payload: PosReceiptPayload): Bitmap {
    val canvasWidth = 1080
    val outerMarginX = 48f
    val outerMarginY = 52f
    val ticketLeft = outerMarginX
    val ticketRight = canvasWidth - outerMarginX
    val ticketWidth = ticketRight - ticketLeft
    val padX = 64f
    val contentLeft = ticketLeft + padX
    val contentRight = ticketRight - padX
    val contentWidth = (contentRight - contentLeft).toInt()

    val localeEs = Locale("es", "MX")
    val formattedDate = SimpleDateFormat("d MMM yyyy", localeEs)
        .format(Date(payload.dateMillis))
        .replace(".", "")
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(localeEs) else it.toString() }

    // Clean, high-contrast mobile ticket palette
    val bgBackdrop = 0xFFE2E8F0.toInt()
    val paperWhite = 0xFFFFFFFF.toInt()
    val inkPrimary = 0xFF0F172A.toInt()
    val inkSecondary = 0xFF475569.toInt()
    val dividerLight = 0xFFE2E8F0.toInt()
    val dividerDashed = 0xFFCBD5E1.toInt()
    val emeraldDeep = 0xFF064E3B.toInt()
    val emeraldMid = 0xFF047857.toInt()
    val emeraldSoftBg = 0xFFECFDF5.toInt()
    val emeraldSoftBorder = 0xFF6EE7B7.toInt()
    val redExpense = 0xFFDC2626.toInt()

    fun makePaint(
        sizePx: Float,
        color: Int,
        bold: Boolean = false,
        mono: Boolean = false,
        align: Paint.Align = Paint.Align.LEFT
    ): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply {
        textSize = sizePx
        this.color = color
        textAlign = align
        typeface = when {
            mono && bold -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            mono -> Typeface.MONOSPACE
            bold -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            else -> Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
    }

    val pPosTitle = makePaint(58f, paperWhite, bold = true)
    val pHeaderDate = makePaint(34f, 0xFFD1FAE5.toInt(), bold = false)
    val pRowLabel = makePaint(46f, inkSecondary, bold = false)
    val pRowValue = makePaint(54f, inkPrimary, bold = true, mono = true, align = Paint.Align.RIGHT)
    val pExpenseLabel = makePaint(40f, redExpense, bold = false)
    val pExpenseValue = makePaint(44f, redExpense, bold = true, mono = true, align = Paint.Align.RIGHT)
    val pTotalLabel = makePaint(42f, emeraldDeep, bold = true)

    val pSolidDivider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = dividerLight
        strokeWidth = 3f
    }
    val pDashedDivider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = dividerDashed
        strokeWidth = 4f
        style = Paint.Style.STROKE
        pathEffect = DashPathEffect(floatArrayOf(18f, 14f), 0f)
    }

    fun buildStaticLayout(text: String, paint: TextPaint, maxWidth: Int): StaticLayout {
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, maxWidth.coerceAtLeast(100))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(6f, 1.0f)
            .setIncludePad(false)
            .build()
    }

    // Wrap POS name cleanly if long
    val posTitleLayout = buildStaticLayout(payload.posName, pPosTitle, contentWidth)

    // Only include expenses actually deducted from delivery so the math stays crystal clear and uncluttered
    val deductedExpenses = payload.relatedExpenses.filter { it.isDeductedFromDelivery && it.amount > 0.0 }

    // Dynamic vertical metrics
    val toothHeight = 18f
    val headerPadTop = 44f
    val headerPadBottom = 42f
    val headerHeight = headerPadTop + posTitleLayout.height + 18f + 42f + headerPadBottom
    val rowHeight = 114f
    val bodyTopPad = 36f
    val coreRowsHeight = rowHeight * 3f // Surtidas, Quedaron, Almuerzo
    val expenseRowHeight = 84f
    val expensesBlockHeight = if (deductedExpenses.isNotEmpty()) {
        32f + (deductedExpenses.size * expenseRowHeight)
    } else {
        0f
    }
    val totalDividerSpace = 44f
    val totalBoxHeight = 156f
    val bottomPaperPad = 56f

    val ticketContentHeight = toothHeight +
        headerHeight +
        bodyTopPad +
        coreRowsHeight +
        expensesBlockHeight +
        totalDividerSpace +
        totalBoxHeight +
        bottomPaperPad +
        toothHeight

    val canvasHeight = (outerMarginY * 2f + ticketContentHeight).roundToInt()
    val bitmap = Bitmap.createBitmap(canvasWidth, canvasHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    // 1. Clean light backdrop
    canvas.drawColor(bgBackdrop)

    val ticketTop = outerMarginY
    val ticketBottom = outerMarginY + ticketContentHeight

    // 2. Serrated ticket silhouette
    val ticketPath = Path().apply {
        val toothWidth = 34f
        val teethCount = (ticketWidth / toothWidth).toInt().coerceAtLeast(10)
        val actualToothW = ticketWidth / teethCount

        moveTo(ticketLeft, ticketTop + toothHeight)
        for (i in 0 until teethCount) {
            val xStart = ticketLeft + i * actualToothW
            lineTo(xStart + actualToothW / 2f, ticketTop)
            lineTo(xStart + actualToothW, ticketTop + toothHeight)
        }
        lineTo(ticketRight, ticketBottom - toothHeight)
        for (i in teethCount - 1 downTo 0) {
            val xStart = ticketLeft + i * actualToothW
            lineTo(xStart + actualToothW / 2f, ticketBottom)
            lineTo(xStart, ticketBottom - toothHeight)
        }
        close()
    }

    // Subtle soft drop shadow
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x1A0F172A
        style = Paint.Style.FILL
    }
    canvas.save()
    canvas.translate(0f, 12f)
    canvas.drawPath(ticketPath, shadowPaint)
    canvas.restore()

    // White ticket paper + crisp border
    canvas.drawPath(ticketPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = paperWhite
        style = Paint.Style.FILL
    })
    canvas.drawPath(ticketPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFCBD5E1.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    })

    // 3. Minimal Emerald Header (POS Name + Date only)
    var cursorY = ticketTop + toothHeight
    val headerRect = RectF(ticketLeft + 2f, cursorY, ticketRight - 2f, cursorY + headerHeight)
    val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(
            headerRect.left,
            headerRect.top,
            headerRect.right,
            headerRect.bottom,
            intArrayOf(emeraldDeep, emeraldMid),
            null,
            Shader.TileMode.CLAMP
        )
    }
    canvas.drawRect(headerRect, headerPaint)

    canvas.save()
    canvas.translate(contentLeft, cursorY + headerPadTop)
    posTitleLayout.draw(canvas)
    canvas.restore()

    val dateBaselineY = cursorY + headerPadTop + posTitleLayout.height + 18f + 32f
    canvas.drawText(formattedDate, contentLeft, dateBaselineY, pHeaderDate)

    cursorY = headerRect.bottom + bodyTopPad

    // 4. Core Simple Rows: Surtidas, Quedaron, Almuerzo
    fun drawSimpleRow(label: String, value: String, drawBottomDivider: Boolean) {
        val textBaselineY = cursorY + (rowHeight / 2f) + 16f
        canvas.drawText(label, contentLeft, textBaselineY, pRowLabel)
        canvas.drawText(value, contentRight, textBaselineY, pRowValue)
        cursorY += rowHeight
        if (drawBottomDivider) {
            canvas.drawLine(contentLeft, cursorY, contentRight, cursorY, pSolidDivider)
        }
    }

    drawSimpleRow("Surtidas", payload.deliveredPieces.toString(), drawBottomDivider = true)
    drawSimpleRow("Quedaron", payload.leftoverPieces.toString(), drawBottomDivider = true)
    drawSimpleRow("Almuerzo", payload.lunchPieces.toString(), drawBottomDivider = deductedExpenses.isNotEmpty())

    // 5. Deducted Expenses (only when present, minimal single-line rows)
    if (deductedExpenses.isNotEmpty()) {
        cursorY += 16f
        deductedExpenses.forEach { exp ->
            val baselineY = cursorY + (expenseRowHeight / 2f) + 14f
            val amtText = "-$${LedgerViewModel.formatAmount(exp.amount)}"
            val amtWidth = pExpenseValue.measureText(amtText)
            val maxLabelWidth = (contentWidth - amtWidth - 36f).coerceAtLeast(180f)
            canvas.drawText(
                ellipsizeText(exp.concept, pExpenseLabel, maxLabelWidth),
                contentLeft,
                baselineY,
                pExpenseLabel
            )
            canvas.drawText(amtText, contentRight, baselineY, pExpenseValue)
            cursorY += expenseRowHeight
        }
        cursorY += 16f
    }

    // 6. Perforated dashed line before TOTAL
    val dashY = cursorY + 12f
    val dashPath = Path().apply {
        moveTo(contentLeft, dashY)
        lineTo(contentRight, dashY)
    }
    canvas.drawPath(dashPath, pDashedDivider)
    cursorY += totalDividerSpace

    // 7. High-Contrast TOTAL Pill Box
    val totalRect = RectF(contentLeft, cursorY, contentRight, cursorY + totalBoxHeight)
    canvas.drawRoundRect(
        totalRect,
        24f,
        24f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldSoftBg }
    )
    canvas.drawRoundRect(
        totalRect,
        24f,
        24f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emeraldSoftBorder
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
    )

    val totalAmountStr = "$${LedgerViewModel.formatAmount(payload.netAmountToDeliver)}"
    val totalInnerLeft = totalRect.left + 40f
    val totalInnerRight = totalRect.right - 40f
    val totalLabelWidth = pTotalLabel.measureText("TOTAL")
    val maxAmountWidth = (totalInnerRight - totalInnerLeft - totalLabelWidth - 32f).coerceAtLeast(240f)

    // Auto-scale total font size so large numbers stay crisp and never collide with "TOTAL"
    var amountTextSize = 78f
    val pTotalAmount = makePaint(amountTextSize, emeraldDeep, bold = true, mono = true, align = Paint.Align.RIGHT)
    while (amountTextSize > 48f && pTotalAmount.measureText(totalAmountStr) > maxAmountWidth) {
        amountTextSize -= 4f
        pTotalAmount.textSize = amountTextSize
    }

    val totalCenterY = totalRect.centerY()
    canvas.drawText("TOTAL", totalInnerLeft, totalCenterY + 15f, pTotalLabel)
    canvas.drawText(totalAmountStr, totalInnerRight, totalCenterY + (amountTextSize * 0.35f), pTotalAmount)

    return bitmap
}

private fun ellipsizeText(text: String, paint: TextPaint, maxWidth: Float): String {
    if (maxWidth <= 0f || paint.measureText(text) <= maxWidth) return text
    val ellipsis = "…"
    var end = text.length
    while (end > 1 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
        end--
    }
    return text.substring(0, end).trimEnd() + ellipsis
}

/**
 * Shares the Ultra HD POS receipt PNG directly to the responsible employee's WhatsApp chat via JID,
 * falling back cleanly to WhatsApp Business or the Android share sheet.
 */
fun sharePosReceiptViaWhatsApp(
    context: Context,
    bitmap: Bitmap,
    posName: String,
    rawWhatsAppPhone: String
): Boolean {
    return try {
        val cacheDir = File(context.cacheDir, "shared_reports").apply { mkdirs() }
        val safeName = posName.replace(Regex("[^A-Za-z0-9]"), "_").take(24).ifBlank { "punto" }
        val file = File(cacheDir, "comprobante_${safeName}_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val jid = formatPhoneToWhatsAppJid(rawWhatsAppPhone)

        fun buildIntent(targetPackage: String?): Intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("Comprobante de Venta", uri)
            if (!jid.isNullOrBlank()) {
                putExtra("jid", jid)
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (targetPackage != null) {
                setPackage(targetPackage)
            }
        }

        val pm = context.packageManager
        val waIntent = buildIntent("com.whatsapp")
        val waBizIntent = buildIntent("com.whatsapp.w4b")
        when {
            waIntent.resolveActivity(pm) != null -> context.startActivity(waIntent)
            waBizIntent.resolveActivity(pm) != null -> context.startActivity(waBizIntent)
            else -> context.startActivity(
                Intent.createChooser(buildIntent(null), "Enviar comprobante de venta")
            )
        }
        true
    } catch (e: Exception) {
        Toast.makeText(
            context,
            "No se pudo compartir el comprobante: ${e.message ?: "error desconocido"}",
            Toast.LENGTH_LONG
        ).show()
        false
    }
}

/**
 * Shares the Ultra HD POS receipt PNG through the system share sheet.
 */
fun sharePosReceiptGeneric(
    context: Context,
    bitmap: Bitmap,
    posName: String
): Boolean {
    return try {
        val cacheDir = File(context.cacheDir, "shared_reports").apply { mkdirs() }
        val safeName = posName.replace(Regex("[^A-Za-z0-9]"), "_").take(24).ifBlank { "punto" }
        val file = File(cacheDir, "comprobante_${safeName}_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("Comprobante de Venta", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Compartir comprobante UHD"))
        true
    } catch (e: Exception) {
        Toast.makeText(
            context,
            "Error al compartir: ${e.message ?: "error desconocido"}",
            Toast.LENGTH_LONG
        ).show()
        false
    }
}

/**
 * Saves the Ultra HD POS receipt PNG to the device Gallery (Pictures/FinFlow) using zero-permission MediaStore.
 */
fun savePosReceiptToGallery(
    context: Context,
    bitmap: Bitmap,
    posName: String,
    dateMillis: Long
): Boolean {
    return try {
        val safeName = posName.replace(Regex("[^A-Za-z0-9]"), "_").take(22).ifBlank { "punto" }
        val dateStamp = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(dateMillis))
        val fileName = "Comprobante_${safeName}_${dateStamp}_${System.currentTimeMillis() % 10000}.png"

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/FinFlow")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: return false

        resolver.openOutputStream(uri)?.use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        } ?: return false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }

        Toast.makeText(
            context,
            "Comprobante Ultra HD guardado en Galería",
            Toast.LENGTH_SHORT
        ).show()
        true
    } catch (e: Exception) {
        Toast.makeText(
            context,
            "No se pudo guardar en Galería: ${e.message ?: "error"}",
            Toast.LENGTH_LONG
        ).show()
        false
    }
}
