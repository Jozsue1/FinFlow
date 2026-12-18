package com.example.ui.components

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.data.model.CategoryType
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentStatus
import com.example.ui.theme.FinFlowThemePreset
import com.example.ui.theme.LocalFinFlowThemePreset
import com.example.ui.viewmodel.FinancialAccountUiModel
import com.example.ui.viewmodel.LedgerViewModel
import com.example.ui.viewmodel.PaymentPlanUiModel
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

object MonthlyReportImageGenerator {

    data class ReportPayload(
        val monthName: String,
        val year: Int,
        val monthIndex: Int,
        val incomes: List<LedgerTransaction>,
        val expenses: List<LedgerTransaction>,
        val paymentPlans: List<PaymentPlanUiModel>,
        val completedPlans: List<PaymentPlanUiModel>,
        val accounts: List<FinancialAccountUiModel>
    )

    private data class ReportThemePalette(
        val bgGradientColors: IntArray,
        val headerGradientColors: IntArray,
        val headerSubtitleColor: Int,
        val badgeBgColor: Int,
        val badgeTextColor: Int,
        val cardBgColor: Int,
        val cardAltRowColor: Int,
        val tableHeaderBgColor: Int,
        val cardBorderColor: Int,
        val innerBoxBgColor: Int,
        val trackBgColor: Int,
        val primaryTextColor: Int,
        val secondaryTextColor: Int,
        val mutedTextColor: Int,
        val incomeAccentHex: String,
        val expenseAccentHex: String,
        val netPositiveHex: String,
        val netNegativeHex: String,
        val planAccentHex: String,
        val pendingAccentHex: String
    )

    private data class IncomeSourceSummary(
        val name: String,
        val totalAmount: Double,
        val txCount: Int,
        val gorditasSold: Long
    )

    private data class ExpenseCategorySummary(
        val name: String,
        val totalAmount: Double,
        val paidAmount: Double,
        val pendingAmount: Double,
        val txCount: Int
    )

