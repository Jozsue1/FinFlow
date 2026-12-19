package com.example.assistant

import android.content.Context
import android.util.Log
import com.example.data.model.AttendanceDayState
import com.example.data.model.CategoryType
import com.example.data.model.EmployeeRecord
import com.example.data.model.InvestmentProduct
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentPlan
import com.example.data.model.PaymentPlanFrequency
import com.example.data.model.PaymentPlanStatus
import com.example.data.model.PaymentStatus
import com.example.data.model.PointOfSale
import com.example.data.model.TransactionType
import com.example.data.repository.LedgerRepository
import com.example.ui.components.translateUnitToSpanish
import com.example.ui.viewmodel.LedgerDashboardData
import com.example.ui.viewmodel.LedgerViewModel
import com.example.ui.viewmodel.LedgerViewModel.Companion.formatAmount
import com.example.ui.viewmodel.LedgerViewModel.Companion.normalizePatternText
import com.example.ui.viewmodel.PaymentPlanUiModel
import com.example.ui.viewmodel.RecurringExpensePattern
import kotlinx.coroutines.flow.first
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.round

/**
 * Processes natural-language WhatsApp instructions sent from the user's personal number (+525655236577)
 * to their WhatsApp Business number (+528713850126) using deterministic local rules:
 * - Register sales and expenses (single or multi-record batches, keeping "Jaco" and "Jacobo" strictly distinct).
 * - Default all expense registrations to PENDING ("Pendiente") unless explicitly marked paid.
 * - Update investment product prices in the database ("El prensado ahora cuesta $280" and variants).
 * - Update same-day or historical transaction records and optionally their payment status in one message
 *   ("el prensado cambio a $200", "el prensado cambio a $200 y ya lo pague").
 * - Execute user-created Advanced Functions & Programmable Prompts ("Funciones Avanzadas") at runtime.
 */
