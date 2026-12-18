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
 * Generates an Ultra HD (1600px wide) ticket-style receipt Bitmap for a POS income record.
 * Every typographic element, border, and ledger row is drawn with full vector precision
 * so the recipient can zoom in seamlessly on WhatsApp with razor-sharp legibility.
 */
fun generatePosSalesReceiptBitmap(payload: PosReceiptPayload): Bitmap {
    val canvasWidth = 1600
    val outerMarginX = 64f
    val outerMarginY = 64f
    val ticketLeft = outerMarginX
    val ticketRight = canvasWidth - outerMarginX
    val ticketWidth = ticketRight - ticketLeft
    val contentLeft = ticketLeft + 76f
    val contentRight = ticketRight - 76f
    val contentWidth = (contentRight - contentLeft).toInt()

    val localeEs = Locale("es", "MX")
    val formattedDate = SimpleDateFormat("EEEE d 'de' MMMM, yyyy", localeEs)
        .format(Date(payload.dateMillis))
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(localeEs) else it.toString() }
    val generatedTimestamp = SimpleDateFormat("dd/MM/yyyy • HH:mm", localeEs)
        .format(Date(System.currentTimeMillis()))

    // Colors — crisp editorial receipt palette
    val bgBackdrop = 0xFFE2E8F0.toInt()
    val paperWhite = 0xFFFFFFFF.toInt()
    val inkPrimary = 0xFF0F172A.toInt()
    val inkSecondary = 0xFF475569.toInt()
    val inkMuted = 0xFF64748B.toInt()
    val dividerLight = 0xFFCBD5E1.toInt()
    val dividerSubtle = 0xFFE2E8F0.toInt()
    val cardFill = 0xFFF8FAFC.toInt()
    val emeraldDeep = 0xFF064E3B.toInt()
    val emeraldMid = 0xFF047857.toInt()
    val emeraldAccent = 0xFF059669.toInt()
    val emeraldSoftBg = 0xFFECFDF5.toInt()
    val emeraldSoftBorder = 0xFF6EE7B7.toInt()
    val amberDark = 0xFFB45309.toInt()
    val amberSoftBg = 0xFFFEF3C7.toInt()
    val redExpense = 0xFFDC2626.toInt()
    val redSoftBg = 0xFFFEF2F2.toInt()
    val redSoftBorder = 0xFFFECACA.toInt()

    // Reusable high-DPI anti-aliased paints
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

    val pBrandKicker = makePaint(26f, 0xFFA7F3D0.toInt(), bold = true)
    val pHeaderTitle = makePaint(50f, paperWhite, bold = true)
    val pHeaderSub = makePaint(30f, 0xFFD1FAE5.toInt(), bold = false)
    val pBadgeText = makePaint(24f, emeraldDeep, bold = true, mono = true, align = Paint.Align.CENTER)
    val pMetaLabel = makePaint(24f, inkMuted, bold = true)
    val pMetaValue = makePaint(34f, inkPrimary, bold = true)
    val pSectionTitle = makePaint(28f, emeraldDeep, bold = true)
    val pRowLabel = makePaint(33f, inkPrimary, bold = false)
    val pRowLabelSub = makePaint(25f, inkMuted, bold = false)
    val pRowLabelBold = makePaint(35f, inkPrimary, bold = true)
    val pRowValue = makePaint(35f, inkPrimary, bold = true, mono = true, align = Paint.Align.RIGHT)
    val pRowValueAmber = makePaint(35f, amberDark, bold = true, mono = true, align = Paint.Align.RIGHT)
    val pRowValueRed = makePaint(35f, redExpense, bold = true, mono = true, align = Paint.Align.RIGHT)
    val pRowValueEmerald = makePaint(38f, emeraldMid, bold = true, mono = true, align = Paint.Align.RIGHT)
    val pTotalLabel = makePaint(30f, emeraldDeep, bold = true)
    val pTotalSub = makePaint(26f, inkSecondary, bold = false)
    val pTotalHeroAmount = makePaint(74f, emeraldDeep, bold = true, mono = true, align = Paint.Align.RIGHT)
    val pTotalFormula = makePaint(26f, emeraldMid, bold = true, mono = true)
    val pNoteText = makePaint(28f, inkSecondary, bold = false)
    val pFooter = makePaint(24f, inkMuted, bold = false, align = Paint.Align.CENTER)
    val pFooterBold = makePaint(25f, inkSecondary, bold = true, align = Paint.Align.CENTER)

    val pSolidDivider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = dividerSubtle
        strokeWidth = 3f
    }
    val pStrongDivider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = dividerLight
        strokeWidth = 4f
    }
    val pDashedDivider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = dividerLight
        strokeWidth = 3.5f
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

    // Pre-measure dynamic wrapped blocks so ticket height fits with zero clipping
    val expenseLayouts = payload.relatedExpenses.map { exp ->
        val label = if (exp.isDeductedFromDelivery) exp.concept else "${exp.concept} (informativo)"
        exp to buildStaticLayout(label, pRowLabel, (contentWidth * 0.66f).toInt())
    }
    val notesLayout = if (payload.notes.isNotBlank()) {
        buildStaticLayout(payload.notes, pNoteText, contentWidth - 48)
    } else {
        null
    }

    // Calculate exact vertical height
    val toothHeight = 22f
    val headerHeight = 278f
    val metaBoxHeight = 276f
    val breakdownSectionHeight = 64f + (4 * 78f) + 34f + 98f // header + 4 piece rows + divider + gross sales row
    val expensesSectionHeight = if (expenseLayouts.isNotEmpty()) {
        val rowsH = expenseLayouts.sumOf { (_, layout) ->
            maxOf(layout.height + 34, 74)
        }.toFloat()
        86f + rowsH + 34f
    } else {
        0f
    }
    val totalBoxHeight = if (payload.deductedExpenseTotal > 0.0) 258f else 212f
    val notesBoxHeight = if (notesLayout != null) (notesLayout.height + 92f) else 0f
    val footerHeight = 216f

    val ticketContentHeight = toothHeight +
        headerHeight +
        44f + metaBoxHeight +
        48f + breakdownSectionHeight +
        (if (expensesSectionHeight > 0f) 36f + expensesSectionHeight else 0f) +
        44f + totalBoxHeight +
        (if (notesBoxHeight > 0f) 36f + notesBoxHeight else 0f) +
        44f + footerHeight +
        toothHeight

    val canvasHeight = (outerMarginY * 2f + ticketContentHeight).roundToInt().coerceAtLeast(1600)
    val bitmap = Bitmap.createBitmap(canvasWidth, canvasHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    // 1. Soft slate outer backdrop
    canvas.drawColor(bgBackdrop)

    val ticketTop = outerMarginY
    val ticketBottom = outerMarginY + ticketContentHeight

    // 2. Build serrated ticket silhouette path
    val ticketPath = Path().apply {
        val toothWidth = 36f
        val teethCount = (ticketWidth / toothWidth).toInt().coerceAtLeast(10)
        val actualToothW = ticketWidth / teethCount

        // Top serrated edge
        moveTo(ticketLeft, ticketTop + toothHeight)
        for (i in 0 until teethCount) {
            val xStart = ticketLeft + i * actualToothW
            lineTo(xStart + actualToothW / 2f, ticketTop)
            lineTo(xStart + actualToothW, ticketTop + toothHeight)
        }
        // Right edge
        lineTo(ticketRight, ticketBottom - toothHeight)
        // Bottom serrated edge (right to left)
        for (i in teethCount - 1 downTo 0) {
            val xStart = ticketLeft + i * actualToothW
            lineTo(xStart + actualToothW / 2f, ticketBottom)
            lineTo(xStart, ticketBottom - toothHeight)
        }
        close()
    }

    // Drop shadow behind paper
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x1E0F172A
        style = Paint.Style.FILL
    }
    canvas.save()
    canvas.translate(0f, 14f)
    canvas.drawPath(ticketPath, shadowPaint)
    canvas.restore()

    // White receipt paper
    val paperPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = paperWhite
        style = Paint.Style.FILL
    }
    canvas.drawPath(ticketPath, paperPaint)

    // Paper subtle border
    val paperStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFCBD5E1.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }
    canvas.drawPath(ticketPath, paperStroke)

    // 3. Header Banner inside the receipt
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

    // Subtle decorative accent strip at bottom of header
    val accentStripPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF34D399.toInt()
    }
    canvas.drawRect(
        RectF(ticketLeft + 2f, headerRect.bottom - 10f, ticketRight - 2f, headerRect.bottom),
        accentStripPaint
    )

    // Header text left
    canvas.drawText("COMPROBANTE DE OPERACIÓN", contentLeft, cursorY + 74f, pBrandKicker)
    canvas.drawText("INGRESO POR VENTA", contentLeft, cursorY + 144f, pHeaderTitle)
    canvas.drawText("Liquidación diaria de Punto de Venta", contentLeft, cursorY + 198f, pHeaderSub)

    // Right badges: Folio + Status
    val folioText = "FOLIO #${payload.folio}"
    val folioBadgeW = 280f
    val folioBadgeH = 54f
    val folioRect = RectF(contentRight - folioBadgeW, cursorY + 52f, contentRight, cursorY + 52f + folioBadgeH)
    val folioFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFECFDF5.toInt() }
    canvas.drawRoundRect(folioRect, 14f, 14f, folioFill)
    canvas.drawText(folioText, folioRect.centerX(), folioRect.centerY() + 9f, pBadgeText)

    val statusLabel = if (payload.isPending) "POR CONFIRMAR" else "CONFIRMADO"
    val statusRect = RectF(contentRight - folioBadgeW, cursorY + 124f, contentRight, cursorY + 124f + 50f)
    val statusFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (payload.isPending) amberSoftBg else 0xFFD1FAE5.toInt()
    }
    val pStatusText = makePaint(
        22f,
        if (payload.isPending) amberDark else emeraldDeep,
        bold = true,
        align = Paint.Align.CENTER
    )
    canvas.drawRoundRect(statusRect, 14f, 14f, statusFill)
    canvas.drawText(statusLabel, statusRect.centerX(), statusRect.centerY() + 8f, pStatusText)

    cursorY = headerRect.bottom + 44f

    // 4. Operation Metadata Card (Punto de Venta, Encargado, Fecha, Precio)
    val metaRect = RectF(contentLeft, cursorY, contentRight, cursorY + metaBoxHeight)
    val metaFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardFill }
    val metaBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = dividerSubtle
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }
    canvas.drawRoundRect(metaRect, 22f, 22f, metaFillPaint)
    canvas.drawRoundRect(metaRect, 22f, 22f, metaBorderPaint)

    val colMidX = contentLeft + (contentWidth * 0.54f)
    val metaPadX = 34f
    val row1LabelY = metaRect.top + 52f
    val row1ValY = metaRect.top + 98f
    val row2LabelY = metaRect.top + 178f
    val row2ValY = metaRect.top + 224f

    // Horizontal inner rule
    canvas.drawLine(
        metaRect.left + metaPadX,
        metaRect.top + 136f,
        metaRect.right - metaPadX,
        metaRect.top + 136f,
        pSolidDivider
    )

    // Top-left: Punto de Venta
    canvas.drawText("PUNTO DE VENTA", metaRect.left + metaPadX, row1LabelY, pMetaLabel)
    canvas.drawText(
        ellipsizeText(payload.posName, pMetaValue, (colMidX - metaRect.left - metaPadX * 1.5f)),
        metaRect.left + metaPadX,
        row1ValY,
        pMetaValue
    )

    // Top-right: Encargado
    canvas.drawText("ENCARGADO DEL PUNTO", colMidX, row1LabelY, pMetaLabel)
    val managerDisplay = payload.managerName.ifBlank { "No asignado" }
    canvas.drawText(
        ellipsizeText(managerDisplay, pMetaValue, (metaRect.right - colMidX - metaPadX)),
        colMidX,
        row1ValY,
        pMetaValue
    )

    // Bottom-left: Fecha
    canvas.drawText("FECHA DE OPERACIÓN", metaRect.left + metaPadX, row2LabelY, pMetaLabel)
    canvas.drawText(
        ellipsizeText(formattedDate, pMetaValue, (colMidX - metaRect.left - metaPadX * 1.5f)),
        metaRect.left + metaPadX,
        row2ValY,
        pMetaValue
    )

    // Bottom-right: Precio unitario
    canvas.drawText("PRECIO POR GORDITA", colMidX, row2LabelY, pMetaLabel)
    val priceDisplay = if (payload.unitPrice > 0.0) {
        "$${LedgerViewModel.formatAmount(payload.unitPrice)} MXN"
    } else {
        "N/A"
    }
    canvas.drawText(priceDisplay, colMidX, row2ValY, makePaint(34f, emeraldMid, bold = true, mono = true))

    cursorY = metaRect.bottom + 48f

    // 5. Section: Desglose de Gorditas & Venta Bruta
    canvas.drawText("DESGLOSE DE GORDITAS Y VENTA", contentLeft, cursorY + 26f, pSectionTitle)
    cursorY += 46f
    canvas.drawLine(contentLeft, cursorY, contentRight, cursorY, pStrongDivider)
    cursorY += 18f

    fun drawLedgerRow(
        label: String,
        subLabel: String? = null,
        valueText: String,
        valuePaint: TextPaint = pRowValue,
        boldLabel: Boolean = false
    ) {
        val rowCenterY = cursorY + 44f
        if (subLabel.isNullOrBlank()) {
            canvas.drawText(label, contentLeft, rowCenterY, if (boldLabel) pRowLabelBold else pRowLabel)
        } else {
            canvas.drawText(label, contentLeft, cursorY + 34f, if (boldLabel) pRowLabelBold else pRowLabel)
            canvas.drawText(subLabel, contentLeft, cursorY + 66f, pRowLabelSub)
        }
        canvas.drawText(valueText, contentRight, rowCenterY, valuePaint)
        cursorY += 78f
        canvas.drawLine(contentLeft, cursorY - 6f, contentRight, cursorY - 6f, pSolidDivider)
    }

    drawLedgerRow(
        label = "Gorditas entregadas",
        subLabel = "Total despachado al punto",
        valueText = "${payload.deliveredPieces} pz",
        valuePaint = pRowValue
    )
    drawLedgerRow(
        label = "(-) Resta de almuerzo",
        subLabel = if (payload.lunchPieces > 0L) "Consumo descontado de entrega" else "Sin descuento de almuerzo",
        valueText = if (payload.lunchPieces > 0L) "-${payload.lunchPieces} pz" else "0 pz",
        valuePaint = if (payload.lunchPieces > 0L) pRowValueAmber else makePaint(34f, inkMuted, bold = true, mono = true, align = Paint.Align.RIGHT)
    )
    drawLedgerRow(
        label = "(-) Quedaron (sobrantes)",
        subLabel = "Piezas devueltas al cierre",
        valueText = if (payload.leftoverPieces > 0L) "-${payload.leftoverPieces} pz" else "0 pz",
        valuePaint = if (payload.leftoverPieces > 0L) pRowValueAmber else makePaint(34f, inkMuted, bold = true, mono = true, align = Paint.Align.RIGHT)
    )
    drawLedgerRow(
        label = "Gorditas vendidas",
        subLabel = "Entregadas − almuerzo − quedaron",
        valueText = "${payload.soldPieces} pz",
        valuePaint = pRowValueEmerald,
        boldLabel = true
    )

    // Dashed rule before Gross Income
    cursorY += 16f
    val dashPath1 = Path().apply {
        moveTo(contentLeft, cursorY)
        lineTo(contentRight, cursorY)
    }
    canvas.drawPath(dashPath1, pDashedDivider)
    cursorY += 18f

    val grossSub = if (payload.unitPrice > 0.0 && payload.soldPieces > 0L) {
        "${payload.soldPieces} pz × $${LedgerViewModel.formatAmount(payload.unitPrice)}"
    } else {
        "Subtotal antes de gastos del punto"
    }
    canvas.drawText("Ingreso por venta (Bruto)", contentLeft, cursorY + 38f, pRowLabelBold)
    canvas.drawText(grossSub, contentLeft, cursorY + 72f, pRowLabelSub)
    canvas.drawText(
        "$${LedgerViewModel.formatAmount(payload.grossSalesAmount)}",
        contentRight,
        cursorY + 52f,
        makePaint(42f, inkPrimary, bold = true, mono = true, align = Paint.Align.RIGHT)
    )
    cursorY += 98f

    // 6. Section: Gastos Relacionados al Punto (only if present)
    if (expenseLayouts.isNotEmpty()) {
        cursorY += 36f
        val expCardTop = cursorY
        val expRowsH = expenseLayouts.sumOf { (_, layout) ->
            maxOf(layout.height + 34, 74)
        }.toFloat()
        val expCardBottom = expCardTop + 86f + expRowsH + 26f

        val expCardRect = RectF(contentLeft, expCardTop, contentRight, expCardBottom)
        canvas.drawRoundRect(
            expCardRect,
            20f,
            20f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = redSoftBg }
        )
        canvas.drawRoundRect(
            expCardRect,
            20f,
            20f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = redSoftBorder
                style = Paint.Style.STROKE
                strokeWidth = 3f
            }
        )

        val expPadX = 32f
        canvas.drawText(
            "GASTOS RELACIONADOS AL PUNTO",
            expCardRect.left + expPadX,
            expCardTop + 52f,
            makePaint(27f, redExpense, bold = true)
        )
        canvas.drawLine(
            expCardRect.left + expPadX,
            expCardTop + 72f,
            expCardRect.right - expPadX,
            expCardTop + 72f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = redSoftBorder; strokeWidth = 2.5f }
        )

        var expY = expCardTop + 90f
        expenseLayouts.forEachIndexed { idx, (exp, layout) ->
            val rowH = maxOf(layout.height + 34, 74).toFloat()
            canvas.save()
            canvas.translate(expCardRect.left + expPadX, expY + (rowH - layout.height) / 2f - 8f)
            layout.draw(canvas)
            canvas.restore()

            val amtText = if (exp.isDeductedFromDelivery) {
                "-$${LedgerViewModel.formatAmount(exp.amount)}"
            } else {
                "$${LedgerViewModel.formatAmount(exp.amount)}"
            }
            val amtPaint = if (exp.isDeductedFromDelivery) {
                pRowValueRed
            } else {
                makePaint(33f, inkSecondary, bold = true, mono = true, align = Paint.Align.RIGHT)
            }
            canvas.drawText(amtText, expCardRect.right - expPadX, expY + rowH / 2f + 4f, amtPaint)
            expY += rowH
            if (idx < expenseLayouts.lastIndex) {
                canvas.drawLine(
                    expCardRect.left + expPadX,
                    expY - 8f,
                    expCardRect.right - expPadX,
                    expY - 8f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = redSoftBorder; strokeWidth = 2f }
                )
            }
        }
        cursorY = expCardBottom
    }

    // 7. TOTAL A ENTREGAR Hero Box
    cursorY += 44f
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
    // Left vertical emerald bar
    canvas.drawRoundRect(
        RectF(totalRect.left, totalRect.top, totalRect.left + 18f, totalRect.bottom),
        12f,
        12f,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldAccent }
    )

    val totalTextLeft = totalRect.left + 48f
    val totalTextRight = totalRect.right - 40f
    canvas.drawText("TOTAL A ENTREGAR", totalTextLeft, totalRect.top + 68f, pTotalLabel)
    val deliverySub = if (payload.managerName.isNotBlank()) {
        "Encargado: ${payload.managerName}"
    } else {
        "Efectivo neto a entregar por el punto"
    }
    canvas.drawText(
        ellipsizeText(deliverySub, pTotalSub, (contentWidth * 0.48f)),
        totalTextLeft,
        totalRect.top + 112f,
        pTotalSub
    )
    canvas.drawText(
        "$${LedgerViewModel.formatAmount(payload.netAmountToDeliver)}",
        totalTextRight,
        totalRect.top + 132f,
        pTotalHeroAmount
    )

    if (payload.deductedExpenseTotal > 0.0) {
        canvas.drawLine(
            totalTextLeft,
            totalRect.top + 178f,
            totalTextRight,
            totalRect.top + 178f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = emeraldSoftBorder; strokeWidth = 2.5f }
        )
        val formulaText =
            "Venta $${LedgerViewModel.formatAmount(payload.grossSalesAmount)}  −  Gastos $${LedgerViewModel.formatAmount(payload.deductedExpenseTotal)}  =  $${LedgerViewModel.formatAmount(payload.netAmountToDeliver)}"
        canvas.drawText(
            ellipsizeText(formulaText, pTotalFormula, totalTextRight - totalTextLeft),
            totalTextLeft,
            totalRect.top + 224f,
            pTotalFormula
        )
    } else {
        canvas.drawText(
            "Sin gastos descontados • 100% de la venta",
            totalTextLeft,
            totalRect.top + 168f,
            makePaint(25f, emeraldMid, bold = true)
        )
    }

    cursorY = totalRect.bottom

    // 8. Notes Box (if any user observations exist)
    if (notesLayout != null) {
        cursorY += 36f
        val notesRect = RectF(contentLeft, cursorY, contentRight, cursorY + notesBoxHeight)
        canvas.drawRoundRect(notesRect, 18f, 18f, metaFillPaint)
        canvas.drawRoundRect(notesRect, 18f, 18f, metaBorderPaint)
        canvas.drawText("OBSERVACIONES", notesRect.left + 24f, notesRect.top + 42f, pMetaLabel)
        canvas.save()
        canvas.translate(notesRect.left + 24f, notesRect.top + 60f)
        notesLayout.draw(canvas)
        canvas.restore()
        cursorY = notesRect.bottom
    }

    // 9. Perforated Footer + Crisp Ticket Barcode Strip
    cursorY += 44f
    val footerDash = Path().apply {
        moveTo(contentLeft, cursorY)
        lineTo(contentRight, cursorY)
    }
    canvas.drawPath(footerDash, pDashedDivider)

    // Decorative high-contrast ticket barcode pattern centered above timestamp
    val barTop = cursorY + 34f
    val barBottom = barTop + 56f
    val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF334155.toInt() }
    val pattern = intArrayOf(6, 3, 2, 5, 2, 8, 3, 4, 2, 6, 3, 2, 7, 3, 2, 4, 6, 2, 3, 5, 2, 8, 3, 2, 5, 4, 2, 6)
    val totalBarUnits = pattern.sum() + pattern.size * 3
    val unitW = 4.6f
    val barTotalW = totalBarUnits * unitW
    var bx = (canvasWidth - barTotalW) / 2f
    pattern.forEach { units ->
        val w = units * unitW
        canvas.drawRect(bx, barTop, bx + w, barBottom, barPaint)
        bx += w + 3 * unitW
    }

    canvas.drawText(
        "Comprobante digital de ingreso por venta • ${payload.posName}",
        canvasWidth / 2f,
        barBottom + 46f,
        pFooterBold
    )
    canvas.drawText(
        "Folio #${payload.folio}  •  Generado el $generatedTimestamp",
        canvasWidth / 2f,
        barBottom + 86f,
        pFooter
    )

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