    private fun resolvePalette(themePreset: FinFlowThemePreset): ReportThemePalette {
        return when (themePreset) {
            FinFlowThemePreset.EMERALD_CLARITY -> ReportThemePalette(
                bgGradientColors = intArrayOf(
                    android.graphics.Color.parseColor("#EEF2F6"),
                    android.graphics.Color.parseColor("#F8FAFC"),
                    android.graphics.Color.parseColor("#ECFDF5")
                ),
                headerGradientColors = intArrayOf(
                    android.graphics.Color.parseColor("#062319"),
                    android.graphics.Color.parseColor("#0B3B2B"),
                    android.graphics.Color.parseColor("#047857")
                ),
                headerSubtitleColor = android.graphics.Color.parseColor("#D1FAE5"),
                badgeBgColor = android.graphics.Color.argb(52, 255, 255, 255),
                badgeTextColor = android.graphics.Color.parseColor("#FDE68A"),
                cardBgColor = android.graphics.Color.parseColor("#FFFFFF"),
                cardAltRowColor = android.graphics.Color.parseColor("#F8FAFC"),
                tableHeaderBgColor = android.graphics.Color.parseColor("#F1F5F9"),
                cardBorderColor = android.graphics.Color.parseColor("#CBD5E1"),
                innerBoxBgColor = android.graphics.Color.parseColor("#F8FAFC"),
                trackBgColor = android.graphics.Color.parseColor("#E2E8F0"),
                primaryTextColor = android.graphics.Color.parseColor("#0F172A"),
                secondaryTextColor = android.graphics.Color.parseColor("#334155"),
                mutedTextColor = android.graphics.Color.parseColor("#64748B"),
                incomeAccentHex = "#059669",
                expenseAccentHex = "#DC2626",
                netPositiveHex = "#0284C7",
                netNegativeHex = "#E11D48",
                planAccentHex = "#D97706",
                pendingAccentHex = "#D97706"
            )

            FinFlowThemePreset.TERRACOTTA_WARM -> ReportThemePalette(
                bgGradientColors = intArrayOf(
                    android.graphics.Color.parseColor("#FDF7F0"),
                    android.graphics.Color.parseColor("#FAF0E4"),
                    android.graphics.Color.parseColor("#F5EBE0")
                ),
                headerGradientColors = intArrayOf(
                    android.graphics.Color.parseColor("#431407"),
                    android.graphics.Color.parseColor("#7C2D12"),
                    android.graphics.Color.parseColor("#B45309")
                ),
                headerSubtitleColor = android.graphics.Color.parseColor("#FFEDD5"),
                badgeBgColor = android.graphics.Color.argb(55, 255, 255, 255),
                badgeTextColor = android.graphics.Color.parseColor("#FEF08A"),
                cardBgColor = android.graphics.Color.parseColor("#FFFDF9"),
                cardAltRowColor = android.graphics.Color.parseColor("#FAF3EB"),
                tableHeaderBgColor = android.graphics.Color.parseColor("#F3E7DA"),
                cardBorderColor = android.graphics.Color.parseColor("#D6C3B3"),
                innerBoxBgColor = android.graphics.Color.parseColor("#F5EBE0"),
                trackBgColor = android.graphics.Color.parseColor("#E7D8C9"),
                primaryTextColor = android.graphics.Color.parseColor("#271710"),
                secondaryTextColor = android.graphics.Color.parseColor("#573D2E"),
                mutedTextColor = android.graphics.Color.parseColor("#785E4D"),
                incomeAccentHex = "#15803D",
                expenseAccentHex = "#B91C1C",
                netPositiveHex = "#9A3412",
                netNegativeHex = "#BE123C",
                planAccentHex = "#D97706",
                pendingAccentHex = "#D97706"
            )

            FinFlowThemePreset.MIDNIGHT_SAPPHIRE -> ReportThemePalette(
                bgGradientColors = intArrayOf(
                    android.graphics.Color.parseColor("#0B1017"),
                    android.graphics.Color.parseColor("#111823"),
                    android.graphics.Color.parseColor("#0B1017")
                ),
                headerGradientColors = intArrayOf(
                    android.graphics.Color.parseColor("#121B27"),
                    android.graphics.Color.parseColor("#172433"),
                    android.graphics.Color.parseColor("#1E3348")
                ),
                headerSubtitleColor = android.graphics.Color.parseColor("#C7EBE0"),
                badgeBgColor = android.graphics.Color.argb(48, 255, 255, 255),
                badgeTextColor = android.graphics.Color.parseColor("#67B7A4"),
                cardBgColor = android.graphics.Color.parseColor("#151D29"),
                cardAltRowColor = android.graphics.Color.parseColor("#1A2433"),
                tableHeaderBgColor = android.graphics.Color.parseColor("#1E2A3B"),
                cardBorderColor = android.graphics.Color.parseColor("#26354A"),
                innerBoxBgColor = android.graphics.Color.parseColor("#0F151E"),
                trackBgColor = android.graphics.Color.parseColor("#233044"),
                primaryTextColor = android.graphics.Color.parseColor("#F1F5F9"),
                secondaryTextColor = android.graphics.Color.parseColor("#CBD5E1"),
                mutedTextColor = android.graphics.Color.parseColor("#94A3B8"),
                incomeAccentHex = "#34D399",
                expenseAccentHex = "#F87171",
                netPositiveHex = "#60A5FA",
                netNegativeHex = "#F87171",
                planAccentHex = "#FBBF24",
                pendingAccentHex = "#FBBF24"
            )

            FinFlowThemePreset.NORDIC_INDIGO -> ReportThemePalette(
                bgGradientColors = intArrayOf(
                    android.graphics.Color.parseColor("#F1F5FB"),
                    android.graphics.Color.parseColor("#F7F9FC"),
                    android.graphics.Color.parseColor("#EEF2FF")
                ),
                headerGradientColors = intArrayOf(
                    android.graphics.Color.parseColor("#111D3B"),
                    android.graphics.Color.parseColor("#1E3A8A"),
                    android.graphics.Color.parseColor("#0284C7")
                ),
                headerSubtitleColor = android.graphics.Color.parseColor("#DBEAFE"),
                badgeBgColor = android.graphics.Color.argb(52, 255, 255, 255),
                badgeTextColor = android.graphics.Color.parseColor("#BAE6FD"),
                cardBgColor = android.graphics.Color.parseColor("#FFFFFF"),
                cardAltRowColor = android.graphics.Color.parseColor("#F8FAFC"),
                tableHeaderBgColor = android.graphics.Color.parseColor("#EEF2FF"),
                cardBorderColor = android.graphics.Color.parseColor("#CBD5E1"),
                innerBoxBgColor = android.graphics.Color.parseColor("#F1F5FB"),
                trackBgColor = android.graphics.Color.parseColor("#E2E8F0"),
                primaryTextColor = android.graphics.Color.parseColor("#0F172A"),
                secondaryTextColor = android.graphics.Color.parseColor("#334155"),
                mutedTextColor = android.graphics.Color.parseColor("#64748B"),
                incomeAccentHex = "#059669",
                expenseAccentHex = "#DC2626",
                netPositiveHex = "#1D4ED8",
                netNegativeHex = "#E11D48",
                planAccentHex = "#0369A1",
                pendingAccentHex = "#D97706"
            )

            FinFlowThemePreset.OBSIDIAN_GOLD -> ReportThemePalette(
                bgGradientColors = intArrayOf(
                    android.graphics.Color.parseColor("#101012"),
                    android.graphics.Color.parseColor("#16161A"),
                    android.graphics.Color.parseColor("#101012")
                ),
                headerGradientColors = intArrayOf(
                    android.graphics.Color.parseColor("#1A1917"),
                    android.graphics.Color.parseColor("#26231F"),
                    android.graphics.Color.parseColor("#332E27")
                ),
                headerSubtitleColor = android.graphics.Color.parseColor("#F2E6D4"),
                badgeBgColor = android.graphics.Color.argb(48, 255, 255, 255),
                badgeTextColor = android.graphics.Color.parseColor("#E5C185"),
                cardBgColor = android.graphics.Color.parseColor("#1B1B1F"),
                cardAltRowColor = android.graphics.Color.parseColor("#212126"),
                tableHeaderBgColor = android.graphics.Color.parseColor("#26252B"),
                cardBorderColor = android.graphics.Color.parseColor("#323138"),
                innerBoxBgColor = android.graphics.Color.parseColor("#131316"),
                trackBgColor = android.graphics.Color.parseColor("#2C2B32"),
                primaryTextColor = android.graphics.Color.parseColor("#F5F2EB"),
                secondaryTextColor = android.graphics.Color.parseColor("#D4CFC7"),
                mutedTextColor = android.graphics.Color.parseColor("#A39E96"),
                incomeAccentHex = "#4ADE80",
                expenseAccentHex = "#F87171",
                netPositiveHex = "#E5C185",
                netNegativeHex = "#F87171",
                planAccentHex = "#E5C185",
                pendingAccentHex = "#FBBF24"
            )

            FinFlowThemePreset.ROYAL_AMETHYST -> ReportThemePalette(
                bgGradientColors = intArrayOf(
                    android.graphics.Color.parseColor("#0B0F19"),
                    android.graphics.Color.parseColor("#111726"),
                    android.graphics.Color.parseColor("#0B0F19")
                ),
                headerGradientColors = intArrayOf(
                    android.graphics.Color.parseColor("#0F172A"),
                    android.graphics.Color.parseColor("#1E293B"),
                    android.graphics.Color.parseColor("#312E81")
                ),
                headerSubtitleColor = android.graphics.Color.parseColor("#E0E7FF"),
                badgeBgColor = android.graphics.Color.argb(48, 255, 255, 255),
                badgeTextColor = android.graphics.Color.parseColor("#A5B4FC"),
                cardBgColor = android.graphics.Color.parseColor("#161D2F"),
                cardAltRowColor = android.graphics.Color.parseColor("#1B243A"),
                tableHeaderBgColor = android.graphics.Color.parseColor("#202B44"),
                cardBorderColor = android.graphics.Color.parseColor("#2B3856"),
                innerBoxBgColor = android.graphics.Color.parseColor("#0E1320"),
                trackBgColor = android.graphics.Color.parseColor("#25304A"),
                primaryTextColor = android.graphics.Color.parseColor("#F8FAFC"),
                secondaryTextColor = android.graphics.Color.parseColor("#CBD5E1"),
                mutedTextColor = android.graphics.Color.parseColor("#94A3B8"),
                incomeAccentHex = "#34D399",
                expenseAccentHex = "#FB7185",
                netPositiveHex = "#818CF8",
                netNegativeHex = "#FB7185",
                planAccentHex = "#38BDF8",
                pendingAccentHex = "#FBBF24"
            )
        }
    }