class WhatsAppCommandProcessor(
    private val repository: LedgerRepository,
    private val currentUserId: String,
    private val appContext: Context? = null
) {

    suspend fun processIncomingMessage(
        rawMessage: String,
        dashboardData: LedgerDashboardData,
        config: WhatsAppConnectionConfig = WhatsAppConnectionConfig(),
        nowMillis: Long = System.currentTimeMillis()
    ): CommandExecutionResult {
        val trimmed = rawMessage.trim()
        if (trimmed.isBlank()) {
            return CommandExecutionResult(
                replyText = "Por favor escribe una instrucción de venta, gasto, actualización o consulta. Ejemplos:\n" +
                    "• *\"jaco 48, jacobo 60, Colonia 64\"*\n" +
                    "• *\"El prensado ahora cuesta \$280\"*\n" +
                    "• *\"el prensado cambio a \$200 y ya lo pague\"*\n" +
                    "• *\"cuanto gaste en gasolina esta semana\"*\n" +
                    "• *\"comandos\"* o *\"que puedes hacer por mi\"*",
                isError = true
            )
        }

        val latestProducts = if (dashboardData.investmentProducts.isNotEmpty()) {
            dashboardData.investmentProducts
        } else {
            runCatching { repository.observeInvestmentProducts(currentUserId).first() }.getOrDefault(emptyList())
        }
        val latestCategories = if (dashboardData.categories.isNotEmpty()) {
            dashboardData.categories
        } else {
            runCatching { repository.observeCategories(currentUserId).first() }.getOrDefault(emptyList())
        }
        val enrichedDashboardData = if (
            latestProducts !== dashboardData.investmentProducts ||
            latestCategories !== dashboardData.categories
        ) {
            dashboardData.copy(
                investmentProducts = latestProducts,
                categories = latestCategories
            )
        } else {
            dashboardData
        }

        // 00. Active Rule Conversation Cycle (pauses all other rules so nothing intercepts the cycle answer)
        val activeCycle = WhatsAppAssistantStorage.loadActiveRuleCycle(currentUserId, appContext)
            ?.takeIf { !it.isExpired(nowMillis) }
        if (activeCycle != null) {
            val cycleResult = processActiveRuleCycleAnswer(
                userAnswer = trimmed,
                activeCycle = activeCycle,
                dashboardData = enrichedDashboardData,
                config = config,
                nowMillis = nowMillis
            )
            return cycleResult
        }

        // 0A. Check if there is an active Payment Plan creation draft or a "Nuevo plan de pago" command
        val planDraftOrCreationResult = tryHandlePaymentPlanCreationOrDraft(
            rawMessage = trimmed,
            dashboardData = enrichedDashboardData,
            nowMillis = nowMillis
        )
        if (planDraftOrCreationResult != null) {
            return planDraftOrCreationResult
        }

        // 0B. Check if the message is a Payment Plan Contribution command (e.g. "Aporte $500 a la pitarra y $500 a Ramon")
        val contributionResult = tryExecutePaymentPlanContributions(
            rawMessage = trimmed,
            dashboardData = enrichedDashboardData,
            nowMillis = nowMillis
        )
        if (contributionResult != null) {
            return contributionResult
        }

        // 0C. Check Programmable Advanced Functions, Custom Prompts & Built-in Queries first
        val customPrompts = WhatsAppAssistantStorage.loadCustomPrompts(currentUserId, appContext)
            .filter { it.enabled }

        val queryOrCustomResult = tryExecuteQueryOrCustomPrompt(
            rawMessage = trimmed,
            customPrompts = customPrompts,
            dashboardData = enrichedDashboardData,
            config = config,
            nowMillis = nowMillis
        )
        if (queryOrCustomResult != null) {
            return queryOrCustomResult
        }

        // 1. Split multi-item messages (e.g. "jaco 48, jacobo 60" or "prensado 300, manteca 1.7 y 5 de leche")
        val atomicCommands = splitIntoAtomicCommands(trimmed)
        if (atomicCommands.size > 1) {
            return executeBatchCommands(
                commands = atomicCommands,
                initialDashboardData = enrichedDashboardData,
                config = config,
                nowMillis = nowMillis
            )
        }

        // 2. Single command deterministic execution
        val deterministicResult = tryDeterministicExecution(
            rawMessage = trimmed,
            dashboardData = enrichedDashboardData,
            config = config,
            nowMillis = nowMillis
        )
        if (deterministicResult != null) {
            return deterministicResult
        }

        // 3. Fallback to deterministic help
        return tryAiStructuredExecution(
            rawMessage = trimmed,
            customPrompts = customPrompts,
            dashboardData = enrichedDashboardData,
            config = config,
            nowMillis = nowMillis
        )
    }

    // =========================================================================
    // ADVANCED FUNCTIONS ("FUNCIONES AVANZADAS"), PROMPTS & SMART QUERIES ENGINE
    // =========================================================================

    private suspend fun tryExecuteQueryOrCustomPrompt(
        rawMessage: String,
        customPrompts: List<CustomAssistantPrompt>,
        dashboardData: LedgerDashboardData,
        config: WhatsAppConnectionConfig,
        nowMillis: Long
    ): CommandExecutionResult? {
        val norm = normalizePatternText(rawMessage).trim('?', '¿', '!', '¡', '.', ',')
        if (norm.isBlank()) return null

        // Early intercept 00: Assistant Commands List ("comandos", "que puedes hacer por mi", "lista de comandos", "ayuda")
        if (isCommandsHelpQuery(norm)) {
            return buildCommandsListResult(customPrompts)
        }

        // Priority 0: User-created or customized rules ("al pie de la letra")
        // Evaluate custom non-default rules FIRST so any rule created in the app takes immediate precedence.
        val userPriorityPrompts = customPrompts.filter { prompt ->
            !prompt.id.startsWith("default_") && prompt.allTriggerPatterns().isNotEmpty()
        }
        for (prompt in userPriorityPrompts) {
            val matchedEntity = matchPromptWithVariations(
                rawMessage = rawMessage,
                prompt = prompt,
                dashboardData = dashboardData
            )
            if (matchedEntity != null) {
                return executeMatchedCustomPromptOrFunction(
                    prompt = prompt,
                    rawMessage = rawMessage,
                    matchedEntity = matchedEntity.ifBlank { null },
                    dashboardData = dashboardData,
                    config = config,
                    nowMillis = nowMillis
                )
            }
        }

        // Early intercept 0: Employee Attendance Rules ("Asistencia de hoy: completa" / "Asistencia de hoy: falto [nombre de empleado]")
        tryExecuteEmployeeAttendanceCommand(
            rawMessage = rawMessage,
            nowMillis = nowMillis
        )?.let { attendanceResult ->
            return attendanceResult
        }

        // Early intercept 1: Batch POS sales with 'ok' / date (e.g. "sábado 3 de octubre\njosue 64 ok\ncolonia 64 ok\njaco 49 ok")
        // Must intercept before line splitting or mutation checks to avoid any duplicate or partial rule execution.
        if (isBatchPosSalesOkMessage(rawMessage)) {
            val matchingPrompt = customPrompts.firstOrNull {
                it.actionType == CustomAssistantPrompt.ACTION_BATCH_POS_SALES_OK ||
                    it.id == "default_batch_pos_sales_ok" ||
                    it.allTriggerPatterns().any { pattern ->
                        val pNorm = normalizePatternText(pattern)
                        pNorm.contains("ok") && (pNorm.contains("josue") || pNorm.contains("colonia") || pNorm.contains("jaco") || pNorm.contains("punto"))
                    }
            }
            return executeBatchPosSalesOk(
                rawMessage = rawMessage,
                customPrompt = matchingPrompt,
                dashboardData = dashboardData,
                config = config,
                nowMillis = nowMillis
            )
        }

        // Early intercept 2: POS Settlement for Colonia and Other Points
        // ("En la colonia se vendio todo, se fue en taxi", "Colina ok, pago taxi", "Jaco vendio todo", "A Jaco le quedaron 4", etc.)
        extractPosSettlementSpec(rawMessage, dashboardData)?.let { spec ->
            return executePosSettlement(
                rawPosQuery = spec.rawPosName,
                leftoverPieces = spec.leftoverPieces,
                expenseAmount = spec.expenseAmount,
                rawExpenseReason = spec.expenseReason,
                targetDateMillis = parseDateFromMessage(rawMessage, nowMillis),
                dashboardData = dashboardData,
                config = config
            )
        }

        // Early intercept 3: POS Delivery (current day or specific date/weekday, 1 or multiple POS items)
        // ("Jaco 64, Colonia 64, Jacobo 48, Jaco 48", "01 nov: Jaco 64 Colonia 64 Jacobo 48 Jaco 48", "Lunes: Jaco 64...", "Jaco llevo 64 el Lunes")
        val posDeliveryItems = extractPosDeliveryItems(rawMessage, dashboardData)
        if (posDeliveryItems.isNotEmpty()) {
            val targetDateMillis = parseDateFromMessage(rawMessage, nowMillis)
            return executePosDeliveryBatch(
                items = posDeliveryItems,
                dateMillis = targetDateMillis,
                dashboardData = dashboardData,
                config = config
            )
        }

        // Early intercept 4: Investment Expense Registration ("Anota 4 de leche, 2 de manteca y 350 de prensado", "Anota 300 de prensado", "anota del martes 4 de leche...")
        if (isInvestmentExpenseRegistrationMessage(rawMessage, dashboardData)) {
            return executeInvestmentExpenseRegistration(
                rawMessage = rawMessage,
                dashboardData = dashboardData,
                config = config,
                nowMillis = nowMillis
            )
        }

        // Early intercept 5: Update Investment Status to Paid ("pague la leche", "ya pague el queso", "marca como pagado el prensado", "pague toda la inversion de hoy")
        extractMarkPaidCommandSpec(rawMessage)?.let { paidSpec ->
            val targetDateMillis = parseDateFromMessage(rawMessage, nowMillis)
            if (paidSpec.isAllInvestmentsOfDay) {
                return executeMarkAllInvestmentsPaidForDate(
                    targetDateMillis = targetDateMillis,
                    dashboardData = dashboardData
                )
            } else {
                return executeStatusUpdateByDate(
                    conceptQuery = paidSpec.conceptQuery,
                    newStatus = PaymentStatus.PAID,
                    targetDateMillis = targetDateMillis,
                    hasExplicitDateWord = hasExplicitDateReference(norm),
                    dashboardData = dashboardData
                )
            }
        }

        // Do not intercept mutation commands (like "ahora cuesta", "cambio a", "pague", "eliminar") as read-only queries
        // UNLESS they match a user-programmed custom function with an explicit mutation instruction.
        val isBuiltInMutation = extractProductPriceUpdate(rawMessage) != null ||
            extractDayRecordChangeCommand(rawMessage) != null ||
            Regex("""^(?:ya\s+)?(?:pague|pagamos|liquide|liquidamos|salde|cubri|marca|marcar|eliminar|elimina|borrar|borra|aporte|abone|aparte|anota|anotar)\b""").containsMatchIn(norm)

        if (!isBuiltInMutation) {
            // 0A. Built-in Query: "¿Cuánto tengo que aportar hoy?"
            if (isTodayContributionsQuery(norm)) {
                return executeTodayContributionsQuery(
                    dashboardData = dashboardData,
                    nowMillis = nowMillis
                )
            }

            // 0B. Built-in Query: "Resumen semanal" (grouped corte de caja / ticket)
            if (isWeeklySummaryTicketQuery(norm)) {
                return executeWeeklySummaryTicket(
                    dashboardData = dashboardData,
                    nowMillis = nowMillis
                )
            }

            // 0C. Built-in / Programmable Query: "Resumen diario" (daily corte de caja / ticket)
            if (isDailySummaryTicketQuery(norm)) {
                val matchingDailyPrompt = customPrompts.firstOrNull { p ->
                    val pNorm = normalizePatternText(p.triggerExample)
                    isDailySummaryTicketQuery(pNorm) ||
                        p.allTriggerPatterns().any { isDailySummaryTicketQuery(normalizePatternText(it)) } ||
                        p.expectedResponseTemplate.contains("{{total_aportaciones_hoy}}") ||
                        p.expectedResponseTemplate.contains("{{balance_hoy}}")
                }
                return executeDailySummaryTicket(
                    dashboardData = dashboardData,
                    customPrompt = matchingDailyPrompt,
                    nowMillis = nowMillis
                )
            }

            // 1. Built-in / Programmable Query: Unpaid / Pending Payments ("que pagos tengo sin pagar hoy")
            if (isUnpaidPaymentsQuery(norm)) {
                val targetDateMillis = resolveRelativeDateMillis(norm, nowMillis)
                val hasExplicitDate = hasExplicitDateReference(norm)
                val matchingUnpaidPrompt = customPrompts.firstOrNull { p ->
                    val pNorm = normalizePatternText(p.triggerExample)
                    isUnpaidPaymentsQuery(pNorm) ||
                        p.expectedResponseTemplate.contains("{{lista_pendientes") ||
                        p.expectedResponseTemplate.contains("{{total_pendiente")
                }
                return executeUnpaidPaymentsQuery(
                    targetDateMillis = targetDateMillis,
                    hasExplicitDateWord = hasExplicitDate,
                    customPrompt = matchingUnpaidPrompt,
                    dashboardData = dashboardData,
                    nowMillis = nowMillis
                )
            }

            // 2. Built-in / Programmable Query: Last time a product/expense was bought ("cuando fue la ultima vez que compre maiz?")
            val lastPurchaseTarget = extractLastPurchaseTarget(norm)
            if (lastPurchaseTarget != null) {
                val matchingLastPurchasePrompt = customPrompts.firstOrNull { p ->
                    val pNorm = normalizePatternText(p.triggerExample)
                    extractLastPurchaseTarget(pNorm) != null ||
                        p.expectedResponseTemplate.contains("{{ultima_fecha}}") ||
                        p.expectedResponseTemplate.contains("{{ultima_cantidad}}")
                }
                return executeLastPurchaseQuery(
                    targetConcept = lastPurchaseTarget,
                    customPrompt = matchingLastPurchasePrompt,
                    dashboardData = dashboardData,
                    nowMillis = nowMillis
                )
            }
        }

        // 3. Match against User-Created & AI Studio Rules (including all triggerVariations & matchModes)
        for (prompt in customPrompts) {
            if (prompt.allTriggerPatterns().isEmpty()) continue

            val matchedEntity = matchPromptWithVariations(
                rawMessage = rawMessage,
                prompt = prompt,
                dashboardData = dashboardData
            )
            if (matchedEntity != null) {
                return executeMatchedCustomPromptOrFunction(
                    prompt = prompt,
                    rawMessage = rawMessage,
                    matchedEntity = matchedEntity.ifBlank { null },
                    dashboardData = dashboardData,
                    config = config,
                    nowMillis = nowMillis
                )
            }
        }

        // 4. Built-in Period & Concept Aggregation Query (e.g., "cuanto gaste en gasolina esta semana",
        //    "cuanto gaste en manteca este mes", "cuanto vendi en jaco esta semana", "total de gastos de esta semana")
        if (!isBuiltInMutation) {
            val periodQuery = extractPeriodAggregationQuery(norm)
            if (periodQuery != null) {
                return executePeriodAggregationQuery(
                    querySpec = periodQuery,
                    instructionOverride = null,
                    dashboardData = dashboardData,
                    nowMillis = nowMillis
                )
            }
        }

        return null
    }

    private suspend fun tryExecuteEmployeeAttendanceCommand(
        rawMessage: String,
        nowMillis: Long
    ): CommandExecutionResult? {
        val cleaned = rawMessage.trim().trim('.', '!', '¡', '?', '¿')
        val norm = normalizePatternText(cleaned)
        if (!norm.contains("asistencia")) return null

        val completeRegex = Regex(
            """^asistencia(?:\s+de)?(?:\s+hoy)?\s*:?\s*(?:completa|completo|todos|todo\s+el\s+personal|100%?)$""",
            RegexOption.IGNORE_CASE
        )
        val absentRegex = Regex(
            """^asistencia(?:\s+de)?(?:\s+hoy)?\s*:?\s*(?:falto|faltaron|sin\s+asistencia|no\s+vino|no\s+asistio|ausente)\s+(.+)$""",
            RegexOption.IGNORE_CASE
        )

        val isCompleteMatch = completeRegex.matches(norm)
        val absentMatch = absentRegex.find(norm)
        if (!isCompleteMatch && absentMatch == null) {
            return null
        }

        val (year, weekOfYear) = LedgerTransaction.computeYearAndWeek(nowMillis)
        val cal = Calendar.getInstance(Locale("es", "MX")).apply {
            timeInMillis = nowMillis
        }
        val (dayKey, dayNameEs) = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "LUN" to "Lunes"
            Calendar.TUESDAY -> "MAR" to "Martes"
            Calendar.WEDNESDAY -> "MIE" to "Miércoles"
            Calendar.THURSDAY -> "JUE" to "Jueves"
            Calendar.FRIDAY -> "VIE" to "Viernes"
            Calendar.SATURDAY -> "SAB" to "Sábado"
            Calendar.SUNDAY -> "SAB" to "Sábado"
            else -> "LUN" to "Lunes"
        }

        val allEmployees = runCatching {
            repository.observeEmployees(currentUserId).first()
        }.getOrDefault(emptyList())
        val activeEmployees = allEmployees.filter { it.isActive }.toMutableList()

        if (isCompleteMatch) {
            if (activeEmployees.isEmpty()) {
                return CommandExecutionResult(
                    replyText = "⚠️ No tienes empleados activos registrados todavía. Agrega tus empleados en la sección *Empleados* para registrar su asistencia.",
                    actionBadges = listOf("ASISTENCIA • Sin empleados activos"),
                    isError = true
                )
            }

            val updatedNames = mutableListOf<String>()
            for (emp in activeEmployees) {
                val weekMap = emp.getAttendanceForWeek(
                    year = year,
                    weekOfYear = weekOfYear,
                    isCurrentWeek = true
                ).toMutableMap()
                weekMap[dayKey] = AttendanceDayState.PRESENT.name
                val updatedEmp = emp.withUpdatedWeekAttendance(
                    year = year,
                    weekOfYear = weekOfYear,
                    weekMap = weekMap,
                    updateCurrentAttendance = true
                )
                repository.saveEmployee(updatedEmp)
                updatedNames.add(emp.name)
            }

            val reply = buildString {
                appendLine("✅ *Asistencia de hoy ($dayNameEs) registrada: Completa*")
                appendLine("📅 *Historial:* Semana $weekOfYear de $year")
                updatedNames.forEach { name ->
                    appendLine("• *$name*: ✓ Asistió")
                }
            }.trim()

            return CommandExecutionResult(
                replyText = reply,
                actionBadges = listOf("ASISTENCIA COMPLETA • $dayNameEs (Sem $weekOfYear)")
            )
        }

        // Absent rule: "Asistencia de hoy: falto [nombre de empleado]"
        val rawAbsentSegment = absentMatch?.groupValues?.getOrNull(1).orEmpty().trim()
        val requestedAbsentTokens = rawAbsentSegment
            .split(Regex("""\s*(?:,|;|\by\b|\be\b)\s*"""))
            .map { it.trim().trim('[', ']') }
            .filter { it.isNotBlank() && normalizePatternText(it) != "nombre de empleado" }

        if (requestedAbsentTokens.isEmpty()) {
            return CommandExecutionResult(
                replyText = "⚠️ Indica el nombre del empleado que faltó. Ejemplo: *\"Asistencia de hoy: falto Esau\"*",
                isError = true
            )
        }

        val matchedAbsentIds = mutableSetOf<String>()
        for (rawToken in requestedAbsentTokens) {
            val tokenNorm = normalizePatternText(rawToken)
            val existing = activeEmployees.firstOrNull { emp ->
                val empNorm = normalizePatternText(emp.name)
                empNorm == tokenNorm ||
                    empNorm.startsWith("$tokenNorm ") ||
                    empNorm.endsWith(" $tokenNorm") ||
                    empNorm.contains(tokenNorm)
            }
            if (existing != null) {
                matchedAbsentIds.add(existing.id)
            } else {
                // Create the employee automatically so the command succeeds even if not created beforehand
                val cleanName = rawToken.split(Regex("\\s+")).joinToString(" ") { word ->
                    word.lowercase(Locale("es", "MX")).replaceFirstChar { it.titlecase(Locale("es", "MX")) }
                }
                val newEmp = EmployeeRecord(
                    id = UUID.randomUUID().toString(),
                    userId = currentUserId,
                    name = cleanName,
                    role = "Operativo",
                    dailySalary = 250.0,
                    baseSalary = 1500.0,
                    isActive = true,
                    hireDateMillis = nowMillis
                )
                activeEmployees.add(newEmp)
                matchedAbsentIds.add(newEmp.id)
            }
        }

        val absentNames = mutableListOf<String>()
        val presentNames = mutableListOf<String>()

        for (emp in activeEmployees) {
            val weekMap = emp.getAttendanceForWeek(
                year = year,
                weekOfYear = weekOfYear,
                isCurrentWeek = true
            ).toMutableMap()
            val isAbsent = emp.id in matchedAbsentIds
            weekMap[dayKey] = if (isAbsent) {
                AttendanceDayState.ABSENT.name
            } else {
                AttendanceDayState.PRESENT.name
            }
            val updatedEmp = emp.withUpdatedWeekAttendance(
                year = year,
                weekOfYear = weekOfYear,
                weekMap = weekMap,
                updateCurrentAttendance = true
            )
            repository.saveEmployee(updatedEmp)
            if (isAbsent) {
                absentNames.add(emp.name)
            } else {
                presentNames.add(emp.name)
            }
        }

        val reply = buildString {
            appendLine("✅ *Asistencia de hoy ($dayNameEs) actualizada*")
            appendLine("📅 *Historial:* Semana $weekOfYear de $year")
            absentNames.forEach { name ->
                appendLine("• *$name*: ✕ *Falta*")
            }
            presentNames.forEach { name ->
                appendLine("• *$name*: ✓ Asistió")
            }
        }.trim()

        return CommandExecutionResult(
            replyText = reply,
            actionBadges = listOf(
                "ASISTENCIA ($dayNameEs) • Faltó: ${absentNames.joinToString(", ")} • Asistieron: ${presentNames.size}"
            )
        )
    }

    // =========================================================================
    // NEW COMMANDS: PAYMENT PLAN CREATION WITH DRAFT MEMORY, CONTRIBUTIONS & WEEKLY TICKET
    // =========================================================================

    private suspend fun tryHandlePaymentPlanCreationOrDraft(
        rawMessage: String,
        dashboardData: LedgerDashboardData,
        nowMillis: Long
    ): CommandExecutionResult? {
        val norm = normalizePatternText(rawMessage).trim()
        val existingDraft = WhatsAppAssistantStorage.loadPendingPlanDraft(currentUserId, appContext)
            ?.takeIf { nowMillis - it.updatedAtMillis <= 24L * 60L * 60L * 1000L }

        if (existingDraft != null && Regex("""^(?:cancelar|cancela|cancelar\s+plan|olvida\s+el\s+plan|salir)$""").matches(norm)) {
            WhatsAppAssistantStorage.clearPendingPlanDraft(currentUserId, appContext)
            return CommandExecutionResult(
                replyText = "✅ Se canceló el borrador del plan de pago en curso.",
                actionBadges = listOf("PLAN DE PAGO • Borrador cancelado")
            )
        }

        val isExplicitCreateCommand = isNewPaymentPlanCommand(rawMessage)
        if (!isExplicitCreateCommand && existingDraft == null) {
            return null
        }

        // If a draft exists, verify that the incoming message is either an explicit plan command or provides missing plan fields
        val baseDraft = if (isExplicitCreateCommand) {
            PendingPaymentPlanDraft(
                startDateMillis = PaymentPlan.normalizeCalendarDateMillis(nowMillis),
                updatedAtMillis = nowMillis
            )
        } else {
            existingDraft!!
        }

        val mergedDraft = mergePaymentPlanDraftFromMessage(
            rawMessage = rawMessage,
            currentDraft = baseDraft,
            isContinuation = !isExplicitCreateCommand,
            nowMillis = nowMillis
        )

        // If we are in continuation mode and the message didn't contribute any missing field and looks like a normal POS/expense command,
        // only intercept if it actually supplied a missing datum
        if (!isExplicitCreateCommand && mergedDraft == baseDraft) {
            return null
        }

        val missingQuestion = getNextMissingPaymentPlanPrompt(mergedDraft)
        if (missingQuestion != null) {
            WhatsAppAssistantStorage.savePendingPlanDraft(
                userId = currentUserId,
                draft = mergedDraft.copy(updatedAtMillis = nowMillis),
                context = appContext
            )
            return CommandExecutionResult(
                replyText = missingQuestion,
                actionBadges = listOf("PLAN EN PROCESO • Falta información")
            )
        }

        // All required fields are present -> Create the payment plan batch!
        val cleanName = mergedDraft.name!!.trim()
        val isRecurring = mergedDraft.isRecurring ?: true
        val effectiveFrequency = when (mergedDraft.frequency) {
            PaymentPlanFrequency.WEEKLY.name -> PaymentPlanFrequency.WEEKLY
            PaymentPlanFrequency.BIWEEKLY.name -> PaymentPlanFrequency.BIWEEKLY
            PaymentPlanFrequency.MONTHLY.name -> PaymentPlanFrequency.MONTHLY
            else -> if (isRecurring) PaymentPlanFrequency.WEEKLY else PaymentPlanFrequency.NONE
        }
        val effectiveInstallments = if (isRecurring) {
            (mergedDraft.totalInstallments ?: 1).coerceIn(1, 240)
        } else {
            1
        }
        val paymentAmount = mergedDraft.paymentAmount ?: 0.0
        val normalizedStart = PaymentPlan.normalizeCalendarDateMillis(mergedDraft.startDateMillis)
        val normalizedDue = PaymentPlan.normalizeCalendarDateMillis(mergedDraft.dueDateMillis ?: nowMillis)
        val groupId = "grp_${UUID.randomUUID()}"

        val plansToCreate = (1..effectiveInstallments).map { idx ->
            val installmentDue = PaymentPlan.advanceDateByFrequency(normalizedDue, effectiveFrequency, idx - 1)
            val installmentStart = if (idx == 1) {
                normalizedStart
            } else {
                val prevDue = PaymentPlan.advanceDateByFrequency(normalizedDue, effectiveFrequency, idx - 2)
                val nextDay = Calendar.getInstance().apply {
                    timeInMillis = prevDue
                    add(Calendar.DAY_OF_YEAR, 1)
                }.timeInMillis
                nextDay.coerceAtMost(installmentDue)
            }

            PaymentPlan(
                id = "plan_${UUID.randomUUID()}",
                userId = currentUserId,
                name = cleanName,
                displayLabel = if (isRecurring && effectiveInstallments > 1) {
                    PaymentPlan.formatInstallmentLabel(cleanName, idx, effectiveInstallments)
                } else {
                    cleanName
                },
                groupId = groupId,
                startDateMillis = installmentStart,
                dueDateMillis = installmentDue,
                isRecurring = isRecurring && effectiveInstallments > 1,
                frequency = effectiveFrequency.name,
                installmentNumber = idx.toLong(),
                totalInstallments = effectiveInstallments.toLong(),
                totalAmount = paymentAmount,
                paidAmount = 0.0,
                status = PaymentPlanStatus.ACTIVE.name
            )
        }

        val saveResult = repository.createPaymentPlansBatch(plansToCreate)
        WhatsAppAssistantStorage.clearPendingPlanDraft(currentUserId, appContext)

        return if (saveResult.isSuccess) {
            val freqLabelEs = when (effectiveFrequency) {
                PaymentPlanFrequency.WEEKLY -> "Semanal"
                PaymentPlanFrequency.BIWEEKLY -> "Quincenal"
                PaymentPlanFrequency.MONTHLY -> "Mensual"
                PaymentPlanFrequency.NONE -> "Pago único"
            }
            val recurringEs = if (isRecurring) "Sí" else "No"
            CommandExecutionResult(
                replyText = buildString {
                    append("✅ *Nuevo plan de pago creado con éxito*\n")
                    append("• Nombre del plan: *$cleanName*\n")
                    append("• Fecha de inicio: *${formatShortSpanishDate(normalizedStart)}*\n")
                    append("• Fecha de primer pago: *${formatDayAndShortDate(normalizedDue)}*\n")
                    append("• Pago recurrente: *$recurringEs*\n")
                    append("• Frecuencia de pago: *$freqLabelEs*\n")
                    append("• Número de pagos: *$effectiveInstallments ${if (effectiveInstallments == 1) "pago" else "pagos"}*\n")
                    append("• Monto por exhibición: *$${formatAmount(paymentAmount)}*")
                },
                actionBadges = listOf(
                    "NUEVO PLAN • $cleanName ($effectiveInstallments × $${formatAmount(paymentAmount)} $freqLabelEs)"
                )
            )
        } else {
            CommandExecutionResult(
                replyText = "❌ Error al guardar el plan de pago *$cleanName*: ${saveResult.exceptionOrNull()?.localizedMessage ?: "Error"}",
                isError = true
            )
        }
    }

    private suspend fun resolveDashboardDataWithPaymentPlans(
        dashboardData: LedgerDashboardData,
        nowMillis: Long
    ): LedgerDashboardData {
        if (dashboardData.paymentPlans.isNotEmpty()) {
            return dashboardData
        }
        val rawPlans = runCatching {
            repository.observePaymentPlans(currentUserId).first()
        }.getOrDefault(emptyList())
        val rawContribs = runCatching {
            repository.observePaymentContributions(currentUserId).first()
        }.getOrDefault(emptyList())
        if (rawPlans.isEmpty()) {
            return dashboardData
        }
        val planUiModels = LedgerViewModel.buildPaymentPlanUiModels(
            plans = rawPlans,
            contributions = rawContribs,
            todayMillis = nowMillis
        )
        val activeListPlans = planUiModels.filter { !it.isMarkedAsPaid }
        val weekGroups = LedgerViewModel.groupPaymentPlansByWeekNearestFirst(
            plans = activeListPlans,
            todayMillis = nowMillis
        )
        return dashboardData.copy(
            paymentPlans = planUiModels,
            paymentPlanWeekGroups = weekGroups,
            completedPaymentPlans = planUiModels.filter { it.isMarkedAsPaid },
            todayTotalSuggestedContribution = activeListPlans
                .filter { !it.isCompleted && it.hasStartedCycle }
                .sumOf { it.todayPromptAmount },
            todayTotalContributed = planUiModels.sumOf { it.todayContributedAmount }
        )
    }

    private suspend fun tryExecutePaymentPlanContributions(
        rawMessage: String,
        dashboardData: LedgerDashboardData,
        nowMillis: Long
    ): CommandExecutionResult? {
        val specs = extractPaymentPlanContributions(rawMessage)
        if (specs.isEmpty()) return null

        val enrichedData = resolveDashboardDataWithPaymentPlans(dashboardData, nowMillis)
        val uiModels = enrichedData.paymentPlans
        val activeCycleModels = uiModels.filter { !it.isCompleted && !it.isMarkedAsPaid && it.todayPromptAmount > 0.0 }
        val activeIncompleteModels = uiModels.filter { !it.isCompleted && !it.isMarkedAsPaid }

        val savedSummaries = mutableListOf<String>()
        val badges = mutableListOf<String>()
        val notFoundTargets = mutableListOf<String>()

        for ((targetQuery, amount) in specs) {
            val matchedUi = findMatchingPaymentPlanForContribution(
                targetQuery = targetQuery,
                activeCycleModels = activeCycleModels,
                activeIncompleteModels = activeIncompleteModels,
                allModels = uiModels
            )
            if (matchedUi == null) {
                notFoundTargets.add(targetQuery)
                continue
            }

            val currentPaid = matchedUi.paidAmount
            val newTotalPaid = round((currentPaid + amount) * 100.0) / 100.0
            val res = repository.addPaymentContribution(
                plan = matchedUi.plan,
                amount = amount,
                dateMillis = nowMillis,
                note = "Aportación por WhatsApp",
                newTotalPaid = newTotalPaid
            )
            val planTitle = matchedUi.plan.displayLabel.ifBlank { matchedUi.plan.name }
            if (res.isSuccess) {
                savedSummaries.add(
                    "• *$planTitle*: +$${formatAmountCompact(amount)} _(Abonado: $${formatAmountCompact(newTotalPaid)} / $${formatAmountCompact(matchedUi.plan.totalAmount)})_"
                )
                badges.add("APORTACIÓN • $planTitle: +$${formatAmountCompact(amount)}")
            } else {
                notFoundTargets.add(targetQuery)
            }
        }

        if (savedSummaries.isEmpty()) {
            return CommandExecutionResult(
                replyText = "⚠️ No encontré una cuenta activa en Plan de Pagos que coincida con: *${notFoundTargets.joinToString(", ")}*.",
                isError = true
            )
        }

        val reply = buildString {
            if (savedSummaries.size == 1) {
                append("✅ *Listo, registré la aportación correctamente:*\n")
            } else {
                append("✅ *Listo, registré las ${savedSummaries.size} aportaciones correctamente:*\n")
            }
            append(savedSummaries.joinToString("\n"))
            if (notFoundTargets.isNotEmpty()) {
                append("\n⚠️ No se encontró plan activo para: ${notFoundTargets.joinToString(", ")}")
            }
        }

        return CommandExecutionResult(
            replyText = reply,
            actionBadges = badges
        )
    }

    private suspend fun executeTodayContributionsQuery(
        dashboardData: LedgerDashboardData,
        nowMillis: Long
    ): CommandExecutionResult {
        val enrichedData = resolveDashboardDataWithPaymentPlans(dashboardData, nowMillis)
        return buildTodayContributionsResult(enrichedData, nowMillis)
    }

    private suspend fun executeWeeklySummaryTicket(
        dashboardData: LedgerDashboardData,
        nowMillis: Long
    ): CommandExecutionResult {
        val enrichedData = resolveDashboardDataWithPaymentPlans(dashboardData, nowMillis)
        return buildWeeklySummaryTicketResult(enrichedData, nowMillis)
    }

    private suspend fun saveExpenseTransaction(
        amount: Double,
        category: String,
        concept: String,
        paymentStatus: PaymentStatus,
        dateMillis: Long,
        note: String,
        dashboardData: LedgerDashboardData? = null,
        quantity: Double? = null,
        unit: String? = null,
        unitPrice: Double? = null
    ): Result<String> {
        val (year, week) = LedgerTransaction.computeYearAndWeek(dateMillis)
        val matchedProduct = dashboardData?.let { findInvestmentProduct(concept, it.investmentProducts) }
        val inferredSmart = inferSmartExpenseCategory(concept, fallbackCategory = null)
        val resolvedCategory = matchedProduct?.category?.trim()?.takeIf { it.isNotBlank() }
            ?: category.trim().takeIf {
                it.isNotBlank() && !(inferredSmart == "Nómina" && it.equals("Inversión", ignoreCase = true))
            }
            ?: inferredSmart.takeIf { it == "Nómina" }
            ?: "Inversión"
        val isInvCat = resolvedCategory.equals("Inversión", ignoreCase = true) ||
            resolvedCategory.equals("Investment", ignoreCase = true)
        val prodName = matchedProduct?.name?.takeIf { it.isNotBlank() } ?: concept
        val effectiveUnit = unit?.takeIf { it.isNotBlank() }
            ?: matchedProduct?.unit?.takeIf { it.isNotBlank() }
            ?: ""
        val effectiveUnitPrice = unitPrice?.takeIf { it > 0.0 }
            ?: matchedProduct?.pricePerUnit?.takeIf { it > 0.0 }
            ?: 0.0
        val effectiveQty = quantity?.takeIf { it > 0.0 }
            ?: if (matchedProduct != null && !matchedProduct.isFreeSale && effectiveUnitPrice > 0.0) {
                round((amount / effectiveUnitPrice) * 100.0) / 100.0
            } else {
                0.0
            }

        val tx = LedgerTransaction(
            id = UUID.randomUUID().toString(),
            userId = currentUserId,
            type = TransactionType.EXPENSE.name,
            category = resolvedCategory,
            categoryType = if (isInvCat) CategoryType.INVESTMENT.name else CategoryType.CUSTOM.name,
            amount = amount,
            grossAmount = amount,
            productId = matchedProduct?.id.orEmpty(),
            productName = if (matchedProduct != null) prodName else "",
            productUnit = effectiveUnit,
            productQuantity = effectiveQty,
            productUnitPrice = effectiveUnitPrice,
            dateMillis = dateMillis,
            year = year,
            weekOfYear = week,
            paymentStatus = paymentStatus.name,
            reason = prodName,
            details = if (note.contains("WhatsApp", ignoreCase = true)) note else "$note [WhatsApp]".trim()
        )
        return repository.addTransactionWithSync(tx)
    }

    /**
     * Responds to an active conversational rule cycle (e.g., after the assistant asked "¿pagaste alguna de estas cosas?").
     * While this cycle is active, all other rules are paused so replies like "pague la manteca" or "pague el prensado"
     * do not trigger other rules.
     */
    private suspend fun processActiveRuleCycleAnswer(
        userAnswer: String,
        activeCycle: ActiveRuleCycle,
        dashboardData: LedgerDashboardData,
        config: WhatsAppConnectionConfig,
        nowMillis: Long
    ): CommandExecutionResult {
        val normAnswer = normalizePatternText(userAnswer).trim('?', '¿', '!', '¡', '.', ',')

        // 1. User wants to cancel the cycle
        if (Regex("""^(?:cancelar|cancela|cancelar\s+ciclo|olvidalo|olvida|salir|no\s+registrar|no\s+guardar|cancel)$""").matches(normAnswer)) {
            WhatsAppAssistantStorage.clearActiveRuleCycle(currentUserId, appContext)
            return CommandExecutionResult(
                replyText = "✅ *Ciclo cancelado.* No se registró ningún gasto en la aplicación.",
                actionBadges = listOf("CICLO DE REGLA • Cancelado")
            )
        }

        // 1B. Category Assignment Cycle (when a new investment/expense product had no assigned category)
        if (activeCycle.cycleMode == ActiveRuleCycle.MODE_ASSIGN_CATEGORY) {
            val cleanedCategoryRaw = userAnswer.trim().trim('.', ',', '!', '¡', '?', '¿')
                .replace(Regex("""^(?:en\s+|a\s+|la\s+|el\s+|categoria\s+|categoría\s+|es\s+de\s+|pertenece\s+a\s+)+""", RegexOption.IGNORE_CASE), "")
                .trim()
            val resolvedCategory = when (normalizePatternText(cleanedCategoryRaw)) {
                "inversion", "inversiones", "insumo", "insumos", "materia prima" -> "Inversión"
                "operacion", "operativo", "operativos" -> "Operación"
                "transporte", "envio", "taxi", "gasolina" -> "Transporte"
                "alimentos", "comida", "alimento" -> "Alimentos"
                "servicios", "servicio" -> "Servicios"
                "mantenimiento" -> "Mantenimiento"
                "nomina", "sueldo", "sueldos" -> "Nómina"
                else -> capitalizeWords(cleanedCategoryRaw.ifBlank { "Inversión" })
            }

            val createdLines = mutableListOf<String>()
            val badges = mutableListOf<String>()

            for (item in activeCycle.pendingItems) {
                val cleanProdName = capitalizeWords(item.concept)
                WhatsAppAssistantStorage.saveProductCategoryAssignment(
                    userId = currentUserId,
                    productName = cleanProdName,
                    category = resolvedCategory,
                    context = appContext
                )
                if (resolvedCategory.equals("Inversión", ignoreCase = true)) {
                    val unitToSave = item.unit?.ifBlank { "unidades" } ?: defaultUnitForProduct(normalizePatternText(cleanProdName))
                    val priceToSave = item.unitPrice?.takeIf { it > 0.0 } ?: item.calculatedAmount
                    if (findInvestmentProduct(cleanProdName, dashboardData.investmentProducts) == null) {
                        repository.addInvestmentProduct(cleanProdName, unitToSave, priceToSave)
                    }
                }
                saveExpenseTransaction(
                    amount = item.calculatedAmount,
                    category = resolvedCategory,
                    concept = cleanProdName,
                    paymentStatus = PaymentStatus.PENDING,
                    dateMillis = activeCycle.targetDateMillis,
                    note = item.note.ifBlank { "Registrado en $resolvedCategory (Pendiente)" },
                    dashboardData = dashboardData,
                    quantity = item.quantity,
                    unit = item.unit,
                    unitPrice = item.unitPrice
                )
                val detailPart = if (item.quantity != null && item.unitPrice != null) {
                    "${formatQuantity(item.quantity)} ${item.unit ?: ""} a $${formatAmount(item.unitPrice)} = "
                } else ""
                createdLines.add("• *$cleanProdName* ($resolvedCategory): $detailPart*$${formatAmount(item.calculatedAmount)}* (*Pendiente*)")
                badges.add("GASTO (Pendiente) • $cleanProdName: $${formatAmount(item.calculatedAmount)} [$resolvedCategory]")
            }

            WhatsAppAssistantStorage.clearActiveRuleCycle(currentUserId, appContext)
            val dateLabel = formatPosConfirmationDate(activeCycle.targetDateMillis)
            val reply = buildString {
                append("✅ *Categoría asignada ($resolvedCategory) y gasto registrado (Pendiente)*\n")
                append("Fecha: $dateLabel\n")
                createdLines.forEach { append("$it\n") }
            }.trim()

            return CommandExecutionResult(
                replyText = reply,
                actionBadges = badges
            )
        }

        // 2. Determine payment statuses for each pending item
        val isAllPaid = Regex("""\b(?:todos|todo|todas|si\s+todos|si\s+todo|si\s+todas|ya\s+los\s+pague|ya\s+pague\s+todo|ya\s+se\s+pago\s+todo|todo\s+pagado|todos\s+pagados|estan\s+pagados|quedaron\s+pagados)\b""").containsMatchIn(normAnswer)
        val isNonePaid = (Regex("""\b(?:ninguno|ninguna|ningunos|nada|no|no\s+ninguno|estan\s+pendientes|quedaron\s+pendientes|todos\s+pendientes|aun\s+no|todavia\s+no)\b""").containsMatchIn(normAnswer) &&
            !Regex("""\b(?:pague|pagamos|liquide|solamente|solo|menos|excepto)\b""").containsMatchIn(normAnswer))

        val itemsWithStatus = activeCycle.pendingItems.map { item ->
            val normConcept = normalizePatternText(item.concept)
            val status = when {
                isAllPaid -> PaymentStatus.PAID
                isNonePaid -> PaymentStatus.PENDING
                else -> {
                    // Check if user stated they paid this concept:
                    // e.g. "pague el prensado", "pague la manteca", "el prensado", "prensado y leche"
                    val conceptMentioned = normAnswer.contains(normConcept) ||
                        normConcept.split(" ").any { it.length >= 4 && normAnswer.contains(it) }

                    if (conceptMentioned) {
                        val isExplicitlyNotPaid = normAnswer.contains("no pague $normConcept") ||
                            normAnswer.contains("no $normConcept") ||
                            normAnswer.contains("$normConcept pendiente") ||
                            normAnswer.contains("$normConcept no")
                        if (isExplicitlyNotPaid) PaymentStatus.PENDING else PaymentStatus.PAID
                    } else {
                        PaymentStatus.PENDING
                    }
                }
            }
            Pair(item, status)
        }

        // 3. Persist transactions to database
        val createdLines = mutableListOf<String>()
        var totalAmount = 0.0
        var totalPaid = 0.0
        var totalPending = 0.0

        for ((item, status) in itemsWithStatus) {
            saveExpenseTransaction(
                amount = item.calculatedAmount,
                category = item.defaultCategory.ifBlank { "Inversión" },
                concept = capitalizeWords(item.concept),
                paymentStatus = status,
                dateMillis = activeCycle.targetDateMillis,
                note = item.note.ifBlank { "Registrado por regla interactiva" },
                dashboardData = dashboardData,
                quantity = item.quantity,
                unit = item.unit,
                unitPrice = item.unitPrice
            )

            totalAmount += item.calculatedAmount
            if (status == PaymentStatus.PAID) totalPaid += item.calculatedAmount else totalPending += item.calculatedAmount

            val statusLabel = if (status == PaymentStatus.PAID) "*Pagado*" else "*Pendiente*"
            val detailPart = if (item.quantity != null && item.unitPrice != null) {
                "${formatQuantity(item.quantity)} ${item.unit ?: ""} a $${formatAmount(item.unitPrice)} = "
            } else ""

            createdLines.add("• *${capitalizeWords(item.concept)}*: $detailPart*$${formatAmount(item.calculatedAmount)}* ($statusLabel)")
        }

        // 4. Clear active cycle so normal operations resume
        WhatsAppAssistantStorage.clearActiveRuleCycle(currentUserId, appContext)

        // 5. Response formatting
        val dateLabel = formatReadableDateWithRelativeSpanish(activeCycle.targetDateMillis, nowMillis)
        val reply = buildString {
            append("✅ *Registros guardados correctamente* (Fecha: $dateLabel):\n")
            createdLines.forEach { line ->
                append("$line\n")
            }
            append("\n*Total registrado:* $${formatAmount(totalAmount)}")
            if (totalPaid > 0.0 && totalPending > 0.0) {
                append(" ($${formatAmount(totalPaid)} pagado • $${formatAmount(totalPending)} pendiente)")
            } else if (totalPaid > 0.0) {
                append(" (100% Pagado)")
            } else {
                append(" (Pendiente)")
            }
        }.trim()

        return CommandExecutionResult(
            replyText = reply,
            actionBadges = listOf("REGLA INTERACTIVA • ${createdLines.size} registros guardados")
        )
    }

    /**
     * Executes a matched user-defined `CustomAssistantPrompt`, which can be either:
     * 1) An **Advanced Function Instruction** written in natural language (e.g.,
     *    "duna el total de los gastos fe gasolina de esta semana y muestra el detalle" /
     *    "Suma el total de los gastos de gasolina de esta semana y muestra el detalle"), OR
     * 2) A **Response Template** using `{{...}}` dynamic tokens or literal example values.
     */
    private suspend fun executeMatchedCustomPromptOrFunction(
        prompt: CustomAssistantPrompt,
        rawMessage: String,
        matchedEntity: String?,
        dashboardData: LedgerDashboardData,
        config: WhatsAppConnectionConfig,
        nowMillis: Long
    ): CommandExecutionResult {
        val template = prompt.expectedResponseTemplate.trim()
        val normMessage = normalizePatternText(rawMessage)
        val normTrigger = normalizePatternText(prompt.triggerExample)
        val normInstruction = normalizeTyposInInstruction(normalizePatternText(template))

        // Check if this rule initiates a conversational expense cycle (e.g. asking "¿pagaste alguna de estas cosas?")
        val isConversationalCycle = prompt.actionType == CustomAssistantPrompt.ACTION_CONVERSATIONAL_EXPENSE_CYCLE ||
            template.contains("¿pagaste", ignoreCase = true) ||
            template.contains("pagaste alguna", ignoreCase = true) ||
            template.contains("pagaste algo", ignoreCase = true) ||
            (template.trim().endsWith("?") && (normMessage.contains("leche") || normMessage.contains("manteca") || normMessage.contains("prensado") || normTrigger.contains("leche") || normTrigger.contains("prensado") || normTrigger.contains("fueron")))

        if (isConversationalCycle) {
            val targetDate = resolveRelativeDateMillis(normMessage, nowMillis)
            val parsedItems = parseExpenseItemsFromSentence(rawMessage, dashboardData, config)
                .takeIf { it.isNotEmpty() }
                ?: parseExpenseItemsFromSentence(prompt.triggerExample, dashboardData, config)

            if (parsedItems.isNotEmpty()) {
                val cycle = ActiveRuleCycle(
                    promptId = prompt.id,
                    originalUserMessage = rawMessage,
                    targetDateMillis = targetDate,
                    pendingItems = parsedItems,
                    questionAsked = template.ifBlank { "¿Pagaste alguna de estas cosas?" },
                    createdAtMillis = nowMillis
                )
                WhatsAppAssistantStorage.saveActiveRuleCycle(currentUserId, cycle, appContext)
                return CommandExecutionResult(
                    replyText = template.ifBlank { "¿Pagaste alguna de estas cosas?" },
                    actionBadges = listOf("CICLO DE REGLA ACTIVO • Esperando confirmación de pago")
                )
            }
        }

        // 0. If this rule was created with a specific database actionType (e.g., via AI Studio or Gemini AI Chat),
        //    execute the corresponding database record creation/update and reply with the custom confirmation!
        val extractedNum = Regex("""\d+(?:\.\d+)?""").find(rawMessage)?.value?.toDoubleOrNull()
            ?: Regex("""\d+(?:\.\d+)?""").find(prompt.triggerExample)?.value?.toDoubleOrNull()
            ?: 0.0
        val resolvedConcept = when {
            !matchedEntity.isNullOrBlank() -> translateCommonEnglishConcept(matchedEntity, prompt.defaultConcept)
            prompt.defaultConcept.isNotBlank() -> prompt.defaultConcept
            else -> extractPrimaryConceptFromVariation(rawMessage).ifBlank { prompt.triggerExample }
        }
        val resolvedDateMillis = resolveRelativeDateMillis(normMessage, nowMillis)
        val resolvedStatus = when {
            hasExplicitPaidConfirmation(normMessage) -> PaymentStatus.PAID
            Regex("""\b(pending|pendiente|pendientes|debo|fiado|unpaid)\b""").containsMatchIn(normMessage) -> PaymentStatus.PENDING
            prompt.defaultPaymentStatus.equals("PAID", ignoreCase = true) -> PaymentStatus.PAID
            else -> PaymentStatus.PENDING
        }

        when (prompt.actionType) {
            CustomAssistantPrompt.ACTION_CREATE_EXPENSE -> {
                val multiItems = parseExpenseItemsFromSentence(rawMessage, dashboardData, config)
                if (multiItems.size > 1) {
                    val batchReplies = mutableListOf<String>()
                    val badges = mutableListOf<String>()
                    for ((idx, item) in multiItems.withIndex()) {
                        val catalogCat = findInvestmentProduct(item.concept, dashboardData.investmentProducts)
                            ?.category?.trim()?.takeIf { it.isNotBlank() }
                        val resolvedCat = catalogCat
                            ?: item.defaultCategory.takeIf { it.isNotBlank() }
                            ?: prompt.defaultCategory.ifBlank { "Inversión" }
                        saveExpenseTransaction(
                            amount = item.calculatedAmount,
                            category = resolvedCat,
                            concept = capitalizeWords(item.concept),
                            paymentStatus = resolvedStatus,
                            dateMillis = resolvedDateMillis,
                            note = item.note.ifBlank { "Registrado por regla: ${prompt.displayTitle()}" },
                            dashboardData = dashboardData,
                            quantity = item.quantity,
                            unit = item.unit,
                            unitPrice = item.unitPrice
                        )
                        val statusLabel = if (resolvedStatus == PaymentStatus.PAID) "Pagado" else "Pendiente"
                        val detailPart = if (item.quantity != null && item.unitPrice != null) {
                            "${formatQuantity(item.quantity)} ${item.unit ?: ""} a $${formatAmount(item.unitPrice)} = "
                        } else ""
                        batchReplies.add("${idx + 1}. *${capitalizeWords(item.concept)}* ($resolvedCat): $detailPart*$${formatAmount(item.calculatedAmount)}* ($statusLabel)")
                        badges.add("GASTO • ${capitalizeWords(item.concept)} ($resolvedCat) $${formatAmount(item.calculatedAmount)}")
                    }
                    val dateLabel = formatReadableDateWithRelativeSpanish(resolvedDateMillis, nowMillis)
                    val reply = buildString {
                        append("✅ *Se registraron ${multiItems.size} gastos* (Fecha: $dateLabel):\n")
                        batchReplies.forEach { append("• $it\n") }
                        append("\nEstatus: *${if (resolvedStatus == PaymentStatus.PAID) "Pagado" else "Pendiente"}*")
                    }.trim()
                    return CommandExecutionResult(
                        replyText = reply,
                        actionBadges = badges
                    )
                }

                val singleParsed = multiItems.firstOrNull()
                val effectiveAmount = singleParsed?.calculatedAmount?.takeIf { it > 0.0 } ?: extractedNum
                val effectiveConcept = singleParsed?.concept?.takeIf { it.isNotBlank() }?.let {
                    translateCommonEnglishConcept(it, prompt.defaultConcept)
                } ?: resolvedConcept

                if (effectiveAmount > 0.0) {
                    val baseResult = if (singleParsed?.quantity != null && singleParsed.quantity > 0.0) {
                        executeQuantityProductExpense(
                            rawProductName = effectiveConcept,
                            quantity = singleParsed.quantity,
                            paymentStatus = resolvedStatus,
                            dateMillis = resolvedDateMillis,
                            dashboardData = dashboardData,
                            config = config,
                            unitOverride = singleParsed.unit
                        )
                    } else {
                        executeExplicitAmountExpense(
                            conceptQuery = effectiveConcept,
                            explicitAmount = effectiveAmount,
                            paymentStatus = resolvedStatus,
                            dateMillis = resolvedDateMillis,
                            dashboardData = dashboardData
                        )
                    }
                    if (prompt.id == "default_expense_investments") {
                        return baseResult
                    }
                    if (!baseResult.isError && template.isNotBlank()) {
                        val unitPriceVal = singleParsed?.unitPrice ?: effectiveAmount
                        val qtyLabel = if (singleParsed?.quantity != null && singleParsed.unit != null) {
                            "${formatQuantity(singleParsed.quantity)} ${singleParsed.unit}"
                        } else {
                            "$${formatAmount(effectiveAmount)}"
                        }
                        val catalogProduct = findInvestmentProduct(effectiveConcept, dashboardData.investmentProducts)
                        val resolvedCategoryForReply = catalogProduct?.category?.trim()?.takeIf { it.isNotBlank() }
                            ?: singleParsed?.defaultCategory?.takeIf { it.isNotBlank() }
                            ?: prompt.defaultCategory.ifBlank { "Operación" }
                        val customReply = formatCustomConfirmationReply(
                            template = template,
                            triggerExample = prompt.triggerExample,
                            concept = catalogProduct?.name?.takeIf { it.isNotBlank() } ?: capitalizeWords(effectiveConcept),
                            amount = effectiveAmount,
                            quantityLabel = qtyLabel,
                            unitPrice = unitPriceVal,
                            category = resolvedCategoryForReply,
                            status = resolvedStatus,
                            dateMillis = resolvedDateMillis,
                            dashboardData = dashboardData,
                            nowMillis = nowMillis
                        )
                        return baseResult.copy(replyText = customReply)
                    }
                    return baseResult
                }
            }
            CustomAssistantPrompt.ACTION_CREATE_INCOME -> {
                val atomic = splitIntoAtomicCommands(rawMessage)
                if (atomic.size > 1) {
                    return executeBatchCommands(
                        commands = atomic,
                        initialDashboardData = dashboardData,
                        config = config,
                        nowMillis = nowMillis
                    )
                }
                if (extractedNum > 0.0) {
                    val baseResult = executePosDispatch(
                        rawPosName = resolvedConcept,
                        piecesSent = extractedNum.toLong().coerceAtLeast(1L),
                        dateMillis = resolvedDateMillis,
                        dashboardData = dashboardData,
                        config = config
                    )
                    if (!baseResult.isError && template.isNotBlank()) {
                        val posObj = findPointOfSale(resolvedConcept, dashboardData.pointsOfSale)
                        val unitPrice = posObj?.sellingPrice ?: config.defaultPosSellingPrice
                        val totalAmount = extractedNum * unitPrice
                        val customReply = formatCustomConfirmationReply(
                            template = template,
                            triggerExample = prompt.triggerExample,
                            concept = canonicalPosDisplayName(resolvedConcept),
                            amount = totalAmount,
                            quantityLabel = "${extractedNum.toLong()} piezas",
                            unitPrice = unitPrice,
                            category = "Venta",
                            status = PaymentStatus.PENDING,
                            dateMillis = resolvedDateMillis,
                            dashboardData = dashboardData,
                            nowMillis = nowMillis
                        )
                        return baseResult.copy(replyText = customReply)
                    }
                    return baseResult
                }
            }
            CustomAssistantPrompt.ACTION_BATCH_POS_SALES_OK -> {
                return executeBatchPosSalesOk(
                    rawMessage = rawMessage,
                    customPrompt = prompt,
                    dashboardData = dashboardData,
                    config = config,
                    nowMillis = nowMillis
                )
            }
            CustomAssistantPrompt.ACTION_POS_SETTLEMENT -> {
                val settlementResult = tryDeterministicExecution(
                    rawMessage = rawMessage,
                    dashboardData = dashboardData,
                    config = config,
                    nowMillis = nowMillis
                )
                if (settlementResult != null) return settlementResult
            }
            CustomAssistantPrompt.ACTION_UPDATE_STATUS_PAID -> {
                val concepts = splitStatusUpdateConcepts(rawMessage)
                if (concepts.size > 1) {
                    val detResult = tryDeterministicExecution(
                        rawMessage = rawMessage,
                        dashboardData = dashboardData,
                        config = config,
                        nowMillis = nowMillis
                    )
                    if (detResult != null) return detResult
                }
                val targetConcept = concepts.firstOrNull()?.takeIf { it.isNotBlank() } ?: resolvedConcept
                val baseResult = executeStatusUpdateByDate(
                    conceptQuery = targetConcept,
                    newStatus = PaymentStatus.PAID,
                    targetDateMillis = resolvedDateMillis,
                    hasExplicitDateWord = hasExplicitDateReference(normMessage),
                    dashboardData = dashboardData
                )
                if (!baseResult.isError && template.isNotBlank()) {
                    val customReply = formatCustomConfirmationReply(
                        template = template,
                        triggerExample = prompt.triggerExample,
                        concept = capitalizeWords(targetConcept),
                        amount = extractedNum,
                        quantityLabel = "",
                        unitPrice = extractedNum,
                        category = prompt.defaultCategory.ifBlank { "Operación" },
                        status = PaymentStatus.PAID,
                        dateMillis = resolvedDateMillis,
                        dashboardData = dashboardData,
                        nowMillis = nowMillis
                    )
                    return baseResult.copy(replyText = customReply)
                }
                return baseResult
            }
            CustomAssistantPrompt.ACTION_UPDATE_DAY_RECORD_AMOUNT -> {
                val changeSpec = extractDayRecordChangeCommand(rawMessage)
                val targetConcept = changeSpec?.conceptQuery?.takeIf { it.isNotBlank() } ?: resolvedConcept
                val targetAmt = changeSpec?.newAmount?.takeIf { it > 0.0 } ?: extractedNum
                val statusOverride = changeSpec?.newPaymentStatus ?: if (
                    hasExplicitPaidConfirmation(normMessage) ||
                    prompt.defaultPaymentStatus.equals("PAID", ignoreCase = true)
                ) PaymentStatus.PAID else null

                if (targetAmt > 0.0) {
                    val baseResult = executeEditRecord(
                        conceptQuery = targetConcept,
                        numericValue = targetAmt,
                        isExplicitCurrency = changeSpec?.isExplicitCurrency ?: true,
                        targetDateMillis = resolvedDateMillis,
                        hasExplicitDateWord = hasExplicitDateReference(normMessage),
                        dashboardData = dashboardData,
                        newPaymentStatusOverride = statusOverride
                    )
                    if (!baseResult.isError && template.isNotBlank()) {
                        val customReply = formatCustomConfirmationReply(
                            template = template,
                            triggerExample = prompt.triggerExample,
                            concept = capitalizeWords(targetConcept),
                            amount = targetAmt,
                            quantityLabel = "$${formatAmount(targetAmt)}",
                            unitPrice = targetAmt,
                            category = prompt.defaultCategory.ifBlank { "Operación" },
                            status = statusOverride ?: resolvedStatus,
                            dateMillis = resolvedDateMillis,
                            dashboardData = dashboardData,
                            nowMillis = nowMillis
                        )
                        return baseResult.copy(replyText = customReply)
                    }
                    return baseResult
                }
            }
            CustomAssistantPrompt.ACTION_UPDATE_PRODUCT_PRICE -> {
                val priceSpec = extractProductPriceUpdate(rawMessage)
                val targetProd = priceSpec?.first?.takeIf { it.isNotBlank() } ?: resolvedConcept
                val targetPrice = priceSpec?.second?.takeIf { it > 0.0 } ?: extractedNum
                if (targetPrice > 0.0) {
                    val baseResult = executeProductPriceUpdate(
                        rawProductName = targetProd,
                        newPrice = targetPrice,
                        dashboardData = dashboardData,
                        config = config
                    )
                    if (!baseResult.isError && template.isNotBlank()) {
                        val customReply = formatCustomConfirmationReply(
                            template = template,
                            triggerExample = prompt.triggerExample,
                            concept = capitalizeWords(targetProd),
                            amount = targetPrice,
                            quantityLabel = "$${formatAmount(targetPrice)}",
                            unitPrice = targetPrice,
                            category = "Inversión",
                            status = PaymentStatus.PAID,
                            dateMillis = resolvedDateMillis,
                            dashboardData = dashboardData,
                            nowMillis = nowMillis
                        )
                        return baseResult.copy(replyText = customReply)
                    }
                    return baseResult
                }
            }
            CustomAssistantPrompt.ACTION_ADD_PLAN_CONTRIBUTION -> {
                val contribResult = tryExecutePaymentPlanContributions(
                    rawMessage = rawMessage,
                    dashboardData = dashboardData,
                    nowMillis = nowMillis
                ) ?: tryExecutePaymentPlanContributions(
                    rawMessage = if (prompt.defaultConcept.isNotBlank() && extractedNum > 0.0) {
                        "Aporte $${formatAmount(extractedNum)} a ${prompt.defaultConcept}"
                    } else {
                        prompt.triggerExample
                    },
                    dashboardData = dashboardData,
                    nowMillis = nowMillis
                )
                if (contribResult != null) {
                    val customBadge = "REGLA: ${prompt.displayTitle().take(28)}"
                    return contribResult.copy(
                        actionBadges = (listOf(customBadge) + contribResult.actionBadges).distinct()
                    )
                }
            }
            CustomAssistantPrompt.ACTION_CREATE_PAYMENT_PLAN -> {
                val planResult = tryHandlePaymentPlanCreationOrDraft(
                    rawMessage = rawMessage,
                    dashboardData = dashboardData,
                    nowMillis = nowMillis
                )
                if (planResult != null) return planResult
            }
            CustomAssistantPrompt.ACTION_EMPLOYEE_ATTENDANCE -> {
                val attendanceCmd = if (normMessage.contains("asistencia")) {
                    rawMessage
                } else if (prompt.defaultConcept.contains("falta", ignoreCase = true) ||
                    prompt.triggerExample.contains("falto", ignoreCase = true)
                ) {
                    val targetEmp = matchedEntity?.takeIf { it.isNotBlank() }
                        ?: prompt.defaultConcept.replace("Asistencia con falta", "", ignoreCase = true).trim()
                    if (targetEmp.isNotBlank()) "Asistencia de hoy: falto $targetEmp" else "Asistencia de hoy: completa"
                } else {
                    "Asistencia de hoy: completa"
                }
                val attResult = tryExecuteEmployeeAttendanceCommand(
                    rawMessage = attendanceCmd,
                    nowMillis = nowMillis
                )
                if (attResult != null) {
                    val customBadge = "REGLA: ${prompt.displayTitle().take(28)}"
                    return attResult.copy(
                        actionBadges = (listOf(customBadge) + attResult.actionBadges).distinct()
                    )
                }
            }
        }

        // Check if the user wrote a natural-language function instruction (e.g. "suma el total de los gastos de gasolina de esta semana y muestra el detalle")
        if (isDynamicFunctionInstruction(normInstruction, template)) {
            // A) Check if the instruction is a mutation command (e.g. update price, update record, mark paid)
            extractProductPriceUpdate(template)?.let { (prod, price) ->
                val targetProd = matchedEntity?.takeIf { it.isNotBlank() } ?: prod
                return executeProductPriceUpdate(targetProd, price, dashboardData, config)
            }
            extractDayRecordChangeCommand(template)?.let { changeSpec ->
                val targetConcept = matchedEntity?.takeIf { it.isNotBlank() } ?: changeSpec.conceptQuery
                return executeEditRecord(
                    conceptQuery = targetConcept,
                    numericValue = changeSpec.newAmount,
                    isExplicitCurrency = changeSpec.isExplicitCurrency,
                    targetDateMillis = resolveRelativeDateMillis(normMessage, nowMillis),
                    hasExplicitDateWord = hasExplicitDateReference(normMessage),
                    dashboardData = dashboardData,
                    newPaymentStatusOverride = changeSpec.newPaymentStatus
                )
            }

            // B) Check if it's an unpaid payments instruction
            if (normInstruction.contains("sin pagar") || normInstruction.contains("pendientes de hoy") ||
                (normInstruction.contains("pendientes") && !normInstruction.contains("gastos de "))
            ) {
                return executeUnpaidPaymentsQuery(
                    targetDateMillis = resolveRelativeDateMillis(normMessage, nowMillis),
                    hasExplicitDateWord = hasExplicitDateReference(normMessage),
                    customPrompt = null,
                    dashboardData = dashboardData,
                    nowMillis = nowMillis
                )
            }

            // C) Check if it's a last-purchase query instruction
            if (normInstruction.contains("ultima vez") || normInstruction.contains("ultima compra")) {
                val target = matchedEntity
                    ?: extractLastPurchaseTarget(normMessage)
                    ?: extractConceptFromFunctionInstruction(normInstruction, normTrigger)
                    ?: ""
                if (target.isNotBlank()) {
                    return executeLastPurchaseQuery(
                        targetConcept = target,
                        customPrompt = null,
                        dashboardData = dashboardData,
                        nowMillis = nowMillis
                    )
                }
            }

            // D) Period & Concept Aggregation Instruction (e.g. "suma el total de los gastos de gasolina de esta semana y muestra el detalle")
            val querySpec = extractPeriodAggregationFromInstruction(
                normMessage = normMessage,
                normTrigger = normTrigger,
                normInstruction = normInstruction,
                matchedEntity = matchedEntity
            )
            return executePeriodAggregationQuery(
                querySpec = querySpec,
                instructionOverride = template,
                dashboardData = dashboardData,
                nowMillis = nowMillis
            )
        }

        // Otherwise, render as a template with {{...}} tokens or literal example replacement
        val rendered = renderPromptTemplate(
            template = template,
            triggerExample = prompt.triggerExample,
            queriedEntity = matchedEntity,
            dashboardData = dashboardData,
            nowMillis = nowMillis
        )
        return CommandExecutionResult(
            replyText = rendered,
            actionBadges = listOf("REGLA EJECUTADA • ${prompt.displayTitle().take(32)}")
        )
    }

    private fun formatCustomConfirmationReply(
        template: String,
        triggerExample: String,
        concept: String,
        amount: Double,
        quantityLabel: String,
        unitPrice: Double = amount,
        category: String,
        status: PaymentStatus,
        dateMillis: Long,
        dashboardData: LedgerDashboardData = LedgerDashboardData(),
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val statusLabel = if (status == PaymentStatus.PAID) "Pagado" else "Pendiente"
        val formattedAmt = "$${formatAmount(amount)}"
        val formattedUnitPrice = "$${formatAmount(unitPrice)}"
        val formattedDate = formatShortSpanishDate(dateMillis)
        var reply = template
            .replace("{{concepto}}", concept, ignoreCase = true)
            .replace("{{item}}", concept, ignoreCase = true)
            .replace("{{producto}}", concept, ignoreCase = true)
            .replace("{{punto_venta}}", concept, ignoreCase = true)
            .replace("{{monto}}", formattedAmt, ignoreCase = true)
            .replace("{{amount}}", formattedAmt, ignoreCase = true)
            .replace("{{ultimo_monto}}", formattedAmt, ignoreCase = true)
            .replace("{{precio_unitario}}", formattedUnitPrice, ignoreCase = true)
            .replace("{{unit_price}}", formattedUnitPrice, ignoreCase = true)
            .replace("{{cantidad}}", quantityLabel.ifBlank { formattedAmt }, ignoreCase = true)
            .replace("{{quantity}}", quantityLabel.ifBlank { formattedAmt }, ignoreCase = true)
            .replace("{{ultima_cantidad}}", quantityLabel.ifBlank { formattedAmt }, ignoreCase = true)
            .replace("{{categoria}}", category, ignoreCase = true)
            .replace("{{category}}", category, ignoreCase = true)
            .replace("{{estatus}}", statusLabel, ignoreCase = true)
            .replace("{{status}}", statusLabel, ignoreCase = true)
            .replace("{{ultimo_estatus}}", statusLabel, ignoreCase = true)
            .replace("{{fecha}}", formattedDate, ignoreCase = true)
            .replace("{{date}}", formattedDate, ignoreCase = true)

        // Also render any global dynamic parameters ({{total_sales_today}}, {{total_expenses_today}}, etc.)
        if (reply.contains("{{")) {
            reply = renderPromptTemplate(
                template = reply,
                triggerExample = triggerExample,
                queriedEntity = concept,
                dashboardData = dashboardData,
                nowMillis = nowMillis
            )
        }

        // If the template had a literal number from the triggerExample (e.g., "300" or "$300"), replace it with the current amount
        val triggerNumber = Regex("""\d+(?:\.\d+)?""").find(triggerExample)?.value
        if (!triggerNumber.isNullOrBlank() && amount > 0.0 && !template.contains("{{monto}}", ignoreCase = true) && !template.contains("{{amount}}", ignoreCase = true)) {
            reply = reply.replace("$$triggerNumber", formattedAmt)
                .replace(Regex("""\b${Regex.escape(triggerNumber)}\b"""), formatAmount(amount))
        }
        return reply
    }

    private fun executeUnpaidPaymentsQuery(
        targetDateMillis: Long,
        hasExplicitDateWord: Boolean,
        customPrompt: CustomAssistantPrompt?,
        dashboardData: LedgerDashboardData,
        nowMillis: Long
    ): CommandExecutionResult {
        val pendingOnDate = dashboardData.expenseTransactions.filter { tx ->
            tx.paymentStatus == PaymentStatus.PENDING.name &&
                PaymentPlan.isSameCalendarDay(tx.dateMillis, targetDateMillis)
        }
        val allPending = dashboardData.expenseTransactions.filter { tx ->
            tx.paymentStatus == PaymentStatus.PENDING.name
        }

        val targetList = if (hasExplicitDateWord) {
            pendingOnDate
        } else {
            pendingOnDate.ifEmpty { allPending }
        }

        val dateLabel = if (PaymentPlan.isSameCalendarDay(targetDateMillis, nowMillis)) {
            "hoy (${formatShortSpanishDate(targetDateMillis)})"
        } else {
            formatShortSpanishDate(targetDateMillis)
        }

        if (targetList.isEmpty()) {
            return CommandExecutionResult(
                replyText = "✅ *No tienes ningún pago ni gasto pendiente de pagar de $dateLabel.*",
                actionBadges = listOf("SIN PENDIENTES • ${dateLabel.replaceFirstChar { it.uppercase() }}")
            )
        }

        if (customPrompt != null &&
            (customPrompt.expectedResponseTemplate.contains("{{lista_pendientes") ||
                customPrompt.expectedResponseTemplate.contains("{{total_pendiente"))
        ) {
            val rendered = renderPromptTemplate(
                template = customPrompt.expectedResponseTemplate,
                triggerExample = customPrompt.triggerExample,
                queriedEntity = null,
                dashboardData = dashboardData,
                nowMillis = targetDateMillis
            )
            return CommandExecutionResult(
                replyText = rendered,
                actionBadges = listOf(
                    "PENDIENTES (${targetList.size}) • Total: $${formatAmount(targetList.sumOf { it.amount })}"
                )
            )
        }

        val totalUnpaid = targetList.sumOf { it.amount }
        val listLines = targetList.mapIndexed { idx, tx ->
            val title = tx.productName.ifBlank { tx.reason.ifBlank { tx.category } }
            val qtySuffix = if (tx.productQuantity > 0.0) {
                val roundedQty = com.example.ui.components.roundQuantity2Decimals(tx.productQuantity)
                val qtyStr = com.example.ui.components.formatQuantityMax2Decimals(roundedQty)
                val unitEs = translateUnitToSpanish(tx.productUnit, roundedQty)
                " ($qtyStr $unitEs)"
            } else ""
            "${idx + 1}. *$title*$qtySuffix — *$${formatAmount(tx.amount)}*"
        }.joinToString("\n")

        return CommandExecutionResult(
            replyText = "📋 *Pagos y gastos sin pagar de $dateLabel (${targetList.size}):*\n" +
                "$listLines\n\n" +
                "• *Total sin pagar: $${formatAmount(totalUnpaid)}*\n" +
                "_(Para marcarlos como pagados envía por ejemplo: \"pague ${targetList.first().productName.ifBlank { targetList.first().reason }.lowercase()} de hoy\")_",
            actionBadges = listOf(
                "PENDIENTES (${targetList.size}) • Total: $${formatAmount(totalUnpaid)}"
            )
        )
    }

    private fun executeLastPurchaseQuery(
        targetConcept: String,
        customPrompt: CustomAssistantPrompt?,
        dashboardData: LedgerDashboardData,
        nowMillis: Long
    ): CommandExecutionResult {
        val normConcept = normalizePatternText(targetConcept)
        val matchingTx = dashboardData.allTransactions
            .filter { tx -> matchesTransactionConcept(tx, normConcept) }
            .maxByOrNull { it.dateMillis }

        val cleanDisplayConcept = matchingTx?.productName?.ifBlank { null }
            ?: matchingTx?.reason?.ifBlank { null }
            ?: targetConcept.trim()

        if (matchingTx == null) {
            return CommandExecutionResult(
                replyText = "🔎 No encontré compras o registros previos de *\"$cleanDisplayConcept\"* en tu historial.",
                actionBadges = listOf("CONSULTA • Sin registros de $cleanDisplayConcept")
            )
        }

        val formattedDate = formatShortSpanishDate(matchingTx.dateMillis)
        val formattedQty = formatTransactionQuantityDescription(matchingTx)
        val formattedAmt = "$${formatAmount(matchingTx.amount)}"

        val replyText = if (customPrompt != null && !isDynamicFunctionInstruction(normalizeTyposInInstruction(normalizePatternText(customPrompt.expectedResponseTemplate)), customPrompt.expectedResponseTemplate)) {
            renderPromptTemplate(
                template = customPrompt.expectedResponseTemplate,
                triggerExample = customPrompt.triggerExample,
                queriedEntity = cleanDisplayConcept.lowercase(Locale.getDefault()),
                dashboardData = dashboardData,
                nowMillis = nowMillis,
                matchedTransactionOverride = matchingTx
            )
        } else {
            "La última vez que compraste ${cleanDisplayConcept.lowercase(Locale.getDefault())} fue el $formattedDate y compraste $formattedQty ($formattedAmt)."
        }

        return CommandExecutionResult(
            replyText = replyText,
            actionBadges = listOf(
                "ÚLTIMA COMPRA • $cleanDisplayConcept: $formattedDate ($formattedQty)"
            )
        )
    }

    /**
     * Executes dynamic period aggregation functions like:
     * - Command: "cuanto gaste en gasolina esta semana"
     * - Function Instruction: "duna el total de los gastos fe gasolina de esta semana y muestra el detalle"
     * Also supports any other concept ("manteca", "prensado", "taxi", "colonia", "jaco", "jacobo"),
     * any period ("hoy", "ayer", "esta semana", "semana pasada", "este mes", "mes pasado", "todo"),
     * and Expenses, Sales/Incomes, or Net Balance.
     */
    private fun executePeriodAggregationQuery(
        querySpec: PeriodAggregationSpec,
        instructionOverride: String?,
        dashboardData: LedgerDashboardData,
        nowMillis: Long
    ): CommandExecutionResult {
        val filteredByPeriod = filterTransactionsByPeriod(
            transactions = dashboardData.allTransactions,
            period = querySpec.period,
            nowMillis = nowMillis
        )

        val periodLabel = formatPeriodDisplayLabel(querySpec.period, nowMillis)

        // Handle Net Balance / Profit ("ganancia", "balance", "ventas menos gastos")
        if (querySpec.recordKind == RecordKindFilter.NET_BALANCE) {
            val incomes = filteredByPeriod.filter { it.type == TransactionType.INCOME.name }
            val expenses = filteredByPeriod.filter { it.type == TransactionType.EXPENSE.name }
            val totalIncomes = incomes.sumOf { it.amount }
            val totalExpenses = expenses.sumOf { it.amount }
            val netBalance = totalIncomes - totalExpenses
            return CommandExecutionResult(
                replyText = buildString {
                    append("📊 *Balance de $periodLabel*\n")
                    append("• Total de ingresos/ventas (${incomes.size}): *$${formatAmount(totalIncomes)}*\n")
                    append("• Total de gastos (${expenses.size}): *$${formatAmount(totalExpenses)}*\n")
                    append("• *Balance neto: $${formatAmount(netBalance)}*")
                },
                actionBadges = listOf(
                    "BALANCE ${periodLabel.uppercase()} • Neto: $${formatAmount(netBalance)}"
                )
            )
        }

        val byType = when (querySpec.recordKind) {
            RecordKindFilter.EXPENSE -> filteredByPeriod.filter { it.type == TransactionType.EXPENSE.name }
            RecordKindFilter.INCOME -> filteredByPeriod.filter { it.type == TransactionType.INCOME.name }
            RecordKindFilter.ALL -> filteredByPeriod
            RecordKindFilter.NET_BALANCE -> filteredByPeriod
        }

        val normConcept = normalizePatternText(querySpec.targetConcept.orEmpty())
        val matchingTxs = if (normConcept.isNotBlank()) {
            byType.filter { tx -> matchesTransactionConcept(tx, normConcept) }
        } else {
            byType
        }.sortedBy { it.dateMillis }

        val displayConcept = if (normConcept.isNotBlank()) {
            matchingTxs.firstOrNull()?.let { tx ->
                tx.productName.ifBlank { tx.posName.ifBlank { tx.reason.ifBlank { tx.category } } }
            } ?: capitalizeWords(querySpec.targetConcept.orEmpty())
        } else {
            if (querySpec.recordKind == RecordKindFilter.INCOME) "Ventas" else "Gastos"
        }

        val kindNoun = if (querySpec.recordKind == RecordKindFilter.INCOME) "ventas" else "gastos"

        if (matchingTxs.isEmpty()) {
            val targetPhrase = if (normConcept.isNotBlank()) "de *$displayConcept*" else "de *$kindNoun*"
            return CommandExecutionResult(
                replyText = "📊 No encontré registros $targetPhrase en *$periodLabel*.\n" +
                    "• *Total: \$0.00*",
                actionBadges = listOf(
                    "SIN REGISTROS • $displayConcept ($periodLabel): $0.00"
                )
            )
        }

        val totalAmount = matchingTxs.sumOf { it.amount }
        val totalPaid = matchingTxs.filter { it.paymentStatus == PaymentStatus.PAID.name }.sumOf { it.amount }
        val totalPending = matchingTxs.filter { it.paymentStatus == PaymentStatus.PENDING.name }.sumOf { it.amount }
        val totalPieces = matchingTxs.sumOf { it.gorditasSold }
        val totalQty = matchingTxs.sumOf { it.productQuantity }

        val detailLines = matchingTxs.mapIndexed { idx, tx ->
            val dayStr = formatDayAndShortDate(tx.dateMillis)
            val itemTitle = tx.productName.ifBlank { tx.posName.ifBlank { tx.reason.ifBlank { tx.category } } }
            val extraInfo = when {
                tx.productQuantity > 0.0 -> " (${formatTransactionQuantityDescription(tx)})"
                tx.gorditasSold > 0L -> " (${tx.gorditasSold} pzas)"
                else -> ""
            }
            val statusStr = if (tx.paymentStatus == PaymentStatus.PENDING.name) "Pendiente" else "Pagado"
            "${idx + 1}. *$dayStr* — $itemTitle$extraInfo: *$${formatAmount(tx.amount)}* _($statusStr)_"
        }.joinToString("\n")

        val reply = buildString {
            if (normConcept.isNotBlank()) {
                append("📊 *Total de $kindNoun de $displayConcept ($periodLabel): $${formatAmount(totalAmount)}*\n")
            } else {
                append("📊 *Total de $kindNoun ($periodLabel): $${formatAmount(totalAmount)}*\n")
            }
            append("• Registros encontrados: *${matchingTxs.size}*\n")
            if (querySpec.recordKind == RecordKindFilter.INCOME && totalPieces > 0L) {
                append("• Total piezas: *$totalPieces piezas*\n")
            } else if (totalQty > 0.0 && normConcept.isNotBlank()) {
                val unitEs = translateUnitToSpanish(matchingTxs.first().productUnit.ifBlank { "unidades" }, totalQty)
                val qtyStr = if (totalQty % 1.0 == 0.0) totalQty.toLong().toString() else (round(totalQty * 100.0) / 100.0).toString()
                append("• Cantidad acumulada: *$qtyStr $unitEs*\n")
            }
            if (totalPending > 0.0 && totalPaid > 0.0) {
                append("• Pagado: *$${formatAmount(totalPaid)}*  |  Pendiente: *$${formatAmount(totalPending)}*\n")
            }
            if (querySpec.includeDetail) {
                append("\n📋 *Detalle de movimientos:*\n")
                append(detailLines)
            }
        }.trim()

        return CommandExecutionResult(
            replyText = reply,
            actionBadges = listOf(
                "TOTAL ${displayConcept.uppercase()} (${matchingTxs.size}) • $${formatAmount(totalAmount)}"
            )
        )
    }

    // =========================================================================
    // MULTI-COMMAND BATCH PROCESSOR (2, 3, 5, 6, 7+ records in a single line)
    // =========================================================================

    private suspend fun executeBatchCommands(
        commands: List<String>,
        initialDashboardData: LedgerDashboardData,
        config: WhatsAppConnectionConfig,
        nowMillis: Long
    ): CommandExecutionResult {
        var workingData = initialDashboardData
        val successfulReplies = mutableListOf<String>()
        val errorReplies = mutableListOf<String>()
        val allBadges = mutableListOf<String>()

        for ((index, cmd) in commands.withIndex()) {
            val singleResult = tryDeterministicExecution(
                rawMessage = cmd,
                dashboardData = workingData,
                config = config,
                nowMillis = nowMillis,
                onDashboardDataMutated = { updatedData ->
                    workingData = updatedData
                }
            ) ?: tryAiStructuredExecution(
                rawMessage = cmd,
                customPrompts = emptyList(),
                dashboardData = workingData,
                config = config,
                nowMillis = nowMillis
            )

            if (!singleResult.isError) {
                val compactLine = singleResult.actionBadges.firstOrNull()
                    ?: singleResult.replyText.lines().firstOrNull().orEmpty()
                successfulReplies.add("${index + 1}. $compactLine")
                allBadges.addAll(singleResult.actionBadges)
            } else {
                errorReplies.add("${index + 1}. ⚠️ \"$cmd\": ${singleResult.replyText.lines().firstOrNull().orEmpty()}")
            }
        }

        val totalSucceeded = successfulReplies.size
        val summaryReply = buildString {
            if (totalSucceeded > 0) {
                append("✅ *Se procesaron $totalSucceeded movimientos:*\n")
                successfulReplies.forEach { line ->
                    append("• $line\n")
                }
            }
            if (errorReplies.isNotEmpty()) {
                if (isNotEmpty()) append("\n")
                append("⚠️ *Observaciones (${errorReplies.size}):*\n")
                errorReplies.forEach { line ->
                    append("• $line\n")
                }
            }
        }.trim()

        return CommandExecutionResult(
            replyText = summaryReply,
            actionBadges = allBadges,
            isError = totalSucceeded == 0
        )
    }

    // =========================================================================
    // SINGLE ATOMIC COMMAND DETERMINISTIC PARSER
    // =========================================================================

    private suspend fun tryDeterministicExecution(
        rawMessage: String,
        dashboardData: LedgerDashboardData,
        config: WhatsAppConnectionConfig,
        nowMillis: Long,
        onDashboardDataMutated: ((LedgerDashboardData) -> Unit)? = null
    ): CommandExecutionResult? {
        val norm = normalizePatternText(rawMessage)
        val targetDateMillis = resolveRelativeDateMillis(norm, nowMillis)

        // --- PATTERN 0A: Update Product Price in Database ("El prensado ahora cuesta $280", "la manteca ahora cuesta $48", "el precio del queso es $115") ---
        extractProductPriceUpdate(rawMessage)?.let { (rawProductName, newPrice) ->
            return executeProductPriceUpdate(
                rawProductName = rawProductName,
                newPrice = newPrice,
                dashboardData = dashboardData,
                config = config,
                onDashboardDataMutated = onDashboardDataMutated
            )
        }

        // --- PATTERN 0B: Update Record of the Day Amount + Optional Status ("el prensado cambio a $200", "el prensado cambio a $200 y ya lo pague") ---
        extractDayRecordChangeCommand(rawMessage)?.let { changeSpec ->
            return executeEditRecord(
                conceptQuery = changeSpec.conceptQuery,
                numericValue = changeSpec.newAmount,
                isExplicitCurrency = changeSpec.isExplicitCurrency,
                targetDateMillis = targetDateMillis,
                hasExplicitDateWord = hasExplicitDateReference(norm),
                dashboardData = dashboardData,
                newPaymentStatusOverride = changeSpec.newPaymentStatus
            )
        }

        // --- PATTERN A: Point of Sale Settlement ("En la colonia se vendio todo, se fue en taxi", "Jaco vendio todo", "A Jaco le quedaron 4", "en la colonia quedaron 15 y pago 25 de taxi") ---
        extractPosSettlementSpec(rawMessage, dashboardData)?.let { spec ->
            return executePosSettlement(
                rawPosQuery = spec.rawPosName,
                leftoverPieces = spec.leftoverPieces,
                expenseAmount = spec.expenseAmount,
                rawExpenseReason = spec.expenseReason,
                targetDateMillis = parseDateFromMessage(rawMessage, nowMillis),
                dashboardData = dashboardData,
                config = config
            )
        }

        // --- PATTERN B: Status Change (Single, Multi-Item, or All Investments of Day: "pague la leche", "marca como pagado el prensado", "pague toda la inversion de hoy") ---
        extractMarkPaidCommandSpec(rawMessage)?.let { paidSpec ->
            val resolvedDate = parseDateFromMessage(rawMessage, nowMillis)
            return if (paidSpec.isAllInvestmentsOfDay) {
                executeMarkAllInvestmentsPaidForDate(
                    targetDateMillis = resolvedDate,
                    dashboardData = dashboardData
                )
            } else {
                executeStatusUpdateByDate(
                    conceptQuery = paidSpec.conceptQuery,
                    newStatus = PaymentStatus.PAID,
                    targetDateMillis = resolvedDate,
                    hasExplicitDateWord = hasExplicitDateReference(norm),
                    dashboardData = dashboardData
                )
            }
        }

        val statusUpdatePendingRegex = Regex(
            """^(?:dejar\s+pendiente|marcar\s+pendiente|cambiar\s+a\s+pendiente)\s+(?:el\s+|la\s+|los\s+|las\s+)?(.+)$""",
            RegexOption.IGNORE_CASE
        )
        statusUpdatePendingRegex.find(norm)?.let { match ->
            val cleanConcept = stripRelativeDateWords(match.groupValues[1].trim())
            if (cleanConcept.isNotBlank()) {
                return executeStatusUpdateByDate(
                    conceptQuery = cleanConcept,
                    newStatus = PaymentStatus.PENDING,
                    targetDateMillis = targetDateMillis,
                    hasExplicitDateWord = hasExplicitDateReference(norm),
                    dashboardData = dashboardData
                )
            }
        }

        // --- PATTERN C: Delete Record ("eliminar manteca de hoy", "borrar colonia de hoy") ---
        val deleteRegex = Regex(
            """^(?:eliminar|elimina|borrar|borra|quitar|quita)\s+(?:el\s+|la\s+|registro\s+de\s+)?(.+)$""",
            RegexOption.IGNORE_CASE
        )
        deleteRegex.find(norm)?.let { match ->
            val cleanConcept = stripRelativeDateWords(match.groupValues[1].trim())
            if (cleanConcept.isNotBlank()) {
                return executeDeleteRecord(
                    conceptQuery = cleanConcept,
                    targetDateMillis = targetDateMillis,
                    hasExplicitDateWord = hasExplicitDateReference(norm),
                    dashboardData = dashboardData
                )
            }
        }

        // --- PATTERN E: Explicit-Amount Expense ("$150 de manteca", "150 pesos de manteca") -> Defaults to PENDING ---
        val hasDollarSign = rawMessage.contains("$")
        val explicitExpenseRegex = Regex(
            """^(?:gasto\s+|compre\s+)?\$\s*(\d+(?:\.\d+)?)\s*(?:pesos\s*)?(?:de\s+|por\s+|en\s+)?(.+)$""",
            RegexOption.IGNORE_CASE
        )
        val explicitMatch = explicitExpenseRegex.find(rawMessage.trim())
            ?: if (!hasDollarSign) {
                Regex(
                    """^(?:gasto\s+|compre\s+)?(\d+(?:\.\d+)?)\s+(?:pesos\s+de|de)\s+(.+)$""",
                    RegexOption.IGNORE_CASE
                ).find(norm)?.takeIf { m ->
                    val num = m.groupValues[1].toDoubleOrNull() ?: 0.0
                    val rest = stripStatusAndDateWords(m.groupValues[2])
                    num >= 80.0 ||
                        m.groupValues[0].contains("pesos") ||
                        isDirectAmountOperationalExpense(rest, dashboardData)
                }
            } else null

        if (explicitMatch != null) {
            val explicitAmount = explicitMatch.groupValues[1].toDoubleOrNull() ?: 0.0
            val rawTail = explicitMatch.groupValues[2].trim()
            val status = extractStatusFromText(rawTail, defaultStatus = PaymentStatus.PENDING)
            val cleanConcept = stripStatusAndDateWords(rawTail)
            if (explicitAmount > 0.0 && cleanConcept.isNotBlank()) {
                return executeExplicitAmountExpense(
                    conceptQuery = cleanConcept,
                    explicitAmount = explicitAmount,
                    paymentStatus = status,
                    dateMillis = targetDateMillis,
                    dashboardData = dashboardData
                )
            }
        }

        // --- PATTERN F: Number-First ("1.5 manteca", "5 de leche", "1 bulto de maiz", "64 Colonia", "ayer fueron 4 de leche") -> Expenses default to PENDING ---
        val qtyFirstRegex = Regex(
            """^(?:ayer\s+|antier\s+|hoy\s+)?(?:fueron\s+|compre\s+|gasto\s+|compramos\s+|se\s+compro\s+)?(\d+(?:\.\d+)?)\s*(?:(kg|kilos?|litros?|lts?|lt|l|paquetes?|paq|unidades?|unidad|piezas?|pzas?|bolsas?|bultos?|bulto|costales?|costal|cajas?|gramos?|gr)\s+)?(?:de\s+)?(.+)$""",
            RegexOption.IGNORE_CASE
        )
        qtyFirstRegex.find(norm)?.let { match ->
            val qty = match.groupValues[1].toDoubleOrNull() ?: 0.0
            val explicitUnit = match.groupValues[2].trim()
            val rawTail = match.groupValues[3].trim()
            val status = extractStatusFromText(rawTail, defaultStatus = PaymentStatus.PENDING)
            val cleanName = stripStatusAndDateWords(rawTail)

            if (qty > 0.0 && cleanName.isNotBlank()) {
                return when {
                    isKnownPos(cleanName, dashboardData) && qty % 1.0 == 0.0 && explicitUnit.isBlank() -> {
                        executePosDispatch(
                            rawPosName = cleanName,
                            piecesSent = qty.toLong(),
                            dateMillis = targetDateMillis,
                            dashboardData = dashboardData,
                            config = config,
                            onDashboardDataMutated = onDashboardDataMutated
                        )
                    }
                    (isDirectAmountOperationalExpense(cleanName, dashboardData) || qty >= 100.0) && explicitUnit.isBlank() -> {
                        executeExplicitAmountExpense(
                            conceptQuery = cleanName,
                            explicitAmount = qty,
                            paymentStatus = status,
                            dateMillis = targetDateMillis,
                            dashboardData = dashboardData
                        )
                    }
                    else -> {
                        executeQuantityProductExpense(
                            rawProductName = cleanName,
                            quantity = qty,
                            paymentStatus = status,
                            dateMillis = targetDateMillis,
                            dashboardData = dashboardData,
                            config = config,
                            unitOverride = explicitUnit.ifBlank { null },
                            onDashboardDataMutated = onDashboardDataMutated
                        )
                    }
                }
            }
        }

        // --- PATTERN G: Name-First ("Colonia 64", "jaco 48", "jacobo 60", "prensado 300", "manteca 1.7", "compre tacos en la taquiza del guero $300") -> Expenses default to PENDING ---
        val nameFirstRegex = Regex(
            """^(?:venta\s+|enviar\s+|envie\s+|mande\s+|gasto\s+|compre\s+)?(.+?)\s+(?:por\s+|en\s+|de\s+)?\$?\s*(\d+(?:\.\d+)?)(?:\s*(kg|kilos?|litros?|lts?|lt|l|paquetes?|paq|unidades?|piezas?|gorditas|pzas?|bultos?|bulto|costales?|costal|pesos|pendiente|pagado))*$""",
            RegexOption.IGNORE_CASE
        )
        nameFirstRegex.find(norm)?.let { match ->
            val rawName = stripStatusAndDateWords(match.groupValues[1].trim())
            val numberVal = match.groupValues[2].toDoubleOrNull() ?: 0.0
            val trailingWord = match.groupValues[3].trim()
            val explicitUnit = if (trailingWord.isNotBlank() &&
                trailingWord !in setOf("pesos", "pendiente", "pagado", "gorditas")
            ) trailingWord else null
            val status = extractStatusFromText(norm, defaultStatus = PaymentStatus.PENDING)
            val hasExplicitDollar = rawMessage.contains("$") || norm.contains("pesos")

            if (rawName.isNotBlank() && numberVal > 0.0) {
                return when {
                    // 1. Known Point of Sale (Colonia, Jaco, Jacobo, Josue, Ruth, Chevy, or user's POS list)
                    isKnownPos(rawName, dashboardData) && !hasExplicitDollar -> {
                        executePosDispatch(
                            rawPosName = rawName,
                            piecesSent = numberVal.toLong().coerceAtLeast(1L),
                            dateMillis = targetDateMillis,
                            dashboardData = dashboardData,
                            config = config,
                            onDashboardDataMutated = onDashboardDataMutated
                        )
                    }
                    // 2. Operational / Direct-Amount Expense ("prensado 300", "taxi 25", "gas 400") or explicit $
                    hasExplicitDollar || isDirectAmountOperationalExpense(rawName, dashboardData) -> {
                        executeExplicitAmountExpense(
                            conceptQuery = rawName,
                            explicitAmount = numberVal,
                            paymentStatus = status,
                            dateMillis = targetDateMillis,
                            dashboardData = dashboardData
                        )
                    }
                    // 3. Raw Material Investment Product ("manteca 1.7", "harina 2", "leche 5", "maiz 1 bulto")
                    isKnownProduct(rawName, dashboardData) || explicitUnit != null -> {
                        if (numberVal >= 100.0 && explicitUnit == null) {
                            executeExplicitAmountExpense(
                                conceptQuery = rawName,
                                explicitAmount = numberVal,
                                paymentStatus = status,
                                dateMillis = targetDateMillis,
                                dashboardData = dashboardData
                            )
                        } else {
                            executeQuantityProductExpense(
                                rawProductName = rawName,
                                quantity = numberVal,
                                paymentStatus = status,
                                dateMillis = targetDateMillis,
                                dashboardData = dashboardData,
                                config = config,
                                unitOverride = explicitUnit,
                                onDashboardDataMutated = onDashboardDataMutated
                            )
                        }
                    }
                    // 4. Default heuristic for new names
                    numberVal % 1.0 != 0.0 -> {
                        executeQuantityProductExpense(
                            rawProductName = rawName,
                            quantity = numberVal,
                            paymentStatus = status,
                            dateMillis = targetDateMillis,
                            dashboardData = dashboardData,
                            config = config,
                            onDashboardDataMutated = onDashboardDataMutated
                        )
                    }
                    numberVal >= 100.0 -> {
                        executeExplicitAmountExpense(
                            conceptQuery = rawName,
                            explicitAmount = numberVal,
                            paymentStatus = status,
                            dateMillis = targetDateMillis,
                            dashboardData = dashboardData
                        )
                    }
                    else -> {
                        executePosDispatch(
                            rawPosName = rawName,
                            piecesSent = numberVal.toLong(),
                            dateMillis = targetDateMillis,
                            dashboardData = dashboardData,
                            config = config,
                            onDashboardDataMutated = onDashboardDataMutated
                        )
                    }
                }
            }
        }

        return null
    }

    /**
     * Executes Pattern 0A: Updates the unit price of an Investment Product in the database
     * E.g. "El prensado ahora cuesta $280", "la manteca ahora cuesta $48", "el precio del queso ahora es $115"
     */
    private suspend fun executeProductPriceUpdate(
        rawProductName: String,
        newPrice: Double,
        dashboardData: LedgerDashboardData,
        config: WhatsAppConnectionConfig,
        onDashboardDataMutated: ((LedgerDashboardData) -> Unit)? = null
    ): CommandExecutionResult {
        val cleanQuery = stripStatusAndDateWords(rawProductName)
            .replace(Regex("""^(?:el|la|los|las|insumo|producto)\s+""", RegexOption.IGNORE_CASE), "")
            .trim()
        if (cleanQuery.isBlank() || newPrice <= 0.0) {
            return CommandExecutionResult(
                replyText = "⚠️ Indica el nombre del producto y su nuevo precio (por ejemplo: *\"El prensado ahora cuesta \$280\"*).",
                isError = true
            )
        }

        val matchedProduct = findInvestmentProduct(cleanQuery, dashboardData.investmentProducts)
        return if (matchedProduct != null) {
            val previousPrice = matchedProduct.pricePerUnit
            val updatedProduct = matchedProduct.copy(pricePerUnit = newPrice)
            val updateResult = repository.updateInvestmentProduct(updatedProduct)
            if (updateResult.isSuccess) {
                onDashboardDataMutated?.invoke(
                    dashboardData.copy(
                        investmentProducts = dashboardData.investmentProducts.map {
                            if (it.id == updatedProduct.id) updatedProduct else it
                        }
                    )
                )
                val unitBase = translateUnitToSpanish(updatedProduct.unit, 1.0)
                CommandExecutionResult(
                    replyText = "✅ *Precio de producto actualizado en la base de datos*\n" +
                        "• Producto: *${updatedProduct.name}*\n" +
                        "• Precio anterior: $${formatAmount(previousPrice)}/$unitBase\n" +
                        "• *Nuevo precio: $${formatAmount(newPrice)}/$unitBase*",
                    actionBadges = listOf(
                        "PRECIO ACTUALIZADO • ${updatedProduct.name}: $${formatAmount(previousPrice)} → $${formatAmount(newPrice)}"
                    )
                )
            } else {
                CommandExecutionResult(
                    replyText = "❌ Error al actualizar el precio de ${matchedProduct.name}: ${updateResult.exceptionOrNull()?.localizedMessage ?: "Error"}",
                    isError = true
                )
            }
        } else {
            // Product was not yet in investmentProducts collection (e.g. "Prensado"); register it with the new price
            val normName = normalizePatternText(cleanQuery)
            val inferredUnit = defaultUnitForProduct(normName)
            val cleanTitle = capitalizeWords(cleanQuery)
            val createResult = repository.addInvestmentProduct(cleanTitle, inferredUnit, newPrice)
            if (createResult.isSuccess) {
                val createdId = createResult.getOrNull().orEmpty()
                val newProd = InvestmentProduct(
                    id = createdId,
                    userId = currentUserId,
                    name = cleanTitle,
                    unit = inferredUnit,
                    pricePerUnit = newPrice
                )
                onDashboardDataMutated?.invoke(
                    dashboardData.copy(
                        investmentProducts = dashboardData.investmentProducts + newProd
                    )
                )
                val unitBase = translateUnitToSpanish(inferredUnit, 1.0)
                CommandExecutionResult(
                    replyText = "✅ *Precio guardado en productos de inversión*\n" +
                        "• Producto: *$cleanTitle*\n" +
                        "• *Nuevo precio: $${formatAmount(newPrice)}/$unitBase*",
                    actionBadges = listOf(
                        "PRECIO ACTUALIZADO • $cleanTitle: $${formatAmount(newPrice)}"
                    )
                )
            } else {
                CommandExecutionResult(
                    replyText = "❌ Error al guardar el nuevo precio de $cleanTitle: ${createResult.exceptionOrNull()?.localizedMessage ?: "Error"}",
                    isError = true
                )
            }
        }
    }

    /**
     * Executes Pattern 1: "[Colonia/Jaco/Jacobo/Josue/Ruth/Chevy] 64"
     * Strictly separates "Jaco" and "Jacobo" as independent Points of Sale.
     */
    private suspend fun executePosDispatch(
        rawPosName: String,
        piecesSent: Long,
        dateMillis: Long,
        dashboardData: LedgerDashboardData,
        config: WhatsAppConnectionConfig,
        onDashboardDataMutated: ((LedgerDashboardData) -> Unit)? = null
    ): CommandExecutionResult {
        val matchedPos = findPointOfSale(rawPosName, dashboardData.pointsOfSale)
        val effectivePos: PointOfSale = if (matchedPos != null) {
            matchedPos
        } else {
            val canonicalName = canonicalPosDisplayName(rawPosName)
            val inferredPrice = dashboardData.pointsOfSale.firstOrNull()?.sellingPrice
                ?: config.defaultPosSellingPrice.coerceAtLeast(1.0)
            val createdId = repository.addPointOfSale(canonicalName, inferredPrice).getOrNull().orEmpty()
            PointOfSale(
                id = createdId,
                userId = currentUserId,
                name = canonicalName,
                sellingPrice = inferredPrice
            )
        }

        val grossSales = piecesSent * effectivePos.sellingPrice
        val (year, week) = LedgerTransaction.computeYearAndWeek(dateMillis)

        val tx = LedgerTransaction(
            id = "",
            userId = currentUserId,
            type = TransactionType.INCOME.name,
            dateMillis = dateMillis,
            year = year,
            weekOfYear = week,
            category = effectivePos.name,
            categoryType = CategoryType.POS.name,
            amount = grossSales,
            grossAmount = grossSales,
            deductedExpenseAmount = 0.0,
            gorditasSold = piecesSent,
            posId = effectivePos.id,
            posName = effectivePos.name,
            posUnitPrice = effectivePos.sellingPrice,
            linkedExpenseReason = "",
            linkedExpenseId = "",
            paymentStatus = PaymentStatus.PENDING.name,
            reason = "Venta: ${effectivePos.name} ($piecesSent pzas enviadas)",
            details = "[Enviadas: $piecesSent] Venta en ${effectivePos.name}: $piecesSent piezas × $${formatAmount(effectivePos.sellingPrice)} = $${formatAmount(grossSales)} (Pendiente)"
        )

        val result = repository.addTransactionWithSync(tx).map { createdId ->
            val savedTx = tx.copy(id = createdId)
            val updatedPosList = if (matchedPos == null) {
                dashboardData.pointsOfSale + effectivePos
            } else {
                dashboardData.pointsOfSale
            }
            onDashboardDataMutated?.invoke(
                dashboardData.copy(
                    pointsOfSale = updatedPosList,
                    allTransactions = listOf(savedTx) + dashboardData.allTransactions,
                    incomeTransactions = listOf(savedTx) + dashboardData.incomeTransactions
                )
            )
        }

        return if (result.isSuccess) {
            val formattedPosDate = formatPosConfirmationDate(dateMillis)
            CommandExecutionResult(
                replyText = "✅ Ingreso por venta creado.\n" +
                    "- $formattedPosDate,*${effectivePos.name}* $piecesSent pz entregadas, ⏳ por confirmar.",
                actionBadges = listOf(
                    "VENTA PENDIENTE • ${effectivePos.name}: $${formatAmount(grossSales)} ($piecesSent pzas)"
                )
            )
        } else {
            CommandExecutionResult(
                replyText = "❌ No se pudo guardar el ingreso para ${effectivePos.name}: ${result.exceptionOrNull()?.localizedMessage ?: "Error"}",
                isError = true
            )
        }
    }

    /**
     * Executes 1 or more POS delivery items for either the current date or a specific date/weekday:
     * Single record response:
     * "✅ Ingreso por venta creado.
     * - 02 Nov 2026,*Colonia* 64 pz entregadas, ⏳ por confirmar."
     *
     * Multiple records response:
     * "✅ Ingresos por ventas creados
     * 02 Nov 2026
     * - *Colonia* 64 pz entregadas, ⏳ por confirmar.
     * - *Josue* 64 pz entregadas, ⏳ por confirmar."
     */
    private suspend fun executePosDeliveryBatch(
        items: List<PosDeliveryItem>,
        dateMillis: Long,
        dashboardData: LedgerDashboardData,
        config: WhatsAppConnectionConfig
    ): CommandExecutionResult {
        val (year, week) = LedgerTransaction.computeYearAndWeek(dateMillis)
        val updatedPosList = dashboardData.pointsOfSale.toMutableList()

        val badges = mutableListOf<String>()
        val createdItems = mutableListOf<Pair<String, Long>>()

        for (item in items) {
            val rawName = item.rawPosName
            val piecesSent = item.piecesSent
            val matchedPos = findPointOfSale(rawName, updatedPosList)
            val effectivePos: PointOfSale = if (matchedPos != null) {
                matchedPos
            } else {
                val canonicalName = canonicalPosDisplayName(rawName)
                val inferredPrice = updatedPosList.firstOrNull()?.sellingPrice
                    ?: config.defaultPosSellingPrice.coerceAtLeast(1.0)
                val createdId = repository.addPointOfSale(canonicalName, inferredPrice).getOrNull().orEmpty()
                val newPos = PointOfSale(
                    id = createdId,
                    userId = currentUserId,
                    name = canonicalName,
                    sellingPrice = inferredPrice
                )
                updatedPosList.add(newPos)
                newPos
            }

            val unitPrice = if (effectivePos.sellingPrice > 0.0) {
                effectivePos.sellingPrice
            } else {
                config.defaultPosSellingPrice.coerceAtLeast(1.0)
            }
            val grossSales = piecesSent * unitPrice

            val tx = LedgerTransaction(
                id = "",
                userId = currentUserId,
                type = TransactionType.INCOME.name,
                dateMillis = dateMillis,
                year = year,
                weekOfYear = week,
                category = effectivePos.name,
                categoryType = CategoryType.POS.name,
                amount = grossSales,
                grossAmount = grossSales,
                deductedExpenseAmount = 0.0,
                gorditasSold = piecesSent,
                posId = effectivePos.id,
                posName = effectivePos.name,
                posUnitPrice = unitPrice,
                linkedExpenseReason = "",
                linkedExpenseId = "",
                paymentStatus = PaymentStatus.PENDING.name,
                reason = "Venta: ${effectivePos.name} ($piecesSent pzas enviadas)",
                details = "[Enviadas: $piecesSent] Venta en ${effectivePos.name}: $piecesSent piezas × $${formatAmount(unitPrice)} = $${formatAmount(grossSales)} (Pendiente)"
            )

            repository.addTransactionWithSync(tx)

            createdItems.add(effectivePos.name to piecesSent)
            badges.add("VENTA PENDIENTE • ${effectivePos.name}: $${formatAmount(grossSales)} ($piecesSent pzas)")
        }

        val formattedDate = formatPosConfirmationDate(dateMillis)
        val reply = if (createdItems.size == 1) {
            val (posName, pzas) = createdItems.first()
            "✅ Ingreso por venta creado.\n" +
                "- $formattedDate,*$posName* $pzas pz entregadas, ⏳ por confirmar."
        } else {
            buildString {
                append("✅ Ingresos por ventas creados\n")
                append("$formattedDate\n")
                createdItems.forEachIndexed { index, (posName, pzas) ->
                    append("- *$posName* $pzas pz entregadas, ⏳ por confirmar.")
                    if (index < createdItems.lastIndex) append("\n")
                }
            }
        }

        return CommandExecutionResult(
            replyText = reply,
            actionBadges = badges
        )
    }

    /**
     * Executes Batch Point-of-Sale Sales rule with Date and 'OK' (all sold, paid):
     * e.g.
     * "sábado 3 de octubre
     * josue 64 ok
     * colonia 64 ok
     * jaco 49 ok"
     *
     * Processes every point of sale in the message on the specified date, calculates total
     * pieces × unit price, marks status as PAID, and returns a unified summary response.
     */
    private suspend fun executeBatchPosSalesOk(
        rawMessage: String,
        customPrompt: CustomAssistantPrompt?,
        dashboardData: LedgerDashboardData,
        config: WhatsAppConnectionConfig,
        nowMillis: Long
    ): CommandExecutionResult {
        val items = extractBatchPosSaleItems(rawMessage)
        if (items.isEmpty()) {
            return CommandExecutionResult(
                replyText = "⚠️ No se detectaron puntos de venta válidos en el mensaje (ejemplo: *josue 64 ok*).",
                isError = true
            )
        }

        val targetDateMillis = parseDateFromMessage(rawMessage, nowMillis)
        val (year, week) = LedgerTransaction.computeYearAndWeek(targetDateMillis)

        val updatedPosList = dashboardData.pointsOfSale.toMutableList()
        val actionBadges = mutableListOf<String>()
        val detailLines = mutableListOf<String>()
        var totalPieces = 0L
        var totalSales = 0.0

        for (item in items) {
            val rawName = item.rawPosName
            val piecesSent = item.piecesSent
            val isOk = item.isOkSoldAll

            val matchedPos = findPointOfSale(rawName, updatedPosList)
            val effectivePos: PointOfSale = if (matchedPos != null) {
                matchedPos
            } else {
                val canonicalName = canonicalPosDisplayName(rawName)
                val inferredPrice = updatedPosList.firstOrNull()?.sellingPrice
                    ?: config.defaultPosSellingPrice.coerceAtLeast(1.0)
                val createdId = repository.addPointOfSale(canonicalName, inferredPrice).getOrNull().orEmpty()
                val newPos = PointOfSale(
                    id = createdId,
                    userId = currentUserId,
                    name = canonicalName,
                    sellingPrice = inferredPrice
                )
                updatedPosList.add(newPos)
                newPos
            }

            val unitPrice = when {
                effectivePos.sellingPrice > 0.0 -> effectivePos.sellingPrice
                else -> config.defaultPosSellingPrice.coerceAtLeast(1.0)
            }

            val itemTotalAmount = piecesSent * unitPrice
            totalPieces += piecesSent
            totalSales += itemTotalAmount

            val txStatus = if (isOk) PaymentStatus.PAID.name else PaymentStatus.PENDING.name
            val detailsText = if (isOk) {
                "[Enviadas: $piecesSent | Vendidas: $piecesSent] Venta en ${effectivePos.name}: $piecesSent piezas × $${formatAmount(unitPrice)} = $${formatAmount(itemTotalAmount)} (Todo vendido - Pagado)"
            } else {
                "[Enviadas: $piecesSent] Venta en ${effectivePos.name}: $piecesSent piezas × $${formatAmount(unitPrice)} = $${formatAmount(itemTotalAmount)} (Pendiente)"
            }

            val tx = LedgerTransaction(
                id = "",
                userId = currentUserId,
                type = TransactionType.INCOME.name,
                dateMillis = targetDateMillis,
                year = year,
                weekOfYear = week,
                category = effectivePos.name,
                categoryType = CategoryType.POS.name,
                amount = itemTotalAmount,
                grossAmount = itemTotalAmount,
                deductedExpenseAmount = 0.0,
                gorditasSold = piecesSent,
                posId = effectivePos.id,
                posName = effectivePos.name,
                posUnitPrice = unitPrice,
                linkedExpenseReason = "",
                linkedExpenseId = "",
                paymentStatus = txStatus,
                reason = "Venta: ${effectivePos.name} ($piecesSent pzas ${if (isOk) "vendidas" else "enviadas"})",
                details = detailsText
            )

            repository.addTransactionWithSync(tx)

            val badge = if (isOk) {
                "VENTA PAGADA • ${effectivePos.name}: $${formatAmount(itemTotalAmount)} ($piecesSent pzas)"
            } else {
                "VENTA PENDIENTE • ${effectivePos.name}: $${formatAmount(itemTotalAmount)} ($piecesSent pzas)"
            }
            actionBadges.add(badge)

            val detailLine = "• *${effectivePos.name}*: $piecesSent pzas × $${formatAmount(unitPrice)} = *$${formatAmount(itemTotalAmount)}* (${if (isOk) "Todo vendido / Pagado" else "Pendiente"})"
            detailLines.add(detailLine)
        }

        val template = customPrompt?.expectedResponseTemplate.orEmpty()
        val formattedDate = formatDayOfWeekAndDate(targetDateMillis)

        val reply = if (template.isNotBlank()) {
            var formatted = template
                .replace("{{fecha}}", formattedDate, ignoreCase = true)
                .replace("{{date}}", formattedDate, ignoreCase = true)
                .replace("{{detalle_puntos_venta}}", detailLines.joinToString("\n"), ignoreCase = true)
                .replace("{{total_ventas_reportadas}}", "$${formatAmount(totalSales)}", ignoreCase = true)
                .replace("{{total_piezas_reportadas}}", "$totalPieces piezas", ignoreCase = true)
                .replace("{{total_ventas_hoy}}", "$${formatAmount(totalSales)}", ignoreCase = true)
                .replace("{{monto}}", "$${formatAmount(totalSales)}", ignoreCase = true)

            if (formatted.contains("{{")) {
                formatted = renderPromptTemplate(
                    template = formatted,
                    triggerExample = customPrompt?.triggerExample ?: rawMessage,
                    queriedEntity = null,
                    dashboardData = dashboardData,
                    nowMillis = nowMillis
                )
            }
            formatted
        } else {
            buildString {
                append("✅ *Ventas registradas ($formattedDate)*:\n")
                detailLines.forEach { append("$it\n") }
                append("• *Total vendido: $${formatAmount(totalSales)}* ($totalPieces piezas)")
            }
        }

        return CommandExecutionResult(
            replyText = reply,
            actionBadges = actionBadges
        )
    }

    /**
     * Executes POS Settlement & Confirmation for Colonia and all other Points of Sale:
     * - Colonia ("En la colonia se vendio todo, se fue en taxi", "Colina ok, pago taxi", "En la colonia quedaron 4, pago taxi"):
     *   Always subtracts 1 piece for the manager's lunch (sold = sent - 1 - leftover).
     *   If taxi is specified, subtracts $25 (or explicit amount) from the total and creates a PAID expense in category "Transporte" with concept "Taxi".
     * - Other points ("Jaco vendio todo", "Josue ok", "A Jaco le quedaron 4"):
     *   Does NOT subtract 1 lunch piece (sold = sent - leftover).
     * - Confirmation response:
     *   "✅ Ingreso por venta confirmado:\n- *<POS>* <soldPieces> pz vendidas, *$<netReceived>*"
     */
    private suspend fun executePosSettlement(
        rawPosQuery: String,
        leftoverPieces: Long,
        expenseAmount: Double,
        rawExpenseReason: String,
        targetDateMillis: Long,
        dashboardData: LedgerDashboardData,
        config: WhatsAppConnectionConfig
    ): CommandExecutionResult {
        val normPosQuery = normalizePatternText(
            rawPosQuery.removePrefix("la ").removePrefix("el ").removePrefix("punto ")
        )
        val matchedPos = findPointOfSale(normPosQuery, dashboardData.pointsOfSale)

        val matchingIncomeTx = dashboardData.incomeTransactions.firstOrNull { tx ->
            PaymentPlan.isSameCalendarDay(tx.dateMillis, targetDateMillis) &&
                tx.paymentStatus == PaymentStatus.PENDING.name &&
                matchesPosTransaction(tx, normPosQuery, matchedPos)
        } ?: dashboardData.incomeTransactions.firstOrNull { tx ->
            PaymentPlan.isSameCalendarDay(tx.dateMillis, targetDateMillis) &&
                matchesPosTransaction(tx, normPosQuery, matchedPos)
        } ?: dashboardData.incomeTransactions.firstOrNull { tx ->
            tx.paymentStatus == PaymentStatus.PENDING.name &&
                matchesPosTransaction(tx, normPosQuery, matchedPos)
        } ?: dashboardData.incomeTransactions.firstOrNull { tx ->
            matchesPosTransaction(tx, normPosQuery, matchedPos)
        }

        if (matchingIncomeTx == null) {
            return CommandExecutionResult(
                replyText = "⚠️ No encontré un registro previo de envío para el punto *\"${canonicalPosDisplayName(normPosQuery)}\"*. Primero envía las piezas iniciales (por ejemplo: *\"${canonicalPosDisplayName(normPosQuery)} 64\"*).",
                isError = true
            )
        }

        val posDisplayName = matchingIncomeTx.posName.ifBlank { matchedPos?.name ?: canonicalPosDisplayName(normPosQuery) }
        val isColonia = isColoniaPosName(posDisplayName) || isColoniaPosName(normPosQuery)
        val lunchPieces = if (isColonia) 1L else 0L

        val sentPieces = extractOriginalSentPieces(matchingIncomeTx)
        val soldPieces = (sentPieces - lunchPieces - leftoverPieces).coerceAtLeast(0L)
        val unitPrice = when {
            matchingIncomeTx.posUnitPrice > 0.0 -> matchingIncomeTx.posUnitPrice
            matchedPos != null && matchedPos.sellingPrice > 0.0 -> matchedPos.sellingPrice
            else -> config.defaultPosSellingPrice
        }

        val newGrossSales = soldPieces * unitPrice
        val cleanExpenseAmount = if (expenseAmount > 0.0) expenseAmount else matchingIncomeTx.deductedExpenseAmount
        val cleanExpenseReason = when {
            rawExpenseReason.contains("taxi", ignoreCase = true) -> "Taxi"
            rawExpenseReason.isNotBlank() -> capitalizeWords(stripRelativeDateWords(rawExpenseReason))
            matchingIncomeTx.linkedExpenseReason.isNotBlank() -> matchingIncomeTx.linkedExpenseReason
            else -> "Gasto de punto"
        }
        val netReceived = (newGrossSales - cleanExpenseAmount).coerceAtLeast(0.0)

        val updatedDetails = buildString {
            append("[Enviadas: $sentPieces")
            if (lunchPieces > 0L) append(" | Almuerzo: $lunchPieces")
            append(" | Quedaron: $leftoverPieces | Vendidas: $soldPieces] ")
            append("Venta bruta: $${formatAmount(newGrossSales)} ($soldPieces × $${formatAmount(unitPrice)})")
            if (cleanExpenseAmount > 0.0) {
                append(" | Gasto descontado ($cleanExpenseReason): -$${formatAmount(cleanExpenseAmount)}")
                append(" | Total recibido: $${formatAmount(netReceived)}")
            }
        }

        val updatedIncomeTx = matchingIncomeTx.copy(
            category = matchingIncomeTx.category.ifBlank { posDisplayName },
            categoryType = CategoryType.POS.name,
            gorditasSold = soldPieces,
            posId = matchingIncomeTx.posId.ifBlank { matchedPos?.id.orEmpty() },
            posName = posDisplayName,
            posUnitPrice = unitPrice,
            grossAmount = newGrossSales,
            deductedExpenseAmount = cleanExpenseAmount,
            amount = netReceived,
            linkedExpenseReason = if (cleanExpenseAmount > 0.0) cleanExpenseReason else "",
            paymentStatus = PaymentStatus.PAID.name,
            reason = "Venta: $posDisplayName ($soldPieces vendidas de $sentPieces)",
            details = updatedDetails
        )

        val updateResult = repository.updateTransaction(updatedIncomeTx)
        if (updateResult.isFailure) {
            return CommandExecutionResult(
                replyText = "❌ Error al actualizar el corte de $posDisplayName: ${updateResult.exceptionOrNull()?.localizedMessage ?: "Error"}",
                isError = true
            )
        }

        val badges = mutableListOf(
            "CORTE CONFIRMADO • $posDisplayName: $${formatAmount(netReceived)} ($soldPieces pz vendidas)"
        )
        if (cleanExpenseAmount > 0.0) {
            badges.add("GASTO TRANSPORTE (Pagado) • $cleanExpenseReason: $${formatAmount(cleanExpenseAmount)}")
        }

        val reply = "✅ Ingreso por venta confirmado:\n" +
            "- *$posDisplayName* $soldPieces pz vendidas, *$${formatAmountCompact(netReceived)}*"

        return CommandExecutionResult(
            replyText = reply,
            actionBadges = badges
        )
    }

    /**
     * Executes Rule 5: Investment Expense Registration ("Anota 4 de leche, 2 de manteca y 350 de prensado", "anota del martes 4 de leche...")
     * Saves all expenses as PENDING on the current or specified date.
     * If any product is not saved in the app and has no assigned category, notifies the user and starts an active category assignment cycle.
     */
    private suspend fun executeInvestmentExpenseRegistration(
        rawMessage: String,
        dashboardData: LedgerDashboardData,
        config: WhatsAppConnectionConfig,
        nowMillis: Long
    ): CommandExecutionResult {
        val targetDateMillis = parseDateFromMessage(rawMessage, nowMillis)
        val parsedItems = parseExpenseItemsFromSentence(rawMessage, dashboardData, config)
        if (parsedItems.isEmpty()) {
            return CommandExecutionResult(
                replyText = "⚠️ No pude identificar los productos o montos en el mensaje.",
                isError = true
            )
        }

        val resolvedItems = parsedItems.map { item ->
            val catalogProduct = findInvestmentProduct(item.concept, dashboardData.investmentProducts)
            val savedCategory = WhatsAppAssistantStorage.getAssignedProductCategory(
                userId = currentUserId,
                productName = item.concept,
                context = appContext
            )
            when {
                catalogProduct != null && catalogProduct.category.isNotBlank() -> {
                    item.copy(
                        concept = catalogProduct.name,
                        defaultCategory = catalogProduct.category.trim(),
                        hasAssignedCategory = true
                    )
                }
                !savedCategory.isNullOrBlank() -> {
                    item.copy(defaultCategory = savedCategory, hasAssignedCategory = true)
                }
                else -> item
            }
        }

        val assignedItems = resolvedItems.filter { it.hasAssignedCategory }
        val unassignedItems = resolvedItems.filter { !it.hasAssignedCategory }

        val savedLines = mutableListOf<String>()
        val badges = mutableListOf<String>()

        for (item in assignedItems) {
            val resolvedCat = item.defaultCategory.ifBlank { "Inversión" }
            saveExpenseTransaction(
                amount = item.calculatedAmount,
                category = resolvedCat,
                concept = capitalizeWords(item.concept),
                paymentStatus = PaymentStatus.PENDING,
                dateMillis = targetDateMillis,
                note = item.note.ifBlank { "Gasto en $resolvedCat registrado por WhatsApp (Pendiente)" },
                dashboardData = dashboardData,
                quantity = item.quantity,
                unit = item.unit,
                unitPrice = item.unitPrice
            )
            val detailPart = if (item.quantity != null && item.unitPrice != null) {
                "${formatQuantity(item.quantity)} ${item.unit ?: ""} × $${formatAmountCompact(item.unitPrice)} = "
            } else ""
            savedLines.add("- *${capitalizeWords(item.concept)}* ($resolvedCat): $detailPart*$${formatAmountCompact(item.calculatedAmount)}* (⏳ Pendiente)")
            badges.add("GASTO (Pendiente) • ${capitalizeWords(item.concept)} ($resolvedCat): $${formatAmount(item.calculatedAmount)}")
        }

        val dateStr = formatPosConfirmationDate(targetDateMillis)

        if (unassignedItems.isNotEmpty()) {
            val missingNames = unassignedItems.joinToString(", ") { "*${capitalizeWords(it.concept)}*" }
            val questionText = buildString {
                if (savedLines.isNotEmpty()) {
                    append("✅ *Gastos registrados ($dateStr):*\n")
                    savedLines.forEach { append("$it\n") }
                    append("\n")
                }
                if (unassignedItems.size == 1) {
                    append("⚠️ El producto $missingNames no está guardado y no tiene una categoría asignada. ¿A qué categoría pertenece? (Ej. *Inversión*, *Operación*, *Transporte*, *Alimentos*, *Servicios*)")
                } else {
                    append("⚠️ Los productos $missingNames no están guardados y no tienen una categoría asignada. ¿A qué categoría pertenecen? (Ej. *Inversión*, *Operación*, *Transporte*, *Alimentos*, *Servicios*)")
                }
            }.trim()

            val cycle = ActiveRuleCycle(
                promptId = "default_expense_investments",
                originalUserMessage = rawMessage,
                targetDateMillis = targetDateMillis,
                pendingItems = unassignedItems,
                questionAsked = questionText,
                cycleMode = ActiveRuleCycle.MODE_ASSIGN_CATEGORY,
                createdAtMillis = nowMillis
            )
            WhatsAppAssistantStorage.saveActiveRuleCycle(currentUserId, cycle, appContext)
            badges.add("FALTA CATEGORÍA • ${unassignedItems.joinToString(", ") { it.concept }}")

            return CommandExecutionResult(
                replyText = questionText,
                actionBadges = badges
            )
        }

        val reply = buildString {
            if (savedLines.size == 1) {
                append("✅ *Gasto registrado (Pendiente)*\n")
            } else {
                append("✅ *Gastos registrados (Pendiente)*\n")
            }
            append("$dateStr\n")
            savedLines.forEachIndexed { idx, line ->
                append(line)
                if (idx < savedLines.lastIndex) append("\n")
            }
        }

        return CommandExecutionResult(
            replyText = reply,
            actionBadges = badges
        )
    }

    /**
     * Marks all PENDING expense/investment transactions on [targetDateMillis] as PAID
     * (e.g., "pague toda la inversion de hoy" / "pague toda la inversion").
     */
    private suspend fun executeMarkAllInvestmentsPaidForDate(
        targetDateMillis: Long,
        dashboardData: LedgerDashboardData
    ): CommandExecutionResult {
        val pendingOnDate = dashboardData.expenseTransactions.filter { tx ->
            PaymentPlan.isSameCalendarDay(tx.dateMillis, targetDateMillis) &&
                tx.paymentStatus == PaymentStatus.PENDING.name
        }
        if (pendingOnDate.isEmpty()) {
            return CommandExecutionResult(
                replyText = "✅ No hay inversiones ni gastos pendientes por pagar en la fecha *${formatPosConfirmationDate(targetDateMillis)}*.",
                actionBadges = listOf("SIN PENDIENTES • ${formatPosConfirmationDate(targetDateMillis)}")
            )
        }

        val updatedList = mutableListOf<LedgerTransaction>()
        val badges = mutableListOf<String>()
        for (tx in pendingOnDate) {
            val updatedTx = tx.copy(paymentStatus = PaymentStatus.PAID.name)
            val res = repository.updateTransaction(updatedTx)
            if (res.isSuccess) {
                updatedList.add(updatedTx)
                val title = tx.productName.ifBlank { tx.reason.ifBlank { tx.category } }
                badges.add("ESTATUS → Pagado • $title ($${formatAmount(tx.amount)})")
            }
        }

        val totalPaidNow = updatedList.sumOf { it.amount }
        val reply = buildString {
            append("✅ *Se marcaron como Pagados todos los gastos de inversión del día (${formatPosConfirmationDate(targetDateMillis)}):*\n")
            updatedList.forEach { tx ->
                val title = tx.productName.ifBlank { tx.reason.ifBlank { tx.category } }
                append("- *$title*: *$${formatAmountCompact(tx.amount)}* → *Pagado*\n")
            }
            append("• *Total liquidado: $${formatAmountCompact(totalPaidNow)}*")
        }.trim()

        return CommandExecutionResult(
            replyText = reply,
            actionBadges = badges
        )
    }

    /**
     * Executes Pattern 3: "1.5 manteca", "manteca 1.7", "5 de leche", "1 bulto de maiz"
     * Multiplies quantity * pricePerUnit of the product and saves the EXPENSE record in "Inversión"
     * with status PENDING ("Pendiente") by default.
     */
    private suspend fun executeQuantityProductExpense(
        rawProductName: String,
        quantity: Double,
        paymentStatus: PaymentStatus,
        dateMillis: Long,
        dashboardData: LedgerDashboardData,
        config: WhatsAppConnectionConfig,
        unitOverride: String? = null,
        onDashboardDataMutated: ((LedgerDashboardData) -> Unit)? = null
    ): CommandExecutionResult {
        val matchedProduct = findInvestmentProduct(rawProductName, dashboardData.investmentProducts)
        val effectiveProduct: InvestmentProduct = if (matchedProduct != null) {
            if (!unitOverride.isNullOrBlank()) {
                matchedProduct.copy(unit = translateUnitToSpanish(unitOverride))
            } else {
                matchedProduct
            }
        } else {
            val normName = normalizePatternText(rawProductName)
            val pattern = dashboardData.recurringExpensePatterns.firstOrNull {
                normalizePatternText(it.productName) == normName || normalizePatternText(it.reason) == normName
            }
            val inferredPrice = pattern?.productUnitPrice?.takeIf { it > 0.0 }
                ?: defaultUnitPriceForProduct(normName, config.defaultProductUnitPrice)
            val inferredUnit = unitOverride?.takeIf { it.isNotBlank() }?.let { translateUnitToSpanish(it) }
                ?: pattern?.productUnit?.ifBlank { null }
                ?: defaultUnitForProduct(normName)
            val cleanTitle = capitalizeWords(rawProductName)
            val createdId = repository.addInvestmentProduct(cleanTitle, inferredUnit, inferredPrice).getOrNull().orEmpty()
            InvestmentProduct(
                id = createdId,
                userId = currentUserId,
                name = cleanTitle,
                unit = inferredUnit,
                pricePerUnit = inferredPrice
            )
        }

        val isFreeSale = effectiveProduct.isFreeSale
        val totalCost = if (isFreeSale) {
            round(quantity * 100.0) / 100.0
        } else {
            round(quantity * effectiveProduct.pricePerUnit * 100.0) / 100.0
        }
        val effectiveQty = if (isFreeSale) 1.0 else com.example.ui.components.roundQuantity2Decimals(quantity)
        val (year, week) = LedgerTransaction.computeYearAndWeek(dateMillis)
        val formattedQty = com.example.ui.components.formatQuantityMax2Decimals(effectiveQty)
        val unitEs = if (isFreeSale) "venta_libre" else translateUnitToSpanish(effectiveProduct.unit, effectiveQty)
        val unitBaseEs = if (isFreeSale) "venta_libre" else translateUnitToSpanish(effectiveProduct.unit, 1.0)
        val statusLabel = if (paymentStatus == PaymentStatus.PENDING) "Pendiente" else "Pagado"
        val prodCat = resolveCategoryFromCatalogAndPatterns(
            rawConcept = rawProductName,
            matchedProduct = effectiveProduct,
            matchedPattern = null,
            dashboardData = dashboardData,
            userId = currentUserId,
            context = appContext
        )
        val isInvCat = prodCat.equals("Inversión", ignoreCase = true) || prodCat.equals("Investment", ignoreCase = true)

        val tx = LedgerTransaction(
            userId = currentUserId,
            type = TransactionType.EXPENSE.name,
            dateMillis = dateMillis,
            year = year,
            weekOfYear = week,
            category = prodCat,
            categoryType = if (isInvCat) CategoryType.INVESTMENT.name else CategoryType.CUSTOM.name,
            amount = totalCost,
            grossAmount = totalCost,
            productId = effectiveProduct.id,
            productName = effectiveProduct.name,
            productUnit = if (isFreeSale) "venta_libre" else translateUnitToSpanish(effectiveProduct.unit),
            productQuantity = effectiveQty,
            productUnitPrice = if (isFreeSale) totalCost else effectiveProduct.pricePerUnit,
            paymentStatus = paymentStatus.name,
            reason = if (isFreeSale) effectiveProduct.name else "${effectiveProduct.name} ($formattedQty $unitEs)",
            details = if (isFreeSale) {
                "Venta libre • Monto pagado: $${formatAmount(totalCost)} [WhatsApp]"
            } else {
                "$formattedQty $unitEs × $${formatAmount(effectiveProduct.pricePerUnit)}/$unitBaseEs [WhatsApp]"
            }
        )

        val saveResult = repository.addTransactionWithSync(tx)
        return if (saveResult.isSuccess) {
            val savedTx = tx.copy(id = saveResult.getOrNull().orEmpty())
            val updatedProdList = if (matchedProduct == null) {
                dashboardData.investmentProducts + effectiveProduct
            } else {
                dashboardData.investmentProducts
            }
            onDashboardDataMutated?.invoke(
                dashboardData.copy(
                    investmentProducts = updatedProdList,
                    allTransactions = listOf(savedTx) + dashboardData.allTransactions,
                    expenseTransactions = listOf(savedTx) + dashboardData.expenseTransactions
                )
            )
            CommandExecutionResult(
                replyText = if (isFreeSale) {
                    "✅ *Gasto registrado ($statusLabel)*\n" +
                        "• Producto: *${effectiveProduct.name}* (Venta libre)\n" +
                        "• Categoría: *$prodCat*\n" +
                        "• Monto pagado: *$${formatAmount(totalCost)}*\n" +
                        "• Estatus: *$statusLabel*"
                } else {
                    "✅ *Gasto registrado ($statusLabel)*\n" +
                        "• Producto: *${effectiveProduct.name}*\n" +
                        "• Categoría: *$prodCat*\n" +
                        "• Cálculo: *$formattedQty $unitEs* × $${formatAmount(effectiveProduct.pricePerUnit)}/$unitBaseEs = *$${formatAmount(totalCost)}*\n" +
                        "• Estatus: *$statusLabel*"
                },
                actionBadges = listOf(
                    if (isFreeSale) {
                        "GASTO ($statusLabel) • ${effectiveProduct.name} ($prodCat): $${formatAmount(totalCost)}"
                    } else {
                        "GASTO ($statusLabel) • ${effectiveProduct.name} ($prodCat): $${formatAmount(totalCost)} ($formattedQty $unitEs)"
                    }
                )
            )
        } else {
            CommandExecutionResult(
                replyText = "❌ Error al guardar el gasto de ${effectiveProduct.name}: ${saveResult.exceptionOrNull()?.localizedMessage ?: "Error"}",
                isError = true
            )
        }
    }

    /**
     * Executes Pattern 4: "$150 de manteca", "prensado 300", "300 de gasolina", "taxi 25"
     * Does NOT multiply because the explicit total amount is given directly.
     * Always searches Categoría y Productos (`dashboardData.investmentProducts` and `dashboardData.categories`)
     * so products like Gasolina -> Transporte or Queso -> Inversión are saved with their exact database category.
     */
    private suspend fun executeExplicitAmountExpense(
        conceptQuery: String,
        explicitAmount: Double,
        paymentStatus: PaymentStatus,
        dateMillis: Long,
        dashboardData: LedgerDashboardData
    ): CommandExecutionResult {
        val cleanedQuery = formatSmartExpenseConcept(conceptQuery)
        val matchedProduct = findInvestmentProduct(cleanedQuery, dashboardData.investmentProducts)
            ?: findInvestmentProduct(conceptQuery, dashboardData.investmentProducts)
        val predictedPattern = LedgerViewModel.predictExpenseAmount(
            reasonInput = cleanedQuery,
            categoryInput = "",
            patterns = dashboardData.recurringExpensePatterns,
            expenses = dashboardData.expenseTransactions
        )
        val (year, week) = LedgerTransaction.computeYearAndWeek(dateMillis)
        val statusLabel = if (paymentStatus == PaymentStatus.PENDING) "Pendiente" else "Pagado"
        val cleanTitle = matchedProduct?.name?.takeIf { it.isNotBlank() }
            ?: predictedPattern?.reason?.takeIf { it.isNotBlank() && !conceptQuery.contains(" en ", ignoreCase = true) }
            ?: cleanedQuery

        val resolvedCategory = resolveCategoryFromCatalogAndPatterns(
            rawConcept = conceptQuery,
            matchedProduct = matchedProduct,
            matchedPattern = predictedPattern,
            dashboardData = dashboardData,
            userId = currentUserId,
            context = appContext
        )
        val isInvCat = resolvedCategory.equals("Inversión", ignoreCase = true) ||
            resolvedCategory.equals("Investment", ignoreCase = true)

        val isCatalogOrRawProduct = matchedProduct != null ||
            (isKnownProduct(cleanedQuery, dashboardData) &&
                !isDirectAmountOperationalExpense(cleanedQuery, dashboardData) &&
                !isSmartFoodOrPlacePurchase(conceptQuery))

        val tx = if (isCatalogOrRawProduct) {
            val prodName = matchedProduct?.name?.takeIf { it.isNotBlank() } ?: cleanTitle
            val isFreeSale = matchedProduct?.isFreeSale == true
            val unitBase = if (isFreeSale) {
                "venta_libre"
            } else {
                translateUnitToSpanish(matchedProduct?.unit ?: defaultUnitForProduct(normalizePatternText(cleanedQuery)))
            }
            val approxQty = if (matchedProduct != null && !isFreeSale && matchedProduct.pricePerUnit > 0.0) {
                round((explicitAmount / matchedProduct.pricePerUnit) * 100.0) / 100.0
            } else if (isFreeSale) {
                1.0
            } else {
                0.0
            }
            LedgerTransaction(
                userId = currentUserId,
                type = TransactionType.EXPENSE.name,
                dateMillis = dateMillis,
                year = year,
                weekOfYear = week,
                category = resolvedCategory,
                categoryType = if (isInvCat) CategoryType.INVESTMENT.name else CategoryType.CUSTOM.name,
                amount = explicitAmount,
                grossAmount = explicitAmount,
                productId = matchedProduct?.id.orEmpty(),
                productName = prodName,
                productUnit = unitBase,
                productQuantity = approxQty,
                productUnitPrice = if (isFreeSale) explicitAmount else (matchedProduct?.pricePerUnit ?: 0.0),
                paymentStatus = paymentStatus.name,
                reason = prodName,
                details = "Monto directo registrado por mensaje: $${formatAmount(explicitAmount)} ($statusLabel)"
            )
        } else {
            LedgerTransaction(
                userId = currentUserId,
                type = TransactionType.EXPENSE.name,
                dateMillis = dateMillis,
                year = year,
                weekOfYear = week,
                category = resolvedCategory,
                categoryType = if (isInvCat) CategoryType.INVESTMENT.name else CategoryType.CUSTOM.name,
                amount = explicitAmount,
                grossAmount = explicitAmount,
                paymentStatus = paymentStatus.name,
                reason = cleanTitle,
                details = "Gasto registrado por mensaje: $cleanTitle ($${formatAmount(explicitAmount)} • $statusLabel)"
            )
        }

        val saveResult = repository.addTransactionWithSync(tx)
        return if (saveResult.isSuccess) {
            CommandExecutionResult(
                replyText = "✅ *Gasto registrado ($statusLabel)*\n" +
                    "• Concepto: *$cleanTitle*\n" +
                    "• Categoría: *${tx.category}*\n" +
                    "• Monto: *$${formatAmount(explicitAmount)}*\n" +
                    "• Estatus: *$statusLabel*",
                actionBadges = listOf(
                    "GASTO ($statusLabel) • $cleanTitle (${tx.category}): $${formatAmount(explicitAmount)}"
                )
            )
        } else {
            CommandExecutionResult(
                replyText = "❌ Error al registrar el gasto de $cleanTitle: ${saveResult.exceptionOrNull()?.localizedMessage ?: "Error"}",
                isError = true
            )
        }
    }

    /**
     * Executes Pattern 5: Single or Multi-Record Status Update
     * E.g., "pague la manteca y el queso de hoy", "ya pague la manteca de hoy", "pague la manteca de ayer"
     */
    private suspend fun executeStatusUpdateByDate(
        conceptQuery: String,
        newStatus: PaymentStatus,
        targetDateMillis: Long,
        hasExplicitDateWord: Boolean,
        dashboardData: LedgerDashboardData
    ): CommandExecutionResult {
        val concepts = splitStatusUpdateConcepts(conceptQuery)
        if (concepts.isEmpty()) {
            return CommandExecutionResult(
                replyText = "⚠️ Indica qué gasto deseas actualizar (por ejemplo: *\"pague la manteca y el queso de hoy\"*).",
                isError = true
            )
        }

        val statusLabel = if (newStatus == PaymentStatus.PAID) "Pagado" else "Pendiente"
        val updatedItems = mutableListOf<LedgerTransaction>()
        val notFoundConcepts = mutableListOf<String>()
        val alreadyUpdatedIds = mutableSetOf<String>()

        for (rawConcept in concepts) {
            val normConcept = normalizePatternText(rawConcept)
            val candidatesOnDate = dashboardData.allTransactions.filter { tx ->
                tx.id !in alreadyUpdatedIds &&
                    PaymentPlan.isSameCalendarDay(tx.dateMillis, targetDateMillis) &&
                    matchesTransactionConcept(tx, normConcept)
            }

            val targetTx = candidatesOnDate.firstOrNull { it.paymentStatus != newStatus.name }
                ?: candidatesOnDate.firstOrNull()
                ?: if (!hasExplicitDateWord) {
                    dashboardData.allTransactions.firstOrNull { tx ->
                        tx.id !in alreadyUpdatedIds &&
                            tx.paymentStatus != newStatus.name &&
                            matchesTransactionConcept(tx, normConcept)
                    } ?: dashboardData.allTransactions.firstOrNull { tx ->
                        tx.id !in alreadyUpdatedIds &&
                            matchesTransactionConcept(tx, normConcept)
                    }
                } else {
                    null
                }

            if (targetTx != null) {
                val updatedTx = targetTx.copy(paymentStatus = newStatus.name)
                val res = repository.updateTransaction(updatedTx)
                if (res.isSuccess) {
                    alreadyUpdatedIds.add(targetTx.id)
                    updatedItems.add(updatedTx)
                } else {
                    notFoundConcepts.add(capitalizeWords(rawConcept))
                }
            } else {
                notFoundConcepts.add(capitalizeWords(rawConcept))
            }
        }

        if (updatedItems.isEmpty()) {
            val missingStr = notFoundConcepts.joinToString(", ")
            return CommandExecutionResult(
                replyText = "⚠️ No encontré registros de *\"$missingStr\"* con fecha del *${formatReadableDate(targetDateMillis)}*.",
                isError = true
            )
        }

        if (updatedItems.size == 1 && notFoundConcepts.isEmpty()) {
            val single = updatedItems.first()
            val displayTitle = single.productName.ifBlank { single.posName.ifBlank { single.reason.ifBlank { single.category } } }
            return CommandExecutionResult(
                replyText = "✅ *Estatus actualizado a $statusLabel*\n" +
                    "• Registro: *$displayTitle*\n" +
                    "• Fecha: ${formatReadableDate(single.dateMillis)}\n" +
                    "• Monto: *$${formatAmount(single.amount)}*\n" +
                    "• Nuevo estatus: *$statusLabel*",
                actionBadges = listOf(
                    "ESTATUS → $statusLabel • $displayTitle ($${formatAmount(single.amount)})"
                )
            )
        }

        val badges = updatedItems.map { tx ->
            val title = tx.productName.ifBlank { tx.posName.ifBlank { tx.reason.ifBlank { tx.category } } }
            "ESTATUS → $statusLabel • $title ($${formatAmount(tx.amount)})"
        }
        val reply = buildString {
            append("✅ *Se actualizaron ${updatedItems.size} registros a $statusLabel:*\n")
            updatedItems.forEach { tx ->
                val title = tx.productName.ifBlank { tx.posName.ifBlank { tx.reason.ifBlank { tx.category } } }
                append("• *$title* (${formatShortSpanishDate(tx.dateMillis)}) — *$${formatAmount(tx.amount)}* → *$statusLabel*\n")
            }
            if (notFoundConcepts.isNotEmpty()) {
                append("\n⚠️ No se encontró: ${notFoundConcepts.joinToString(", ")}")
            }
        }.trim()

        return CommandExecutionResult(
            replyText = reply,
            actionBadges = badges
        )
    }

    private suspend fun executeDeleteRecord(
        conceptQuery: String,
        targetDateMillis: Long,
        hasExplicitDateWord: Boolean,
        dashboardData: LedgerDashboardData
    ): CommandExecutionResult {
        val normConcept = normalizePatternText(conceptQuery)
        val targetTx = if (normConcept == "ultimo" || normConcept == "ultimo registro" || normConcept == "ultimo gasto" || normConcept == "ultimo ingreso") {
            dashboardData.allTransactions.firstOrNull()
        } else {
            dashboardData.allTransactions.firstOrNull { tx ->
                PaymentPlan.isSameCalendarDay(tx.dateMillis, targetDateMillis) &&
                    matchesTransactionConcept(tx, normConcept)
            } ?: if (!hasExplicitDateWord) {
                dashboardData.allTransactions.firstOrNull { tx ->
                    matchesTransactionConcept(tx, normConcept)
                }
            } else null
        }

        if (targetTx == null) {
            return CommandExecutionResult(
                replyText = "⚠️ No encontré ningún registro de *\"${capitalizeWords(conceptQuery)}\"* para eliminar.",
                isError = true
            )
        }

        val displayTitle = targetTx.productName.ifBlank { targetTx.posName.ifBlank { targetTx.reason.ifBlank { targetTx.category } } }
        val deleteResult = repository.deleteTransaction(targetTx)
        return if (deleteResult.isSuccess) {
            CommandExecutionResult(
                replyText = "🗑️ *Registro eliminado con éxito*\n" +
                    "• Concepto: *$displayTitle*\n" +
                    "• Fecha: ${formatReadableDate(targetTx.dateMillis)}\n" +
                    "• Monto eliminado: *$${formatAmount(targetTx.amount)}*",
                actionBadges = listOf(
                    "ELIMINADO • $displayTitle ($${formatAmount(targetTx.amount)})"
                )
            )
        } else {
            CommandExecutionResult(
                replyText = "❌ Error al eliminar $displayTitle: ${deleteResult.exceptionOrNull()?.localizedMessage ?: "Error"}",
                isError = true
            )
        }
    }

    /**
     * Updates a transaction record of the day (or specified date) with a new amount or quantity,
     * and optionally updates its `paymentStatus` in the same operation
     * (e.g. "el prensado cambio a $200" or "el prensado cambio a $200 y ya lo pague").
     */
    private suspend fun executeEditRecord(
        conceptQuery: String,
        numericValue: Double,
        isExplicitCurrency: Boolean,
        targetDateMillis: Long,
        hasExplicitDateWord: Boolean,
        dashboardData: LedgerDashboardData,
        newPaymentStatusOverride: PaymentStatus? = null
    ): CommandExecutionResult {
        val normConcept = normalizePatternText(conceptQuery)
        val targetTx = dashboardData.allTransactions.firstOrNull { tx ->
            PaymentPlan.isSameCalendarDay(tx.dateMillis, targetDateMillis) &&
                matchesTransactionConcept(tx, normConcept)
        } ?: if (!hasExplicitDateWord) {
            dashboardData.allTransactions.firstOrNull { tx ->
                matchesTransactionConcept(tx, normConcept)
            }
        } else null

        if (targetTx == null) {
            return CommandExecutionResult(
                replyText = "⚠️ No encontré ningún registro del día para *\"${capitalizeWords(conceptQuery)}\"* que pueda actualizar.",
                isError = true
            )
        }

        val previousAmount = targetTx.amount
        val isPos = targetTx.type == TransactionType.INCOME.name &&
            (targetTx.categoryType == CategoryType.POS.name || targetTx.posName.isNotBlank())
        val isProduct = targetTx.type == TransactionType.EXPENSE.name &&
            targetTx.productName.isNotBlank() && targetTx.productUnitPrice > 0.0

        val effectivePaymentStatus = newPaymentStatusOverride?.name ?: targetTx.paymentStatus

        val updatedTx = when {
            isPos && !isExplicitCurrency && numericValue < 200.0 -> {
                val newPieces = numericValue.toLong()
                val unitPrice = targetTx.posUnitPrice.takeIf { it > 0.0 } ?: 15.0
                val newGross = newPieces * unitPrice
                val newNet = (newGross - targetTx.deductedExpenseAmount).coerceAtLeast(0.0)
                targetTx.copy(
                    gorditasSold = newPieces,
                    grossAmount = newGross,
                    amount = newNet,
                    paymentStatus = effectivePaymentStatus,
                    reason = "Venta: ${targetTx.posName} ($newPieces pzas)",
                    details = "[Enviadas: $newPieces] Venta actualizada: $newPieces × $${formatAmount(unitPrice)} = $${formatAmount(newGross)}"
                )
            }
            isProduct && !isExplicitCurrency && numericValue < 50.0 -> {
                val newTotal = round(numericValue * targetTx.productUnitPrice * 100.0) / 100.0
                val unitEs = translateUnitToSpanish(targetTx.productUnit, numericValue)
                val qtyStr = if (numericValue % 1.0 == 0.0) numericValue.toLong().toString() else numericValue.toString()
                targetTx.copy(
                    productQuantity = numericValue,
                    grossAmount = newTotal,
                    amount = newTotal,
                    paymentStatus = effectivePaymentStatus,
                    reason = "${targetTx.productName} ($qtyStr $unitEs)"
                )
            }
            else -> {
                targetTx.copy(
                    amount = numericValue,
                    grossAmount = numericValue,
                    paymentStatus = effectivePaymentStatus
                )
            }
        }

        val displayTitle = updatedTx.productName.ifBlank { updatedTx.posName.ifBlank { updatedTx.reason.ifBlank { updatedTx.category } } }
        val statusLabel = if (updatedTx.paymentStatus == PaymentStatus.PAID.name) "Pagado" else "Pendiente"
        val result = repository.updateTransaction(updatedTx)
        return if (result.isSuccess) {
            val badgeText = if (newPaymentStatusOverride != null) {
                "ACTUALIZADO Y ${statusLabel.uppercase()} • $displayTitle: $${formatAmount(updatedTx.amount)}"
            } else {
                "EDITADO • $displayTitle: $${formatAmount(previousAmount)} → $${formatAmount(updatedTx.amount)}"
            }
            CommandExecutionResult(
                replyText = buildString {
                    append("✅ *Registro del día actualizado con éxito*\n")
                    append("• Concepto: *$displayTitle*\n")
                    append("• Fecha: ${formatReadableDate(updatedTx.dateMillis)}\n")
                    append("• Monto anterior: $${formatAmount(previousAmount)} → *Nuevo monto: $${formatAmount(updatedTx.amount)}*\n")
                    if (newPaymentStatusOverride != null) {
                        append("• Nuevo estatus: *$statusLabel*")
                    } else {
                        append("• Estatus: *$statusLabel*")
                    }
                },
                actionBadges = listOf(badgeText)
            )
        } else {
            CommandExecutionResult(
                replyText = "❌ Error al actualizar $displayTitle: ${result.exceptionOrNull()?.localizedMessage ?: "Error"}",
                isError = true
            )
        }
    }

    private fun tryAiStructuredExecution(
        rawMessage: String,
        customPrompts: List<CustomAssistantPrompt>,
        dashboardData: LedgerDashboardData,
        config: WhatsAppConnectionConfig,
        nowMillis: Long
    ): CommandExecutionResult {
        return buildHelpFallbackResult(rawMessage)
    }

    private fun buildHelpFallbackResult(rawMessage: String): CommandExecutionResult {
        return CommandExecutionResult(
            replyText = "🤖 No pude identificar una instrucción en: *\"$rawMessage\"*.\n\n" +
                "Ejemplos compatibles:\n" +
                "• *\"jaco 48, jacobo 60, Colonia 64\"* (ventas por punto separadas)\n" +
                "• *\"El prensado ahora cuesta \$280\"* (actualizar precio de producto)\n" +
                "• *\"el prensado cambio a \$200 y ya lo pague\"* (actualizar registro del día y estatus)\n" +
                "• *\"cuanto gaste en gasolina esta semana\"* (funciones avanzadas)\n" +
                "• *\"que pagos tengo sin pagar hoy\"*",
            isError = true
        )
    }

    enum class PeriodFilter {
        TODAY,
        YESTERDAY,
        THIS_WEEK,
        LAST_WEEK,
        THIS_MONTH,
        LAST_MONTH,
        ALL
    }

    enum class RecordKindFilter {
        EXPENSE,
        INCOME,
        NET_BALANCE,
        ALL
    }

    data class PeriodAggregationSpec(
        val targetConcept: String?,
        val period: PeriodFilter,
        val recordKind: RecordKindFilter,
        val includeDetail: Boolean = true
    )

    data class DayRecordChangeSpec(
        val conceptQuery: String,
        val newAmount: Double,
        val isExplicitCurrency: Boolean,
        val newPaymentStatus: PaymentStatus?
    )

    data class PosDeliveryItem(
        val rawPosName: String,
        val piecesSent: Long
    )

    data class PosSettlementSpec(
        val rawPosName: String,
        val leftoverPieces: Long,
        val expenseAmount: Double,
        val expenseReason: String
    )

    data class MarkPaidCommandSpec(
        val conceptQuery: String,
        val isAllInvestmentsOfDay: Boolean = false
    )

    companion object {
        private const val TAG = "WhatsAppCmdProcessor"

        // Known Points of Sale (Jaco and Jacobo are strictly separate!)
        private val KNOWN_POS_KEYWORDS = setOf(
            "colonia", "colona", "colina", "jaco", "jacobo", "josue", "ruth", "chevy",
            "centro", "norte", "sur", "puesto", "sucursal"
        )

        // IMPORTANT: "jaco" and "jacobo" are in SEPARATE sets so they are never treated as the same POS!
        private val POS_ALIAS_GROUPS = listOf(
            setOf("jaco"),
            setOf("jacobo"),
            setOf("colonia", "la colonia", "colona", "la colona", "colina", "la colina"),
            setOf("josue", "josué"),
            setOf("ruth"),
            setOf("chevy")
        )

        // Raw material investment products measured by weight/volume/package/sack
        private val KNOWN_PRODUCT_KEYWORDS = setOf(
            "manteca", "harina", "aceite", "queso", "leche", "bolsa", "bolsas",
            "azucar", "sal", "huevo", "carne", "pollo",
            "chicharron", "frijol", "chile", "tomate", "cebolla", "nopales",
            "papel", "servilleta", "servilletas", "refresco", "maiz",
            "masa", "plastico", "aluminio", "salsa", "crema", "chorizo"
        )

        // Operational / service expenses where the number represents the direct amount in pesos ($)
        private val DIRECT_AMOUNT_EXPENSE_KEYWORDS = setOf(
            "prensado", "taxi", "uber", "didi", "flete", "pasaje", "envio",
            "gas", "gasolina", "lena", "carbon", "luz", "renta", "agua",
            "internet", "telefono", "sueldo", "raya", "ayudante", "limpieza",
            "basura", "mantenimiento", "reparacion", "mandado", "comision"
        )

        /**
         * Extracts a product price update command from any natural phrasing:
         * - "El prensado ahora cuesta $280" / "el prensado ahora cuesta 280"
         * - "la manteca ahora vale $48" / "el queso cuesta $115 ahora"
         * - "el precio del prensado ahora es $280" / "el precio de la manteca subio a $48"
         * - "cambiar precio de prensado a $280" / "actualizar precio de manteca a $48"
         */
        fun extractProductPriceUpdate(rawMessage: String): Pair<String, Double>? {
            val norm = normalizePatternText(rawMessage).trim('?', '¿', '!', '¡', '.', ',')
            val patterns = listOf(
                // "el prensado ahora cuesta $280" / "la manteca ahora vale 48" / "el maiz ahora esta en $380"
                Regex("""^(?:el\s+|la\s+|los\s+|las\s+)?(?:producto\s+|insumo\s+)?(.+?)\s+(?:ahora\s+)?(?:cuesta|vale|esta\s+en|esta\s+a)\s+(?:ahora\s+)?\$?\s*(\d+(?:\.\d+)?)(?:\s*pesos)?(?:\s+ahora)?$"""),
                // "ahora el prensado cuesta $280"
                Regex("""^ahora\s+(?:el\s+|la\s+|los\s+|las\s+)?(.+?)\s+(?:cuesta|vale|esta\s+en|es\s+de)\s+\$?\s*(\d+(?:\.\d+)?)(?:\s*pesos)?$"""),
                // "el precio del prensado ahora es $280" / "el precio de la manteca cambio a $48" / "el precio del queso subio a $115"
                Regex("""^(?:el\s+)?(?:nuevo\s+)?precio\s+(?:de\s+el|del|de\s+la|de\s+los|de\s+las|de)\s+(.+?)\s+(?:ahora\s+)?(?:es\s+de|es|cambio\s+a|subio\s+a|bajo\s+a|quedo\s+en|cuesta)\s+\$?\s*(\d+(?:\.\d+)?)(?:\s*pesos)?$"""),
                // "cambiar/actualizar/modificar precio del prensado a $280"
                Regex("""^(?:cambiar|cambia|actualizar|actualiza|modificar|modifica|poner|pon)\s+(?:el\s+)?precio\s+(?:de\s+el|del|de\s+la|de)\s+(.+?)\s+a\s+\$?\s*(\d+(?:\.\d+)?)(?:\s*pesos)?$"""),
                // "el prensado subio de precio a $280" / "la manteca bajo de precio a $42"
                Regex("""^(?:el\s+|la\s+|los\s+|las\s+)?(.+?)\s+(?:subio|bajo)\s+de\s+precio\s+a\s+\$?\s*(\d+(?:\.\d+)?)(?:\s*pesos)?$""")
            )

            for (regex in patterns) {
                val match = regex.find(norm) ?: continue
                val rawProd = match.groupValues[1]
                    .replace(Regex("""\bahora\b"""), "")
                    .replace(Regex("""^(?:el|la|los|las|de|del)\s+"""), "")
                    .trim()
                val newPrice = match.groupValues[2].toDoubleOrNull() ?: 0.0
                if (rawProd.isNotBlank() && newPrice > 0.0) {
                    return rawProd to newPrice
                }
            }
            return null
        }

        /**
         * Extracts a day-record modification command (and optional status change) from natural phrasing:
         * - "el prensado cambio a $200"
         * - "el prensado cambio a $200 y ya lo pague"
         * - "la manteca de hoy cambio a $180 y ya la pague"
         * - "el registro del prensado cambio a $200"
         * - "editar el prensado a $200 y ya lo pague"
         * - "modificar manteca de hoy a $180"
         */
        fun extractDayRecordChangeCommand(rawMessage: String): DayRecordChangeSpec? {
            val norm = normalizePatternText(rawMessage).trim('?', '¿', '!', '¡', '.', ',')
            // Make sure we don't intercept a catalog price update ("el precio de X cambio a $280" / "ahora cuesta")
            if (norm.contains("precio") || norm.contains("ahora cuesta") || norm.contains("cuesta ahora") || norm.contains("ahora vale")) {
                return null
            }

            val alsoPaid = hasExplicitPaidConfirmation(norm)
            val alsoPending = Regex("""\b(?:dejar\s+pendiente|quedo\s+pendiente|a\s+pendiente)\b""").containsMatchIn(norm) ||
                norm.endsWith(" pendiente")

            val newPaymentStatus = when {
                alsoPaid -> PaymentStatus.PAID
                alsoPending -> PaymentStatus.PENDING
                else -> null
            }

            // Strip trailing payment confirmation clause so we can cleanly extract concept + new amount
            val withoutPaidTail = norm
                .replace(
                    Regex("""\s*(?:y\s+|,\s*)?(?:ya\s+)?(?:lo\s+|la\s+|los\s+|las\s+|se\s+)?(?:pague|pagamos|pago|liquide|salde|quedo\s+pagad[oa]|marcar\s+pagad[oa]|pagad[oa])\s*$"""),
                    ""
                )
                .replace(
                    Regex("""\s*(?:y\s+|,\s*)?(?:dejar\s+pendiente|quedo\s+pendiente|pendiente)\s*$"""),
                    ""
                )
                .trim()

            val patterns = listOf(
                // "el prensado cambio a $200", "el prensado de hoy paso a $200", "el prensado quedo en $200"
                Regex("""^(?:el\s+|la\s+|los\s+|las\s+)?(?:registro\s+de\s+|gasto\s+de\s+|venta\s+de\s+)?(.+?)\s+(?:cambio\s+a|cambia\s+a|paso\s+a|quedo\s+en|se\s+modifico\s+a|se\s+actualizo\s+a|subio\s+a|bajo\s+a)\s+\$?\s*(\d+(?:\.\d+)?)(?:\s*pesos)?$"""),
                // "editar/modificar/cambiar/ajustar el prensado a $200"
                Regex("""^(?:editar|edita|modificar|modifica|cambiar|cambia|ajustar|ajusta|actualizar|actualiza)\s+(?:el\s+|la\s+|los\s+|las\s+)?(?:registro\s+de\s+|gasto\s+de\s+)?(.+?)\s+a\s+\$?\s*(\d+(?:\.\d+)?)(?:\s*pesos)?$""")
            )

            for (regex in patterns) {
                val match = regex.find(withoutPaidTail) ?: continue
                val rawConcept = stripRelativeDateWords(match.groupValues[1])
                    .replace(Regex("""^(?:el|la|los|las|de|del|en)\s+"""), "")
                    .trim()
                val newAmount = match.groupValues[2].toDoubleOrNull() ?: 0.0
                val isExplicitCurrency = rawMessage.contains("$") ||
                    norm.contains("pesos") ||
                    norm.contains("cambio a") ||
                    norm.contains("quedo en") ||
                    newAmount >= 80.0
                if (rawConcept.isNotBlank() && newAmount > 0.0) {
                    return DayRecordChangeSpec(
                        conceptQuery = rawConcept,
                        newAmount = newAmount,
                        isExplicitCurrency = isExplicitCurrency,
                        newPaymentStatus = newPaymentStatus
                    )
                }
            }
            return null
        }

        fun hasExplicitPaidConfirmation(norm: String): Boolean {
            val cleaned = norm.replace(Regex("""[()\[\],;.]"""), " ").replace(Regex("""\s+"""), " ").trim()
            return Regex(
                """\b(?:ya\s+lo\s+pague|ya\s+la\s+pague|ya\s+los\s+pague|ya\s+las\s+pague|ya\s+se\s+pago|ya\s+pague|y\s+lo\s+pague|y\s+la\s+pague|y\s+pague|y\s+se\s+pago|quedo\s+pagad[oa]|y\s+pagad[oa]|pague|pagado|pagada|paid)\b"""
            ).containsMatchIn(cleaned) || cleaned.endsWith(" pagado") || cleaned.endsWith(" pagada") || cleaned.endsWith(" paid")
        }

        /**
         * Normalizes common Spanish typing typos in user-written function instructions
         * (e.g. "duna el total de los gastos fe gasolina de esta semana" -> "suma el total de los gastos de gasolina de esta semana").
         */
        fun normalizeTyposInInstruction(normText: String): String {
            return normText
                .replace(Regex("""\bduna\b"""), "suma")
                .replace(Regex("""\bsunar\b"""), "sumar")
                .replace(Regex("""\bfe\b"""), "de")
                .replace(Regex("""\bmuesra\b"""), "muestra")
                .replace(Regex("""\bdetaye\b"""), "detalle")
                .replace(Regex("""\bgasata\b"""), "gasto")
        }

        /**
         * Determines whether a user's `expectedResponseTemplate` is an Advanced Function Instruction
         * (telling the assistant how to calculate/filter/respond) vs a literal text template.
         */
        fun isDynamicFunctionInstruction(normInstruction: String, rawTemplate: String): Boolean {
            if (rawTemplate.contains("{{") && rawTemplate.contains("}}")) return false
            val instructionCues = listOf(
                "suma ", "sumar ", "suma el total", "calcula", "calcular",
                "muestra el detalle", "mostrar el detalle", "muestra la lista",
                "muestra los ", "muestra las ", "lista los ", "listar ",
                "desglosa", "busca ", "buscar ", "filtra ", "filtrar ",
                "total de los gastos", "total de gastos", "total de las ventas", "total de ventas",
                "actualiza ", "actualizar ", "cambia ", "cambiar ", "modifica "
            )
            return instructionCues.any { normInstruction.contains(it) }
        }

        /**
         * Extracts a built-in or dynamic period aggregation query from natural questions like:
         * - "cuanto gaste en gasolina esta semana"
         * - "cuanto gaste en manteca este mes"
         * - "total de gastos de gasolina esta semana"
         * - "cuanto vendi en colonia esta semana"
         * - "cuanto llevamos de gastos esta semana"
         */
        fun extractPeriodAggregationQuery(normInput: String): PeriodAggregationSpec? {
            val norm = normalizeTyposInInstruction(normInput.trim('?', '¿', '!', '¡', '.', ','))
            val period = detectPeriodFromText(norm) ?: return null

            // Check if it's a question/summary about expenses or sales in that period
            val patterns = listOf(
                // "cuanto gaste en gasolina esta semana" / "cuanto hemos gastado en gasolina esta semana"
                Regex("""^(?:cuanto\s+)?(?:gaste|gastamos|he\s+gastado|llevamos\s+de\s+gasto[s]?|total\s+de\s+gastos?|gastos?)\s+(?:en\s+|de\s+|del\s+|de\s+la\s+|por\s+)?(.+?)$"""),
                // "cuanto vendi en colonia esta semana" / "ventas de jaco esta semana"
                Regex("""^(?:cuanto\s+)?(?:vendi|vendimos|he\s+vendido|llevamos\s+de\s+venta[s]?|total\s+de\s+ventas?|ventas?|ingresos?)\s+(?:en\s+|de\s+|del\s+|de\s+la\s+)?(.+?)$"""),
                // "cuanto gaste esta semana en gasolina"
                Regex("""^(?:cuanto\s+)?(?:gaste|gastamos|gastos?)\s+(?:esta\s+semana|la\s+semana\s+pasada|este\s+mes|el\s+mes\s+pasado|hoy|ayer)\s+(?:en\s+|de\s+|por\s+)(.+?)$""")
            )

            val isIncome = norm.contains("vendi") || norm.contains("venta") || norm.contains("ingreso")
            val recordKind = if (isIncome) RecordKindFilter.INCOME else RecordKindFilter.EXPENSE

            for (regex in patterns) {
                val match = regex.find(norm) ?: continue
                val rawConcept = stripPeriodWords(match.groupValues[1])
                    .replace(Regex("""^(?:en|de|del|la|el|los|las|por)\s+"""), "")
                    .trim()
                return PeriodAggregationSpec(
                    targetConcept = rawConcept.ifBlank { null },
                    period = period,
                    recordKind = recordKind,
                    includeDetail = true
                )
            }

            // General period totals: "cuanto gaste esta semana" / "cuanto vendi esta semana"
            if (Regex("""^(?:cuanto\s+)?(?:gaste|gastamos|llevamos\s+de\s+gastos?|total\s+de\s+gastos?)\s*(?:esta\s+semana|la\s+semana\s+pasada|este\s+mes|el\s+mes\s+pasado|hoy|ayer)$""").containsMatchIn(norm)) {
                return PeriodAggregationSpec(
                    targetConcept = null,
                    period = period,
                    recordKind = RecordKindFilter.EXPENSE,
                    includeDetail = true
                )
            }
            if (Regex("""^(?:cuanto\s+)?(?:vendi|vendimos|llevamos\s+de\s+ventas?|total\s+de\s+ventas?)\s*(?:esta\s+semana|la\s+semana\s+pasada|este\s+mes|el\s+mes\s+pasado|hoy|ayer)$""").containsMatchIn(norm)) {
                return PeriodAggregationSpec(
                    targetConcept = null,
                    period = period,
                    recordKind = RecordKindFilter.INCOME,
                    includeDetail = true
                )
            }

            return null
        }

        fun extractPeriodAggregationFromInstruction(
            normMessage: String,
            normTrigger: String,
            normInstruction: String,
            matchedEntity: String?
        ): PeriodAggregationSpec {
            val period = detectPeriodFromText(normMessage)
                ?: detectPeriodFromText(normInstruction)
                ?: detectPeriodFromText(normTrigger)
                ?: PeriodFilter.THIS_WEEK

            val recordKind = when {
                normInstruction.contains("menos el total de gastos") ||
                    normInstruction.contains("balance") ||
                    normInstruction.contains("utilidad") ||
                    normInstruction.contains("ganancia") -> RecordKindFilter.NET_BALANCE
                normInstruction.contains("venta") || normInstruction.contains("vendi") ||
                    normInstruction.contains("ingreso") || normTrigger.contains("vendi") -> RecordKindFilter.INCOME
                else -> RecordKindFilter.EXPENSE
            }

            val concept = matchedEntity?.takeIf { it.isNotBlank() }
                ?: extractPeriodAggregationQuery(normMessage)?.targetConcept
                ?: extractConceptFromFunctionInstruction(normInstruction, normTrigger)

            val includeDetail = normInstruction.contains("detalle") ||
                normInstruction.contains("lista") ||
                normInstruction.contains("desglos") ||
                normInstruction.contains("movimientos") ||
                !normInstruction.contains("solo el total")

            return PeriodAggregationSpec(
                targetConcept = concept,
                period = period,
                recordKind = recordKind,
                includeDetail = includeDetail
            )
        }

        private fun extractConceptFromFunctionInstruction(normInstruction: String, normTrigger: String): String? {
            // E.g. "suma el total de los gastos de gasolina de esta semana y muestra el detalle"
            val instructionRegex = Regex(
                """(?:gastos?|ventas?|ingresos?|compras?|registros?)\s+(?:de\s+|en\s+|del\s+|de\s+la\s+)(.+?)(?:\s+de\s+esta\s+semana|\s+esta\s+semana|\s+de\s+este\s+mes|\s+este\s+mes|\s+de\s+hoy|\s+hoy|\s+de\s+ayer|\s+ayer|\s+y\s+muestra|\s+y\s+lista|$)"""
            )
            val fromInstr = instructionRegex.find(normInstruction)?.groupValues?.get(1)?.trim()
            if (!fromInstr.isNullOrBlank() &&
                fromInstr !in setOf("este concepto", "ese concepto", "este producto", "este punto", "esta semana", "este mes", "hoy")
            ) {
                return stripPeriodWords(fromInstr)
            }
            return extractPeriodAggregationQuery(normTrigger)?.targetConcept
        }

        fun detectPeriodFromText(norm: String): PeriodFilter? {
            return when {
                norm.contains("semana pasada") || norm.contains("semana anterior") -> PeriodFilter.LAST_WEEK
                norm.contains("esta semana") || norm.contains("semana actual") || norm.contains("en la semana") || norm.contains("de la semana") -> PeriodFilter.THIS_WEEK
                norm.contains("mes pasado") || norm.contains("mes anterior") -> PeriodFilter.LAST_MONTH
                norm.contains("este mes") || norm.contains("mes actual") || norm.contains("en el mes") || norm.contains("del mes") -> PeriodFilter.THIS_MONTH
                norm.contains("ayer") -> PeriodFilter.YESTERDAY
                norm.contains("hoy") || norm.contains("del dia") -> PeriodFilter.TODAY
                else -> null
            }
        }

        private fun stripPeriodWords(text: String): String {
            return text
                .replace(Regex("""\b(?:de\s+|en\s+)?(?:esta\s+semana|la\s+semana\s+pasada|semana\s+pasada|semana\s+actual|en\s+la\s+semana|de\s+la\s+semana)\b"""), "")
                .replace(Regex("""\b(?:de\s+|en\s+)?(?:este\s+mes|el\s+mes\s+pasado|mes\s+pasado|mes\s+actual|en\s+el\s+mes|del\s+mes)\b"""), "")
                .replace(Regex("""\b(?:de\s+|del\s+)?(?:hoy|ayer|antier|anteayer|dia)\b"""), "")
                .trim()
        }

        fun filterTransactionsByPeriod(
            transactions: List<LedgerTransaction>,
            period: PeriodFilter,
            nowMillis: Long
        ): List<LedgerTransaction> {
            return when (period) {
                PeriodFilter.TODAY -> transactions.filter {
                    PaymentPlan.isSameCalendarDay(it.dateMillis, nowMillis)
                }
                PeriodFilter.YESTERDAY -> {
                    val yesterday = offsetDaysMillis(nowMillis, -1)
                    transactions.filter {
                        PaymentPlan.isSameCalendarDay(it.dateMillis, yesterday)
                    }
                }
                PeriodFilter.THIS_WEEK -> {
                    val (startMs, endMs) = getWeekBoundsMillis(nowMillis, weekOffset = 0)
                    val (targetYear, targetWeek) = LedgerTransaction.computeYearAndWeek(nowMillis)
                    transactions.filter { tx ->
                        val normDate = PaymentPlan.normalizeCalendarDateMillis(tx.dateMillis)
                        normDate in startMs..endMs || (tx.year == targetYear && tx.weekOfYear == targetWeek)
                    }
                }
                PeriodFilter.LAST_WEEK -> {
                    val lastWeekRef = offsetDaysMillis(nowMillis, -7)
                    val (startMs, endMs) = getWeekBoundsMillis(nowMillis, weekOffset = -1)
                    val (targetYear, targetWeek) = LedgerTransaction.computeYearAndWeek(lastWeekRef)
                    transactions.filter { tx ->
                        val normDate = PaymentPlan.normalizeCalendarDateMillis(tx.dateMillis)
                        normDate in startMs..endMs || (tx.year == targetYear && tx.weekOfYear == targetWeek)
                    }
                }
                PeriodFilter.THIS_MONTH -> {
                    val calNow = Calendar.getInstance().apply {
                        timeInMillis = PaymentPlan.normalizeCalendarDateMillis(nowMillis)
                    }
                    val targetYear = calNow.get(Calendar.YEAR)
                    val targetMonth = calNow.get(Calendar.MONTH)
                    transactions.filter { tx ->
                        val c = Calendar.getInstance().apply {
                            timeInMillis = PaymentPlan.normalizeCalendarDateMillis(tx.dateMillis)
                        }
                        c.get(Calendar.YEAR) == targetYear && c.get(Calendar.MONTH) == targetMonth
                    }
                }
                PeriodFilter.LAST_MONTH -> {
                    val calPrev = Calendar.getInstance().apply {
                        timeInMillis = PaymentPlan.normalizeCalendarDateMillis(nowMillis)
                        add(Calendar.MONTH, -1)
                    }
                    val targetYear = calPrev.get(Calendar.YEAR)
                    val targetMonth = calPrev.get(Calendar.MONTH)
                    transactions.filter { tx ->
                        val c = Calendar.getInstance().apply {
                            timeInMillis = PaymentPlan.normalizeCalendarDateMillis(tx.dateMillis)
                        }
                        c.get(Calendar.YEAR) == targetYear && c.get(Calendar.MONTH) == targetMonth
                    }
                }
                PeriodFilter.ALL -> transactions
            }
        }

        private fun getWeekBoundsMillis(nowMillis: Long, weekOffset: Int): Pair<Long, Long> {
            val cal = Calendar.getInstance().apply {
                timeInMillis = PaymentPlan.normalizeCalendarDateMillis(nowMillis)
                add(Calendar.WEEK_OF_YEAR, weekOffset)
                val dow = get(Calendar.DAY_OF_WEEK)
                val diffToMonday = if (dow == Calendar.SUNDAY) -6 else Calendar.MONDAY - dow
                add(Calendar.DAY_OF_YEAR, diffToMonday)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val startOfMonday = cal.timeInMillis
            cal.add(Calendar.DAY_OF_YEAR, 6)
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 999)
            val endOfSunday = cal.timeInMillis
            return startOfMonday to endOfSunday
        }

        private fun formatPeriodDisplayLabel(period: PeriodFilter, nowMillis: Long): String {
            return when (period) {
                PeriodFilter.TODAY -> "hoy (${formatShortSpanishDate(nowMillis)})"
                PeriodFilter.YESTERDAY -> "ayer (${formatShortSpanishDate(offsetDaysMillis(nowMillis, -1))})"
                PeriodFilter.THIS_WEEK -> "esta semana"
                PeriodFilter.LAST_WEEK -> "la semana pasada"
                PeriodFilter.THIS_MONTH -> "este mes"
                PeriodFilter.LAST_MONTH -> "el mes pasado"
                PeriodFilter.ALL -> "todo el historial"
            }
        }

        fun formatDayAndShortDate(millis: Long): String {
            val normalized = PaymentPlan.normalizeCalendarDateMillis(millis)
            val cal = Calendar.getInstance().apply { timeInMillis = normalized }
            val dayName = when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> "Lun"
                Calendar.TUESDAY -> "Mar"
                Calendar.WEDNESDAY -> "Mié"
                Calendar.THURSDAY -> "Jue"
                Calendar.FRIDAY -> "Vie"
                Calendar.SATURDAY -> "Sáb"
                else -> "Dom"
            }
            return "$dayName ${formatShortSpanishDate(normalized)}"
        }

        fun formatDayOfWeekAndDate(millis: Long): String {
            val normalized = PaymentPlan.normalizeCalendarDateMillis(millis)
            val cal = Calendar.getInstance().apply { timeInMillis = normalized }
            val dayName = when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> "lunes"
                Calendar.TUESDAY -> "martes"
                Calendar.WEDNESDAY -> "miércoles"
                Calendar.THURSDAY -> "jueves"
                Calendar.FRIDAY -> "viernes"
                Calendar.SATURDAY -> "sábado"
                else -> "domingo"
            }
            val day = cal.get(Calendar.DAY_OF_MONTH)
            val monthNames = arrayOf(
                "enero", "febrero", "marzo", "abril", "mayo", "junio",
                "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre"
            )
            val monthName = monthNames[cal.get(Calendar.MONTH).coerceIn(0, 11)]
            return "$dayName $day de $monthName"
        }

        /**
         * Detects any natural variation of asking what payments or expenses are unpaid/pending.
         */
        fun isUnpaidPaymentsQuery(normInput: String): Boolean {
            val norm = normInput.trim('?', '¿', '!', '¡', '.', ',')
            if (Regex("""\d+""").containsMatchIn(norm)) return false
            if (norm.startsWith("dejar pendiente") || norm.startsWith("marcar pendiente") || norm.startsWith("cambiar a pendiente")) {
                return false
            }

            val hasUnpaidPhrase = norm.contains("sin pagar") ||
                norm.contains("por pagar") ||
                norm.contains("falta pagar") ||
                norm.contains("faltan por pagar") ||
                norm.contains("pendiente") ||
                norm.contains("pendientes") ||
                norm.contains("que debo") ||
                norm.contains("cuanto debo") ||
                norm.contains("cuentas por pagar")

            val hasQuestionOrListCue = norm.contains("que ") ||
                norm.contains("cual") ||
                norm.contains("cuales") ||
                norm.contains("cuanto") ||
                norm.contains("tengo") ||
                norm.contains("hay") ||
                norm.contains("lista") ||
                norm.contains("mostrar") ||
                norm.contains("ver ") ||
                norm.startsWith("pagos") ||
                norm.startsWith("gastos") ||
                norm.startsWith("pendientes")

            return hasUnpaidPhrase && hasQuestionOrListCue
        }

        /**
         * Extracts the product/expense name from any natural variation of asking when something
         * was last bought/purchased/registered.
         */
        fun extractLastPurchaseTarget(normInput: String): String? {
            val norm = normInput.trim('?', '¿', '!', '¡', '.', ',')
            val patterns = listOf(
                Regex("""(?:cuando\s+fue\s+)?(?:la\s+)?ultima\s+vez\s+que\s+(?:compre|compramos|pedi|gaste\s+en|pague|registre)\s+(?:el\s+|la\s+|los\s+|las\s+|un\s+|una\s+)?(.+)$"""),
                Regex("""^cuando\s+(?:compre|compramos|pedi)\s+(?:el\s+|la\s+|los\s+|las\s+)?(.+?)(?:\s+por\s+ultima\s+vez)?$"""),
                Regex("""^(?:fecha\s+de\s+)?(?:la\s+)?ultima\s+compra\s+de\s+(?:el\s+|la\s+)?(.+)$"""),
                Regex("""^ultimo\s+(?:gasto|registro|pedido)\s+de\s+(?:el\s+|la\s+)?(.+)$""")
            )
            for (regex in patterns) {
                val match = regex.find(norm)
                if (match != null) {
                    val extracted = match.groupValues[1]
                        .replace(Regex("""\bpor\s+ultima\s+vez\b"""), "")
                        .trim()
                    if (extracted.isNotBlank()) return extracted
                }
            }
            return null
        }

        /**
         * Splits a status update target phrase like "la manteca y el queso" into ["manteca", "queso"].
         */
        fun splitStatusUpdateConcepts(rawConceptsText: String): List<String> {
            val cleaned = stripRelativeDateWords(rawConceptsText)
            if (cleaned.isBlank()) return emptyList()

            return cleaned
                .split(Regex("""(?:,|;|\s+(?:y|e)\s+)""", RegexOption.IGNORE_CASE))
                .map { item ->
                    item.trim()
                        .replace(Regex("""^(?:ya\s+)?(?:pague|pagamos|liquide|liquidamos|salde|cubri)\s+""", RegexOption.IGNORE_CASE), "")
                        .replace(Regex("""^(?:el|la|los|las|lo\s+de|de|del|un|una)\s+""", RegexOption.IGNORE_CASE), "")
                        .trim()
                }
                .filter { it.isNotBlank() }
        }

        /**
         * Splits a single WhatsApp message into 1..N atomic commands so the user can send
         * 2, 3, 5, 6, or 7+ records in a single line (e.g. "jaco 48, jacobo 60" or
         * "prensado 300, manteca 1.7 y 5 de leche"), while keeping single sentences like
         * "El prensado ahora cuesta $280", "el prensado cambio a $200 y ya lo pague",
         * "en la colonia quedaron 15 y pago 25 de taxi", and "pague la manteca y el queso de hoy"
         * intact as 1 atomic command.
         */
        fun splitIntoAtomicCommands(rawMessage: String): List<String> {
            val trimmed = rawMessage.trim()
            if (trimmed.isBlank()) return emptyList()

            val norm = normalizePatternText(trimmed)

            // 1. Keep queries, command list help, weekly summary, payment plan creation, payment plan contributions, and batch POS sales intact as 1 command
            if (isCommandsHelpQuery(norm) ||
                isUnpaidPaymentsQuery(norm) ||
                isTodayContributionsQuery(norm) ||
                isWeeklySummaryTicketQuery(norm) ||
                isDailySummaryTicketQuery(norm) ||
                isBatchPosSalesOkMessage(trimmed) ||
                isNewPaymentPlanCommand(trimmed) ||
                extractPaymentPlanContributions(trimmed).isNotEmpty() ||
                extractLastPurchaseTarget(norm) != null ||
                extractPeriodAggregationQuery(norm) != null ||
                trimmed.endsWith("?")
            ) {
                return listOf(trimmed)
            }

            // 2. Keep product price updates ("El prensado ahora cuesta $280") and record change sentences
            //    ("el prensado cambio a $200 y ya lo pague") intact as 1 command
            if (extractProductPriceUpdate(trimmed) != null || extractDayRecordChangeCommand(trimmed) != null) {
                return listOf(trimmed)
            }

            // 3. Keep status update sentences ("pague la manteca y el queso de hoy") intact as 1 command
            val isStatusUpdateSentence = Regex(
                """^(?:ya\s+)?(?:pague|pagamos|liquide|liquidamos|salde|cubri|marcar\s+pagado|cambiar\s+a\s+pagado|dejar\s+pendiente|marcar\s+pendiente|cambiar\s+a\s+pendiente)\b""",
                RegexOption.IGNORE_CASE
            ).containsMatchIn(norm) && !norm.any { it.isDigit() }
            if (isStatusUpdateSentence) {
                return listOf(trimmed)
            }

            // 4. Keep single POS settlement sentence without commas separating other POS settlements intact
            val isSingleSettlement = norm.contains(Regex("""\b(quedaron|sobraron|regresaron|devolvieron|quedo)\b""")) &&
                !trimmed.contains(";") &&
                !trimmed.contains("\n") &&
                !Regex(""",\s*(?:en\s+)?(?:la\s+|el\s+)?[a-zA-Z]""").containsMatchIn(norm)

            if (isSingleSettlement) {
                return listOf(trimmed)
            }

            // 5. Split by newlines, semicolons, and commas
            val commaSplitRegex = Regex("""(?:\r?\n|;|,(?=\s*[a-zA-ZáéíóúñÁÉÍÓÚÑ$]|\s+\d))""")
            val primaryParts = trimmed.split(commaSplitRegex)
                .map { it.trim() }
                .filter { it.isNotBlank() }

            // 6. For each part, split on conjunction " y " / " e " UNLESS it's part of a settlement ("quedaron X y pago Y")
            //    or a "cambio a $200 y ya lo pague" clause
            val secondaryParts = mutableListOf<String>()
            val conjunctionRegex = Regex("""\s+(?:y|e)\s+""", RegexOption.IGNORE_CASE)

            for (part in primaryParts) {
                val partNorm = normalizePatternText(part)
                val isSettlementOrEditPart = partNorm.contains(Regex("""\b(quedaron|sobraron|regresaron|devolvieron|quedo|cambio\s+a|ahora\s+cuesta)\b"""))
                if (isSettlementOrEditPart) {
                    secondaryParts.add(part)
                } else {
                    val subParts = part.split(conjunctionRegex)
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                    if (subParts.size > 1 && subParts.all { hasNumberToken(it) }) {
                        secondaryParts.addAll(subParts)
                    } else {
                        secondaryParts.add(part)
                    }
                }
            }

            return secondaryParts
        }

        private fun hasNumberToken(text: String): Boolean {
            return Regex("""\d+(?:\.\d+)?""").containsMatchIn(text)
        }

        private val BILINGUAL_CONCEPT_SYNONYMS = mapOf(
            "butter" to "manteca",
            "milk" to "leche",
            "cheese" to "queso",
            "corn" to "maiz",
            "flour" to "harina",
            "oil" to "aceite",
            "gas" to "gasolina",
            "gasoline" to "gasolina",
            "fuel" to "gasolina",
            "meat" to "carne",
            "water" to "agua",
            "eggs" to "huevo",
            "egg" to "huevo",
            "beans" to "frijol",
            "pork" to "prensado"
        )

        private val VARIATION_STOP_WORDS = setOf(
            "de", "del", "la", "el", "los", "las", "por", "para", "en", "a", "al", "un", "una",
            "for", "of", "the", "in", "to", "on", "with"
        )

        private val VARIATION_PAID_WORDS = setOf(
            "paid", "pague", "pagado", "pagada", "pagados", "pagadas", "liquide", "liquidado", "liquidada", "salde", "saldado"
        )

        private val VARIATION_PENDING_WORDS = setOf(
            "pending", "pendiente", "pendientes", "debo", "fiado", "unpaid"
        )

        fun translateCommonEnglishConcept(rawConcept: String, ruleDefaultConcept: String = ""): String {
            val norm = normalizePatternText(rawConcept).trim()
            val mappedSpanish = BILINGUAL_CONCEPT_SYNONYMS[norm]
            if (mappedSpanish != null) {
                if (ruleDefaultConcept.isNotBlank() && normalizePatternText(ruleDefaultConcept) == mappedSpanish) {
                    return ruleDefaultConcept
                }
                return capitalizeWords(mappedSpanish)
            }
            return rawConcept
        }

        fun extractPrimaryConceptFromVariation(rawText: String): String {
            val norm = normalizePatternText(rawText)
                .replace(Regex("""[()\[\],;.!?¿¡$]"""), " ")
                .replace(Regex("""\d+(?:\.\d+)?"""), " ")
            val tokens = norm.split(Regex("""\s+""")).filter { word ->
                word.isNotBlank() &&
                    word !in VARIATION_STOP_WORDS &&
                    word !in VARIATION_PAID_WORDS &&
                    word !in VARIATION_PENDING_WORDS &&
                    word !in setOf("ayer", "hoy", "antier", "anteayer", "yesterday", "today")
            }
            val rawConcept = tokens.joinToString(" ").trim()
            return translateCommonEnglishConcept(rawConcept)
        }

        /**
         * Matches a user message against a rule's primary `triggerExample` and all its `triggerVariations`,
         * respecting `prompt.matchMode` (`SMART`, `CONTAINS`, `EXACT`).
         */
        fun matchPromptWithVariations(
            rawMessage: String,
            prompt: CustomAssistantPrompt,
            dashboardData: LedgerDashboardData
        ): String? {
            val normMsg = normalizePatternText(rawMessage).trim('?', '¿', '!', '¡', '.', ',')
            if (normMsg.isBlank()) return null

            val cleanMsg = normMsg.replace(Regex("""[,;()\[\]]"""), " ").replace(Regex("""\s+"""), " ").trim()
            val numRegex = Regex("""\$?\d+(?:\.\d+)?""")
            val msgMasked = cleanMsg.replace(numRegex, "#NUM#").replace(Regex("""\s+"""), " ").trim()

            for (rawPattern in prompt.allTriggerPatterns()) {
                val normPattern = normalizePatternText(rawPattern).trim('?', '¿', '!', '¡', '.', ',')
                if (normPattern.isBlank()) continue

                val cleanTrig = normPattern.replace(Regex("""[,;()\[\]]"""), " ").replace(Regex("""\s+"""), " ").trim()
                val trigMasked = cleanTrig.replace(numRegex, "#NUM#").replace(Regex("""\s+"""), " ").trim()

                when (prompt.matchMode.uppercase(Locale.ROOT)) {
                    CustomAssistantPrompt.MATCH_EXACT -> {
                        if (cleanMsg == cleanTrig || (numRegex.containsMatchIn(cleanTrig) && msgMasked == trigMasked)) {
                            return ""
                        }
                    }
                    CustomAssistantPrompt.MATCH_CONTAINS -> {
                        if (cleanMsg.contains(cleanTrig) || (numRegex.containsMatchIn(cleanTrig) && msgMasked.contains(trigMasked))) {
                            return ""
                        }
                    }
                    else -> {
                        val matched = matchCustomTriggerWithEntity(normMsg, normPattern, dashboardData)
                        if (matched != null) {
                            return matched
                        }
                    }
                }
            }
            return null
        }

        /**
         * Matches a user message against a custom prompt/function's triggerExample or variation.
         * Supports:
         * - Exact normalized match (returns "")
         * - Explicit placeholders `{{producto}}` / `{{punto_venta}}` / `{{concepto}}` (returns extracted entity)
         * - Masked numeric match (with or without `$` or parentheses `()`, e.g., "$300 for butter (paid)")
         * - Smart canonical word-order permutation match for flexible phrasings:
         *   e.g. "paid $300 for butter", "$300 for butter (paid)", "butter 300 paid",
         *   "pague $300 de manteca", "$300 de manteca (pagado)", "manteca 300 pagado"
         * - Parameterized pattern match where the user swaps the concept/product/POS in the middle or end
         */
        fun matchCustomTriggerWithEntity(
            messageNorm: String,
            triggerNorm: String,
            dashboardData: LedgerDashboardData
        ): String? {
            if (messageNorm == triggerNorm) return ""

            val cleanMsg = messageNorm.replace(Regex("""[,;()\[\]]"""), " ").replace(Regex("""\s+"""), " ").trim()
            val cleanTrig = triggerNorm.replace(Regex("""[,;()\[\]]"""), " ").replace(Regex("""\s+"""), " ").trim()
            if (cleanMsg == cleanTrig) return ""

            // Compare with date prefix stripped (e.g. "ayer fueron..." vs "hoy fueron..." or "fueron...")
            val datePrefixRegex = Regex("""^(?:ayer|hoy|antier|anteayer|yesterday|today|el\s+[a-zA-Z]+)\s+""")
            val cleanMsgNoDate = cleanMsg.replace(datePrefixRegex, "").trim()
            val cleanTrigNoDate = cleanTrig.replace(datePrefixRegex, "").trim()
            if (cleanMsgNoDate.isNotBlank() && cleanMsgNoDate == cleanTrigNoDate) return ""

            // 1. Check if triggerNorm has {{producto}}, {{concepto}}, {{item}}, {{punto_venta}}
            val placeholderRegex = Regex("""(?:\{\{producto\}\}|\[producto\]|\{\{concepto\}\}|\[concepto\]|\{\{item\}\}|\[item\]|\{\{punto_venta\}\}|\[punto_venta\])""")
            if (placeholderRegex.containsMatchIn(triggerNorm)) {
                val patternStr = "^" + Regex.escape(triggerNorm)
                    .replace(Regex.escape("{{producto}}"), "(.+)")
                    .replace(Regex.escape("[producto]"), "(.+)")
                    .replace(Regex.escape("{{concepto}}"), "(.+)")
                    .replace(Regex.escape("[concepto]"), "(.+)")
                    .replace(Regex.escape("{{item}}"), "(.+)")
                    .replace(Regex.escape("[item]"), "(.+)")
                    .replace(Regex.escape("{{punto_venta}}"), "(.+)")
                    .replace(Regex.escape("[punto_venta]"), "(.+)") + "$"
                val match = Regex(patternStr).find(messageNorm)
                if (match != null) {
                    return match.groupValues[1].trim()
                }
            }

            // 2. Check if both triggerNorm and messageNorm are period aggregation queries with the same period & kind
            //    (e.g., trigger = "cuanto gaste en gasolina esta semana", message = "gastos de gasolina esta semana" or "cuanto gaste en manteca esta semana")
            val triggerPeriodSpec = extractPeriodAggregationQuery(triggerNorm)
            val msgPeriodSpec = extractPeriodAggregationQuery(messageNorm)
            if (triggerPeriodSpec != null && msgPeriodSpec != null &&
                triggerPeriodSpec.period == msgPeriodSpec.period &&
                triggerPeriodSpec.recordKind == msgPeriodSpec.recordKind
            ) {
                val trigConcept = triggerPeriodSpec.targetConcept.orEmpty()
                val msgConcept = msgPeriodSpec.targetConcept.orEmpty()
                if (trigConcept == msgConcept) return trigConcept
                if (trigConcept.isNotBlank() && msgConcept.isNotBlank()) return msgConcept
            }

            // 3. Check if triggerNorm and messageNorm match when numeric amounts/quantities are replaced by a wildcard
            //    (e.g., trigger = "le di 300 a don pedro de lena", message = "le di 450 a don pedro de lena",
            //     or "$300 for butter (paid)" vs "$450 for butter (paid)")
            val numRegex = Regex("""\$?\d+(?:\.\d+)?""")
            if (numRegex.containsMatchIn(cleanTrig) && numRegex.containsMatchIn(cleanMsg)) {
                val trigMasked = cleanTrig.replace(numRegex, "#NUM#").replace(Regex("\\s+"), " ").trim()
                val msgMasked = cleanMsg.replace(numRegex, "#NUM#").replace(Regex("\\s+"), " ").trim()
                if (trigMasked == msgMasked) {
                    return ""
                }
                val trigMaskedNoDate = cleanTrigNoDate.replace(numRegex, "#NUM#").replace(Regex("\\s+"), " ").trim()
                val msgMaskedNoDate = cleanMsgNoDate.replace(numRegex, "#NUM#").replace(Regex("\\s+"), " ").trim()
                if (trigMaskedNoDate.isNotBlank() && trigMaskedNoDate == msgMaskedNoDate) {
                    return ""
                }

                // 3B. Smart Word-Order Permutation & Bilingual Synonym Match for single-record expense/status variations:
                //     Matches "paid $300 for butter", "$300 for butter (paid)", "butter 300 paid",
                //     "pague $300 de manteca", "$300 de manteca (pagado)", "manteca 300 pagado"
                val complexClauseWords = setOf(
                    "quedaron", "sobraron", "regresaron", "devolvieron", "quedo",
                    "cambio", "cuesta", "precio", "aporte", "abone", "plan",
                    "elimina", "borra", "fueron", "semana", "mes", "cuando", "cuanto", "y"
                )
                val trigRawWords = cleanTrigNoDate.split(" ").filter { it.isNotBlank() }
                val msgRawWords = cleanMsgNoDate.split(" ").filter { it.isNotBlank() }
                if (trigRawWords.none { it in complexClauseWords } && msgRawWords.none { it in complexClauseWords }) {
                    fun toCanonicalTokens(words: List<String>): Pair<List<String>, List<String>> {
                        val structural = mutableListOf<String>()
                        val concepts = mutableListOf<String>()
                        for (w in words) {
                            val cleanW = w.trim('$')
                            when {
                                cleanW.isBlank() || cleanW in VARIATION_STOP_WORDS -> Unit
                                numRegex.matches(w) || numRegex.matches(cleanW) -> structural.add("#NUM#")
                                cleanW in VARIATION_PAID_WORDS -> structural.add("#PAID#")
                                cleanW in VARIATION_PENDING_WORDS -> structural.add("#PENDING#")
                                else -> {
                                    val canonicalConcept = BILINGUAL_CONCEPT_SYNONYMS[cleanW] ?: cleanW
                                    concepts.add(canonicalConcept)
                                }
                            }
                        }
                        return structural to concepts
                    }

                    val (trigStruct, trigConcepts) = toCanonicalTokens(trigRawWords)
                    val (msgStruct, msgConcepts) = toCanonicalTokens(msgRawWords)

                    if (trigStruct.size >= 2 &&
                        trigStruct.contains("#NUM#") &&
                        (trigStruct.contains("#PAID#") || trigStruct.contains("#PENDING#")) &&
                        trigStruct.sorted() == msgStruct.sorted() &&
                        trigConcepts.size == 1 &&
                        msgConcepts.size == 1
                    ) {
                        val trigC = trigConcepts.first()
                        val msgC = msgConcepts.first()
                        if (trigC == msgC) {
                            return ""
                        }
                        if ((isKnownProduct(trigC, dashboardData) || isDirectAmountOperationalExpense(trigC, dashboardData)) &&
                            (isKnownProduct(msgC, dashboardData) || isDirectAmountOperationalExpense(msgC, dashboardData))
                        ) {
                            return msgC
                        }
                    }
                }
            }

            // 4. Check if triggerNorm and messageNorm differ by only 1 word (the entity/product/POS)
            val triggerWords = cleanTrig.split(" ").filter { it.isNotBlank() }
            val msgWords = cleanMsg.split(" ").filter { it.isNotBlank() }
            if (triggerWords.size >= 3 && triggerWords.size == msgWords.size) {
                val diffIndices = triggerWords.indices.filter { idx -> triggerWords[idx] != msgWords[idx] }
                if (diffIndices.size == 1) {
                    val diffIdx = diffIndices.first()
                    val triggerWord = triggerWords[diffIdx]
                    val msgWord = msgWords[diffIdx]
                    if (isKnownProduct(triggerWord, dashboardData) ||
                        isKnownPos(triggerWord, dashboardData) ||
                        isDirectAmountOperationalExpense(triggerWord, dashboardData)
                    ) {
                        return msgWord
                    }
                }
            }

            return null
        }

        fun formatShortSpanishDate(millis: Long): String {
            val normalized = PaymentPlan.normalizeCalendarDateMillis(millis)
            val cal = Calendar.getInstance().apply { timeInMillis = normalized }
            val day = cal.get(Calendar.DAY_OF_MONTH)
            val monthNames = arrayOf(
                "Ene", "Feb", "Mar", "Abr", "May", "Jun",
                "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"
            )
            val month = monthNames[cal.get(Calendar.MONTH).coerceIn(0, 11)]
            return "$day $month"
        }

        fun formatTransactionQuantityDescription(tx: LedgerTransaction): String {
            if (tx.productQuantity > 0.0) {
                val roundedQty = com.example.ui.components.roundQuantity2Decimals(tx.productQuantity)
                val qtyStr = com.example.ui.components.formatQuantityMax2Decimals(roundedQty)
                val unitEs = translateUnitToSpanish(tx.productUnit.ifBlank { "unidades" }, roundedQty)
                return "$qtyStr $unitEs"
            }
            if (tx.gorditasSold > 0L) {
                return "${tx.gorditasSold} piezas"
            }
            return "$${formatAmount(tx.amount)}"
        }

        fun resolveRelativeDateMillis(normalizedText: String, nowMillis: Long): Long {
            val cal = Calendar.getInstance().apply {
                timeInMillis = PaymentPlan.normalizeCalendarDateMillis(nowMillis)
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            when {
                Regex("""\b(antier|anteayer)\b""").containsMatchIn(normalizedText) -> {
                    cal.add(Calendar.DAY_OF_YEAR, -2)
                }
                Regex("""\bayer\b""").containsMatchIn(normalizedText) -> {
                    cal.add(Calendar.DAY_OF_YEAR, -1)
                }
                Regex("""\bhace\s+(\d+)\s+dias?\b""").containsMatchIn(normalizedText) -> {
                    val days = Regex("""\bhace\s+(\d+)\s+dias?\b""").find(normalizedText)
                        ?.groupValues?.get(1)?.toIntOrNull() ?: 0
                    cal.add(Calendar.DAY_OF_YEAR, -days)
                }
                else -> {
                    val dayMap = mapOf(
                        "lunes" to Calendar.MONDAY,
                        "martes" to Calendar.TUESDAY,
                        "miercoles" to Calendar.WEDNESDAY,
                        "jueves" to Calendar.THURSDAY,
                        "viernes" to Calendar.FRIDAY,
                        "sabado" to Calendar.SATURDAY,
                        "domingo" to Calendar.SUNDAY
                    )
                    for ((dayWord, dowConst) in dayMap) {
                        if (Regex("""(?:\b(?:del|el)\s+$dayWord\b|^\s*$dayWord\b|\b$dayWord\s*:)""").containsMatchIn(normalizedText)) {
                            var guard = 0
                            while (cal.get(Calendar.DAY_OF_WEEK) != dowConst && guard < 7) {
                                cal.add(Calendar.DAY_OF_YEAR, -1)
                                guard++
                            }
                            break
                        }
                    }
                }
            }
            return cal.timeInMillis
        }

        private fun offsetDaysMillis(baseMillis: Long, dayOffset: Int): Long {
            val cal = Calendar.getInstance().apply {
                timeInMillis = PaymentPlan.normalizeCalendarDateMillis(baseMillis)
                set(Calendar.HOUR_OF_DAY, 12)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.DAY_OF_YEAR, dayOffset)
            }
            return cal.timeInMillis
        }

        fun parseDateFromMessage(rawText: String, nowMillis: Long): Long {
            val norm = normalizePatternText(rawText)

            val dateRegex = Regex(
                """\b(?:(?:lunes|martes|miercoles|jueves|viernes|sabado|domingo)\s+)?(\d{1,2})\s+(?:de\s+)?(enero|febrero|marzo|abril|mayo|junio|julio|agosto|septiembre|setiembre|septiempre|semptiembre|sept|octubre|noviembre|diciembre|ene|feb|mar|abr|may|jun|jul|ago|sep|set|oct|nov|dic)(?:\s+(?:de\s+|del\s+)?(\d{4}))?\b""",
                RegexOption.IGNORE_CASE
            )
            val match = dateRegex.find(norm)
            if (match != null) {
                val day = match.groupValues[1].toIntOrNull() ?: 1
                val monthStr = match.groupValues[2].lowercase(Locale.ROOT)
                val yearStr = match.groupValues[3]
                val month = when (monthStr) {
                    "enero", "ene" -> Calendar.JANUARY
                    "febrero", "feb" -> Calendar.FEBRUARY
                    "marzo", "mar" -> Calendar.MARCH
                    "abril", "abr" -> Calendar.APRIL
                    "mayo", "may" -> Calendar.MAY
                    "junio", "jun" -> Calendar.JUNE
                    "julio", "jul" -> Calendar.JULY
                    "agosto", "ago" -> Calendar.AUGUST
                    "septiembre", "setiembre", "septiempre", "semptiembre", "sept", "sep", "set" -> Calendar.SEPTEMBER
                    "octubre", "oct" -> Calendar.OCTOBER
                    "noviembre", "nov" -> Calendar.NOVEMBER
                    "diciembre", "dic" -> Calendar.DECEMBER
                    else -> Calendar.OCTOBER
                }
                val calNow = Calendar.getInstance().apply { timeInMillis = nowMillis }
                val year = yearStr.toIntOrNull() ?: calNow.get(Calendar.YEAR)
                val cal = Calendar.getInstance().apply {
                    set(Calendar.YEAR, year)
                    set(Calendar.MONTH, month)
                    set(Calendar.DAY_OF_MONTH, day)
                    set(Calendar.HOUR_OF_DAY, 12)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                return PaymentPlan.normalizeCalendarDateMillis(cal.timeInMillis)
            }

            return resolveRelativeDateMillis(norm, nowMillis)
        }

        fun formatPosConfirmationDate(millis: Long): String {
            val cal = Calendar.getInstance().apply {
                timeInMillis = PaymentPlan.normalizeCalendarDateMillis(millis)
            }
            val dayStr = String.format(Locale.US, "%02d", cal.get(Calendar.DAY_OF_MONTH))
            val monthNames = arrayOf(
                "Ene", "Feb", "Mar", "Abr", "May", "Jun",
                "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"
            )
            val monthStr = monthNames[cal.get(Calendar.MONTH).coerceIn(0, 11)]
            val year = cal.get(Calendar.YEAR)
            return "$dayStr $monthStr $year"
        }

        fun isColoniaPosName(name: String): Boolean {
            val norm = normalizePatternText(
                name.removePrefix("la ").removePrefix("el ").removePrefix("punto ")
            )
            return norm in setOf("colonia", "colona", "colina", "la colonia", "la colona", "la colina")
        }

        /**
         * Extracts POS settlement commands for Colonia (Rule 3) and all other Points of Sale (Rule 4):
         * - "En la colonia se vendio todo, se fue en taxi"
         * - "Colina ok, pago taxi"
         * - "En la colonia se vendio todo, pago taxi"
         * - "En la colonia quedaron 4, se fue en taxi"
         * - "En la colonia quedaron 4, pago taxi"
         * - "(Jaco/Josue/Jacobo) vendio todo" / "(Jaco/Josue/Jacobo) ok"
         * - "A (Jaco/Josue/Jacobo) le quedaron 4" / "Le quedaron 4 a (Jaco/Josue/Jacobo)"
         * - "en la colonia quedaron 15 y pago 25 de taxi"
         */
        fun extractPosSettlementSpec(
            rawMessage: String,
            dashboardData: LedgerDashboardData
        ): PosSettlementSpec? {
            if (rawMessage.contains("\n") && isBatchPosSalesOkMessage(rawMessage)) {
                return null
            }
            val norm = normalizePatternText(rawMessage).trim('.', '!', '¡', '?', '¿')
            if (norm.isBlank()) return null

            // Do not match if it's a query
            if (norm.startsWith("cuanto") || norm.startsWith("como va") || norm.startsWith("resumen")) {
                return null
            }

            // Detect taxi or explicit point expense deduction
            val hasTaxiMention = Regex("""\b(?:se\s+fue\s+en\s+taxi|pago\s+taxi|en\s+taxi|de\s+taxi|taxi)\b""")
                .containsMatchIn(norm)
            val explicitTaxiAmount = Regex("""(?:\$?\s*(\d+(?:\.\d+)?)\s*(?:pesos\s*)?(?:de\s+|en\s+)?taxi|taxi\s+\$?\s*(\d+(?:\.\d+)?))""")
                .find(norm)?.let { m ->
                    (m.groupValues[1].ifBlank { m.groupValues[2] }).toDoubleOrNull()
                }
            val otherExpenseMatch = if (!hasTaxiMention) {
                Regex("""(?:y\s+)?(?:pago\s+|gasto\s+|se\s+gasto\s+|menos\s+)?\$?\s*(\d+(?:\.\d+)?)\s*(?:pesos\s*)?(?:de\s+|en\s+)([a-zA-Z\s]+)$""")
                    .find(norm)
            } else null

            val expenseAmount = when {
                hasTaxiMention -> explicitTaxiAmount ?: com.example.ui.components.AppOperationalPreferences.currentTaxiFare()
                otherExpenseMatch != null -> otherExpenseMatch.groupValues[1].toDoubleOrNull() ?: 0.0
                else -> 0.0
            }
            val expenseReason = when {
                hasTaxiMention -> "Taxi"
                otherExpenseMatch != null -> otherExpenseMatch.groupValues[2].trim()
                else -> ""
            }

            // Strip trailing taxi / expense clause to isolate the POS + sold/leftover core
            val core = norm
                .replace(Regex("""[,;\s]+(?:y\s+)?(?:se\s+fue\s+en\s+taxi|pago\s+\$?\s*\d*\s*(?:de\s+)?taxi|pago\s+taxi|en\s+taxi|\$?\s*\d+\s*(?:pesos\s*)?(?:de\s+|en\s+)taxi).*$"""), "")
                .replace(Regex("""[,;\s]+(?:y\s+)?(?:pago\s+|gasto\s+|se\s+gasto\s+|menos\s+)?\$?\s*\d+(?:\.\d+)?\s*(?:pesos\s*)?(?:de\s+|en\s+)[a-zA-Z\s]+$"""), "")
                .let { stripRelativeDateWords(it) }
                .trim(',', ';', ' ')

            // Case 1: "le quedaron 4 a jaco" / "quedaron 4 a jaco"
            Regex("""^(?:le\s+)?(?:quedaron|sobraron)\s+(\d+)\s*(?:piezas?|pzas?|gorditas?)?\s+(?:a|en)\s+(?:la\s+|el\s+)?([a-zA-Z\s]+)$""")
                .find(core)?.let { m ->
                    val leftover = m.groupValues[1].toLongOrNull() ?: 0L
                    val posCandidate = m.groupValues[2].trim()
                    if (isKnownPos(posCandidate, dashboardData)) {
                        return PosSettlementSpec(
                            rawPosName = posCandidate,
                            leftoverPieces = leftover,
                            expenseAmount = expenseAmount,
                            expenseReason = expenseReason
                        )
                    }
                }

            // Case 2: "a jaco le quedaron 4" / "en la colonia quedaron 4" / "colonia quedaron 4"
            Regex("""^(?:a\s+|en\s+)?(?:la\s+|el\s+)?([a-zA-Z\s]+?)\s+(?:le\s+|se\s+)?(?:quedaron|sobraron)\s+(\d+)\s*(?:piezas?|pzas?|gorditas?)?$""")
                .find(core)?.let { m ->
                    val posCandidate = m.groupValues[1].trim()
                    val leftover = m.groupValues[2].toLongOrNull() ?: 0L
                    if (isKnownPos(posCandidate, dashboardData)) {
                        return PosSettlementSpec(
                            rawPosName = posCandidate,
                            leftoverPieces = leftover,
                            expenseAmount = expenseAmount,
                            expenseReason = expenseReason
                        )
                    }
                }

            // Case 3: "en la colonia se vendio todo" / "jaco vendio todo" / "colina ok" / "jaco ok"
            Regex("""^(?:en\s+|a\s+)?(?:la\s+|el\s+)?([a-zA-Z\s]+?)\s+(?:se\s+vendio\s+todo|vendio\s+todo|todo\s+vendido|ok|quedaron\s+0|sobraron\s+0)$""")
                .find(core)?.let { m ->
                    val posCandidate = m.groupValues[1].trim()
                    if (isKnownPos(posCandidate, dashboardData)) {
                        return PosSettlementSpec(
                            rawPosName = posCandidate,
                            leftoverPieces = 0L,
                            expenseAmount = expenseAmount,
                            expenseReason = expenseReason
                        )
                    }
                }

            return null
        }

        /**
         * Extracts 1 or more POS delivery items from messages for either today (Rule 1) or a specific date/weekday (Rule 2):
         * - "Jaco 64, Colonia 64, Jacobo 48, Jaco 48"
         * - "Jaco 64 Colonia 64 Jacobo 48 Jaco 48"
         * - "Jaco llevo 64"
         * - "01 nov: Jaco 64, Colonia 64, Jacobo 48, Jaco 48"
         * - "01 nov: Jaco 64 Colonia 64 Jacobo 48 Jaco 48"
         * - "Lunes: Jaco 64, Colonia 64, Jacobo 48, Jaco 48"
         * - "Martes: Jaco 64 Colonia 64 Jacobo 48 Jaco 48"
         * - "Jaco llevo 64 el Lunes"
         */
        fun extractPosDeliveryItems(
            rawMessage: String,
            dashboardData: LedgerDashboardData
        ): List<PosDeliveryItem> {
            if (rawMessage.contains("$")) return emptyList()
            val norm = normalizePatternText(rawMessage).trim('.', '!', '¡', '?', '¿')
            if (norm.isBlank()) return emptyList()

            // Exclude settlements, queries, expenses, or price updates
            val forbiddenWords = Regex(
                """\b(?:ok|vendio|quedaron|sobraron|taxi|anota|anotar|fueron|compramos|compre|gaste|pague|pagado|pendiente|cuesta|vale|cambio|aporte|abone|aparte|cuanto|resumen|debo|plan)\b"""
            )
            if (forbiddenWords.containsMatchIn(norm)) return emptyList()

            // Strip leading date/weekday prefix (e.g. "01 nov:", "4 de semptiembre:", "Lunes:", "Martes:")
            var body = norm
                .replace(
                    Regex("""^(?:(?:el\s+|del\s+)?(?:lunes|martes|miercoles|jueves|viernes|sabado|domingo)\s*[:,-]?\s*)?(?:\d{1,2}\s+(?:de\s+)?(?:enero|febrero|marzo|abril|mayo|junio|julio|agosto|septiembre|setiembre|septiempre|semptiembre|sept|octubre|noviembre|diciembre|ene|feb|mar|abr|may|jun|jul|ago|sep|set|oct|nov|dic)(?:\s+(?:de\s+|del\s+)?\d{4})?\s*[:,-]?\s*)"""),
                    ""
                )
                .replace(
                    Regex("""^(?:(?:el\s+|del\s+)?(?:lunes|martes|miercoles|jueves|viernes|sabado|domingo|hoy|ayer|antier)\s*[:,-]\s*)"""),
                    ""
                )
                .replace(
                    Regex("""\s+(?:el\s+|del\s+)(?:lunes|martes|miercoles|jueves|viernes|sabado|domingo|ayer|hoy|antier)$"""),
                    ""
                )
                .replace(
                    Regex("""\s+(?:el\s+|del\s+)?\d{1,2}\s+(?:de\s+)?(?:enero|febrero|marzo|abril|mayo|junio|julio|agosto|septiembre|setiembre|septiempre|semptiembre|sept|octubre|noviembre|diciembre|ene|feb|mar|abr|may|jun|jul|ago|sep|set|oct|nov|dic)(?:\s+\d{4})?$"""),
                    ""
                )
                .trim()

            if (body.isBlank()) return emptyList()

            // First check if comma/semicolon-separated segments each match "<POS name> <pieces>" (supports multi-word POS names in Puntos de venta)
            val commaSegments = body.split(Regex("""[,;]+""")).map { it.trim() }.filter { it.isNotBlank() }
            if (commaSegments.isNotEmpty()) {
                val segmentRegex = Regex(
                    """^(?:en\s+)?(?:la\s+|el\s+)?([a-zA-Z]+(?:\s+[a-zA-Z]+)*?)(?:\s+(?:se\s+)?(?:llevo|envie|mande))?\s+(\d{1,4})(?:\s*(?:pz|pzas?|piezas?|gorditas?))?$"""
                )
                val segResults = mutableListOf<PosDeliveryItem>()
                var allSegmentsValid = true
                for (seg in commaSegments) {
                    val m = segmentRegex.find(seg)
                    if (m == null) {
                        allSegmentsValid = false
                        break
                    }
                    val posCandidate = m.groupValues[1].trim()
                    val pieces = m.groupValues[2].toLongOrNull() ?: 0L
                    if (pieces <= 0L || !isKnownPos(posCandidate, dashboardData)) {
                        allSegmentsValid = false
                        break
                    }
                    segResults.add(PosDeliveryItem(rawPosName = posCandidate, piecesSent = pieces))
                }
                if (allSegmentsValid && segResults.isNotEmpty()) {
                    return segResults
                }
            }

            val tokenRegex = Regex(
                """(?:en\s+)?(?:la\s+|el\s+)?([a-zA-Z]+)(?:\s+(?:se\s+)?(?:llevo|envie|mande))?\s+(\d{1,4})(?:\s*(?:pz|pzas?|piezas?|gorditas?))?"""
            )
            val matches = tokenRegex.findAll(body).toList()
            if (matches.isEmpty()) return emptyList()

            // Ensure the entire body consists only of these POS items and separators (",", "y", whitespace)
            val leftoverText = body.replace(tokenRegex, "")
                .replace(Regex("""[,;\s]+|\by\b"""), "")
                .trim()
            if (leftoverText.isNotEmpty()) return emptyList()

            val results = mutableListOf<PosDeliveryItem>()
            for (m in matches) {
                val posCandidate = m.groupValues[1].trim()
                val pieces = m.groupValues[2].toLongOrNull() ?: 0L
                if (pieces <= 0L || !isKnownPos(posCandidate, dashboardData)) {
                    return emptyList()
                }
                results.add(PosDeliveryItem(rawPosName = posCandidate, piecesSent = pieces))
            }
            return results
        }

        /**
         * Detects if a message is a Rule 5 Investment Expense Registration command:
         * - "Anota 4 de leche, 2 de manteca y 350 de prensado"
         * - "Anota 300 de prensado"
         * - "anota del martes 4 de leche, 2 de manteca..."
         * - "4 sept: 4 de leche..."
         */
        fun isInvestmentExpenseRegistrationMessage(
            rawMessage: String,
            dashboardData: LedgerDashboardData
        ): Boolean {
            val norm = normalizePatternText(rawMessage).trim()
            if (norm.isBlank()) return false
            val startsWithAnota = Regex("""^(?:anota|anotar|registra|registrar)\b""").containsMatchIn(norm)
            val startsWithDatePrefixAndDe = Regex(
                """^(?:\d{1,2}\s+(?:de\s+)?(?:enero|febrero|marzo|abril|mayo|junio|julio|agosto|septiembre|setiembre|septiempre|semptiembre|sept|octubre|noviembre|diciembre|ene|feb|mar|abr|may|jun|jul|ago|sep|set|oct|nov|dic)|(?:el\s+|del\s+)?(?:lunes|martes|miercoles|jueves|viernes|sabado|domingo))\s*:\s*\d+(?:\.\d+)?\s*(?:kg|kilos?|litros?|lts?|l\b|bultos?)?\s*de\b"""
            ).containsMatchIn(norm)

            if (!startsWithAnota && !startsWithDatePrefixAndDe) return false
            val items = parseExpenseItemsFromSentence(rawMessage, dashboardData, WhatsAppConnectionConfig())
            return items.isNotEmpty()
        }

        /**
         * Extracts Rule 6 Mark Paid command:
         * - "pague la leche"
         * - "ya pague el queso"
         * - "marca como pagado el prensado"
         * - "pague toda la inversion de hoy"
         */
        fun extractMarkPaidCommandSpec(rawMessage: String): MarkPaidCommandSpec? {
            if (rawMessage.contains("$")) return null
            val norm = normalizePatternText(rawMessage).trim('.', '!', '¡', '?', '¿')
            if (norm.isBlank()) return null

            // Do not intercept record amount edit commands ("el prensado cambio a $200 y ya lo pague")
            if (norm.contains("cambio a") || norm.contains("cuesta") || norm.contains("vale")) {
                return null
            }

            // Check "pague toda la inversion de hoy" / "ya pague toda la inversion"
            val allInversionRegex = Regex(
                """^(?:ya\s+)?(?:pague|liquide|marcar\s+como\s+pagad[oa]s?|marca\s+como\s+pagad[oa]s?|marcar\s+pagad[oa]s?|marca\s+pagad[oa]s?)\s+(?:toda\s+la\s+inversion|todas\s+las\s+inversiones|todo\s+lo\s+pendiente|todos\s+los\s+gastos)(?:\s+de\s+hoy|\s+de\s+ayer|\s+del\s+[a-zA-Z]+)?$"""
            )
            if (allInversionRegex.containsMatchIn(norm)) {
                return MarkPaidCommandSpec(
                    conceptQuery = "toda la inversion",
                    isAllInvestmentsOfDay = true
                )
            }

            val strippedDates = stripRelativeDateWords(norm)
            // Must not contain numbers (otherwise it's an expense registration like "pague 300 de prensado")
            if (strippedDates.any { it.isDigit() }) return null

            val statusRegex = Regex(
                """^(?:ya\s+)?(?:pague|liquide|liquidar|marcar\s+como\s+pagad[oa]s?|marca\s+como\s+pagad[oa]s?|marcar\s+pagad[oa]s?|marca\s+pagad[oa]s?|cambiar\s+a\s+pagad[oa]s?)\s+(?:el\s+|la\s+|los\s+|las\s+)?(.+)$"""
            )
            statusRegex.find(strippedDates)?.let { m ->
                val concept = m.groupValues[1].trim()
                if (concept.isNotBlank()) {
                    return MarkPaidCommandSpec(
                        conceptQuery = concept,
                        isAllInvestmentsOfDay = false
                    )
                }
            }
            return null
        }

        data class BatchPosSaleItem(
            val rawPosName: String,
            val piecesSent: Long,
            val isOkSoldAll: Boolean
        )

        fun extractBatchPosSaleItems(rawMessage: String): List<BatchPosSaleItem> {
            val items = mutableListOf<BatchPosSaleItem>()
            val lines = rawMessage.split(Regex("""[\r\n;]+|,(?=\s*[a-zA-ZáéíóúñÁÉÍÓÚÑ])"""))
                .map { it.trim() }
                .filter { it.isNotBlank() }

            val dateOnlyRegex = Regex(
                """^(?:(?:el\s+|del\s+)?(?:lunes|martes|miercoles|jueves|viernes|sabado|domingo)\s+)?\d{1,2}\s+(?:de\s+)?[a-zA-Z]+(?:\s+(?:de\s+|del\s+)?\d{4})?$|^(?:hoy|ayer|antier|el\s+lunes|el\s+martes|el\s+miercoles|el\s+jueves|el\s+viernes|el\s+sabado|el\s+domingo|lunes|martes|miercoles|jueves|viernes|sabado|domingo)$""",
                RegexOption.IGNORE_CASE
            )

            val itemRegex = Regex(
                """^(?:en\s+(?:la\s+|el\s+)?)?([a-zA-ZáéíóúñÁÉÍÓÚÑ\s]+?)[:\s\-]+(\d+(?:\.\d+)?)\s*(?:pzas?|piezas?|gorditas?)?\s*(ok|todo\s+vendido|vendido\s+todo)?[\s.!]*$""",
                RegexOption.IGNORE_CASE
            )

            for (line in lines) {
                val normLine = normalizePatternText(line)
                if (dateOnlyRegex.matches(normLine)) {
                    continue
                }
                val match = itemRegex.find(line.trim())
                if (match != null) {
                    val rawName = match.groupValues[1].trim()
                    val num = match.groupValues[2].toDoubleOrNull()?.toLong() ?: 0L
                    val okToken = match.groupValues[3].trim()
                    val isMonthWord = normLine.contains(Regex("""\b(enero|febrero|marzo|abril|mayo|junio|julio|agosto|septiembre|setiembre|octubre|noviembre|diciembre)\b"""))
                    if (rawName.isNotBlank() && num > 0L && !isMonthWord) {
                        items.add(
                            BatchPosSaleItem(
                                rawPosName = rawName,
                                piecesSent = num,
                                isOkSoldAll = okToken.isNotBlank()
                            )
                        )
                    }
                }
            }
            return items
        }

        fun isBatchPosSalesOkMessage(rawMessage: String): Boolean {
            val items = extractBatchPosSaleItems(rawMessage)
            if (items.isEmpty()) return false
            val hasOk = items.any { it.isOkSoldAll }
            val norm = normalizePatternText(rawMessage)
            val hasDate = norm.contains(Regex("""\b(enero|febrero|marzo|abril|mayo|junio|julio|agosto|septiembre|setiembre|octubre|noviembre|diciembre|ayer|hoy|antier|lunes|martes|miercoles|jueves|viernes|sabado|domingo)\b"""))
            return hasOk || (items.size >= 2 && hasDate) || (items.size >= 2 && norm.contains("ok"))
        }

        private fun hasExplicitDateReference(norm: String): Boolean {
            return Regex("""\b(hoy|ayer|antier|anteayer|lunes|martes|miercoles|jueves|viernes|sabado|domingo|enero|febrero|marzo|abril|mayo|junio|julio|agosto|septiembre|setiembre|octubre|noviembre|diciembre)\b""")
                .containsMatchIn(norm)
        }

        private fun stripRelativeDateWords(text: String): String {
            return text
                .replace(Regex("""\b(?:de\s+|del\s+)?(?:hoy|ayer|antier|anteayer)\b""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""\b(?:del\s+|el\s+)(?:lunes|martes|miercoles|jueves|viernes|sabado|domingo)\b""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""\bhace\s+\d+\s+dias?\b""", RegexOption.IGNORE_CASE), "")
                .trim()
        }

        private fun stripStatusAndDateWords(text: String): String {
            return stripRelativeDateWords(text)
                .replace(Regex("""\b(?:pendiente|pendientes|pagado|pagada|pagados|por\s+pagar)\b""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""^(?:de|del|la|el|los|las)\s+""", RegexOption.IGNORE_CASE), "")
                .trim()
        }

        private fun extractStatusFromText(text: String, defaultStatus: PaymentStatus): PaymentStatus {
            val norm = normalizePatternText(text)
            return when {
                norm.contains("pagado") || norm.contains("pagada") || norm.contains("pague") ->
                    PaymentStatus.PAID
                norm.contains("pendiente") || norm.contains("por pagar") || norm.contains("debo") || norm.contains("fiado") ->
                    PaymentStatus.PENDING
                else -> defaultStatus
            }
        }

        /**
         * Ensures "jaco" and "jacobo" are NEVER matched to each other, even as substrings.
         */
        fun areDistinctConfusableNames(a: String, b: String): Boolean {
            val aWords = a.split(" ").filter { it.isNotBlank() }.toSet()
            val bWords = b.split(" ").filter { it.isNotBlank() }.toSet()
            if (("jaco" in aWords && "jacobo" in bWords) || ("jacobo" in aWords && "jaco" in bWords)) {
                return true
            }
            return false
        }

        private fun arePosAliasesEquivalent(a: String, b: String): Boolean {
            if (areDistinctConfusableNames(a, b)) return false
            if (a == b) return true
            return POS_ALIAS_GROUPS.any { group -> a in group && b in group }
        }

        fun canonicalPosDisplayName(rawPosName: String): String {
            val norm = normalizePatternText(
                rawPosName.removePrefix("la ").removePrefix("el ").removePrefix("punto ")
            )
            return when (norm) {
                "colonia", "colona", "colina" -> "Colonia"
                "jaco" -> "Jaco"
                "jacobo" -> "Jacobo"
                "josue" -> "Josue"
                "ruth" -> "Ruth"
                "chevy" -> "Chevy"
                else -> capitalizeWords(norm.ifBlank { rawPosName })
            }
        }

        /**
         * Finds a PointOfSale in the user's saved list without EVER confusing "Jaco" with "Jacobo".
         */
        fun findPointOfSale(query: String, pointsOfSale: List<PointOfSale>): PointOfSale? {
            val normQuery = normalizePatternText(
                query.removePrefix("la ").removePrefix("el ").removePrefix("punto ")
            )
            if (normQuery.isBlank()) return null

            val prioritizedList = pointsOfSale.filter { it.isActive } + pointsOfSale.filter { !it.isActive }

            // 1. Exact or explicit alias match
            prioritizedList.firstOrNull { pos ->
                val normPos = normalizePatternText(pos.name)
                arePosAliasesEquivalent(normPos, normQuery)
            }?.let { return it }

            // 2. Whole-word match only (never matching prefix substring "jaco" inside "jacobo")
            val queryWords = normQuery.split(" ").filter { it.isNotBlank() }
            return prioritizedList.firstOrNull { pos ->
                val normPos = normalizePatternText(pos.name)
                if (areDistinctConfusableNames(normPos, normQuery)) {
                    false
                } else {
                    val posWords = normPos.split(" ").filter { it.isNotBlank() }
                    posWords.containsAll(queryWords) || queryWords.containsAll(posWords)
                }
            }
        }

        fun findInvestmentProduct(query: String, products: List<InvestmentProduct>): InvestmentProduct? {
            val cleanedQuery = query.trim()
                .replace(Regex("""^(?:de\s+|del\s+|la\s+|el\s+|los\s+|las\s+|un\s+|una\s+|unos\s+|unas\s+)+""", RegexOption.IGNORE_CASE), "")
                .trim()
            val normQuery = normalizePatternText(cleanedQuery.ifBlank { query })
            if (normQuery.isBlank()) return null

            val translatedNorm = BILINGUAL_CONCEPT_SYNONYMS[normQuery] ?: normQuery
            val candidateQueries = listOf(normQuery, translatedNorm).distinct()

            // Sort products so that products with a specific category (e.g., "Transporte") take priority
            // over any auto-created duplicate that defaulted to "Inversión"
            val prioritizedProducts = products.sortedByDescending { prod ->
                val cat = prod.category.trim()
                cat.isNotBlank() && !cat.equals("Inversión", ignoreCase = true) && !cat.equals("Investment", ignoreCase = true)
            }

            // 1. Exact match on normalized name
            for (q in candidateQueries) {
                prioritizedProducts.firstOrNull { normalizePatternText(it.name) == q }?.let { return it }
            }

            // 2. Singular/plural exact match (e.g., "frijoles" vs "frijol", "bolsas" vs "bolsa")
            fun singularizeSpanish(w: String): String = when {
                w.endsWith("es") && w.length > 4 -> w.removeSuffix("es")
                w.endsWith("s") && w.length > 3 -> w.removeSuffix("s")
                else -> w
            }
            for (q in candidateQueries) {
                val qSing = singularizeSpanish(q)
                prioritizedProducts.firstOrNull {
                    val normProd = normalizePatternText(it.name)
                    singularizeSpanish(normProd) == qSing
                }?.let { return it }
            }

            // 3. Whole-word or substring match
            for (q in candidateQueries) {
                val qWords = q.split(" ").filter { it.isNotBlank() }
                prioritizedProducts.firstOrNull { prod ->
                    val normProd = normalizePatternText(prod.name)
                    val prodWords = normProd.split(" ").filter { it.isNotBlank() }
                    !areDistinctConfusableNames(normProd, q) &&
                        (prodWords.containsAll(qWords) || qWords.containsAll(prodWords) ||
                            normProd.contains(q) || q.contains(normProd))
                }?.let { return it }
            }

            return null
        }

        /**
         * Resolves the expense category by prioritizing the Categoría y Productos catalog database first:
         * 1. Product's assigned category in `dashboardData.investmentProducts` (e.g., Gasolina -> Transporte, Queso -> Inversión)
         * 2. User-assigned category stored in `WhatsAppAssistantStorage`
         * 3. Exact match against a category name in `dashboardData.categories`
         * 4. Smart semantic category inference (e.g., "Transporte" for gasolina/taxi, "Alimentos" for comida)
         * 5. Recurring pattern category from past transactions
         */
        fun resolveCategoryFromCatalogAndPatterns(
            rawConcept: String,
            matchedProduct: InvestmentProduct?,
            matchedPattern: RecurringExpensePattern?,
            dashboardData: LedgerDashboardData,
            userId: String = "",
            context: Context? = null
        ): String {
            // 1. Product found directly in Categoría y Productos database
            val catalogProduct = matchedProduct ?: findInvestmentProduct(rawConcept, dashboardData.investmentProducts)
            if (catalogProduct != null && catalogProduct.category.isNotBlank()) {
                return catalogProduct.category.trim()
            }

            // 2. Saved product-category assignment from interactive assistant cycle
            if (userId.isNotBlank()) {
                val savedCat = WhatsAppAssistantStorage.getAssignedProductCategory(userId, rawConcept, context)
                if (!savedCat.isNullOrBlank()) {
                    return savedCat.trim()
                }
            }

            // 3. Direct match with an existing category name in Categoría y Productos
            val normConcept = normalizePatternText(rawConcept)
            dashboardData.categories
                .filter { it.type.equals("EXPENSE", ignoreCase = true) }
                .firstOrNull { normalizePatternText(it.name) == normConcept }
                ?.let { return it.name.trim() }

            // 4. Semantic category inference (e.g., "gasolina" -> "Transporte")
            val inferred = inferSmartExpenseCategory(rawConcept, fallbackCategory = null)
            if (inferred != "Operación") {
                val matchingDbCategory = dashboardData.categories.firstOrNull {
                    normalizePatternText(it.name) == normalizePatternText(inferred)
                }
                return matchingDbCategory?.name?.trim() ?: inferred
            }

            // 5. Historical transaction pattern fallback
            if (matchedPattern != null && matchedPattern.category.isNotBlank()) {
                return matchedPattern.category.trim()
            }

            // 6. Known raw material fallback
            if (isKnownProduct(rawConcept, dashboardData) || normConcept == "prensado") {
                return "Inversión"
            }

            return "Operación"
        }

        private fun isKnownPos(rawName: String, data: LedgerDashboardData): Boolean {
            val norm = normalizePatternText(
                rawName.removePrefix("la ").removePrefix("el ").removePrefix("punto ")
            )
            return norm in KNOWN_POS_KEYWORDS || findPointOfSale(rawName, data.pointsOfSale) != null
        }

        private fun isKnownProduct(rawName: String, data: LedgerDashboardData): Boolean {
            val norm = normalizePatternText(rawName)
            return findInvestmentProduct(rawName, data.investmentProducts) != null ||
                norm in KNOWN_PRODUCT_KEYWORDS ||
                KNOWN_PRODUCT_KEYWORDS.any { norm.contains(it) }
        }

        private fun isDirectAmountOperationalExpense(rawName: String, data: LedgerDashboardData): Boolean {
            val norm = normalizePatternText(rawName)
            if (norm in DIRECT_AMOUNT_EXPENSE_KEYWORDS ||
                DIRECT_AMOUNT_EXPENSE_KEYWORDS.any { norm == it || norm.startsWith("$it ") }
            ) {
                return true
            }
            return data.recurringExpensePatterns.any {
                !it.isInvestmentProduct && normalizePatternText(it.reason) == norm
            }
        }

        private fun defaultUnitForProduct(normName: String): String {
            return when {
                normName.contains("maiz") -> "bultos"
                normName.contains("leche") || normName.contains("aceite") || normName.contains("agua") -> "litros"
                normName.contains("bolsa") || normName.contains("papel") || normName.contains("servilleta") -> "paquetes"
                normName.contains("huevo") || normName.contains("prensado") -> "unidades"
                else -> "kg"
            }
        }

        private fun defaultUnitPriceForProduct(normName: String, fallbackPrice: Double): Double {
            return when {
                normName.contains("maiz") -> 380.0
                normName.contains("prensado") -> 300.0
                normName.contains("leche") -> 28.0
                normName.contains("manteca") -> 45.0
                normName.contains("harina") -> 24.0
                normName.contains("queso") -> 110.0
                normName.contains("aceite") -> 42.0
                else -> fallbackPrice.coerceAtLeast(1.0)
            }
        }

        private fun matchesPosTransaction(
            tx: LedgerTransaction,
            normPosQuery: String,
            matchedPos: PointOfSale?
        ): Boolean {
            val txPosNorm = normalizePatternText(tx.posName.ifBlank { tx.category })
            if (areDistinctConfusableNames(txPosNorm, normPosQuery)) return false
            if (matchedPos != null && tx.posId.isNotBlank() && tx.posId == matchedPos.id) return true
            val txReasonNorm = normalizePatternText(tx.reason)
            if (areDistinctConfusableNames(txReasonNorm, normPosQuery)) return false

            val posWords = txPosNorm.split(" ").filter { it.isNotBlank() }
            val queryWords = normPosQuery.split(" ").filter { it.isNotBlank() }
            return arePosAliasesEquivalent(txPosNorm, normPosQuery) ||
                (posWords.isNotEmpty() && queryWords.isNotEmpty() &&
                    (posWords.containsAll(queryWords) || queryWords.containsAll(posWords)))
        }

        private fun containsWholeWordOrPhrase(haystackNorm: String, needleNorm: String): Boolean {
            if (haystackNorm.isBlank() || needleNorm.isBlank()) return false
            if (areDistinctConfusableNames(haystackNorm, needleNorm)) return false
            if (haystackNorm == needleNorm) return true
            return Regex("""\b${Regex.escape(needleNorm)}\b""").containsMatchIn(haystackNorm)
        }

        fun matchesTransactionConcept(tx: LedgerTransaction, normConcept: String): Boolean {
            if (normConcept.isBlank()) return false
            val prodNorm = normalizePatternText(tx.productName)
            val posNorm = normalizePatternText(tx.posName)
            val reasonNorm = normalizePatternText(tx.reason)
            val catNorm = normalizePatternText(tx.category)

            if (areDistinctConfusableNames(posNorm, normConcept) ||
                areDistinctConfusableNames(prodNorm, normConcept) ||
                areDistinctConfusableNames(reasonNorm, normConcept)
            ) {
                return false
            }

            return prodNorm == normConcept ||
                arePosAliasesEquivalent(posNorm, normConcept) ||
                reasonNorm == normConcept ||
                containsWholeWordOrPhrase(prodNorm, normConcept) ||
                containsWholeWordOrPhrase(posNorm, normConcept) ||
                containsWholeWordOrPhrase(reasonNorm, normConcept) ||
                catNorm == normConcept
        }

        fun extractOriginalSentPieces(tx: LedgerTransaction): Long {
            val match = Regex("""\[Enviadas:\s*(\d+)""").find(tx.details)
            if (match != null) {
                val parsed = match.groupValues[1].toLongOrNull()
                if (parsed != null && parsed > 0L) return parsed
            }
            return tx.gorditasSold
        }

        private fun capitalizeWords(input: String): String {
            return input.trim()
                .split(Regex("\\s+"))
                .filter { it.isNotBlank() }
                .joinToString(" ") { word ->
                    word.lowercase(Locale.getDefault()).replaceFirstChar {
                        if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
                    }
                }
        }

        fun formatReadableDate(millis: Long): String {
            val normalized = PaymentPlan.normalizeCalendarDateMillis(millis)
            val sdf = SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("es-MX"))
            return sdf.format(Date(normalized))
        }

        fun renderPromptTemplate(
            template: String,
            triggerExample: String,
            queriedEntity: String?,
            dashboardData: LedgerDashboardData,
            nowMillis: Long = System.currentTimeMillis(),
            matchedTransactionOverride: LedgerTransaction? = null
        ): String {
            val entityToSearch = queriedEntity?.takeIf { it.isNotBlank() }
                ?: extractLastPurchaseTarget(normalizePatternText(triggerExample))
                ?: extractPeriodAggregationQuery(normalizePatternText(triggerExample))?.targetConcept
                ?: ""
            val normEntity = normalizePatternText(entityToSearch)

            val matchedTx = matchedTransactionOverride ?: if (normEntity.isNotBlank()) {
                dashboardData.allTransactions
                    .filter { matchesTransactionConcept(it, normEntity) }
                    .maxByOrNull { it.dateMillis }
            } else {
                dashboardData.expenseTransactions.maxByOrNull { it.dateMillis }
            }

            val productDisplay = when {
                queriedEntity != null && queriedEntity.isNotBlank() -> queriedEntity
                matchedTx != null -> matchedTx.productName.ifBlank { matchedTx.reason.ifBlank { matchedTx.category } }.lowercase(Locale.getDefault())
                entityToSearch.isNotBlank() -> entityToSearch
                else -> "producto"
            }

            val lastDateStr = matchedTx?.let { formatShortSpanishDate(it.dateMillis) } ?: "sin fecha"
            val lastQtyStr = matchedTx?.let { formatTransactionQuantityDescription(it) } ?: "0 unidades"
            val lastAmtStr = matchedTx?.let { "$${formatAmount(it.amount)}" } ?: "$0.00"
            val lastStatusStr = matchedTx?.let {
                if (it.paymentStatus == PaymentStatus.PENDING.name) "Pendiente" else "Pagado"
            } ?: "Sin registro"

            // Weekly aggregation for the queried concept
            val weekTxs = filterTransactionsByPeriod(
                transactions = dashboardData.allTransactions,
                period = PeriodFilter.THIS_WEEK,
                nowMillis = nowMillis
            )
            val conceptWeekTxs = if (normEntity.isNotBlank()) {
                weekTxs.filter { matchesTransactionConcept(it, normEntity) }
            } else {
                weekTxs.filter { it.type == TransactionType.EXPENSE.name }
            }
            val totalConceptWeekStr = "$${formatAmount(conceptWeekTxs.sumOf { it.amount })}"
            val detailConceptWeekStr = if (conceptWeekTxs.isEmpty()) {
                "Sin registros esta semana"
            } else {
                conceptWeekTxs.joinToString("\n") { tx ->
                    val statusEs = if (tx.paymentStatus == PaymentStatus.PENDING.name) "Pendiente" else "Pagado"
                    "• ${formatDayAndShortDate(tx.dateMillis)}: $${formatAmount(tx.amount)} ($statusEs)"
                }
            }
            val totalSalesWeekStr = "$${formatAmount(weekTxs.filter { it.type == TransactionType.INCOME.name }.sumOf { it.amount })}"
            val totalExpensesWeekStr = "$${formatAmount(weekTxs.filter { it.type == TransactionType.EXPENSE.name }.sumOf { it.amount })}"

            val pendingToday = dashboardData.expenseTransactions.filter {
                it.paymentStatus == PaymentStatus.PENDING.name &&
                    PaymentPlan.isSameCalendarDay(it.dateMillis, nowMillis)
            }
            val pendingTodayListStr = if (pendingToday.isEmpty()) {
                "Ninguno pendiente hoy"
            } else {
                pendingToday.joinToString("\n") { tx ->
                    val title = tx.productName.ifBlank { tx.reason.ifBlank { tx.category } }
                    val qty = if (tx.productQuantity > 0.0) " (${formatTransactionQuantityDescription(tx)})" else ""
                    "• $title$qty: $${formatAmount(tx.amount)}"
                }
            }
            val pendingTodayTotalStr = "$${formatAmount(pendingToday.sumOf { it.amount })}"

            val allPending = dashboardData.expenseTransactions.filter {
                it.paymentStatus == PaymentStatus.PENDING.name
            }
            val allPendingListStr = if (allPending.isEmpty()) {
                "Ningún gasto pendiente"
            } else {
                allPending.joinToString("\n") { tx ->
                    val title = tx.productName.ifBlank { tx.reason.ifBlank { tx.category } }
                    "• $title (${formatShortSpanishDate(tx.dateMillis)}): $${formatAmount(tx.amount)}"
                }
            }
            val allPendingTotalStr = "$${formatAmount(allPending.sumOf { it.amount })}"

            val matchedPosTx = if (normEntity.isNotBlank()) {
                dashboardData.incomeTransactions.firstOrNull {
                    PaymentPlan.isSameCalendarDay(it.dateMillis, nowMillis) &&
                        matchesTransactionConcept(it, normEntity)
                }
            } else {
                dashboardData.incomeTransactions.firstOrNull {
                    PaymentPlan.isSameCalendarDay(it.dateMillis, nowMillis)
                }
            }
            val posNameStr = matchedPosTx?.posName?.ifBlank { null }
                ?: queriedEntity?.replaceFirstChar { it.uppercase() }
                ?: "Punto de Venta"
            val posPiecesTodayStr = "${matchedPosTx?.gorditasSold ?: 0L} piezas"
            val posSalesTodayStr = "$${formatAmount(matchedPosTx?.amount ?: 0.0)}"

            val totalSalesToday = dashboardData.incomeTransactions
                .filter { PaymentPlan.isSameCalendarDay(it.dateMillis, nowMillis) }
                .sumOf { it.amount }
            val totalExpensesToday = dashboardData.expenseTransactions
                .filter { PaymentPlan.isSameCalendarDay(it.dateMillis, nowMillis) }
                .sumOf { it.amount }

            val yesterdayMillis = offsetDaysMillis(nowMillis, -1)
            val totalSalesYesterday = dashboardData.incomeTransactions
                .filter { PaymentPlan.isSameCalendarDay(it.dateMillis, yesterdayMillis) }
                .sumOf { it.amount }
            val totalExpensesYesterday = dashboardData.expenseTransactions
                .filter { PaymentPlan.isSameCalendarDay(it.dateMillis, yesterdayMillis) }
                .sumOf { it.amount }

            val monthTxs = filterTransactionsByPeriod(
                transactions = dashboardData.allTransactions,
                period = PeriodFilter.THIS_MONTH,
                nowMillis = nowMillis
            )
            val totalSalesMonth = monthTxs.filter { it.type == TransactionType.INCOME.name }.sumOf { it.amount }
            val totalExpensesMonth = monthTxs.filter { it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }

            val gorditasSoldToday = dashboardData.incomeTransactions
                .filter { PaymentPlan.isSameCalendarDay(it.dateMillis, nowMillis) }
                .sumOf { it.gorditasSold }
            val gorditasSoldWeek = weekTxs
                .filter { it.type == TransactionType.INCOME.name }
                .sumOf { it.gorditasSold }

            val paidExpensesToday = dashboardData.expenseTransactions
                .filter {
                    PaymentPlan.isSameCalendarDay(it.dateMillis, nowMillis) &&
                        it.paymentStatus == PaymentStatus.PAID.name
                }
                .sumOf { it.amount }

            val netBalanceToday = totalSalesToday - totalExpensesToday
            val totalSalesWeekVal = weekTxs.filter { it.type == TransactionType.INCOME.name }.sumOf { it.amount }
            val totalExpensesWeekVal = weekTxs.filter { it.type == TransactionType.EXPENSE.name }.sumOf { it.amount }
            val netBalanceWeek = totalSalesWeekVal - totalExpensesWeekVal

            val availableCashVal = dashboardData.cashAccountsSummary.totalAvailableAcrossAccounts
            val todayContributionsDueVal = dashboardData.paymentPlans
                .filter { !it.isCompleted && it.hasStartedCycle }
                .sumOf { it.todayPromptAmount }
            val todayContributionsPaidVal = dashboardData.allContributions
                .filter { PaymentPlan.isSameCalendarDay(it.dateMillis, nowMillis) }
                .sumOf { it.amount }
            val activePlansCountVal = dashboardData.paymentPlans.count { !it.isCompleted && it.hasStartedCycle }

            var result = template
                .replace("{{producto}}", productDisplay, ignoreCase = true)
                .replace("{{concepto}}", productDisplay, ignoreCase = true)
                .replace("{{item}}", productDisplay, ignoreCase = true)
                .replace("{{total_semana}}", totalConceptWeekStr, ignoreCase = true)
                .replace("{{detalle_semana}}", detailConceptWeekStr, ignoreCase = true)
                .replace("{{cantidad_registros_semana}}", conceptWeekTxs.size.toString(), ignoreCase = true)
                .replace("{{total_ventas_semana}}", totalSalesWeekStr, ignoreCase = true)
                .replace("{{total_sales_week}}", totalSalesWeekStr, ignoreCase = true)
                .replace("{{total_gastos_semana}}", totalExpensesWeekStr, ignoreCase = true)
                .replace("{{total_expenses_week}}", totalExpensesWeekStr, ignoreCase = true)
                .replace("{{ultima_fecha}}", lastDateStr, ignoreCase = true)
                .replace("{{ultima_cantidad}}", lastQtyStr, ignoreCase = true)
                .replace("{{ultimo_monto}}", lastAmtStr, ignoreCase = true)
                .replace("{{ultimo_estatus}}", lastStatusStr, ignoreCase = true)
                .replace("{{lista_pendientes_hoy}}", pendingTodayListStr, ignoreCase = true)
                .replace("{{total_pendiente_hoy}}", pendingTodayTotalStr, ignoreCase = true)
                .replace("{{pending_expenses_today}}", pendingTodayTotalStr, ignoreCase = true)
                .replace("{{paid_expenses_today}}", "$${formatAmount(paidExpensesToday)}", ignoreCase = true)
                .replace("{{gastos_pagados_hoy}}", "$${formatAmount(paidExpensesToday)}", ignoreCase = true)
                .replace("{{cantidad_pendientes_hoy}}", pendingToday.size.toString(), ignoreCase = true)
                .replace("{{lista_pendientes_todos}}", allPendingListStr, ignoreCase = true)
                .replace("{{total_pendiente_todos}}", allPendingTotalStr, ignoreCase = true)
                .replace("{{punto_venta}}", posNameStr, ignoreCase = true)
                .replace("{{piezas_hoy_punto}}", posPiecesTodayStr, ignoreCase = true)
                .replace("{{venta_hoy_punto}}", posSalesTodayStr, ignoreCase = true)
                .replace("{{total_ventas_hoy}}", "$${formatAmount(totalSalesToday)}", ignoreCase = true)
                .replace("{{total_sales_today}}", "$${formatAmount(totalSalesToday)}", ignoreCase = true)
                .replace("{{total_gastos_hoy}}", "$${formatAmount(totalExpensesToday)}", ignoreCase = true)
                .replace("{{total_expenses_today}}", "$${formatAmount(totalExpensesToday)}", ignoreCase = true)
                .replace("{{total_sales_yesterday}}", "$${formatAmount(totalSalesYesterday)}", ignoreCase = true)
                .replace("{{total_ventas_ayer}}", "$${formatAmount(totalSalesYesterday)}", ignoreCase = true)
                .replace("{{total_expenses_yesterday}}", "$${formatAmount(totalExpensesYesterday)}", ignoreCase = true)
                .replace("{{total_gastos_ayer}}", "$${formatAmount(totalExpensesYesterday)}", ignoreCase = true)
                .replace("{{total_sales_month}}", "$${formatAmount(totalSalesMonth)}", ignoreCase = true)
                .replace("{{total_ventas_mes}}", "$${formatAmount(totalSalesMonth)}", ignoreCase = true)
                .replace("{{total_expenses_month}}", "$${formatAmount(totalExpensesMonth)}", ignoreCase = true)
                .replace("{{total_gastos_mes}}", "$${formatAmount(totalExpensesMonth)}", ignoreCase = true)
                .replace("{{gorditas_sold_today}}", "$gorditasSoldToday piezas", ignoreCase = true)
                .replace("{{gorditas_vendidas_hoy}}", "$gorditasSoldToday piezas", ignoreCase = true)
                .replace("{{gorditas_sold_week}}", "$gorditasSoldWeek piezas", ignoreCase = true)
                .replace("{{gorditas_vendidas_semana}}", "$gorditasSoldWeek piezas", ignoreCase = true)
                .replace("{{net_balance_today}}", "$${formatAmount(netBalanceToday)}", ignoreCase = true)
                .replace("{{balance_neto_hoy}}", "$${formatAmount(netBalanceToday)}", ignoreCase = true)
                .replace("{{balance_hoy}}", "$${formatAmount(netBalanceToday)}", ignoreCase = true)
                .replace("{{net_balance_week}}", "$${formatAmount(netBalanceWeek)}", ignoreCase = true)
                .replace("{{balance_neto_semana}}", "$${formatAmount(netBalanceWeek)}", ignoreCase = true)
                .replace("{{balance_semana}}", "$${formatAmount(netBalanceWeek)}", ignoreCase = true)
                .replace("{{available_cash}}", "$${formatAmount(availableCashVal)}", ignoreCase = true)
                .replace("{{efectivo_disponible}}", "$${formatAmount(availableCashVal)}", ignoreCase = true)
                .replace("{{saldo_disponible}}", "$${formatAmount(availableCashVal)}", ignoreCase = true)
                .replace("{{today_contributions_due}}", "$${formatAmount(todayContributionsDueVal)}", ignoreCase = true)
                .replace("{{aportacion_sugerida_hoy}}", "$${formatAmount(todayContributionsDueVal)}", ignoreCase = true)
                .replace("{{aportaciones_sugeridas_hoy}}", "$${formatAmount(todayContributionsDueVal)}", ignoreCase = true)
                .replace("{{today_contributions_paid}}", "$${formatAmount(todayContributionsPaidVal)}", ignoreCase = true)
                .replace("{{aportacion_pagada_hoy}}", "$${formatAmount(todayContributionsPaidVal)}", ignoreCase = true)
                .replace("{{aportaciones_pagadas_hoy}}", "$${formatAmount(todayContributionsPaidVal)}", ignoreCase = true)
                .replace("{{total_aportaciones_hoy}}", "$${formatAmount(todayContributionsPaidVal)}", ignoreCase = true)
                .replace("{{total_aportaciones_pagadas_hoy}}", "$${formatAmount(todayContributionsPaidVal)}", ignoreCase = true)
                .replace("{{aportaciones_hoy}}", "$${formatAmount(todayContributionsPaidVal)}", ignoreCase = true)
                .replace("{{active_plans_count}}", activePlansCountVal.toString(), ignoreCase = true)
                .replace("{{planes_activos}}", activePlansCountVal.toString(), ignoreCase = true)
                .replace("{{detalle_puntos_venta}}", "", ignoreCase = true)
                .replace("{{resumen_importacion_ventas}}", "", ignoreCase = true)
                .replace("{{cantidad_registros_importados}}", "0", ignoreCase = true)
                .replace("{{fechas_importadas}}", "1 fecha", ignoreCase = true)
                .replace("{{total_ventas_reportadas}}", "$${formatAmount(totalSalesToday)}", ignoreCase = true)
                .replace("{{total_piezas_reportadas}}", "$gorditasSoldToday piezas", ignoreCase = true)
                .replace("{{fecha}}", formatShortSpanishDate(nowMillis), ignoreCase = true)
                .replace("{{date}}", formatShortSpanishDate(nowMillis), ignoreCase = true)

            if (!template.contains("{{") && matchedTx != null) {
                val triggerExampleProduct = extractLastPurchaseTarget(normalizePatternText(triggerExample))
                if (!triggerExampleProduct.isNullOrBlank()) {
                    result = result.replace(
                        Regex("""\b${Regex.escape(triggerExampleProduct)}\b""", RegexOption.IGNORE_CASE),
                        productDisplay
                    )
                }
                result = result.replace(
                    Regex("""\bel\s+\d{1,2}\s+(?:de\s+)?(?:ene|feb|mar|abr|may|jun|jul|ago|sep|oct|nov|dic)[a-z]*""", RegexOption.IGNORE_CASE),
                    "el $lastDateStr"
                )
                result = result.replace(
                    Regex("""\bcompraste\s+\d+(?:\.\d+)?\s+[a-zA-ZáéíóúñÁÉÍÓÚÑ]+""", RegexOption.IGNORE_CASE),
                    "compraste $lastQtyStr"
                )
            }

            return result
        }

        // =====================================================================
        // SMART EXPENSE CONCEPT & CATEGORY INFERENCE
        // =====================================================================

        fun isSmartFoodOrPlacePurchase(rawConcept: String): Boolean {
            val norm = normalizePatternText(rawConcept)
            if (Regex("""\ben\s+(?:la|el|los|las)\b""").containsMatchIn(norm)) return true
            val foodKeywords = setOf(
                "taco", "tacos", "taquiza", "comida", "almuerzo", "desayuno", "cena",
                "lonche", "torta", "tortas", "burrito", "burritos", "pizza", "hamburguesa",
                "carnitas", "barbacoa", "menudo", "pozole", "tamales", "restaurante",
                "comedor", "fondita", "mariscos", "sushi", "alitas", "boneless"
            )
            val tokens = norm.split(Regex("""\s+""")).filter { it.isNotBlank() }
            return tokens.any { it in foodKeywords }
        }

        /**
         * Cleans establishment purchase phrases such as:
         * - "compre tacos en la taquiza del guero" -> "Tacos taquiza del guero"
         * - "tacos en la taquiza del guero" -> "Tacos taquiza del guero"
         * while preserving normal expense concepts with standard capitalization.
         */
        fun formatSmartExpenseConcept(rawConcept: String): String {
            val strippedPrefix = rawConcept.trim()
                .replace(Regex("""^(?:compre|compré|gaste\s+en|gasto\s+de|gasto\s+en|gasto)\s+""", RegexOption.IGNORE_CASE), "")
                .replace(Regex("""^(?:un|una|unos|unas)\s+""", RegexOption.IGNORE_CASE), "")
                .trim()

            if (Regex("""\s+en\s+(?:la\s+|el\s+|los\s+|las\s+)?""", RegexOption.IGNORE_CASE).containsMatchIn(strippedPrefix)) {
                val collapsed = strippedPrefix
                    .replace(Regex("""\s+en\s+(?:la\s+|el\s+|los\s+|las\s+)?""", RegexOption.IGNORE_CASE), " ")
                    .replace(Regex("""\s+"""), " ")
                    .trim()
                return collapsed.replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
                }
            }

            return capitalizeWords(strippedPrefix)
        }

        /**
         * Intelligently assigns a semantic category based on the expense description.
         * E.g., "compre tacos en la taquiza del guero $300" -> "Alimentos"
         */
        fun inferSmartExpenseCategory(conceptText: String, fallbackCategory: String?): String {
            val norm = normalizePatternText(conceptText)
            val tokens = norm.split(Regex("""\s+""")).filter { it.isNotBlank() }.toSet()

            val foodWords = setOf(
                "taco", "tacos", "taquiza", "taqueria", "comida", "almuerzo", "desayuno", "cena",
                "lonche", "lonches", "torta", "tortas", "gordita", "gorditas", "burrito", "burritos",
                "pizza", "hamburguesa", "hamburguesas", "pollo", "asadero", "carnitas", "barbacoa",
                "menudo", "pozole", "tamal", "tamales", "elote", "snack", "botana", "refresco",
                "refrescos", "coca", "pepsi", "jugo", "cafe", "pan", "pastel", "restaurante",
                "comedor", "fondita", "cocina", "mariscos", "sushi", "alitas", "boneless",
                "quesadilla", "quesadillas", "enchiladas", "chilaquiles", "fruta", "verdura", "despensa"
            )
            if (tokens.any { it in foodWords }) {
                return "Alimentos"
            }

            val transportWords = setOf(
                "taxi", "uber", "didi", "gasolina", "diesel", "combustible", "pasaje",
                "camion", "autobus", "caseta", "peaje", "estacionamiento", "flete", "envio",
                "llanta", "ponchadura", "taller", "mecanico", "afinacion"
            )
            if (tokens.any { it in transportWords }) {
                return "Transporte"
            }

            val serviceWords = setOf(
                "luz", "cfe", "simas", "internet", "telmex", "izzi", "totalplay",
                "telefono", "celular", "recarga", "saldo", "telcel", "renta", "alquiler"
            )
            if (tokens.any { it in serviceWords }) {
                return "Servicios"
            }

            val maintenanceWords = setOf(
                "reparacion", "plomero", "electricista", "pintura", "ferreteria", "herramienta", "mantenimiento"
            )
            if (tokens.any { it in maintenanceWords }) {
                return "Mantenimiento"
            }

            val payrollWords = setOf(
                "sueldo", "sueldos", "salario", "salarios", "raya", "rayas",
                "nomina", "nominas", "adelanto", "liquidacion", "quincena",
                "aguinaldo", "finiquito", "jornal", "empleado", "empleados",
                "ayudante", "trabajador", "trabajadores", "propina", "bono"
            )
            if (tokens.any { it in payrollWords }) {
                return "Nómina"
            }

            val healthWords = setOf(
                "farmacia", "medicina", "medicamento", "doctor", "consulta", "hospital", "dentista"
            )
            if (tokens.any { it in healthWords }) {
                return "Salud"
            }

            return fallbackCategory?.takeIf { it.isNotBlank() } ?: "Operación"
        }

        // =====================================================================
        // ASSISTANT COMMANDS HELP ("comandos", "que puedes hacer por mi")
        // =====================================================================

        fun isCommandsHelpQuery(normInput: String): Boolean {
            val norm = normalizeTyposInInstruction(normInput.trim('?', '¿', '!', '¡', '.', ',', ':'))
            val exactMatches = setOf(
                "comandos",
                "comando",
                "lista de comandos",
                "ver comandos",
                "mostrar comandos",
                "muestrame los comandos",
                "cuales son los comandos",
                "todos los comandos",
                "comandos disponibles",
                "menu de comandos",
                "que comandos tienes",
                "que comandos puedo usar",
                "que puedes hacer por mi",
                "que puedes hacer",
                "que sabes hacer",
                "en que me puedes ayudar",
                "como funcionas",
                "ayuda",
                "help"
            )
            if (norm in exactMatches) return true
            return Regex(
                """^(?:dime\s+|enviame\s+|mandame\s+|muestrame\s+|cuales\s+son\s+|ver\s+|mostrar\s+)?(?:todos\s+)?(?:los\s+|tus\s+)?comandos(?:\s+disponibles|\s+que\s+puedo\s+usar)?$|^que\s+puedes\s+hacer(?:\s+por\s+mi)?$|^en\s+que\s+(?:me\s+)?puedes\s+ayudar$"""
            ).matches(norm)
        }

        fun buildCommandsListResult(
            customPrompts: List<CustomAssistantPrompt> = emptyList()
        ): CommandExecutionResult {
            val userDefinedRules = customPrompts.filter {
                it.enabled && !it.id.startsWith("default_") && it.triggerExample.isNotBlank()
            }

            val reply = buildString {
                append("🤖 *GUÍA DE COMANDOS DEL ASISTENTE*\n")
                append("Aquí tienes todo lo que puedo hacer por ti:\n\n")

                append("📦 *1. VENTAS Y PUNTOS DE VENTA*\n")
                append("• *Registrar envío de piezas (Hoy):*\n")
                append("  _\"Jaco 64, Colonia 64, Jacobo 48\"_ o _\"Jaco llevo 64\"_\n")
                append("• *Registrar envío en fecha específica:*\n")
                append("  _\"Lunes: Jaco 64, Colonia 64\"_ o _\"01 nov: Jaco 64\"_\n")
                append("• *Confirmar venta en Colonia (con almuerzo y taxi):*\n")
                append("  _\"En la colonia se vendio todo, se fue en taxi\"_ o _\"En la colonia quedaron 4, pago taxi\"_\n")
                append("• *Confirmar venta en otros puntos:*\n")
                append("  _\"Jaco vendio todo\"_, _\"Josue ok\"_ o _\"A Jaco le quedaron 4\"_\n")
                append("• *Lote de ventas confirmadas:*\n")
                append("  _\"josue 64 ok, colonia 64 ok, jaco 49 ok\"_\n\n")

                append("🛒 *2. GASTOS Y PRODUCTOS (POR CATEGORÍA)*\n")
                append("_(Busco automáticamente cada producto en tu base de datos de Categoría y Productos)_\n")
                append("• *Registrar por monto directo:*\n")
                append("  _\"300 de gasolina\"_, _\"300 de prensado\"_, _\"$150 de queso\"_\n")
                append("• *Registrar por cantidad (multiplica por su precio):*\n")
                append("  _\"4 de leche\"_, _\"2 kg de manteca\"_, _\"1 bulto de maiz\"_\n")
                append("• *Registrar varios gastos juntos:*\n")
                append("  _\"Anota 4 de leche, 2 de manteca y 300 de gasolina\"_\n")
                append("• *Registrar gasto ya pagado:*\n")
                append("  _\"pague $300 de manteca\"_ o _\"300 de gasolina pagado\"_\n\n")

                append("✅ *3. ACTUALIZAR ESTATUS, MONTOS Y PRECIOS*\n")
                append("• *Marcar gasto como Pagado:*\n")
                append("  _\"pague la leche\"_, _\"ya pague el queso\"_ o _\"pague la manteca y el queso de hoy\"_\n")
                append("• *Liquidar todo lo pendiente del día:*\n")
                append("  _\"pague toda la inversion de hoy\"_\n")
                append("• *Cambiar monto de un registro del día:*\n")
                append("  _\"el prensado cambio a $200 y ya lo pague\"_\n")
                append("• *Actualizar precio base de un producto en catálogo:*\n")
                append("  _\"El prensado ahora cuesta $280\"_\n\n")

                append("👷 *4. ASISTENCIA DE EMPLEADOS*\n")
                append("• *Asistencia completa (todos asistieron):*\n")
                append("  _\"Asistencia de hoy: completa\"_\n")
                append("• *Registrar falta(s) del día:*\n")
                append("  _\"Asistencia de hoy: falto Esau\"_\n\n")

                append("🏦 *5. PLAN DE PAGOS Y APORTACIONES*\n")
                append("• *Registrar aportación a cuenta/plan:*\n")
                append("  _\"Aparte 500 para la pitarra\"_ o _\"Aporte $500 a la pitarra y $500 a Ramon\"_\n")
                append("• *Consultar aportaciones de hoy:*\n")
                append("  _\"¿Cuánto tengo que aportar hoy?\"_\n")
                append("• *Crear nuevo plan de pago:*\n")
                append("  _\"Crear plan de pago para Pitarra, semanal, 8 pagos de $500, inicia el sábado\"_\n\n")

                append("📊 *6. CONSULTAS, CORTES Y RESÚMENES*\n")
                append("• *Corte / Resumen del día:*\n")
                append("  _\"Resumen diario\"_ o _\"Corte de hoy\"_\n")
                append("• *Corte / Resumen de la semana:*\n")
                append("  _\"Resumen semanal\"_ o _\"Ticket semanal\"_\n")
                append("• *Consultar ventas y balance de hoy:*\n")
                append("  _\"¿Cuánto llevamos de ventas hoy?\"_\n")
                append("• *Consultar gastos pendientes:*\n")
                append("  _\"¿Qué pagos tengo sin pagar hoy?\"_\n")
                append("• *Sumar gastos por producto o categoría:*\n")
                append("  _\"¿Cuánto gasté en gasolina esta semana?\"_\n")
                append("• *Consultar última compra de un producto:*\n")
                append("  _\"¿Cuándo fue la última vez que compré maíz?\"_")

                if (userDefinedRules.isNotEmpty()) {
                    append("\n\n⚡ *7. TUS REGLAS PERSONALIZADAS*\n")
                    userDefinedRules.forEach { rule ->
                        append("• *${rule.displayTitle()}:* _\"${rule.triggerExample}\"_\n")
                    }
                }
            }.trim()

            return CommandExecutionResult(
                replyText = reply,
                actionBadges = listOf("LISTA DE COMANDOS • Guía completa del asistente")
            )
        }

        // =====================================================================
        // WEEKLY SUMMARY TICKET & TODAY CONTRIBUTIONS QUERIES
        // =====================================================================

        fun isWeeklySummaryTicketQuery(normInput: String): Boolean {
            val norm = normalizeTyposInInstruction(normInput.trim('?', '¿', '!', '¡', '.', ','))
            return Regex(
                """^(?:dame\s+el\s+|mostrar\s+|muestra\s+el\s+|enviar\s+|envia\s+el\s+|ver\s+)?(?:resumen\s+semanal|resumen\s+de\s+la\s+semana|corte\s+semanal|corte\s+de\s+caja\s+semanal|ticket\s+semanal|tiket\s+semanal|historial\s+semanal)$"""
            ).matches(norm)
        }

        fun isDailySummaryTicketQuery(normInput: String): Boolean {
            val norm = normalizeTyposInInstruction(normInput.trim('?', '¿', '!', '¡', '.', ','))
            return Regex(
                """^(?:dame\s+el\s+|mostrar\s+|muestra\s+el\s+|enviar\s+|envia\s+el\s+|ver\s+)?(?:resumen\s+diario|resumen\s+del\s+dia|resumen\s+de\s+hoy|corte\s+diario|corte\s+de\s+hoy|corte\s+del\s+dia|corte\s+de\s+caja\s+de\s+hoy|corte\s+de\s+caja\s+diario|ticket\s+diario|tiket\s+diario)$"""
            ).matches(norm)
        }

        fun isTodayContributionsQuery(normInput: String): Boolean {
            val norm = normalizeTyposInInstruction(normInput.trim('?', '¿', '!', '¡', '.', ','))
                .replace(Regex("""\btego\b"""), "tengo")
                .replace(Regex("""\btngo\b"""), "tengo")
                .replace(Regex("""\btenog\b"""), "tengo")
            val patterns = listOf(
                Regex("""^(?:cuanto|que)\s+(?:tengo|debo|hay|toca|necesito|me\s+toca|me\s+falta)\s+(?:que\s+|de\s+|por\s+)?(?:aportar|apartar|abonar)(?:\s+(?:hoy|el\s+dia\s+de\s+hoy|ahorita|en\s+el\s+dia))?$"""),
                Regex("""^(?:cuanto\s+es\s+)?(?:el\s+|mi\s+)?total\s+(?:a|por|de)\s+(?:aportar|apartar|abonar)(?:\s+hoy)?$"""),
                Regex("""^(?:que\s+|cuales\s+)?(?:aportaciones|abonos)\s+(?:tengo|tocan|hay|pendientes)(?:\s+(?:hoy|pendientes|por\s+hacer|sin\s+pagar))*$"""),
                Regex("""^(?:aportaciones|abonos)\s+(?:de\s+hoy|hoy|pendientes(?:\s+hoy)?)$""")
            )
            return patterns.any { it.matches(norm) }
        }

        fun buildTodayContributionsResult(
            dashboardData: LedgerDashboardData,
            nowMillis: Long
        ): CommandExecutionResult {
            val scope = com.example.ui.components.PaymentPlanPreferences.dailyReserveScopeFlow.value
            val (nowYear, nowWeek) = LedgerTransaction.computeYearAndWeek(nowMillis)
            val uiModels = when (scope) {
                com.example.ui.components.DailyReserveScope.VISIBLE_TWO_WEEKS -> dashboardData.paymentPlans
                com.example.ui.components.DailyReserveScope.CURRENT_WEEK_ONLY -> dashboardData.paymentPlans.filter { planUi ->
                    planUi.dueYear < nowYear || (planUi.dueYear == nowYear && planUi.dueWeekOfYear <= nowWeek)
                }
            }
            val strictActiveForToday = uiModels
                .filter { !it.isCompleted && !it.isMarkedAsPaid && it.todayPromptAmount > 0.0 }
                .map { it to it.todayPromptAmount }

            val effectiveItems: List<Pair<PaymentPlanUiModel, Double>> = if (strictActiveForToday.isNotEmpty()) {
                strictActiveForToday
            } else {
                // Fallback 1: Incomplete plans in the current active week group that have not received a contribution today
                val activeList = uiModels.filter { !it.isMarkedAsPaid }
                val currentWeekPlans = LedgerViewModel
                    .groupPaymentPlansByWeekNearestFirst(activeList, nowMillis)
                    .firstOrNull { it.isCurrentWeek }
                    ?.plans
                    ?.filter { !it.isCompleted && !it.hasContributedToday && it.remainingAmount > 0.0 }
                    .orEmpty()

                val fallbackPool = if (currentWeekPlans.isNotEmpty()) {
                    currentWeekPlans
                } else {
                    activeList.filter { !it.isCompleted && !it.hasContributedToday && it.remainingAmount > 0.0 }
                }

                fallbackPool.map { model ->
                    val amountForToday = model.todayPromptAmount.takeIf { it > 0.0 }
                        ?: model.recommendedContributionRounded10.takeIf { it > 0.0 }
                        ?: PaymentPlan.roundToNearestTen(model.remainingAmount)
                    model to amountForToday
                }.filter { it.second > 0.0 }
            }

            if (effectiveItems.isEmpty()) {
                val alreadyContributedToday = uiModels.sumOf { it.todayContributedAmount }
                val msg = if (alreadyContributedToday > 0.0) {
                    "Hoy tienes que aportar $0\n✅ Ya cubriste tus aportaciones del día de hoy ($${formatAmountCompact(alreadyContributedToday)} abonados hoy)."
                } else {
                    "Hoy tienes que aportar $0\n✅ No tienes aportaciones pendientes por cubrir el día de hoy."
                }
                return CommandExecutionResult(
                    replyText = msg,
                    actionBadges = listOf("APORTACIONES HOY • $0.00")
                )
            }

            val totalToday = effectiveItems.sumOf { it.second }
            val lines = effectiveItems.joinToString("\n") { (model, amount) ->
                val planTitle = model.plan.displayLabel.ifBlank { model.plan.name }
                "- $planTitle $${formatAmountCompact(amount)}"
            }

            return CommandExecutionResult(
                replyText = "Hoy tienes que aportar $${formatAmountCompact(totalToday)}\n$lines",
                actionBadges = listOf("APORTACIONES HOY (${effectiveItems.size}) • $${formatAmountCompact(totalToday)}")
            )
        }

        fun buildWeeklySummaryTicketResult(
            dashboardData: LedgerDashboardData,
            nowMillis: Long
        ): CommandExecutionResult {
            val currentWeekTxs = filterTransactionsByPeriod(
                transactions = dashboardData.allTransactions,
                period = PeriodFilter.THIS_WEEK,
                nowMillis = nowMillis
            )
            // If current week has transactions, use them; otherwise fallback to the most recent active week
            val weekTxs = if (currentWeekTxs.isNotEmpty()) {
                currentWeekTxs
            } else {
                val latestTx = dashboardData.allTransactions.maxByOrNull { it.dateMillis }
                if (latestTx != null) {
                    filterTransactionsByPeriod(
                        transactions = dashboardData.allTransactions,
                        period = PeriodFilter.THIS_WEEK,
                        nowMillis = latestTx.dateMillis
                    )
                } else {
                    emptyList()
                }
            }

            val referenceMillis = weekTxs.maxOfOrNull { it.dateMillis } ?: nowMillis
            val weekStartMillis = Calendar.getInstance().apply {
                firstDayOfWeek = Calendar.MONDAY
                timeInMillis = referenceMillis
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                val dow = get(Calendar.DAY_OF_WEEK)
                val diffToMonday = if (dow == Calendar.SUNDAY) -6 else (Calendar.MONDAY - dow)
                add(Calendar.DAY_OF_YEAR, diffToMonday)
            }.timeInMillis
            val weekEndMillis = Calendar.getInstance().apply {
                timeInMillis = weekStartMillis
                add(Calendar.DAY_OF_YEAR, 6)
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }.timeInMillis

            val incomes = weekTxs.filter { it.type == TransactionType.INCOME.name }
            val expenses = weekTxs.filter { it.type == TransactionType.EXPENSE.name }

            // Group incomes by Point of Sale / concept (e.g., Josue $3,400, Jaco $3,000)
            val groupedIncomes = incomes
                .groupBy { tx ->
                    val rawKey = tx.posName.ifBlank {
                        tx.reason.substringBefore("(").removePrefix("Venta:").trim().ifBlank {
                            tx.category.ifBlank { "Otros Ingresos" }
                        }
                    }
                    normalizePatternText(rawKey)
                }
                .map { (_, list) ->
                    val sample = list.first()
                    val label = sample.posName.ifBlank {
                        sample.reason.substringBefore("(").removePrefix("Venta:").trim().ifBlank {
                            sample.category.ifBlank { "Otros Ingresos" }
                        }
                    }
                    label to list.sumOf { it.amount }
                }
                .sortedByDescending { it.second }

            // Group expenses by Product / reason, consolidating all payroll payments & advances into a single "Nómina" entry
            val groupedExpenses = expenses
                .groupBy { tx ->
                    if (isPayrollExpenseTransaction(tx)) {
                        "nomina"
                    } else {
                        val rawKey = tx.productName.ifBlank {
                            tx.reason.substringBefore("(").trim().ifBlank {
                                tx.category.ifBlank { "Otros Gastos" }
                            }
                        }
                        normalizePatternText(rawKey)
                    }
                }
                .map { (groupKey, list) ->
                    if (groupKey == "nomina") {
                        "Nómina" to list.sumOf { it.amount }
                    } else {
                        val sample = list.first()
                        val label = sample.productName.ifBlank {
                            sample.reason.substringBefore("(").trim().ifBlank {
                                sample.category.ifBlank { "Otros Gastos" }
                            }
                        }
                        label to list.sumOf { it.amount }
                    }
                }
                .sortedByDescending { it.second }

            // Group payment plan contributions ("Aportaciones") for the week by plan name/label
            val rawContributionEntries = mutableListOf<Pair<String, Double>>()
            for (model in dashboardData.paymentPlans) {
                val planTitle = model.plan.displayLabel.ifBlank { model.plan.name }.ifBlank { "Plan de Pago" }
                val contribsInWeek = model.contributions.filter { c ->
                    c.dateMillis in weekStartMillis..weekEndMillis && c.amount > 0.0
                }
                if (contribsInWeek.isNotEmpty()) {
                    contribsInWeek.forEach { c ->
                        rawContributionEntries.add(planTitle to c.amount)
                    }
                } else if (model.contributions.isEmpty() && model.paidAmount > 0.0) {
                    val dueMillis = model.plan.dueDateMillis
                    if (dueMillis in weekStartMillis..weekEndMillis || !model.isCompleted) {
                        rawContributionEntries.add(planTitle to model.paidAmount)
                    }
                }
            }

            // If no contributions were in the exact [weekStartMillis..weekEndMillis] window, fallback to any contributions recorded on active plans
            if (rawContributionEntries.isEmpty()) {
                for (model in dashboardData.paymentPlans) {
                    val planTitle = model.plan.displayLabel.ifBlank { model.plan.name }.ifBlank { "Plan de Pago" }
                    if (model.contributions.isNotEmpty()) {
                        rawContributionEntries.add(planTitle to model.contributions.sumOf { it.amount })
                    } else if (model.paidAmount > 0.0 && !model.isCompleted) {
                        rawContributionEntries.add(planTitle to model.paidAmount)
                    }
                }
            }

            val groupedContributions = rawContributionEntries
                .groupBy { (label, _) -> normalizePatternText(label) }
                .map { (_, list) ->
                    val displayLabel = list.first().first
                    displayLabel to list.sumOf { it.second }
                }
                .filter { it.second > 0.0 }
                .sortedByDescending { it.second }

            val totalIncomes = groupedIncomes.sumOf { it.second }
            val totalExpenses = groupedExpenses.sumOf { it.second }
            val totalContributions = groupedContributions.sumOf { it.second }
            val netBalance = totalIncomes - totalExpenses
            val balanceAfterContributions = netBalance - totalContributions

            val ticketReply = buildString {
                append("🧾 *RESUMEN SEMANAL / CORTE DE CAJA*\n")
                append("📅 Semana: ${formatShortSpanishDate(weekStartMillis)} al ${formatShortSpanishDate(weekEndMillis)}\n")
                append("────────────────────\n")
                append("📈 *INGRESOS POR PUNTO*\n")
                if (groupedIncomes.isEmpty()) {
                    append("• Sin ingresos registrados\n")
                } else {
                    groupedIncomes.forEach { (label, sum) ->
                        append("• $label: *$${formatAmountCompact(sum)}*\n")
                    }
                }
                append("*Total Ingresos: $${formatAmountCompact(totalIncomes)}*\n")
                append("────────────────────\n")
                append("📉 *GASTOS AGRUPADOS*\n")
                if (groupedExpenses.isEmpty()) {
                    append("• Sin gastos registrados\n")
                } else {
                    groupedExpenses.forEach { (label, sum) ->
                        append("• $label: *$${formatAmountCompact(sum)}*\n")
                    }
                }
                append("*Total Gastos: $${formatAmountCompact(totalExpenses)}*\n")
                append("────────────────────\n")
                append("🏦 *APORTACIONES*\n")
                if (groupedContributions.isEmpty()) {
                    append("• Sin aportaciones registradas\n")
                } else {
                    groupedContributions.forEach { (label, sum) ->
                        append("• $label: *$${formatAmountCompact(sum)}*\n")
                    }
                }
                append("*Total Aportaciones: $${formatAmountCompact(totalContributions)}*\n")
                append("────────────────────\n")
                append("💰 *CORTE NETO: $${formatAmountCompact(netBalance)}*")
                if (totalContributions > 0.0) {
                    append("\n💵 *SALDO TRAS APORTACIONES: $${formatAmountCompact(balanceAfterContributions)}*")
                }
            }

            return CommandExecutionResult(
                replyText = ticketReply,
                actionBadges = listOf(
                    "RESUMEN SEMANAL • Ingresos: $${formatAmountCompact(totalIncomes)} | Gastos: $${formatAmountCompact(totalExpenses)} | Aportaciones: $${formatAmountCompact(totalContributions)}"
                )
            )
        }

        fun isPayrollExpenseTransaction(tx: LedgerTransaction): Boolean {
            val catNorm = normalizePatternText(tx.category)
            val prodNorm = normalizePatternText(tx.productName)
            val reasonNorm = normalizePatternText(tx.reason)
            val payrollKeywords = listOf(
                "nomina",
                "nominas",
                "pago nomina",
                "pago de nomina",
                "adelanto de nomina",
                "adelanto nomina",
                "sueldo",
                "sueldos"
            )
            return payrollKeywords.any { kw ->
                catNorm == kw ||
                    catNorm.startsWith("$kw ") ||
                    prodNorm == kw ||
                    prodNorm.startsWith("$kw ") ||
                    prodNorm.startsWith("$kw:") ||
                    reasonNorm == kw ||
                    reasonNorm.startsWith("$kw ") ||
                    reasonNorm.startsWith("$kw:") ||
                    reasonNorm.startsWith("$kw -")
            }
        }

        fun executeDailySummaryTicket(
            dashboardData: LedgerDashboardData,
            customPrompt: CustomAssistantPrompt?,
            nowMillis: Long
        ): CommandExecutionResult {
            if (customPrompt != null) {
                val reply = renderPromptTemplate(
                    template = customPrompt.expectedResponseTemplate,
                    triggerExample = customPrompt.triggerExample,
                    queriedEntity = null,
                    dashboardData = dashboardData,
                    nowMillis = nowMillis
                )
                return CommandExecutionResult(
                    replyText = reply,
                    actionBadges = listOf("RESUMEN DIARIO • Corte personalizado del día")
                )
            }

            val totalSalesToday = dashboardData.incomeTransactions
                .filter { PaymentPlan.isSameCalendarDay(it.dateMillis, nowMillis) }
                .sumOf { it.amount }
            val totalExpensesToday = dashboardData.expenseTransactions
                .filter { PaymentPlan.isSameCalendarDay(it.dateMillis, nowMillis) }
                .sumOf { it.amount }
            val todayContributionsPaidVal = dashboardData.allContributions
                .filter { PaymentPlan.isSameCalendarDay(it.dateMillis, nowMillis) }
                .sumOf { it.amount }
            val netBalanceToday = totalSalesToday - totalExpensesToday
            val balanceAfterContributions = netBalanceToday - todayContributionsPaidVal
            val formattedDate = formatShortSpanishDate(nowMillis)

            val reply = buildString {
                append("🧾 *RESUMEN DIARIO / CORTE DE CAJA*\n")
                append("📅 Fecha: $formattedDate\n")
                append("────────────────────\n")
                append("📈 *VENTAS / INGRESOS DE HOY*\n")
                val incomeByPos = dashboardData.incomeTransactions
                    .filter { PaymentPlan.isSameCalendarDay(it.dateMillis, nowMillis) }
                    .groupBy { it.posName.ifBlank { "Venta General" } }
                if (incomeByPos.isEmpty()) {
                    append("• Sin ingresos registrados hoy\n")
                } else {
                    incomeByPos.forEach { (pos, txs) ->
                        val posTotal = txs.sumOf { it.amount }
                        val posPzas = txs.sumOf { it.gorditasSold }
                        val pzasStr = if (posPzas > 0) " ($posPzas pzas)" else ""
                        append("• $pos$pzasStr: *$${formatAmountCompact(posTotal)}*\n")
                    }
                }
                append("*Total Ventas: $${formatAmountCompact(totalSalesToday)}*\n")
                append("────────────────────\n")
                append("📉 *GASTOS DE HOY*\n")
                val expenseByCategory = dashboardData.expenseTransactions
                    .filter { PaymentPlan.isSameCalendarDay(it.dateMillis, nowMillis) }
                    .groupBy { tx ->
                        if (isPayrollExpenseTransaction(tx)) "Nómina" else tx.category.ifBlank { "General" }
                    }
                if (expenseByCategory.isEmpty()) {
                    append("• Sin gastos registrados hoy\n")
                } else {
                    expenseByCategory.forEach { (cat, txs) ->
                        val catTotal = txs.sumOf { it.amount }
                        append("• $cat: *$${formatAmountCompact(catTotal)}*\n")
                    }
                }
                append("*Total Gastos: $${formatAmountCompact(totalExpensesToday)}*\n")
                append("────────────────────\n")
                append("🏦 *APORTACIONES A PLANES DE HOY*\n")
                val todayContribs = dashboardData.allContributions
                    .filter { PaymentPlan.isSameCalendarDay(it.dateMillis, nowMillis) }
                if (todayContribs.isEmpty()) {
                    append("• Sin aportaciones hoy\n")
                } else {
                    todayContribs.forEach { contrib ->
                        val planName = dashboardData.paymentPlans.firstOrNull { it.plan.id == contrib.planId }?.plan?.name
                            ?: "Plan"
                        append("• $planName: *$${formatAmountCompact(contrib.amount)}*\n")
                    }
                }
                append("*Total Aportaciones: $${formatAmountCompact(todayContributionsPaidVal)}*\n")
                append("────────────────────\n")
                append("💰 *BALANCE NETO DE HOY: $${formatAmountCompact(netBalanceToday)}*")
                if (todayContributionsPaidVal > 0.0) {
                    append("\n💵 *SALDO TRAS APORTACIONES: $${formatAmountCompact(balanceAfterContributions)}*")
                }
            }

            return CommandExecutionResult(
                replyText = reply,
                actionBadges = listOf(
                    "RESUMEN DIARIO • Ventas: $${formatAmountCompact(totalSalesToday)} | Gastos: $${formatAmountCompact(totalExpensesToday)} | Aportaciones: $${formatAmountCompact(todayContributionsPaidVal)}"
                )
            )
        }

        // =====================================================================
        // PAYMENT PLAN CONTRIBUTIONS ("Aporte $500 a la pitarra y $500 a Ramon")
        // =====================================================================

        fun extractPaymentPlanContributions(rawMessage: String): List<Pair<String, Double>> {
            val norm = normalizePatternText(rawMessage).trim('.', '!', '¡', '?', '¿')
            val triggerPrefix = Regex(
                """^(?:ya\s+)?(?:aporte|abone|aparte|le\s+aporte|le\s+abone|le\s+aparte|meti|deposite)\b""",
                RegexOption.IGNORE_CASE
            )
            if (!triggerPrefix.containsMatchIn(norm)) return emptyList()

            val body = norm.replaceFirst(triggerPrefix, "").trim()
            if (body.isBlank()) return emptyList()

            val results = mutableListOf<Pair<String, Double>>()

            // Pattern 1: "$500 a la pitarra" / "500 a Ramon" / "$500 para pitarra jaco"
            val amountFirstRegex = Regex(
                """\$?\s*(\d+(?:\.\d+)?)\s*(?:pesos\s*)?(?:a|al|para|en|de)\s+(?:la\s+|el\s+|los\s+|las\s+|cuenta\s+|plan\s+)?([a-zA-Z0-9#\s]+?)(?=(?:\s*(?:,|;|\s+y\s+|\s+e\s+)\s*(?:(?:aporte|abone|aparte)\s+)?\$?\s*\d)|(?:\s*(?:,|;|\s+y\s+|\s+e\s+)\s*a\s+)|$)""",
                RegexOption.IGNORE_CASE
            )
            for (match in amountFirstRegex.findAll(body)) {
                val amount = match.groupValues[1].toDoubleOrNull() ?: 0.0
                val target = match.groupValues[2]
                    .replace(Regex("""^(?:la|el|los|las|a|al|para)\s+"""), "")
                    .trim()
                if (amount > 0.0 && target.isNotBlank()) {
                    results.add(target to amount)
                }
            }

            if (results.isNotEmpty()) return results

            // Pattern 2: "a la pitarra $500 y a Ramon $500"
            val targetFirstRegex = Regex(
                """(?:a|al|para|en)\s+(?:la\s+|el\s+|los\s+|las\s+)?([a-zA-Z0-9#\s]+?)\s+(?:le\s+(?:aporte|abone|aparte)\s+)?\$?\s*(\d+(?:\.\d+)?)(?:\s*pesos)?""",
                RegexOption.IGNORE_CASE
            )
            for (match in targetFirstRegex.findAll(body)) {
                val target = match.groupValues[1]
                    .replace(Regex("""^(?:la|el|los|las)\s+"""), "")
                    .trim()
                val amount = match.groupValues[2].toDoubleOrNull() ?: 0.0
                if (amount > 0.0 && target.isNotBlank()) {
                    results.add(target to amount)
                }
            }

            return results
        }

        fun findMatchingPaymentPlanForContribution(
            targetQuery: String,
            activeCycleModels: List<PaymentPlanUiModel>,
            activeIncompleteModels: List<PaymentPlanUiModel>,
            allModels: List<PaymentPlanUiModel>
        ): PaymentPlanUiModel? {
            val stopWords = setOf("el", "la", "los", "las", "de", "del", "a", "al", "para", "en", "cuenta", "plan")
            val normQuery = normalizePatternText(targetQuery)
            val queryTokens = normQuery.split(Regex("""\s+""")).filter { it.isNotBlank() && it !in stopWords }
            if (queryTokens.isEmpty()) return null

            fun tokenSimilarity(a: String, b: String): Double {
                if (a == b) return 1.0
                if (a.contains(b) || b.contains(a)) return 0.9
                val maxLen = maxOf(a.length, b.length)
                if (maxLen == 0) return 1.0
                val dp = IntArray(b.length + 1) { it }
                for (i in 1..a.length) {
                    var prev = dp[0]
                    dp[0] = i
                    for (j in 1..b.length) {
                        val temp = dp[j]
                        val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                        dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + cost)
                        prev = temp
                    }
                }
                val dist = dp[b.length]
                return (1.0 - dist.toDouble() / maxLen.toDouble()).coerceAtLeast(0.0)
            }

            fun scoreCandidate(model: PaymentPlanUiModel): Int {
                val normTitle = normalizePatternText(model.plan.displayLabel)
                val normName = normalizePatternText(model.plan.name)
                if (normTitle == normQuery || normName == normQuery) return 100
                if (normTitle.contains(normQuery) || normName.contains(normQuery)) return 88
                val candidateTokens = (normTitle.split(Regex("""\s+""")) + normName.split(Regex("""\s+""")))
                    .filter { it.isNotBlank() && it !in stopWords }
                    .distinct()
                val matchedTokens = queryTokens.count { qToken ->
                    normTitle.contains(qToken) || normName.contains(qToken) ||
                        candidateTokens.any { cToken -> tokenSimilarity(qToken, cToken) >= 0.72 }
                }
                if (matchedTokens == queryTokens.size) return 78
                if (matchedTokens > 0) return 45 * matchedTokens / queryTokens.size
                val fullSim = maxOf(tokenSimilarity(normQuery, normName), tokenSimilarity(normQuery, normTitle))
                if (fullSim >= 0.68) return (fullSim * 75).toInt()
                return 0
            }

            for (pool in listOf(activeCycleModels, activeIncompleteModels, allModels)) {
                val best = pool
                    .map { it to scoreCandidate(it) }
                    .filter { it.second >= 40 }
                    .maxByOrNull { it.second }
                    ?.first
                if (best != null) return best
            }
            return null
        }

        // =====================================================================
        // "NUEVO PLAN DE PAGO" PARSER & CONVERSATIONAL DRAFT ENGINE
        // =====================================================================

        fun isNewPaymentPlanCommand(rawMessage: String): Boolean {
            val norm = normalizePatternText(rawMessage)
            return Regex(
                """^(?:crea|crear|nuevo|nueva|registrar|registra|agregar|agrega|programa|programar)\s+(?:un\s+)?(?:nuevo\s+)?plan\s*(?:de\s+pagos?|de\s+pago|para\b)""",
                RegexOption.IGNORE_CASE
            ).containsMatchIn(norm) ||
                norm.contains("nombre del plan:")
        }

        fun mergePaymentPlanDraftFromMessage(
            rawMessage: String,
            currentDraft: PendingPaymentPlanDraft,
            isContinuation: Boolean,
            nowMillis: Long
        ): PendingPaymentPlanDraft {
            val norm = normalizePatternText(rawMessage)
            var updated = currentDraft

            // 1. Extract Name
            val explicitNameLabel = Regex("""nombre\s+del\s+plan\s*:\s*([^\n,;]+)""", RegexOption.IGNORE_CASE)
                .find(rawMessage)?.groupValues?.get(1)?.trim()
            val inlinePlanName = Regex(
                """(?:plan\s+(?:de\s+pagos?\s+)?(?:para|de|llamado)\s+|para\s+)([^,;\n]+?)(?=\s*(?:,|;|\bes\s+un\b|\bcargo\b|\brecurrente\b|\bno\s+recurrente\b|\bpago\s+unico\b|\b\d+\s*(?:pagos?|exhibiciones?|semanas?|quincenas?|meses)\b|\binicia\b|\bvence\b|\bfecha\b|\$|$))""",
                RegexOption.IGNORE_CASE
            ).find(rawMessage)?.groupValues?.get(1)?.trim()

            val extractedName = (explicitNameLabel ?: inlinePlanName)
                ?.replace(Regex("""^(?:el|la|un|una)\s+""", RegexOption.IGNORE_CASE), "")
                ?.trim()
                ?.takeIf { it.isNotBlank() }

            if (extractedName != null) {
                updated = updated.copy(name = capitalizeWords(extractedName))
            } else if (isContinuation && updated.name.isNullOrBlank()) {
                // If we asked specifically for the name and user replied with text without numbers
                val candidate = rawMessage.trim().trim('.', ',', '!')
                if (candidate.isNotBlank() && !candidate.any { it.isDigit() }) {
                    updated = updated.copy(name = capitalizeWords(candidate))
                }
            }

            // 2. Extract Frequency & Recurrence
            val hasNonRecurringCue = Regex(
                """\b(?:no\s+recurrente|pago\s+unico|un\s+solo\s+pago|sin\s+recurrencia|recurrente\s*:\s*no)\b"""
            ).containsMatchIn(norm)
            val hasRecurringCue = Regex(
                """\b(?:cargo\s+recurrente|es\s+recurrente|pago\s+recurrente\s*:\s*si|recurrente\s*:\s*si|recurrente)\b"""
            ).containsMatchIn(norm)

            val detectedFrequency = when {
                Regex("""\b(?:semanal|semanales|por\s+semana|cada\s+semana)\b""").containsMatchIn(norm) -> PaymentPlanFrequency.WEEKLY.name
                Regex("""\b(?:quincenal|quincenales|por\s+quincena|cada\s+quincena|cada\s+15\s+dias)\b""").containsMatchIn(norm) -> PaymentPlanFrequency.BIWEEKLY.name
                Regex("""\b(?:mensual|mensuales|por\s+mes|cada\s+mes)\b""").containsMatchIn(norm) -> PaymentPlanFrequency.MONTHLY.name
                hasNonRecurringCue -> PaymentPlanFrequency.NONE.name
                else -> null
            }

            if (hasNonRecurringCue) {
                updated = updated.copy(
                    isRecurring = false,
                    frequency = PaymentPlanFrequency.NONE.name,
                    totalInstallments = 1
                )
            } else {
                if (hasRecurringCue || detectedFrequency != null) {
                    updated = updated.copy(isRecurring = true)
                }
                if (detectedFrequency != null) {
                    updated = updated.copy(frequency = detectedFrequency)
                }
            }

            // 3. Extract Number of Installments ("8 pagos semanales", "Numero de pagos: 8 pagos")
            val installmentsMatch = Regex(
                """(?:numero\s+de\s+pagos\s*:\s*(\d+)|\b(\d+)\s*(?:pagos?|exhibiciones?|abonos?|semanas|quincenas|meses)\b)"""
            ).find(norm)
            val extractedInstallments = installmentsMatch?.let { m ->
                (m.groupValues[1].ifBlank { m.groupValues[2] }).toIntOrNull()
            }?.takeIf { it in 1..240 }

            if (extractedInstallments != null) {
                updated = updated.copy(
                    totalInstallments = extractedInstallments,
                    isRecurring = if (extractedInstallments > 1) true else (updated.isRecurring ?: false)
                )
            } else if (isContinuation && updated.name != null && updated.isRecurring == true && updated.totalInstallments == null && !rawMessage.contains("$")) {
                val standaloneInt = Regex("""^\s*(\d{1,3})\s*$""").find(norm)?.groupValues?.get(1)?.toIntOrNull()
                if (standaloneInt != null && standaloneInt in 1..120) {
                    updated = updated.copy(totalInstallments = standaloneInt)
                }
            }

            // 4. Extract Payment Amount ("$100 por semana", "Monto del pago por cada exhibicion: $100", or continuation "$500")
            val explicitDollarAmount = Regex("""\$\s*(\d+(?:\.\d+)?)""")
                .find(rawMessage)?.groupValues?.get(1)?.toDoubleOrNull()
            val contextualAmount = Regex(
                """\b(\d+(?:\.\d+)?)\s*(?:pesos|por\s+semana|por\s+quincena|por\s+mes|por\s+exhibicion|por\s+cada\s+exhibicion|por\s+pago|cada\s+pago)\b"""
            ).find(norm)?.groupValues?.get(1)?.toDoubleOrNull()
            val labeledAmount = Regex(
                """monto(?:\s+del?\s+pago)?(?:\s+por\s+cada\s+exhibicion)?\s*:\s*\$?\s*(\d+(?:\.\d+)?)"""
            ).find(norm)?.groupValues?.get(1)?.toDoubleOrNull()

            val extractedAmount = explicitDollarAmount ?: labeledAmount ?: contextualAmount
            if (extractedAmount != null && extractedAmount > 0.0) {
                updated = updated.copy(paymentAmount = extractedAmount)
            } else if (isContinuation && updated.paymentAmount == null) {
                // If we asked for the missing amount and the user replied "500" or "$500"
                val standaloneAmt = Regex("""^\s*\$?\s*(\d+(?:\.\d+)?)\s*(?:pesos)?\s*$""")
                    .find(norm)?.groupValues?.get(1)?.toDoubleOrNull()
                if (standaloneAmt != null && standaloneAmt > 0.0) {
                    updated = updated.copy(paymentAmount = standaloneAmt)
                }
            }

            // 5. Extract Due Date / First Payment Day ("inicia el sabado", "proximo sabado", "vence el viernes")
            val extractedDueMillis = extractDueDateFromPlanText(norm, nowMillis)
            if (extractedDueMillis != null) {
                updated = updated.copy(dueDateMillis = extractedDueMillis)
            }

            return updated
        }

        private fun extractDueDateFromPlanText(norm: String, nowMillis: Long): Long? {
            val weekdayMap = mapOf(
                "lunes" to Calendar.MONDAY,
                "martes" to Calendar.TUESDAY,
                "miercoles" to Calendar.WEDNESDAY,
                "jueves" to Calendar.THURSDAY,
                "viernes" to Calendar.FRIDAY,
                "sabado" to Calendar.SATURDAY,
                "domingo" to Calendar.SUNDAY
            )

            for ((dayName, calDayOfWeek) in weekdayMap) {
                if (Regex("""\b$dayName\b""").containsMatchIn(norm)) {
                    return resolveNextOrCurrentWeekdayMillis(nowMillis, calDayOfWeek)
                }
            }

            if (Regex("""\b(?:inicia|empieza|vence|pago)\s+manana\b|^manana$""").containsMatchIn(norm)) {
                val cal = Calendar.getInstance().apply {
                    timeInMillis = PaymentPlan.normalizeCalendarDateMillis(nowMillis)
                    add(Calendar.DAY_OF_YEAR, 1)
                }
                return cal.timeInMillis
            }

            if (Regex("""\b(?:inicia|empieza|vence|pago)\s+hoy\b|^hoy$""").containsMatchIn(norm)) {
                return PaymentPlan.normalizeCalendarDateMillis(nowMillis)
            }

            return null
        }

        private fun resolveNextOrCurrentWeekdayMillis(nowMillis: Long, targetDayOfWeek: Int): Long {
            val cal = Calendar.getInstance().apply {
                timeInMillis = PaymentPlan.normalizeCalendarDateMillis(nowMillis)
            }
            val currentDow = cal.get(Calendar.DAY_OF_WEEK)
            var daysToAdd = (targetDayOfWeek - currentDow + 7) % 7
            if (daysToAdd == 0) {
                daysToAdd = 0
            }
            cal.add(Calendar.DAY_OF_YEAR, daysToAdd)
            return PaymentPlan.normalizeCalendarDateMillis(cal.timeInMillis)
        }

        fun getNextMissingPaymentPlanPrompt(draft: PendingPaymentPlanDraft): String? {
            if (draft.name.isNullOrBlank()) {
                return "Falta el nombre del plan para poder crear el plan (por ejemplo: *\"Pitarra Lizeth\"*)."
            }
            if (draft.isRecurring == null && draft.frequency == null) {
                return "Falta indicar la frecuencia de pago (semanal, quincenal, mensual o pago único) para poder crear el plan de *${draft.name}*."
            }
            if (draft.isRecurring == true && draft.frequency == null) {
                return "Falta la frecuencia de pago (semanal, quincenal o mensual) para poder crear el plan de *${draft.name}*."
            }
            if (draft.isRecurring == true && (draft.totalInstallments == null || draft.totalInstallments <= 0)) {
                return "Falta el número de pagos para poder crear el plan de *${draft.name}*."
            }
            if (draft.paymentAmount == null || draft.paymentAmount <= 0.0) {
                val freqAdjective = when (draft.frequency) {
                    PaymentPlanFrequency.WEEKLY.name -> " semanal"
                    PaymentPlanFrequency.BIWEEKLY.name -> " quincenal"
                    PaymentPlanFrequency.MONTHLY.name -> " mensual"
                    else -> ""
                }
                return "Falta el monto de pago$freqAdjective para poder crear el plan"
            }
            if (draft.dueDateMillis == null) {
                return "Falta el día o fecha de pago (por ejemplo: *\"inicia el sábado\"*) para poder crear el plan de *${draft.name}*."
            }
            return null
        }

        fun formatAmountCompact(value: Double): String {
            val rounded = round(value * 100.0) / 100.0
            return if (rounded % 1.0 == 0.0) {
                String.format(Locale.US, "%,d", rounded.toLong())
            } else {
                String.format(Locale.US, "%,.2f", rounded)
            }
        }

        fun formatAmount(value: Double): String = LedgerViewModel.formatAmount(value)

        val KNOWN_RAW_MATERIAL_KEYWORDS = setOf(
            "leche", "manteca", "maiz", "harina", "queso", "aceite", "huevo", "huevos",
            "frijol", "frijoles", "azucar", "sal", "carne", "chicharron", "bolsa", "bolsas"
        )

        fun formatQuantity(qty: Double): String {
            val rounded = round(qty * 100.0) / 100.0
            return if (rounded % 1.0 == 0.0) {
                rounded.toLong().toString()
            } else {
                String.format(Locale.US, "%.1f", rounded)
            }
        }

        fun formatReadableDateWithRelativeSpanish(millis: Long, nowMillis: Long): String {
            val calTarget = Calendar.getInstance().apply { timeInMillis = PaymentPlan.normalizeCalendarDateMillis(millis) }
            val calNow = Calendar.getInstance().apply { timeInMillis = PaymentPlan.normalizeCalendarDateMillis(nowMillis) }

            val diffDays = ((calTarget.timeInMillis - calNow.timeInMillis) / (1000L * 60 * 60 * 24)).toInt()
            val relativeWord = when (diffDays) {
                0 -> "Hoy"
                -1 -> "Ayer"
                -2 -> "Antier"
                1 -> "Mañana"
                else -> null
            }

            val day = calTarget.get(Calendar.DAY_OF_MONTH)
            val monthNames = arrayOf(
                "Ene", "Feb", "Mar", "Abr", "May", "Jun",
                "Jul", "Ago", "Sep", "Oct", "Nov", "Dic"
            )
            val month = monthNames[calTarget.get(Calendar.MONTH).coerceIn(0, 11)]
            val dateStr = "$day de $month"

            return if (relativeWord != null) "$relativeWord ($dateStr)" else dateStr
        }

        /**
         * Parses multiple expense items from a sentence like:
         * "ayer fueron 4 de leche, 2 kg de manteca y 400 de prensado"
         * Understands:
         * - Quantities multiplied by unit price: e.g. "4 de leche" (4 * $28 = $112), "2 kg de manteca" (2 * $45 = $90)
         * - Direct monetary amounts: e.g. "400 de prensado" ($400), "$300 de gas" ($300)
         */
        fun parseExpenseItemsFromSentence(
            rawText: String,
            dashboardData: LedgerDashboardData,
            config: WhatsAppConnectionConfig
        ): List<PendingRuleItem> {
            val norm = normalizePatternText(rawText).trim('?', '¿', '!', '¡')
            if (norm.isBlank()) return emptyList()

            // Remove prefixes like "anota del martes", "4 sept:", "ayer fueron", "hoy compramos", "anota", etc.
            val stripped = norm
                .replace(
                    Regex("""^(?:anota|anotar|registra|registrar)\s+(?:(?:del|el)\s+(?:lunes|martes|miercoles|jueves|viernes|sabado|domingo)\s*[:,-]?\s*)?"""),
                    ""
                )
                .replace(
                    Regex("""^(?:\d{1,2}\s+(?:de\s+)?(?:enero|febrero|marzo|abril|mayo|junio|julio|agosto|septiembre|setiembre|septiempre|semptiembre|sept|octubre|noviembre|diciembre|ene|feb|mar|abr|may|jun|jul|ago|sep|set|oct|nov|dic)(?:\s+\d{4})?\s*[:,-]?\s*)"""),
                    ""
                )
                .replace(
                    Regex("""^(?:(?:del|el)\s+)?(?:lunes|martes|miercoles|jueves|viernes|sabado|domingo)\s*[:,-]\s*"""),
                    ""
                )
                .replace(Regex("""^(?:ayer|hoy|antier|el\s+[a-zA-Z]+|del\s+[a-zA-Z]+)\s+(?:fueron|compramos|se\s+compro|gaste|gastamos|compre|pague|hubo|se\s+fue\s+en)\s*"""), "")
                .replace(Regex("""^(?:fueron|compramos|se\s+compro|gaste|gastamos|compre|pague|hubo|se\s+fue\s+en|anota|anotar)\s*"""), "")
                .replace(Regex("""^(?:ayer|hoy|antier)\s*"""), "")
                .trim()

            // Convert " y " or " e " before a number or dollar to comma separator
            val normalizedClauses = stripped
                .replace(Regex("""(?:\s+y\s+|\s+e\s+)(?=\d|\$)"""), ", ")
                .split(Regex("""[,;\n]"""))
                .map { it.trim() }
                .filter { it.isNotBlank() }

            val items = mutableListOf<PendingRuleItem>()

            for (clause in normalizedClauses) {
                val cleanClause = clause
                    .replace(Regex("""^(?:y\s+|de\s+|en\s+|anota\s+)"""), "")
                    .let { stripRelativeDateWords(it) }
                    .trim()
                if (cleanClause.isBlank()) continue

                // Pattern 1: <qty/amount> <unit>? (?:de)? <concept>
                // e.g. "4 de leche", "2 kg de manteca", "400 de prensado", "$500 de gas"
                val matchPattern1 = Regex(
                    """^\$?\s*(\d+(?:\.\d+)?)\s*(kg|kilos?|kilogramos?|litros?|lts?|l\b|bultos?|paquetes?|piezas?|pzas?|unidades?)?\s*(?:de\s+)?([a-zA-ZáéíóúÁÉÍÓÚñÑ\s]+)$"""
                ).find(cleanClause)

                // Pattern 2: <concept> <qty/amount> <unit>?
                // e.g. "prensado 400", "gasolina $300", "leche 4", "manteca 2 kg"
                val matchPattern2 = if (matchPattern1 == null) {
                    Regex(
                        """^([a-zA-ZáéíóúÁÉÍÓÚñÑ\s]+?)\s+\$?\s*(\d+(?:\.\d+)?)\s*(kg|kilos?|kilogramos?|litros?|lts?|l\b|bultos?|paquetes?|piezas?|pzas?|unidades?)?$"""
                    ).find(cleanClause)
                } else null

                val (numStr, unitStr, conceptStr) = when {
                    matchPattern1 != null -> Triple(
                        matchPattern1.groupValues[1],
                        matchPattern1.groupValues[2],
                        matchPattern1.groupValues[3]
                    )
                    matchPattern2 != null -> Triple(
                        matchPattern2.groupValues[2],
                        matchPattern2.groupValues[3],
                        matchPattern2.groupValues[1]
                    )
                    else -> continue
                }

                val num = numStr.toDoubleOrNull() ?: continue
                if (num <= 0.0) continue

                val rawConcept = stripStatusAndDateWords(conceptStr.trim().trim('?', '¿', '!', '¡', '.', ','))
                if (rawConcept.isBlank() || rawConcept == "pesos") continue

                val matchedProduct = findInvestmentProduct(rawConcept, dashboardData.investmentProducts)
                val matchedPattern = dashboardData.recurringExpensePatterns.firstOrNull {
                    normalizePatternText(it.productName) == rawConcept || normalizePatternText(it.reason) == rawConcept
                }
                val isKnownBuiltIn = isKnownProduct(rawConcept, dashboardData) ||
                    isDirectAmountOperationalExpense(rawConcept, dashboardData)
                val hasCategoryAssigned = matchedProduct != null ||
                    (matchedPattern != null && matchedPattern.category.isNotBlank()) ||
                    isKnownBuiltIn

                val rawUnit = unitStr.trim().ifBlank { null }
                val hasDollar = clause.contains("$")

                // Business logic: Is it a quantity of raw material to multiply by unit price, or a direct monetary amount?
                val isQuantity = when {
                    matchedProduct?.isFreeSale == true -> false
                    matchedProduct != null && matchedProduct.pricePerUnit <= 0.0 -> false
                    hasDollar -> false
                    !rawUnit.isNullOrBlank() -> true
                    isDirectAmountOperationalExpense(rawConcept, dashboardData) -> false
                    num <= 30.0 && (matchedProduct != null || rawConcept in KNOWN_RAW_MATERIAL_KEYWORDS || KNOWN_RAW_MATERIAL_KEYWORDS.any { rawConcept.contains(it) }) -> true
                    else -> false
                }

                val resolvedCategory = resolveCategoryFromCatalogAndPatterns(
                    rawConcept = rawConcept,
                    matchedProduct = matchedProduct,
                    matchedPattern = matchedPattern,
                    dashboardData = dashboardData
                )
                val canonicalConceptName = matchedProduct?.name?.takeIf { it.isNotBlank() }
                    ?: capitalizeWords(rawConcept)

                if (isQuantity) {
                    val effectiveUnit = when {
                        !rawUnit.isNullOrBlank() -> translateUnitToSpanish(rawUnit)
                        matchedProduct != null && matchedProduct.unit.isNotBlank() -> matchedProduct.unit
                        else -> defaultUnitForProduct(rawConcept)
                    }
                    val unitPrice = when {
                        matchedProduct != null && matchedProduct.pricePerUnit > 0.0 -> matchedProduct.pricePerUnit
                        else -> defaultUnitPriceForProduct(rawConcept, config.defaultProductUnitPrice.takeIf { it > 0.0 } ?: 25.0)
                    }
                    val calculatedAmount = round(num * unitPrice * 100.0) / 100.0
                    val note = "${formatQuantity(num)} $effectiveUnit a $${formatAmountCompact(unitPrice)}"

                    items.add(
                        PendingRuleItem(
                            rawText = cleanClause,
                            concept = canonicalConceptName,
                            quantity = num,
                            unit = effectiveUnit,
                            unitPrice = unitPrice,
                            calculatedAmount = calculatedAmount,
                            isExplicitCurrency = false,
                            defaultCategory = resolvedCategory,
                            note = note,
                            hasAssignedCategory = hasCategoryAssigned
                        )
                    )
                } else {
                    val calculatedAmount = round(num * 100.0) / 100.0
                    val note = "$canonicalConceptName ($${formatAmountCompact(calculatedAmount)})"

                    items.add(
                        PendingRuleItem(
                            rawText = cleanClause,
                            concept = canonicalConceptName,
                            quantity = null,
                            unit = null,
                            unitPrice = null,
                            calculatedAmount = calculatedAmount,
                            isExplicitCurrency = hasDollar || num >= 50.0,
                            defaultCategory = resolvedCategory,
                            note = note,
                            hasAssignedCategory = hasCategoryAssigned
                        )
                    )
                }
            }

            return items
        }
    }
}