    /**
     * Renders an Ultra-HD (2400px wide) Executive Financial Report Infographic with structured
     * tables, clear column alignments, zero overlapping text, and subpixel anti-aliasing.
     */
    fun renderExecutiveMonthlyReportBitmap(
        payload: ReportPayload,
        themePreset: FinFlowThemePreset = FinFlowThemePreset.EMERALD_CLARITY
    ): Bitmap {
        val width = 2400
        val padX = 88f
        val contentW = width - (padX * 2f)
        val palette = resolvePalette(themePreset)

        // 1. Compute consolidated financial metrics
        val totalInflows = payload.incomes.sumOf { it.amount }
        val paidExpenses = payload.expenses.filter { it.paymentStatus == PaymentStatus.PAID.name }.sumOf { it.amount }
        val pendingExpenses = payload.expenses.filter { it.paymentStatus == PaymentStatus.PENDING.name }.sumOf { it.amount }
        val totalOutflows = paidExpenses + pendingExpenses
        val netBalance = totalInflows - totalOutflows
        val totalGorditas = payload.incomes.sumOf { it.gorditasSold }
        val marginPct = if (totalInflows > 0.0) ((netBalance / totalInflows) * 100.0) else 0.0

        val cal = Calendar.getInstance(Locale("es", "MX"))
        val isAllYear = payload.monthIndex == -1
        val allPlans = (payload.paymentPlans + payload.completedPlans).distinctBy { it.plan.id }
        val monthlyContributions = allPlans.flatMap { it.contributions }.filter { c ->
            cal.timeInMillis = c.dateMillis
            (isAllYear || cal.get(Calendar.MONTH) == payload.monthIndex) && cal.get(Calendar.YEAR) == payload.year
        }
        val totalMonthlyContributed = monthlyContributions.sumOf { it.amount }
        val paidPlansInMonth = allPlans.filter { planUi ->
            val refDate = if (planUi.plan.dueDateMillis > 0L) planUi.plan.dueDateMillis else planUi.plan.paidAtMillis
            cal.timeInMillis = refDate
            planUi.isMarkedAsPaid &&
                (isAllYear || cal.get(Calendar.MONTH) == payload.monthIndex) &&
                cal.get(Calendar.YEAR) == payload.year
        }
        val activeMonthPlans = payload.paymentPlans.filter { planUi ->
            cal.timeInMillis = planUi.plan.dueDateMillis
            (isAllYear || cal.get(Calendar.MONTH) == payload.monthIndex) && cal.get(Calendar.YEAR) == payload.year
        }

        // Top Income Sources (up to 6 rows)
        val topIncomeSources = payload.incomes
            .groupBy { tx ->
                if (tx.posName.isNotBlank()) tx.posName.trim()
                else tx.category.ifBlank { "Otros Ingresos" }
            }
            .map { (name, list) ->
                IncomeSourceSummary(
                    name = name,
                    totalAmount = list.sumOf { it.amount },
                    txCount = list.size,
                    gorditasSold = list.sumOf { it.gorditasSold }
                )
            }
            .sortedByDescending { it.totalAmount }
            .take(6)

        // Top Expense Categories (consolidating payroll into "Nómina", up to 6 rows)
        val topExpenseCategories = payload.expenses
            .groupBy { tx ->
                val catNorm = LedgerViewModel.normalizePatternText(tx.category)
                val prodNorm = LedgerViewModel.normalizePatternText(tx.productName)
                val reasonNorm = LedgerViewModel.normalizePatternText(tx.reason)
                val isPayroll = listOf(
                    "nomina", "nominas", "pago nomina", "pago de nomina",
                    "adelanto de nomina", "adelanto nomina", "sueldo", "sueldos"
                ).any { kw ->
                    catNorm == kw || catNorm.startsWith("$kw ") ||
                        prodNorm == kw || prodNorm.startsWith("$kw ") || prodNorm.startsWith("$kw:") ||
                        reasonNorm == kw || reasonNorm.startsWith("$kw ") || reasonNorm.startsWith("$kw:") || reasonNorm.startsWith("$kw -")
                }
                val isInv = tx.categoryType == CategoryType.INVESTMENT.name ||
                    tx.category.equals("Inversión", ignoreCase = true) ||
                    tx.category.equals("Inversion", ignoreCase = true)
                when {
                    isPayroll -> "Nómina"
                    isInv -> "Inversión / Insumos"
                    else -> tx.category.ifBlank { "Otros Gastos" }
                }
            }
            .map { (name, list) ->
                val sum = list.sumOf { it.amount }
                val paid = list.filter { it.paymentStatus == PaymentStatus.PAID.name }.sumOf { it.amount }
                val pending = list.filter { it.paymentStatus == PaymentStatus.PENDING.name }.sumOf { it.amount }
                ExpenseCategorySummary(
                    name = name,
                    totalAmount = sum,
                    paidAmount = paid,
                    pendingAmount = pending,
                    txCount = list.size
                )
            }
            .sortedByDescending { it.totalAmount }
            .take(6)

        val displayPlans = (activeMonthPlans + paidPlansInMonth).distinctBy { it.plan.id }.take(5)
        val displayAccounts = payload.accounts.take(4)

        // 2. Dynamically calculate exact canvas height so there is never cramping or wasted blank space
        val headerHeight = 320f
        val kpiGridHeight = 580f
        val ratioCardHeight = 250f
        val incomeRowsCount = topIncomeSources.size.coerceAtLeast(1)
        val incomeCardHeight = 190f + (incomeRowsCount * 108f) + 96f
        val expenseRowsCount = topExpenseCategories.size.coerceAtLeast(1)
        val expenseCardHeight = 190f + (expenseRowsCount * 108f) + 96f
        val planRowsCount = displayPlans.size.coerceAtLeast(1)
        val plansCardHeight = 190f + (planRowsCount * 116f)
        val accountGridRows = ceil(displayAccounts.size.coerceAtLeast(1) / 2.0).toInt()
        val accountsCardHeight = 160f + (accountGridRows * 210f)
        val sectionGap = 44f
        val footerHeight = 130f

        val totalHeight = (
            padX +
                headerHeight + sectionGap +
                kpiGridHeight + sectionGap +
                ratioCardHeight + sectionGap +
                incomeCardHeight + sectionGap +
                expenseCardHeight + sectionGap +
                plansCardHeight + sectionGap +
                accountsCardHeight +
                footerHeight
            ).roundToInt().coerceAtLeast(3200)

        val bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val textFlags = Paint.ANTI_ALIAS_FLAG or
            Paint.SUBPIXEL_TEXT_FLAG or
            Paint.LINEAR_TEXT_FLAG or
            Paint.FILTER_BITMAP_FLAG

        // Background gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, totalHeight.toFloat(),
                palette.bgGradientColors,
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            isDither = true
        }
        canvas.drawRect(0f, 0f, width.toFloat(), totalHeight.toFloat(), bgPaint)

        // Reusable Paints
        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.cardBgColor
            style = Paint.Style.FILL
        }
        val altRowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.cardAltRowColor
            style = Paint.Style.FILL
        }
        val tableHeaderBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.tableHeaderBgColor
            style = Paint.Style.FILL
        }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = palette.cardBorderColor
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = palette.cardBorderColor
        }
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.trackBgColor
            style = Paint.Style.FILL
        }

        val bannerTitlePaint = Paint(textFlags).apply {
            color = android.graphics.Color.WHITE
            textSize = 68f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            hinting = Paint.HINTING_ON
        }
        val bannerSubtitlePaint = Paint(textFlags).apply {
            color = palette.headerSubtitleColor
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            hinting = Paint.HINTING_ON
        }
        val sectionTitlePaint = Paint(textFlags).apply {
            color = palette.primaryTextColor
            textSize = 44f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            hinting = Paint.HINTING_ON
        }
        val tableHeaderTextPaint = Paint(textFlags).apply {
            color = palette.mutedTextColor
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            hinting = Paint.HINTING_ON
        }
        val bodyBoldPaint = Paint(textFlags).apply {
            color = palette.primaryTextColor
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            hinting = Paint.HINTING_ON
        }
        val bodyRegularPaint = Paint(textFlags).apply {
            color = palette.secondaryTextColor
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            hinting = Paint.HINTING_ON
        }
        val labelPaint = Paint(textFlags).apply {
            color = palette.mutedTextColor
            textSize = 30f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            hinting = Paint.HINTING_ON
        }
        val kpiValuePaint = Paint(textFlags).apply {
            color = palette.primaryTextColor
            textSize = 66f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            hinting = Paint.HINTING_ON
        }
        val tableMonoPaint = Paint(textFlags).apply {
            color = palette.primaryTextColor
            textSize = 38f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            hinting = Paint.HINTING_ON
        }

        fun ellipsizeToWidth(text: String, paint: Paint, maxWidthPx: Float): String {
            if (paint.measureText(text) <= maxWidthPx) return text
            var trimmed = text
            while (trimmed.length > 3 && paint.measureText("$trimmed…") > maxWidthPx) {
                trimmed = trimmed.dropLast(1)
            }
            return "$trimmed…"
        }

        var curY = padX

        // =========================================================================
        // 1. EXECUTIVE HEADER BANNER
        // =========================================================================
        val headerRect = RectF(padX, curY, width - padX, curY + headerHeight)
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                headerRect.left, headerRect.top, headerRect.right, headerRect.bottom,
                palette.headerGradientColors,
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(headerRect, 48f, 48f, headerPaint)

        // Period Badge on Top-Right of Banner
        val badgeW = 540f
        val badgeH = 110f
        val badgeRect = RectF(headerRect.right - badgeW - 56f, headerRect.top + 56f, headerRect.right - 56f, headerRect.top + 56f + badgeH)
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = palette.badgeBgColor }
        canvas.drawRoundRect(badgeRect, 30f, 30f, badgePaint)

        val badgeTextPaint = Paint(textFlags).apply {
            color = palette.badgeTextColor
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            hinting = Paint.HINTING_ON
        }
        canvas.drawText(
            "${payload.monthName.uppercase()} ${payload.year}",
            badgeRect.centerX(),
            badgeRect.centerY() + 13f,
            badgeTextPaint
        )

        canvas.drawText("REPORTE FINANCIERO MENSUAL", headerRect.left + 64f, headerRect.top + 134f, bannerTitlePaint)
        val dateStr = SimpleDateFormat("d 'de' MMMM yyyy", Locale("es", "MX")).format(Date())
        canvas.drawText(
            "Estado de Resultados, Flujo de Efectivo, Planes de Pago y Cuentas  •  Emitido: $dateStr",
            headerRect.left + 64f,
            headerRect.top + 224f,
            bannerSubtitlePaint
        )

        curY += headerHeight + sectionGap

        // =========================================================================
        // 2. 2x2 EXECUTIVE KPI GRID
        // =========================================================================
        val kpiGap = 36f
        val kpiCardW = (contentW - kpiGap) / 2f
        val kpiCardH = (kpiGridHeight - kpiGap) / 2f

        fun drawKpiCard(
            left: Float,
            top: Float,
            title: String,
            mainVal: String,
            subVal: String,
            accentHex: String
        ) {
            val rect = RectF(left, top, left + kpiCardW, top + kpiCardH)
            canvas.drawRoundRect(rect, 38f, 38f, cardBgPaint)
            canvas.drawRoundRect(rect, 38f, 38f, cardBorderPaint)

            val accentInt = android.graphics.Color.parseColor(accentHex)
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentInt }
            canvas.drawRoundRect(
                RectF(rect.left + 32f, rect.top + 40f, rect.left + 48f, rect.bottom - 40f),
                8f,
                8f,
                barPaint
            )

            labelPaint.color = palette.mutedTextColor
            labelPaint.textSize = 30f
            labelPaint.textAlign = Paint.Align.LEFT
            canvas.drawText(title, rect.left + 80f, rect.top + 78f, labelPaint)

            kpiValuePaint.color = accentInt
            val fittedVal = ellipsizeToWidth(mainVal, kpiValuePaint, kpiCardW - 116f)
            canvas.drawText(fittedVal, rect.left + 80f, rect.top + 168f, kpiValuePaint)

            bodyRegularPaint.color = palette.secondaryTextColor
            bodyRegularPaint.textSize = 31f
            val fittedSub = ellipsizeToWidth(subVal, bodyRegularPaint, kpiCardW - 116f)
            canvas.drawText(fittedSub, rect.left + 80f, rect.top + 228f, bodyRegularPaint)
        }

        // Row 1: Total Entradas | Total Salidas
        drawKpiCard(
            left = padX,
            top = curY,
            title = "TOTAL DE ENTRADAS (INGRESOS)",
            mainVal = "+$${LedgerViewModel.formatAmount(totalInflows)}",
            subVal = "${payload.incomes.size} registros  •  $totalGorditas gorditas vendidas",
            accentHex = palette.incomeAccentHex
        )
        drawKpiCard(
            left = padX + kpiCardW + kpiGap,
            top = curY,
            title = "TOTAL DE SALIDAS (GASTOS)",
            mainVal = "-$${LedgerViewModel.formatAmount(totalOutflows)}",
            subVal = "Pagado: $${LedgerViewModel.formatAmount(paidExpenses)}   •   Pendiente: $${LedgerViewModel.formatAmount(pendingExpenses)}",
            accentHex = palette.expenseAccentHex
        )

        // Row 2: Balance Neto | Planes de Pago
        val netSign = if (netBalance >= 0) "+" else "-"
        val netColor = if (netBalance >= 0) palette.netPositiveHex else palette.netNegativeHex
        drawKpiCard(
            left = padX,
            top = curY + kpiCardH + kpiGap,
            title = "UTILIDAD / BALANCE NETO DEL MES",
            mainVal = "$netSign$${LedgerViewModel.formatAmount(abs(netBalance))}",
            subVal = String.format(Locale.US, "Margen operativo mensual: %.1f%%", marginPct),
            accentHex = netColor
        )
        drawKpiCard(
            left = padX + kpiCardW + kpiGap,
            top = curY + kpiCardH + kpiGap,
            title = "APORTACIONES A PLANES DE PAGO",
            mainVal = "$${LedgerViewModel.formatAmount(totalMonthlyContributed)}",
            subVal = "${paidPlansInMonth.size} planes liquidados   •   ${activeMonthPlans.size} planes activos",
            accentHex = palette.planAccentHex
        )

        curY += kpiGridHeight + sectionGap

        // =========================================================================
        // 3. FINANCIAL PROPORTION BAR WITH CLEAR LEGEND
        // =========================================================================
        val ratioRect = RectF(padX, curY, width - padX, curY + ratioCardHeight)
        canvas.drawRoundRect(ratioRect, 38f, 38f, cardBgPaint)
        canvas.drawRoundRect(ratioRect, 38f, 38f, cardBorderPaint)

        canvas.drawText("DISTRIBUCIÓN Y PROPORCIÓN DEL FLUJO MENSUAL", ratioRect.left + 52f, ratioRect.top + 74f, sectionTitlePaint)

        val totalVolume = (totalInflows + totalOutflows + totalMonthlyContributed).coerceAtLeast(1.0)
        val inShare = (totalInflows / totalVolume).toFloat()
        val paidShare = (paidExpenses / totalVolume).toFloat()
        val pendShare = (pendingExpenses / totalVolume).toFloat()
        val contribShare = (totalMonthlyContributed / totalVolume).toFloat()

        val barLeft = ratioRect.left + 52f
        val barRight = ratioRect.right - 52f
        val barW = barRight - barLeft
        val barTop = ratioRect.top + 106f
        val barBottom = barTop + 36f
        canvas.drawRoundRect(RectF(barLeft, barTop, barRight, barBottom), 18f, 18f, trackPaint)

        var cursorX = barLeft
        fun drawBarSegment(share: Float, colorHex: String) {
            if (share <= 0.001f) return
            val segW = (barW * share).coerceAtLeast(14f)
            val segPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor(colorHex)
            }
            val endX = (cursorX + segW).coerceAtMost(barRight)
            canvas.drawRoundRect(RectF(cursorX, barTop, endX, barBottom), 14f, 14f, segPaint)
            cursorX = endX
        }
        drawBarSegment(inShare, palette.incomeAccentHex)
        drawBarSegment(paidShare, palette.expenseAccentHex)
        drawBarSegment(pendShare, palette.pendingAccentHex)
        drawBarSegment(contribShare, palette.planAccentHex)

        // Legend Row (4 evenly spaced items)
        val legendItems = listOf(
            Triple("Entradas", inShare * 100f, palette.incomeAccentHex),
            Triple("Gastos Pagados", paidShare * 100f, palette.expenseAccentHex),
            Triple("Gastos Pendientes", pendShare * 100f, palette.pendingAccentHex),
            Triple("Planes de Pago", contribShare * 100f, palette.planAccentHex)
        )
        val legendSlotW = barW / 4f
        val legendY = ratioRect.top + 204f
        legendItems.forEachIndexed { i, (lbl, pctVal, hex) ->
            val lx = barLeft + (i * legendSlotW)
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.parseColor(hex)
            }
            canvas.drawCircle(lx + 14f, legendY - 11f, 12f, dotPaint)
            bodyRegularPaint.color = palette.secondaryTextColor
            bodyRegularPaint.textSize = 29f
            canvas.drawText(
                String.format(Locale.US, "%s (%.1f%%)", lbl, pctVal),
                lx + 38f,
                legendY,
                bodyRegularPaint
            )
        }

        curY += ratioCardHeight + sectionGap

        // =========================================================================
        // 4. STRUCTURED TABLE 1: FUENTES DE INGRESO
        // =========================================================================
        val incomeRect = RectF(padX, curY, width - padX, curY + incomeCardHeight)
        canvas.drawRoundRect(incomeRect, 38f, 38f, cardBgPaint)
        canvas.drawRoundRect(incomeRect, 38f, 38f, cardBorderPaint)

        canvas.drawText("1. DESGLOSE DE FUENTES DE INGRESO", incomeRect.left + 52f, incomeRect.top + 78f, sectionTitlePaint)
        tableMonoPaint.color = android.graphics.Color.parseColor(palette.incomeAccentHex)
        tableMonoPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(
            "Total: +$${LedgerViewModel.formatAmount(totalInflows)}",
            incomeRect.right - 52f,
            incomeRect.top + 78f,
            tableMonoPaint
        )
        tableMonoPaint.textAlign = Paint.Align.LEFT

        // Table Header Bar
        val inTableLeft = incomeRect.left + 40f
        val inTableRight = incomeRect.right - 40f
        val inTableW = inTableRight - inTableLeft
        val inHeaderTop = incomeRect.top + 110f
        val inHeaderBottom = inHeaderTop + 66f
        canvas.drawRoundRect(RectF(inTableLeft, inHeaderTop, inTableRight, inHeaderBottom), 18f, 18f, tableHeaderBgPaint)

        val col1X = inTableLeft + 28f
        val col2X = inTableLeft + (inTableW * 0.50f)
        val col3X = inTableLeft + (inTableW * 0.73f)
        val col4RightX = inTableRight - 28f

        tableHeaderTextPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("FUENTE / PUNTO DE VENTA", col1X, inHeaderTop + 44f, tableHeaderTextPaint)
        tableHeaderTextPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("VOLUMEN Y REGISTROS", col2X, inHeaderTop + 44f, tableHeaderTextPaint)
        canvas.drawText("% PART.", col3X, inHeaderTop + 44f, tableHeaderTextPaint)
        tableHeaderTextPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("MONTO", col4RightX, inHeaderTop + 44f, tableHeaderTextPaint)
        tableHeaderTextPaint.textAlign = Paint.Align.LEFT

        var rowTop = inHeaderBottom + 8f
        val rowH = 108f
        if (topIncomeSources.isEmpty()) {
            labelPaint.color = palette.mutedTextColor
            labelPaint.textSize = 32f
            canvas.drawText("No se registraron entradas en este periodo mensual.", col1X, rowTop + 64f, labelPaint)
            rowTop += rowH
        } else {
            topIncomeSources.forEachIndexed { idx, item ->
                val rowRect = RectF(inTableLeft, rowTop, inTableRight, rowTop + rowH)
                if (idx % 2 == 1) {
                    canvas.drawRoundRect(rowRect, 14f, 14f, altRowPaint)
                }

                val pct = if (totalInflows > 0.0) (item.totalAmount / totalInflows) * 100.0 else 0.0
                bodyBoldPaint.color = palette.primaryTextColor
                bodyBoldPaint.textSize = 35f
                val nameStr = ellipsizeToWidth("${idx + 1}. ${item.name}", bodyBoldPaint, (inTableW * 0.36f))
                canvas.drawText(nameStr, col1X, rowTop + 50f, bodyBoldPaint)

                // Mini progress bar under name
                val pBarW = inTableW * 0.32f
                val pBarTop = rowTop + 70f
                canvas.drawRoundRect(RectF(col1X, pBarTop, col1X + pBarW, pBarTop + 12f), 6f, 6f, trackPaint)
                val fillW = (pBarW * (pct / 100.0).toFloat()).coerceIn(10f, pBarW)
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.parseColor(palette.incomeAccentHex)
                }
                canvas.drawRoundRect(RectF(col1X, pBarTop, col1X + fillW, pBarTop + 12f), 6f, 6f, fillPaint)

                // Column 2: Volume & records
                bodyRegularPaint.color = palette.secondaryTextColor
                bodyRegularPaint.textSize = 31f
                bodyRegularPaint.textAlign = Paint.Align.CENTER
                val volText = if (item.gorditasSold > 0) {
                    "${item.txCount} regs  •  ${item.gorditasSold} pz"
                } else {
                    "${item.txCount} registro(s)"
                }
                canvas.drawText(volText, col2X, rowTop + 64f, bodyRegularPaint)

                // Column 3: % Share
                bodyBoldPaint.color = palette.secondaryTextColor
                bodyBoldPaint.textSize = 33f
                bodyBoldPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(String.format(Locale.US, "%.1f%%", pct), col3X, rowTop + 64f, bodyBoldPaint)
                bodyBoldPaint.textAlign = Paint.Align.LEFT

                // Column 4: Amount
                tableMonoPaint.color = android.graphics.Color.parseColor(palette.incomeAccentHex)
                tableMonoPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(
                    "+$${LedgerViewModel.formatAmount(item.totalAmount)}",
                    col4RightX,
                    rowTop + 64f,
                    tableMonoPaint
                )
                tableMonoPaint.textAlign = Paint.Align.LEFT
                bodyRegularPaint.textAlign = Paint.Align.LEFT

                rowTop += rowH
            }
        }

        // Footer Total Row for Incomes
        canvas.drawLine(inTableLeft, rowTop + 6f, inTableRight, rowTop + 6f, dividerPaint)
        bodyBoldPaint.color = palette.primaryTextColor
        bodyBoldPaint.textSize = 35f
        canvas.drawText("TOTAL DE ENTRADAS DEL MES", col1X, rowTop + 60f, bodyBoldPaint)
        bodyRegularPaint.color = palette.mutedTextColor
        bodyRegularPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("${payload.incomes.size} regs  •  $totalGorditas pz", col2X, rowTop + 60f, bodyRegularPaint)
        bodyRegularPaint.textAlign = Paint.Align.LEFT
        tableMonoPaint.color = android.graphics.Color.parseColor(palette.incomeAccentHex)
        tableMonoPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("+$${LedgerViewModel.formatAmount(totalInflows)}", col4RightX, rowTop + 60f, tableMonoPaint)
        tableMonoPaint.textAlign = Paint.Align.LEFT

        curY += incomeCardHeight + sectionGap

        // =========================================================================
        // 5. STRUCTURED TABLE 2: DISTRIBUCIÓN DE GASTOS POR CATEGORÍA
        // =========================================================================
        val expenseRect = RectF(padX, curY, width - padX, curY + expenseCardHeight)
        canvas.drawRoundRect(expenseRect, 38f, 38f, cardBgPaint)
        canvas.drawRoundRect(expenseRect, 38f, 38f, cardBorderPaint)

        canvas.drawText("2. DISTRIBUCIÓN DE GASTOS E INVERSIONES", expenseRect.left + 52f, expenseRect.top + 78f, sectionTitlePaint)
        tableMonoPaint.color = android.graphics.Color.parseColor(palette.expenseAccentHex)
        tableMonoPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(
            "Total: -$${LedgerViewModel.formatAmount(totalOutflows)}",
            expenseRect.right - 52f,
            expenseRect.top + 78f,
            tableMonoPaint
        )
        tableMonoPaint.textAlign = Paint.Align.LEFT

        val exHeaderTop = expenseRect.top + 110f
        val exHeaderBottom = exHeaderTop + 66f
        canvas.drawRoundRect(RectF(inTableLeft, exHeaderTop, inTableRight, exHeaderBottom), 18f, 18f, tableHeaderBgPaint)

        tableHeaderTextPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("CATEGORÍA DE SALIDA", col1X, exHeaderTop + 44f, tableHeaderTextPaint)
        tableHeaderTextPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("ESTATUS (PAGADO / PEND.)", col2X, exHeaderTop + 44f, tableHeaderTextPaint)
        canvas.drawText("% PART.", col3X, exHeaderTop + 44f, tableHeaderTextPaint)
        tableHeaderTextPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("MONTO", col4RightX, exHeaderTop + 44f, tableHeaderTextPaint)
        tableHeaderTextPaint.textAlign = Paint.Align.LEFT

        var exRowTop = exHeaderBottom + 8f
        if (topExpenseCategories.isEmpty()) {
            labelPaint.color = palette.mutedTextColor
            labelPaint.textSize = 32f
            canvas.drawText("No se registraron gastos ni inversiones en este periodo mensual.", col1X, exRowTop + 64f, labelPaint)
            exRowTop += rowH
        } else {
            topExpenseCategories.forEachIndexed { idx, item ->
                val rowRect = RectF(inTableLeft, exRowTop, inTableRight, exRowTop + rowH)
                if (idx % 2 == 1) {
                    canvas.drawRoundRect(rowRect, 14f, 14f, altRowPaint)
                }

                val pct = if (totalOutflows > 0.0) (item.totalAmount / totalOutflows) * 100.0 else 0.0
                bodyBoldPaint.color = palette.primaryTextColor
                bodyBoldPaint.textSize = 35f
                val nameStr = ellipsizeToWidth("${idx + 1}. ${item.name}", bodyBoldPaint, (inTableW * 0.36f))
                canvas.drawText(nameStr, col1X, exRowTop + 50f, bodyBoldPaint)

                // Mini progress bar
                val pBarW = inTableW * 0.32f
                val pBarTop = exRowTop + 70f
                canvas.drawRoundRect(RectF(col1X, pBarTop, col1X + pBarW, pBarTop + 12f), 6f, 6f, trackPaint)
                val fillW = (pBarW * (pct / 100.0).toFloat()).coerceIn(10f, pBarW)
                val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.parseColor(palette.expenseAccentHex)
                }
                canvas.drawRoundRect(RectF(col1X, pBarTop, col1X + fillW, pBarTop + 12f), 6f, 6f, fillPaint)

                // Column 2: Paid vs Pending status
                bodyRegularPaint.textSize = 30f
                bodyRegularPaint.textAlign = Paint.Align.CENTER
                if (item.pendingAmount > 0.0) {
                    bodyRegularPaint.color = android.graphics.Color.parseColor(palette.pendingAccentHex)
                    canvas.drawText(
                        "Pend: $${LedgerViewModel.formatAmount(item.pendingAmount)}",
                        col2X,
                        exRowTop + 64f,
                        bodyRegularPaint
                    )
                } else {
                    bodyRegularPaint.color = palette.secondaryTextColor
                    canvas.drawText("${item.txCount} regs  •  Liquidado", col2X, exRowTop + 64f, bodyRegularPaint)
                }
                bodyRegularPaint.textAlign = Paint.Align.LEFT

                // Column 3: % Share
                bodyBoldPaint.color = palette.secondaryTextColor
                bodyBoldPaint.textSize = 33f
                bodyBoldPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(String.format(Locale.US, "%.1f%%", pct), col3X, exRowTop + 64f, bodyBoldPaint)
                bodyBoldPaint.textAlign = Paint.Align.LEFT

                // Column 4: Amount
                tableMonoPaint.color = android.graphics.Color.parseColor(palette.expenseAccentHex)
                tableMonoPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(
                    "-$${LedgerViewModel.formatAmount(item.totalAmount)}",
                    col4RightX,
                    exRowTop + 64f,
                    tableMonoPaint
                )
                tableMonoPaint.textAlign = Paint.Align.LEFT

                exRowTop += rowH
            }
        }

        // Footer Total Row for Expenses
        canvas.drawLine(inTableLeft, exRowTop + 6f, inTableRight, exRowTop + 6f, dividerPaint)
        bodyBoldPaint.color = palette.primaryTextColor
        bodyBoldPaint.textSize = 35f
        canvas.drawText("TOTAL DE SALIDAS DEL MES", col1X, exRowTop + 60f, bodyBoldPaint)
        bodyRegularPaint.color = palette.mutedTextColor
        bodyRegularPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(
            "Pagado: $${LedgerViewModel.formatAmount(paidExpenses)}  |  Pend: $${LedgerViewModel.formatAmount(pendingExpenses)}",
            col2X,
            exRowTop + 60f,
            bodyRegularPaint
        )
        bodyRegularPaint.textAlign = Paint.Align.LEFT
        tableMonoPaint.color = android.graphics.Color.parseColor(palette.expenseAccentHex)
        tableMonoPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("-$${LedgerViewModel.formatAmount(totalOutflows)}", col4RightX, exRowTop + 60f, tableMonoPaint)
        tableMonoPaint.textAlign = Paint.Align.LEFT

        curY += expenseCardHeight + sectionGap

        // =========================================================================
        // 6. STRUCTURED TABLE 3: PLANES DE PAGO Y COMPROMISOS
        // =========================================================================
        val plansRect = RectF(padX, curY, width - padX, curY + plansCardHeight)
        canvas.drawRoundRect(plansRect, 38f, 38f, cardBgPaint)
        canvas.drawRoundRect(plansRect, 38f, 38f, cardBorderPaint)

        canvas.drawText("3. PLANES DE PAGO Y COMPROMISOS DEL MES", plansRect.left + 52f, plansRect.top + 78f, sectionTitlePaint)
        tableMonoPaint.color = android.graphics.Color.parseColor(palette.planAccentHex)
        tableMonoPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(
            "Aportado: $${LedgerViewModel.formatAmount(totalMonthlyContributed)}",
            plansRect.right - 52f,
            plansRect.top + 78f,
            tableMonoPaint
        )
        tableMonoPaint.textAlign = Paint.Align.LEFT

        val plHeaderTop = plansRect.top + 110f
        val plHeaderBottom = plHeaderTop + 66f
        canvas.drawRoundRect(RectF(inTableLeft, plHeaderTop, inTableRight, plHeaderBottom), 18f, 18f, tableHeaderBgPaint)

        val pCol1X = inTableLeft + 28f
        val pCol2X = inTableLeft + (inTableW * 0.50f)
        val pCol3X = inTableLeft + (inTableW * 0.72f)
        val pCol4RightX = inTableRight - 28f

        tableHeaderTextPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("PLAN DE PAGO", pCol1X, plHeaderTop + 44f, tableHeaderTextPaint)
        tableHeaderTextPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("ABONADO / META TOTAL", pCol2X, plHeaderTop + 44f, tableHeaderTextPaint)
        canvas.drawText("AVANCE", pCol3X, plHeaderTop + 44f, tableHeaderTextPaint)
        tableHeaderTextPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("ESTADO ACTUAL", pCol4RightX, plHeaderTop + 44f, tableHeaderTextPaint)
        tableHeaderTextPaint.textAlign = Paint.Align.LEFT

        var plRowTop = plHeaderBottom + 8f
        val plRowH = 116f
        if (displayPlans.isEmpty()) {
            labelPaint.color = palette.mutedTextColor
            labelPaint.textSize = 32f
            canvas.drawText("No hay planes de pago con vencimiento o actividad en este mes.", pCol1X, plRowTop + 68f, labelPaint)
        } else {
            displayPlans.forEachIndexed { idx, planUi ->
                val rowRect = RectF(inTableLeft, plRowTop, inTableRight, plRowTop + plRowH)
                if (idx % 2 == 1) {
                    canvas.drawRoundRect(rowRect, 14f, 14f, altRowPaint)
                }

                val progress = if (planUi.plan.totalAmount > 0.0) {
                    (planUi.paidAmount / planUi.plan.totalAmount).toFloat().coerceIn(0f, 1f)
                } else 1f
                val statusLabel = when {
                    planUi.isMarkedAsPaid -> "LIQUIDADO"
                    planUi.isCompleted -> "META CUBIERTA"
                    else -> "RESTA $${LedgerViewModel.formatAmount(planUi.remainingAmount)}"
                }
                val statusHex = when {
                    planUi.isMarkedAsPaid || planUi.isCompleted -> palette.incomeAccentHex
                    else -> palette.pendingAccentHex
                }

                // Plan Name + Progress bar
                bodyBoldPaint.color = palette.primaryTextColor
                bodyBoldPaint.textSize = 35f
                val pName = ellipsizeToWidth(planUi.plan.name, bodyBoldPaint, inTableW * 0.36f)
                canvas.drawText(pName, pCol1X, plRowTop + 52f, bodyBoldPaint)

                val pBarW = inTableW * 0.32f
                val pBarTop = plRowTop + 74f
                canvas.drawRoundRect(RectF(pCol1X, pBarTop, pCol1X + pBarW, pBarTop + 12f), 6f, 6f, trackPaint)
                if (progress > 0f) {
                    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.parseColor(statusHex)
                    }
                    canvas.drawRoundRect(
                        RectF(pCol1X, pBarTop, pCol1X + (pBarW * progress).coerceAtLeast(10f), pBarTop + 12f),
                        6f,
                        6f,
                        fillPaint
                    )
                }

                // Abonado / Meta
                bodyRegularPaint.color = palette.secondaryTextColor
                bodyRegularPaint.textSize = 31f
                bodyRegularPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(
                    "$${LedgerViewModel.formatAmount(planUi.paidAmount)} / $${LedgerViewModel.formatAmount(planUi.plan.totalAmount)}",
                    pCol2X,
                    plRowTop + 68f,
                    bodyRegularPaint
                )
                bodyRegularPaint.textAlign = Paint.Align.LEFT

                // % Avance
                bodyBoldPaint.color = palette.secondaryTextColor
                bodyBoldPaint.textSize = 33f
                bodyBoldPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(String.format(Locale.US, "%.0f%%", progress * 100f), pCol3X, plRowTop + 68f, bodyBoldPaint)
                bodyBoldPaint.textAlign = Paint.Align.LEFT

                // Status Right-Aligned Text
                tableMonoPaint.color = android.graphics.Color.parseColor(statusHex)
                tableMonoPaint.textSize = 33f
                tableMonoPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(statusLabel, pCol4RightX, plRowTop + 68f, tableMonoPaint)
                tableMonoPaint.textAlign = Paint.Align.LEFT
                tableMonoPaint.textSize = 38f

                plRowTop += plRowH
            }
        }

        curY += plansCardHeight + sectionGap

        // =========================================================================
        // 7. FINANCIAL ACCOUNTS SUMMARY (SPACIOUS 2-COLUMN GRID)
        // =========================================================================
        val accRect = RectF(padX, curY, width - padX, curY + accountsCardHeight)
        canvas.drawRoundRect(accRect, 38f, 38f, cardBgPaint)
        canvas.drawRoundRect(accRect, 38f, 38f, cardBorderPaint)

        val totalAccBalance = payload.accounts.sumOf { it.availableBalance }
        canvas.drawText("4. ESTADO DE CUENTAS Y DISPONIBILIDAD EN CAJA", accRect.left + 52f, accRect.top + 78f, sectionTitlePaint)
        tableMonoPaint.color = android.graphics.Color.parseColor(palette.netPositiveHex)
        tableMonoPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText(
            "Disponible Total: $${LedgerViewModel.formatAmount(totalAccBalance)}",
            accRect.right - 52f,
            accRect.top + 78f,
            tableMonoPaint
        )
        tableMonoPaint.textAlign = Paint.Align.LEFT

        val gridLeft = accRect.left + 44f
        val gridTop = accRect.top + 118f
        val gridColGap = 32f
        val gridRowGap = 28f
        val boxW = (accRect.width() - 88f - gridColGap) / 2f
        val boxH = 180f

        val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = palette.innerBoxBgColor
            style = Paint.Style.FILL
        }

        displayAccounts.forEachIndexed { index, accUi ->
            val col = index % 2
            val row = index / 2
            val bLeft = gridLeft + col * (boxW + gridColGap)
            val bTop = gridTop + row * (boxH + gridRowGap)
            val box = RectF(bLeft, bTop, bLeft + boxW, bTop + boxH)

            canvas.drawRoundRect(box, 26f, 26f, innerPaint)
            canvas.drawRoundRect(box, 26f, 26f, cardBorderPaint)

            bodyBoldPaint.color = palette.primaryTextColor
            bodyBoldPaint.textSize = 36f
            val accTitle = ellipsizeToWidth(accUi.account.name, bodyBoldPaint, boxW * 0.52f)
            canvas.drawText(accTitle, box.left + 32f, box.top + 66f, bodyBoldPaint)

            tableMonoPaint.color = if (accUi.availableBalance >= 0.0) {
                android.graphics.Color.parseColor(palette.incomeAccentHex)
            } else {
                android.graphics.Color.parseColor(palette.expenseAccentHex)
            }
            tableMonoPaint.textSize = 42f
            tableMonoPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(
                "$${LedgerViewModel.formatAmount(accUi.availableBalance)}",
                box.right - 32f,
                box.top + 68f,
                tableMonoPaint
            )
            tableMonoPaint.textAlign = Paint.Align.LEFT
            tableMonoPaint.textSize = 38f

            labelPaint.color = palette.mutedTextColor
            labelPaint.textSize = 28f
            val totalAccIn = accUi.contributionsIn + accUi.transfersIn
            val totalAccOut = accUi.paidPlansOut + accUi.transfersOut
            val detailLine = "Inicial: $${LedgerViewModel.formatAmount(accUi.initialBalance)}   •   Entradas: +$${LedgerViewModel.formatAmount(totalAccIn)}   •   Salidas: -$${LedgerViewModel.formatAmount(totalAccOut)}"
            val fittedDetail = ellipsizeToWidth(detailLine, labelPaint, boxW - 64f)
            canvas.drawText(fittedDetail, box.left + 32f, box.top + 132f, labelPaint)
        }

        // Footer watermark
        labelPaint.textSize = 28f
        labelPaint.color = palette.mutedTextColor
        labelPaint.textAlign = Paint.Align.CENTER
        canvas.drawText(
            "Reporte Ejecutivo Mensual Ultra HD (2400px)  •  Tema: ${themePreset.title}  •  ${payload.monthName} ${payload.year}",
            width / 2f,
            totalHeight - 48f,
            labelPaint
        )
        labelPaint.textAlign = Paint.Align.LEFT

        return bitmap
    }

    fun shareReportBitmap(context: Context, bitmap: Bitmap, monthName: String, year: Int) {
        try {
            val dir = File(context.cacheDir, "shared_reports").apply { mkdirs() }
            val file = File(dir, "Reporte_UHD_${monthName}_${year}.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_TEXT,
                    "📊 Reporte Financiero Mensual UHD: $monthName $year"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(shareIntent, "Compartir Reporte Mensual ($monthName $year)")
            )
        } catch (e: Exception) {
            Toast.makeText(context, "No se pudo compartir la imagen: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    fun saveReportBitmapToGallery(context: Context, bitmap: Bitmap, monthName: String, year: Int) {
        try {
            val filename = "Reporte_Mensual_UHD_${monthName}_${year}_${System.currentTimeMillis()}.png"
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/ReportesFinancieros")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val imageUri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            if (imageUri != null) {
                resolver.openOutputStream(imageUri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    contentValues.clear()
                    contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(imageUri, contentValues, null, null)
                }
                Toast.makeText(context, "Reporte UHD guardado en la Galería (Imágenes)", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(context, "No se pudo guardar en la galería", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Toast.makeText(context, "Error al guardar imagen: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
fun MonthlyReportPreviewDialog(
    payload: MonthlyReportImageGenerator.ReportPayload,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val themePreset = LocalFinFlowThemePreset.current
    val reportBitmap = remember(payload, themePreset) {
        MonthlyReportImageGenerator.renderExecutiveMonthlyReportBitmap(payload, themePreset)
    }
    val imageBitmap = remember(reportBitmap) { reportBitmap.asImageBitmap() }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .testTag("monthly_report_preview_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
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
                            text = "Reporte Mensual UHD",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${payload.monthName} ${payload.year} • Calidad Ultra HD (2400px)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_monthly_report_dialog_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar")
                    }
                }

                // Image Preview Container
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = themePreset.previewBackground),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(8.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = "Vista previa del reporte mensual UHD de ${payload.monthName} ${payload.year}",
                            contentScale = ContentScale.FillWidth,
                            filterQuality = FilterQuality.High,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                }

                // Action Buttons: Share (WhatsApp / Others) & Save to Gallery
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            MonthlyReportImageGenerator.saveReportBitmapToGallery(
                                context = context,
                                bitmap = reportBitmap,
                                monthName = payload.monthName,
                                year = payload.year
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("save_monthly_report_image_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Guardar UHD", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            MonthlyReportImageGenerator.shareReportBitmap(
                                context = context,
                                bitmap = reportBitmap,
                                monthName = payload.monthName,
                                year = payload.year
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("share_monthly_report_image_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Compartir UHD", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
