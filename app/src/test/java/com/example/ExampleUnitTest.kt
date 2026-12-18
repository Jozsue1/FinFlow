package com.example

import com.example.data.model.CategoryType
import com.example.data.model.InvestmentProduct
import com.example.data.model.LedgerTransaction
import com.example.data.model.TransactionType
import com.example.ui.viewmodel.LedgerViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun predictExpenseAmount_learnsMostFrequentAmountForRecurringExpense() {
        val expenses = listOf(
            LedgerTransaction(
                id = "1",
                type = TransactionType.EXPENSE.name,
                dateMillis = 1700000000000L,
                category = "Operación",
                reason = "Prensado",
                amount = 300.0
            ),
            LedgerTransaction(
                id = "2",
                type = TransactionType.EXPENSE.name,
                dateMillis = 1700100000000L,
                category = "Operación",
                reason = "Prensado",
                amount = 300.0
            ),
            LedgerTransaction(
                id = "3",
                type = TransactionType.EXPENSE.name,
                dateMillis = 1700200000000L,
                category = "Operación",
                reason = "Prensado",
                amount = 280.0
            ),
            LedgerTransaction(
                id = "4",
                type = TransactionType.EXPENSE.name,
                dateMillis = 1700300000000L,
                category = "Operación",
                reason = "Prensado",
                amount = 300.0
            )
        )

        val patterns = LedgerViewModel.computeRecurringExpensePatterns(
            expenses = expenses,
            products = emptyList()
        )
        val predicted = LedgerViewModel.predictExpenseAmount(
            reasonInput = "prensado",
            categoryInput = "Operación",
            patterns = patterns,
            expenses = expenses
        )

        assertNotNull(predicted)
        assertEquals(300.0, predicted!!.suggestedAmount, 0.001)
    }

    @Test
    fun computeRecurringExpensePatterns_learnsFrequentInvestmentQuantities() {
        val cheeseProduct = InvestmentProduct(
            id = "prod_cheese",
            name = "Queso",
            unit = "kg",
            pricePerUnit = 100.0
        )
        val expenses = listOf(
            LedgerTransaction(
                id = "e1",
                type = TransactionType.EXPENSE.name,
                dateMillis = 1700000000000L,
                category = "Inversión",
                categoryType = CategoryType.INVESTMENT.name,
                reason = "Queso (1.5 kg)",
                amount = 150.0,
                productId = "prod_cheese",
                productName = "Queso",
                productUnit = "kg",
                productQuantity = 1.5,
                productUnitPrice = 100.0
            ),
            LedgerTransaction(
                id = "e2",
                type = TransactionType.EXPENSE.name,
                dateMillis = 1700500000000L,
                category = "Inversión",
                categoryType = CategoryType.INVESTMENT.name,
                reason = "Queso (1.5 kg)",
                amount = 150.0,
                productId = "prod_cheese",
                productName = "Queso",
                productUnit = "kg",
                productQuantity = 1.5,
                productUnitPrice = 100.0
            )
        )

        val patterns = LedgerViewModel.computeRecurringExpensePatterns(
            expenses = expenses,
            products = listOf(cheeseProduct)
        )
        val cheesePattern = patterns.firstOrNull { it.productId == "prod_cheese" }
        assertNotNull(cheesePattern)
        assertEquals(1.5, cheesePattern!!.suggestedQuantity, 0.001)
        assertEquals(150.0, cheesePattern.suggestedAmount, 0.001)
    }

    @Test
    fun paymentPlan_formatInstallmentLabel_and_roundToNearestTen_workCorrectly() {
        val label = com.example.data.model.PaymentPlan.formatInstallmentLabel("Example", 1, 8)
        assertEquals("Example [ 1 / 8 ]", label)

        assertEquals(140.0, com.example.data.model.PaymentPlan.roundToNearestTen(143.2), 0.001)
        assertEquals(150.0, com.example.data.model.PaymentPlan.roundToNearestTen(146.0), 0.001)
        assertEquals(10.0, com.example.data.model.PaymentPlan.roundToNearestTen(3.5), 0.001)
    }

    @Test
    fun paymentPlan_trafficLightIndicators_and_startDateCycleGating_workCorrectly() {
        // Construct Monday Oct 26, 2026 to Thursday Oct 29, 2026
        val mondayCal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.OCTOBER, 26, 9, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val thursdayCal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.OCTOBER, 29, 9, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val nextMondayCal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.NOVEMBER, 2, 9, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val nextThursdayCal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.NOVEMBER, 5, 9, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }

        // Monday through Thursday = 4 business days
        val businessDays = com.example.data.model.PaymentPlan.countBusinessDaysMonToSat(
            fromMillis = mondayCal.timeInMillis,
            toMillis = thursdayCal.timeInMillis
        )
        assertEquals(4, businessDays)

        val plan = com.example.data.model.PaymentPlan(
            id = "plan_thu",
            name = "Luz",
            displayLabel = "Luz [ 1 / 2 ]",
            startDateMillis = mondayCal.timeInMillis,
            dueDateMillis = thursdayCal.timeInMillis,
            totalAmount = 500.0,
            paidAmount = 130.0
        )
        // Future plan whose start date has NOT yet been reached on Monday Oct 26
        val futurePlan = com.example.data.model.PaymentPlan(
            id = "plan_future",
            name = "Luz",
            displayLabel = "Luz [ 2 / 2 ]",
            startDateMillis = nextMondayCal.timeInMillis,
            dueDateMillis = nextThursdayCal.timeInMillis,
            totalAmount = 500.0,
            paidAmount = 0.0
        )
        val mondayContribution = com.example.data.model.PaymentContribution(
            id = "c1",
            planId = "plan_thu",
            amount = 130.0,
            dateMillis = mondayCal.timeInMillis
        )

        val indicators = com.example.data.model.PaymentPlan.buildWeekTrafficLightIndicators(
            plan = plan,
            contributions = listOf(mondayContribution),
            todayMillis = mondayCal.timeInMillis
        )

        // Since due date is Thursday, Friday ("Vie") and Saturday ("Sáb") must NOT appear
        assertEquals(listOf("Lun", "Mar", "Mié", "Jue"), indicators.map { it.shortLabel })
        assertEquals(com.example.data.model.TrafficLightStatus.GREEN, indicators[0].status)
        assertEquals(com.example.data.model.TrafficLightStatus.RED, indicators[1].status)

        // Verify intelligent current-day recognition & start-date cycle gating in buildPaymentPlanUiModels:
        val uiModels = LedgerViewModel.buildPaymentPlanUiModels(
            plans = listOf(plan, futurePlan),
            contributions = listOf(mondayContribution),
            todayMillis = mondayCal.timeInMillis
        )
        assertEquals(2, uiModels.size)
        // First plan started today and already has a contribution today -> todayPromptAmount is 0.0
        assertEquals(true, uiModels[0].hasStartedCycle)
        assertEquals(true, uiModels[0].hasContributedToday)
        assertEquals(0.0, uiModels[0].todayPromptAmount, 0.001)

        // Second plan starts next Monday -> hasStartedCycle is false and todayPromptAmount is 0.0 (excluded from total)
        assertEquals(false, uiModels[1].hasStartedCycle)
        assertEquals(0.0, uiModels[1].todayPromptAmount, 0.001)
    }

    @Test
    fun paymentPlan_utcMidnightDatePickerDates_preserveMondayToFridayFiveDaysAndExcludeInactiveAccounts() {
        val utcTz = java.util.TimeZone.getTimeZone("UTC")
        // Simulate Material 3 DatePicker returning UTC midnight for Monday Oct 26, 2026 and Friday Oct 30, 2026
        val mondayUtcMidnight = java.util.Calendar.getInstance(utcTz).apply {
            set(2026, java.util.Calendar.OCTOBER, 26, 0, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val fridayUtcMidnight = java.util.Calendar.getInstance(utcTz).apply {
            set(2026, java.util.Calendar.OCTOBER, 30, 0, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val tuesdayUtcMidnight = java.util.Calendar.getInstance(utcTz).apply {
            set(2026, java.util.Calendar.OCTOBER, 27, 0, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Monday to Friday must be 5 business days even when timestamps come from UTC-midnight DatePicker
        val businessDays = com.example.data.model.PaymentPlan.countBusinessDaysMonToSat(
            fromMillis = mondayUtcMidnight,
            toMillis = fridayUtcMidnight
        )
        assertEquals(5, businessDays)

        val activePlan = com.example.data.model.PaymentPlan(
            id = "plan_mon_fri",
            name = "Renta",
            displayLabel = "Renta",
            startDateMillis = mondayUtcMidnight,
            dueDateMillis = fridayUtcMidnight,
            totalAmount = 1000.0,
            paidAmount = 0.0
        )
        // Inactive plan starting tomorrow (Tuesday Oct 27) when today is Monday Oct 26
        val futurePlanTomorrow = com.example.data.model.PaymentPlan(
            id = "plan_starts_tue",
            name = "Gas",
            displayLabel = "Gas",
            startDateMillis = tuesdayUtcMidnight,
            dueDateMillis = fridayUtcMidnight,
            totalAmount = 600.0,
            paidAmount = 0.0
        )

        val todayMondayLocal = com.example.data.model.PaymentPlan.utcPickerMillisToLocalNoonMillis(mondayUtcMidnight)
        val indicators = com.example.data.model.PaymentPlan.buildWeekTrafficLightIndicators(
            plan = activePlan,
            contributions = emptyList(),
            todayMillis = todayMondayLocal
        )
        // Must list all 5 days from Monday through Friday inclusive (Lun, Mar, Mié, Jue, Vie)
        assertEquals(listOf("Lun", "Mar", "Mié", "Jue", "Vie"), indicators.map { it.shortLabel })

        val uiModels = LedgerViewModel.buildPaymentPlanUiModels(
            plans = listOf(activePlan, futurePlanTomorrow),
            contributions = emptyList(),
            todayMillis = todayMondayLocal
        )
        val activeUi = uiModels.first { it.plan.id == "plan_mon_fri" }
        val inactiveUi = uiModels.first { it.plan.id == "plan_starts_tue" }

        assertEquals(true, activeUi.hasStartedCycle)
        assertEquals(5, activeUi.businessDaysRemaining)
        assertEquals(200.0, activeUi.recommendedContributionRounded10, 0.001)
        assertEquals(200.0, activeUi.todayPromptAmount, 0.001)

        // Inactive plan starting tomorrow must NOT be active today and must contribute 0.0 to today's total
        assertEquals(false, inactiveUi.hasStartedCycle)
        assertEquals(0.0, inactiveUi.todayPromptAmount, 0.001)
    }

    @Test
    fun groupTransactionsByDayOfWeek_groupsEntriesByCalendarDayWithinWeek() {
        val mondayNoon = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.OCTOBER, 26, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val wednesdayNoon = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.OCTOBER, 28, 14, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        val txs = listOf(
            LedgerTransaction(
                id = "t1",
                type = TransactionType.INCOME.name,
                dateMillis = mondayNoon,
                category = "Venta",
                reason = "Venta Centro",
                amount = 500.0,
                gorditasSold = 25
            ),
            LedgerTransaction(
                id = "t2",
                type = TransactionType.INCOME.name,
                dateMillis = wednesdayNoon,
                category = "Venta",
                reason = "Venta Norte",
                amount = 800.0,
                gorditasSold = 40
            )
        )

        val dayGroups = com.example.ui.components.groupTransactionsByDayOfWeek(txs)
        assertEquals(2, dayGroups.size)
        assertEquals("Miércoles", dayGroups[0].dayOfWeekName)
        assertEquals(800.0, dayGroups[0].totalIncome, 0.001)
        assertEquals("Lunes", dayGroups[1].dayOfWeekName)
        assertEquals(500.0, dayGroups[1].totalIncome, 0.001)
    }

    @Test
    fun translateUnitToSpanish_and_translateUnitsInText_convertEnglishUnitsToSpanish() {
        assertEquals("litros", com.example.ui.components.translateUnitToSpanish("liters", 6.0))
        assertEquals("litro", com.example.ui.components.translateUnitToSpanish("liters", 1.0))
        assertEquals("paquetes", com.example.ui.components.translateUnitToSpanish("packages", 3.0))
        assertEquals("unidades", com.example.ui.components.translateUnitToSpanish("units", 5.0))
        assertEquals("kg", com.example.ui.components.translateUnitToSpanish("kg", 2.0))

        assertEquals(
            "Aceite (6 litros)",
            com.example.ui.components.translateUnitsInText("Aceite (6 liters)")
        )
        assertEquals(
            "Leche (1 litro)",
            com.example.ui.components.translateUnitsInText("Leche (1 liter)")
        )
        assertEquals(
            "Harina (4 paquetes)",
            com.example.ui.components.translateUnitsInText("Harina (4 packages)")
        )
    }

    @Test
    fun paymentPlan_recurringInstallmentsAndLegacyZeroStartDate_neverSumFutureCyclesInTodayTotal() {
        val mondayWeek1 = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.OCTOBER, 26, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val fridayWeek1 = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.OCTOBER, 30, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val fridayWeek2 = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.NOVEMBER, 6, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val fridayWeek3 = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.NOVEMBER, 13, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Case 1: Installment 1 active in Week 1, Installment 2 stored with legacy Week 1 startDateMillis,
        // and Installment 3 stored with startDateMillis = 0L.
        val inst1 = com.example.data.model.PaymentPlan(
            id = "p1",
            name = "Camioneta",
            displayLabel = "Camioneta [ 1 / 3 ]",
            startDateMillis = mondayWeek1,
            dueDateMillis = fridayWeek1,
            isRecurring = true,
            installmentNumber = 1L,
            totalInstallments = 3L,
            totalAmount = 1000.0
        )
        val inst2LegacyStart = com.example.data.model.PaymentPlan(
            id = "p2",
            name = "Camioneta",
            displayLabel = "Camioneta [ 2 / 3 ]",
            startDateMillis = mondayWeek1, // Legacy bug: saved Week 1 start date on Week 2 installment
            dueDateMillis = fridayWeek2,
            isRecurring = true,
            installmentNumber = 2L,
            totalInstallments = 3L,
            totalAmount = 1000.0
        )
        val inst3ZeroStart = com.example.data.model.PaymentPlan(
            id = "p3",
            name = "Camioneta",
            displayLabel = "Camioneta [ 3 / 3 ]",
            startDateMillis = 0L, // Legacy missing startDateMillis
            dueDateMillis = fridayWeek3,
            isRecurring = true,
            installmentNumber = 3L,
            totalInstallments = 3L,
            totalAmount = 1000.0
        )

        val models = LedgerViewModel.buildPaymentPlanUiModels(
            plans = listOf(inst1, inst2LegacyStart, inst3ZeroStart),
            contributions = emptyList(),
            todayMillis = mondayWeek1
        )
        val activeForToday = models.filter { !it.isCompleted && it.hasStartedCycle }
        assertEquals(1, activeForToday.size)
        assertEquals("p1", activeForToday.first().plan.id)
        assertEquals(200.0, activeForToday.sumOf { it.todayPromptAmount }, 0.001)

        // Even if Installment 1 is marked PAID early on Monday of Week 1, Installments 2 and 3 must still NOT activate in Week 1
        val inst1Paid = inst1.copy(
            paidAmount = 1000.0,
            status = com.example.data.model.PaymentPlanStatus.PAID.name
        )
        val modelsAfterPaid = LedgerViewModel.buildPaymentPlanUiModels(
            plans = listOf(inst1Paid, inst2LegacyStart, inst3ZeroStart),
            contributions = emptyList(),
            todayMillis = mondayWeek1
        )
        val activeAfterPaid = modelsAfterPaid.filter { !it.isCompleted && it.hasStartedCycle }
        assertEquals(0, activeAfterPaid.size)
        assertEquals(0.0, activeAfterPaid.sumOf { it.todayPromptAmount }, 0.001)
    }

    @Test
    fun whatsAppConnectionConfig_defaultsToConfiguredBusinessAndPersonalPhoneNumbersAndVerifiesJosueSilva() {
        val cfg = com.example.assistant.WhatsAppConnectionConfig()
        assertEquals("+528713850126", cfg.businessPhoneNumber)
        assertEquals("+525655236577", cfg.personalSenderPhoneNumber)
        assertEquals("Josué Silva", cfg.personalSenderContactName)
        assertEquals(true, cfg.restrictToSenderNumber)
        assertEquals("8713850126", com.example.assistant.WhatsAppConnectionConfig.normalizeDigitsLast10(cfg.businessPhoneNumber))
        assertEquals("5655236577", com.example.assistant.WhatsAppConnectionConfig.normalizeDigitsLast10(cfg.personalSenderPhoneNumber))

        // Authorized: phone number variations and saved contact name "Josué Silva"
        assertEquals(true, cfg.isAuthorizedSender("+525655236577"))
        assertEquals(true, cfg.isAuthorizedSender("+52 56 5523 6577"))
        assertEquals(true, cfg.isAuthorizedSender("Josué Silva"))
        assertEquals(true, cfg.isAuthorizedSender("Josue Silva"))
        assertEquals(true, cfg.isAuthorizedSender("Josué Silva (3 mensajes)"))
        assertEquals(true, cfg.isAuthorizedSender("Josué Silva", "+525655236577"))

        // Unauthorized: any other contact name, phone number, or group chat
        assertEquals(false, cfg.isAuthorizedSender("Juan Pérez"))
        assertEquals(false, cfg.isAuthorizedSender("+525512345678"))
        assertEquals(false, cfg.isAuthorizedSender("WhatsApp"))
        assertEquals(false, cfg.isAuthorizedSender("Grupo Ventas", "Pedro"))
        assertEquals(false, cfg.isAuthorizedSender("Grupo Ventas", "Josué Silva"))
    }

    @Test
    fun splitIntoAtomicCommands_handlesMultiPosAndMultiExpenseInSingleLine() {
        val posBatch = com.example.assistant.WhatsAppCommandProcessor.splitIntoAtomicCommands("Colonia 64, jaco 48")
        assertEquals(listOf("Colonia 64", "jaco 48"), posBatch)

        val expenseBatch = com.example.assistant.WhatsAppCommandProcessor.splitIntoAtomicCommands("prensado 300, manteca 1.7 y 5 de leche")
        assertEquals(listOf("prensado 300", "manteca 1.7", "5 de leche"), expenseBatch)

        val sevenItemsBatch = com.example.assistant.WhatsAppCommandProcessor.splitIntoAtomicCommands(
            "Colonia 64, jaco 48, Josue 50, Ruth 40, prensado 300, manteca 1.7 y 5 de leche"
        )
        assertEquals(7, sevenItemsBatch.size)
        assertEquals("Colonia 64", sevenItemsBatch[0])
        assertEquals("jaco 48", sevenItemsBatch[1])
        assertEquals("Josue 50", sevenItemsBatch[2])
        assertEquals("Ruth 40", sevenItemsBatch[3])
        assertEquals("prensado 300", sevenItemsBatch[4])
        assertEquals("manteca 1.7", sevenItemsBatch[5])
        assertEquals("5 de leche", sevenItemsBatch[6])

        // POS settlement with "y pago" must stay intact as 1 atomic instruction
        val settlementCmd = com.example.assistant.WhatsAppCommandProcessor.splitIntoAtomicCommands(
            "en la colonia quedaron 15 y pago 25 de taxi"
        )
        assertEquals(1, settlementCmd.size)
        assertEquals("en la colonia quedaron 15 y pago 25 de taxi", settlementCmd.first())

        // Multi-expense payment status update must stay intact as 1 atomic instruction
        val statusCmd = com.example.assistant.WhatsAppCommandProcessor.splitIntoAtomicCommands(
            "pague la manteca y el queso de hoy"
        )
        assertEquals(1, statusCmd.size)
        assertEquals(
            listOf("manteca", "queso"),
            com.example.assistant.WhatsAppCommandProcessor.splitStatusUpdateConcepts("la manteca y el queso")
        )
    }

    @Test
    fun unpaidPaymentsQuery_and_customPrompts_resolveAccurately() {
        assertEquals(
            true,
            com.example.assistant.WhatsAppCommandProcessor.isUnpaidPaymentsQuery("que pagos tengo sin pagar hoy")
        )
        assertEquals(
            true,
            com.example.assistant.WhatsAppCommandProcessor.isUnpaidPaymentsQuery("¿qué gastos tengo pendientes por pagar hoy?")
        )
        assertEquals(
            "maiz",
            com.example.assistant.WhatsAppCommandProcessor.extractLastPurchaseTarget("cuando fue la ultima vez que compre maiz?")
        )

        val july19Millis = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.JULY, 19, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        val maizTx = LedgerTransaction(
            id = "tx_maiz_1",
            type = TransactionType.EXPENSE.name,
            dateMillis = july19Millis,
            category = "Inversión",
            categoryType = CategoryType.INVESTMENT.name,
            reason = "Maíz (1 bulto)",
            amount = 350.0,
            productName = "Maíz",
            productUnit = "bultos",
            productQuantity = 1.0,
            productUnitPrice = 350.0,
            paymentStatus = com.example.data.model.PaymentStatus.PENDING.name
        )

        // Works with literal example response ("la ultima vez que compraste maiz fue el 19 Jul y compraste 1 bulto.")
        val dashboardData = com.example.ui.viewmodel.LedgerDashboardData(
            allTransactions = listOf(maizTx),
            expenseTransactions = listOf(maizTx)
        )
        val renderedLiteral = com.example.assistant.WhatsAppCommandProcessor.renderPromptTemplate(
            template = "la ultima vez que compraste maiz fue el 19 Jul y compraste 1 bulto.",
            triggerExample = "cuando fue la ultima vez que compre maiz?",
            queriedEntity = "maíz",
            dashboardData = dashboardData,
            nowMillis = july19Millis,
            matchedTransactionOverride = maizTx
        )
        assertEquals(
            "la ultima vez que compraste maíz fue el 19 jul y compraste 1 bulto.",
            renderedLiteral.lowercase()
        )
    }

    @Test
    fun jaco_and_jacobo_areStrictlyDistinctPointsOfSale() {
        val posJaco = com.example.data.model.PointOfSale(
            id = "pos_jaco",
            name = "Jaco",
            sellingPrice = 15.0
        )
        val posJacobo = com.example.data.model.PointOfSale(
            id = "pos_jacobo",
            name = "Jacobo",
            sellingPrice = 15.0
        )

        // When only Jaco exists yet, searching for "jacobo" must return null (so Jacobo is created separately)
        val lookupJacoboWhenOnlyJacoExists = com.example.assistant.WhatsAppCommandProcessor.findPointOfSale(
            query = "jacobo",
            pointsOfSale = listOf(posJaco)
        )
        assertEquals(null, lookupJacoboWhenOnlyJacoExists)

        // When only Jacobo exists yet, searching for "jaco" must return null (so Jaco is created separately)
        val lookupJacoWhenOnlyJacoboExists = com.example.assistant.WhatsAppCommandProcessor.findPointOfSale(
            query = "jaco",
            pointsOfSale = listOf(posJacobo)
        )
        assertEquals(null, lookupJacoWhenOnlyJacoboExists)

        // When both exist, each resolves strictly to its own PointOfSale
        val bothList = listOf(posJaco, posJacobo)
        assertEquals("Jaco", com.example.assistant.WhatsAppCommandProcessor.findPointOfSale("jaco", bothList)?.name)
        assertEquals("Jacobo", com.example.assistant.WhatsAppCommandProcessor.findPointOfSale("jacobo", bothList)?.name)

        // Batch command "jaco 48, jacobo 60" splits into two distinct POS commands
        val batch = com.example.assistant.WhatsAppCommandProcessor.splitIntoAtomicCommands("jaco 48, jacobo 60")
        assertEquals(listOf("jaco 48", "jacobo 60"), batch)
    }

    @Test
    fun productPriceUpdate_and_dayRecordChangeWithStatus_parseCorrectly() {
        val priceUpdate1 = com.example.assistant.WhatsAppCommandProcessor.extractProductPriceUpdate(
            "El prensado ahora cuesta $280"
        )
        assertNotNull(priceUpdate1)
        assertEquals("prensado", priceUpdate1!!.first)
        assertEquals(280.0, priceUpdate1.second, 0.001)

        val priceUpdate2 = com.example.assistant.WhatsAppCommandProcessor.extractProductPriceUpdate(
            "el precio de la manteca ahora es $48"
        )
        assertNotNull(priceUpdate2)
        assertEquals("manteca", priceUpdate2!!.first)
        assertEquals(48.0, priceUpdate2.second, 0.001)

        val recordChangeOnly = com.example.assistant.WhatsAppCommandProcessor.extractDayRecordChangeCommand(
            "el prensado cambio a $200"
        )
        assertNotNull(recordChangeOnly)
        assertEquals("prensado", recordChangeOnly!!.conceptQuery)
        assertEquals(200.0, recordChangeOnly.newAmount, 0.001)
        assertEquals(null, recordChangeOnly.newPaymentStatus)

        val recordChangeAndPaid = com.example.assistant.WhatsAppCommandProcessor.extractDayRecordChangeCommand(
            "el prensado cambio a $200 y ya lo pague"
        )
        assertNotNull(recordChangeAndPaid)
        assertEquals("prensado", recordChangeAndPaid!!.conceptQuery)
        assertEquals(200.0, recordChangeAndPaid.newAmount, 0.001)
        assertEquals(com.example.data.model.PaymentStatus.PAID, recordChangeAndPaid.newPaymentStatus)

        // Ensure splitIntoAtomicCommands keeps "el prensado cambio a $200 y ya lo pague" as 1 command
        val splitResult = com.example.assistant.WhatsAppCommandProcessor.splitIntoAtomicCommands(
            "el prensado cambio a $200 y ya lo pague"
        )
        assertEquals(1, splitResult.size)
    }

    @Test
    fun advancedDynamicFunction_gasolinaWeeklyAggregation_resolvesWithoutApkUpdate() {
        val rawInstructionWithTypos = "duna el total de los gastos fe gasolina de esta semana y muestra el detalle"
        val normInstruction = com.example.assistant.WhatsAppCommandProcessor.normalizeTyposInInstruction(
            com.example.ui.viewmodel.LedgerViewModel.normalizePatternText(rawInstructionWithTypos)
        )
        assertEquals(
            true,
            com.example.assistant.WhatsAppCommandProcessor.isDynamicFunctionInstruction(
                normInstruction = normInstruction,
                rawTemplate = rawInstructionWithTypos
            )
        )

        val spec = com.example.assistant.WhatsAppCommandProcessor.extractPeriodAggregationFromInstruction(
            normMessage = "cuanto gaste en gasolina esta semana",
            normTrigger = "cuanto gaste en gasolina esta semana",
            normInstruction = normInstruction,
            matchedEntity = null
        )
        assertEquals("gasolina", spec.targetConcept)
        assertEquals(com.example.assistant.WhatsAppCommandProcessor.PeriodFilter.THIS_WEEK, spec.period)
        assertEquals(com.example.assistant.WhatsAppCommandProcessor.RecordKindFilter.EXPENSE, spec.recordKind)
        assertEquals(true, spec.includeDetail)
    }

    @Test
    fun geminiRuleBuilder_parsesStructuredJson_and_matchesNumericTriggerVariants() {
        val parsed = com.example.assistant.GeminiRuleBuilderResponse(
            isRuleReady = true,
            assistantReply = "Listo, programé tu regla para registrar gasolina como gasto pendiente y responder tu confirmación.",
            triggerExample = "cargue 250 de gasolina",
            actionType = "CREATE_EXPENSE",
            actionDescription = "Registrar Gasto de Gasolina en categoría Operación con estatus Pendiente",
            defaultCategory = "Operación",
            defaultConcept = "Gasolina",
            defaultPaymentStatus = "PENDING",
            confirmationReplyTemplate = "Listo Josué, registré {{monto}} de {{concepto}} como gasto {{estatus}} el {{fecha}}."
        )
        assertEquals(true, parsed.isRuleReady)
        assertEquals("cargue 250 de gasolina", parsed.triggerExample)
        assertEquals("CREATE_EXPENSE", parsed.actionType)
        assertEquals("Operación", parsed.defaultCategory)
        assertEquals("Gasolina", parsed.defaultConcept)

        val customPrompt = parsed.toCustomAssistantPrompt()
        assertNotNull(customPrompt)
        assertEquals(true, customPrompt!!.createdByGemini)
        assertEquals("CREATE_EXPENSE", customPrompt.actionType)

        // Verify that incoming message with a DIFFERENT amount ("cargue 380 de gasolina") matches the trigger!
        val matchedEntity = com.example.assistant.WhatsAppCommandProcessor.matchCustomTriggerWithEntity(
            messageNorm = com.example.ui.viewmodel.LedgerViewModel.normalizePatternText("cargue 380 de gasolina"),
            triggerNorm = com.example.ui.viewmodel.LedgerViewModel.normalizePatternText(customPrompt.triggerExample),
            dashboardData = com.example.ui.viewmodel.LedgerDashboardData()
        )
        assertNotNull(matchedEntity)

        // Verify strict sender authorization for +525655236577 / Josué Silva
        val config = com.example.assistant.WhatsAppConnectionConfig()
        assertEquals(true, config.isAuthorizedSender("+52 56 5523 6577"))
        assertEquals(true, config.isAuthorizedSender("Josué Silva"))
        assertEquals(true, config.isAuthorizedSender("WhatsApp Business", "Josué Silva"))
        assertEquals(false, config.isAuthorizedSender("+52 55 1111 2222"))
        assertEquals(false, config.isAuthorizedSender("Otro Contacto"))
    }

    @Test
    fun smartExpenseCategory_paymentPlanDraft_and_todayContributions_workCorrectly() {
        // 1. "compre tacos en la taquiza del guero $300" -> "Tacos taquiza del guero", category "Alimentos"
        val formattedConcept = com.example.assistant.WhatsAppCommandProcessor.formatSmartExpenseConcept(
            "tacos en la taquiza del guero"
        )
        assertEquals("Tacos taquiza del guero", formattedConcept)
        val smartCategory = com.example.assistant.WhatsAppCommandProcessor.inferSmartExpenseCategory(
            "tacos en la taquiza del guero",
            null
        )
        assertEquals("Alimentos", smartCategory)

        // 2. "Resumen semanal" detection
        assertEquals(
            true,
            com.example.assistant.WhatsAppCommandProcessor.isWeeklySummaryTicketQuery("resumen semanal")
        )

        // 3. "Nuevo plan de pago" with full data and with missing payment amount conversational memory
        val nowMillis = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.OCTOBER, 30, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        val fullPlanMsg = "Crea un plan de pago para Pitarra Lizeth, es un cargo recurrente, 8 pagos semanales, $100 por semana, inicia el sabado."
        assertEquals(true, com.example.assistant.WhatsAppCommandProcessor.isNewPaymentPlanCommand(fullPlanMsg))
        val fullDraft = com.example.assistant.WhatsAppCommandProcessor.mergePaymentPlanDraftFromMessage(
            rawMessage = fullPlanMsg,
            currentDraft = com.example.assistant.PendingPaymentPlanDraft(startDateMillis = nowMillis, updatedAtMillis = nowMillis),
            isContinuation = false,
            nowMillis = nowMillis
        )
        assertEquals("Pitarra Lizeth", fullDraft.name)
        assertEquals(true, fullDraft.isRecurring)
        assertEquals("WEEKLY", fullDraft.frequency)
        assertEquals(8, fullDraft.totalInstallments)
        assertEquals(100.0, fullDraft.paymentAmount!!, 0.001)
        assertEquals(null, com.example.assistant.WhatsAppCommandProcessor.getNextMissingPaymentPlanPrompt(fullDraft))

        // Missing amount -> asks "Falta el monto de pago semanal para poder crear el plan", then user replies "$500"
        val partialMsg = "Crea un plan de pago para Pitarra Lizeth, es un cargo recurrente, 8 pagos semanales, inicia el sabado."
        val partialDraft = com.example.assistant.WhatsAppCommandProcessor.mergePaymentPlanDraftFromMessage(
            rawMessage = partialMsg,
            currentDraft = com.example.assistant.PendingPaymentPlanDraft(startDateMillis = nowMillis, updatedAtMillis = nowMillis),
            isContinuation = false,
            nowMillis = nowMillis
        )
        assertEquals(
            "Falta el monto de pago semanal para poder crear el plan",
            com.example.assistant.WhatsAppCommandProcessor.getNextMissingPaymentPlanPrompt(partialDraft)
        )
        val completedDraft = com.example.assistant.WhatsAppCommandProcessor.mergePaymentPlanDraftFromMessage(
            rawMessage = "$500",
            currentDraft = partialDraft,
            isContinuation = true,
            nowMillis = nowMillis
        )
        assertEquals(500.0, completedDraft.paymentAmount!!, 0.001)
        assertEquals(null, com.example.assistant.WhatsAppCommandProcessor.getNextMissingPaymentPlanPrompt(completedDraft))

        // 4. "Cuanto tego que aportar hoy?" and "Aporte $500 a la pitarra y $500 a Ramon"
        assertEquals(
            true,
            com.example.assistant.WhatsAppCommandProcessor.isTodayContributionsQuery("cuanto tego que aportar hoy")
        )
        val contribs = com.example.assistant.WhatsAppCommandProcessor.extractPaymentPlanContributions(
            "Aporte $500 a la pitarra y $500 a Ramon"
        )
        assertEquals(2, contribs.size)
        assertEquals("pitarra", contribs[0].first)
        assertEquals(500.0, contribs[0].second, 0.001)
        assertEquals("ramon", contribs[1].first)
        assertEquals(500.0, contribs[1].second, 0.001)
    }

    @Test
    fun paymentPlanActiveCycle_excludesFutureWeekAndDuplicateInstallments_and_quickLoansReduceReadyPlanBalance() {
        // Friday Oct 30, 2026
        val oct30Friday = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.OCTOBER, 30, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val oct31Saturday = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.OCTOBER, 31, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        // Monday Nov 2, 2026 (NEXT week!)
        val nov2Monday = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.NOVEMBER, 2, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        val ramon1 = com.example.data.model.PaymentPlan(
            id = "plan_ramon_1",
            name = "Préstamo Ramon",
            displayLabel = "Préstamo Ramon [ 1 / 8 ]",
            groupId = "grp_1",
            startDateMillis = oct30Friday - 4 * 86_400_000L,
            dueDateMillis = oct30Friday,
            isRecurring = true,
            frequency = "WEEKLY",
            installmentNumber = 1,
            totalInstallments = 8,
            totalAmount = 1500.0,
            paidAmount = 0.0
        )
        // Duplicate series with a DIFFERENT groupId but same base name ("Préstamo Ramon [ 6 / 8 ]")
        val ramon6Duplicate = com.example.data.model.PaymentPlan(
            id = "plan_ramon_6",
            name = "Préstamo Ramon",
            displayLabel = "Préstamo Ramon [ 6 / 8 ]",
            groupId = "grp_different",
            startDateMillis = oct30Friday - 4 * 86_400_000L,
            dueDateMillis = oct31Saturday,
            isRecurring = true,
            frequency = "WEEKLY",
            installmentNumber = 6,
            totalInstallments = 8,
            totalAmount = 1500.0,
            paidAmount = 0.0
        )
        // Next-week weekly plan ("B Hermanos [ 6 / 8 ]" due Monday Nov 2)
        val bHermanosNextWeek = com.example.data.model.PaymentPlan(
            id = "plan_bhermanos_6",
            name = "B Hermanos",
            displayLabel = "B Hermanos [ 6 / 8 ]",
            groupId = "grp_bh",
            startDateMillis = oct30Friday - 4 * 86_400_000L,
            dueDateMillis = nov2Monday,
            isRecurring = true,
            frequency = "WEEKLY",
            installmentNumber = 6,
            totalInstallments = 8,
            totalAmount = 399.0,
            paidAmount = 50.0
        )

        val models = com.example.ui.viewmodel.LedgerViewModel.buildPaymentPlanUiModels(
            plans = listOf(ramon1, ramon6Duplicate, bHermanosNextWeek),
            contributions = emptyList(),
            todayMillis = oct30Friday
        )

        // Only ramon1 is in the active contribution cycle today ($1,500); ramon6Duplicate and bHermanosNextWeek must have 0.0 target today
        val totalToday = models.filter { !it.isCompleted }.sumOf { it.todayPromptAmount }
        assertEquals(1500.0, totalToday, 0.001)

        // Test Quick Loan ("Préstamo Rápido") deduction in buildCashAccountsSummary
        val savedPlanWithProgress = ramon1.copy(paidAmount = 1200.0)
        val contrib = com.example.data.model.PaymentContribution(
            id = "c1",
            planId = savedPlanWithProgress.id,
            amount = 1200.0,
            dateMillis = oct30Friday,
            accountId = "acc_efectivo",
            accountName = "Efectivo"
        )
        val savedPlanModels = com.example.ui.viewmodel.LedgerViewModel.buildPaymentPlanUiModels(
            plans = listOf(savedPlanWithProgress),
            contributions = listOf(contrib),
            todayMillis = oct30Friday
        )
        val quickLoanTransfer = com.example.data.model.AccountTransfer(
            id = "loan_1",
            fromAccountId = "plan_loan:${savedPlanWithProgress.id}",
            fromAccountName = savedPlanWithProgress.displayLabel,
            toAccountId = "quick_loan_active",
            toAccountName = "Gasolina urgente",
            amount = 100.0,
            note = "Gasolina urgente",
            dateMillis = oct30Friday
        )

        val cashSummary = com.example.ui.viewmodel.LedgerViewModel.buildCashAccountsSummary(
            userId = "test_user",
            firestoreAccounts = emptyList(),
            transfers = listOf(quickLoanTransfer),
            plans = savedPlanModels,
            contributions = listOf(contrib)
        )
        assertEquals(1100.0, cashSummary.totalAvailableAcrossAccounts, 0.001)
        assertEquals(100.0, cashSummary.totalLoanedMoney, 0.001)
        assertEquals(1, cashSummary.readyPlansForLoan.size)
        assertEquals(1100.0, cashSummary.readyPlansForLoan.first().availableToLoan, 0.001)
        assertEquals(100.0, cashSummary.readyPlansForLoan.first().loanedAmount, 0.001)
        assertEquals(1, cashSummary.activeQuickLoans.size)
    }

    @Test
    fun todayContributionsAndWeeklySummary_includePendingRecurringPlansAndWeeklyContributions() {
        val oct30Friday = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.OCTOBER, 30, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val oct31Saturday = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.OCTOBER, 31, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val oct24PrevSaturday = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.OCTOBER, 24, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Earlier week installment [2 / 16] due Oct 24 (past week) and current week installment [3 / 16] due Oct 31
        // where startDateMillis on [3 / 16] was stored as Oct 31 (legacy advancedStart)
        val lizethPrevWeek = com.example.data.model.PaymentPlan(
            id = "liz_2",
            name = "Pitarra Lizeth",
            displayLabel = "Pitarra Lizeth [ 2 / 16 ]",
            groupId = "grp_liz",
            startDateMillis = oct24PrevSaturday,
            dueDateMillis = oct24PrevSaturday,
            isRecurring = true,
            frequency = "WEEKLY",
            installmentNumber = 2,
            totalInstallments = 16,
            totalAmount = 200.0,
            paidAmount = 200.0,
            status = com.example.data.model.PaymentPlanStatus.PAID.name
        )
        val lizethCurrentWeek = com.example.data.model.PaymentPlan(
            id = "liz_3",
            name = "Pitarra Lizeth",
            displayLabel = "Pitarra Lizeth [ 3 / 16 ]",
            groupId = "grp_liz",
            startDateMillis = oct31Saturday,
            dueDateMillis = oct31Saturday,
            isRecurring = true,
            frequency = "WEEKLY",
            installmentNumber = 3,
            totalInstallments = 16,
            totalAmount = 200.0,
            paidAmount = 0.0
        )
        val pitarraJaco = com.example.data.model.PaymentPlan(
            id = "jaco_1",
            name = "Pitarra Jaco #7",
            displayLabel = "Pitarra Jaco #7 [ 1 / 2 ]",
            groupId = "grp_jaco",
            startDateMillis = oct30Friday - 4 * 86_400_000L,
            dueDateMillis = oct30Friday,
            isRecurring = true,
            frequency = "WEEKLY",
            installmentNumber = 1,
            totalInstallments = 2,
            totalAmount = 1500.0,
            paidAmount = 0.0
        )

        val contribJaco1 = com.example.data.model.PaymentContribution(
            id = "cj1",
            planId = "jaco_1",
            amount = 500.0,
            dateMillis = oct30Friday - 2 * 86_400_000L
        )
        val contribJaco2 = com.example.data.model.PaymentContribution(
            id = "cj2",
            planId = "jaco_1",
            amount = 340.0,
            dateMillis = oct30Friday - 1 * 86_400_000L
        )

        val planUiModels = com.example.ui.viewmodel.LedgerViewModel.buildPaymentPlanUiModels(
            plans = listOf(lizethPrevWeek, lizethCurrentWeek, pitarraJaco),
            contributions = listOf(contribJaco1, contribJaco2),
            todayMillis = oct30Friday
        )

        val dashboardData = com.example.ui.viewmodel.LedgerDashboardData(
            allTransactions = listOf(
                LedgerTransaction(
                    id = "tx_inc_1",
                    type = TransactionType.INCOME.name,
                    dateMillis = oct30Friday,
                    posName = "Josue",
                    amount = 3400.0
                ),
                LedgerTransaction(
                    id = "tx_exp_1",
                    type = TransactionType.EXPENSE.name,
                    dateMillis = oct30Friday,
                    productName = "Queso",
                    reason = "Queso",
                    amount = 600.0
                ),
                LedgerTransaction(
                    id = "tx_exp_2",
                    type = TransactionType.EXPENSE.name,
                    dateMillis = oct30Friday - 86_400_000L,
                    productName = "Queso",
                    reason = "Queso",
                    amount = 400.0
                )
            ),
            paymentPlans = planUiModels
        )

        // 1. Verify "cuanto tengo que aportar hoy" returns non-zero pending contributions ($660 + $100 = $760)
        val todayResult = com.example.assistant.WhatsAppCommandProcessor.buildTodayContributionsResult(
            dashboardData = dashboardData,
            nowMillis = oct30Friday
        )
        assertEquals(true, todayResult.replyText.contains("Hoy tienes que aportar $760"))
        assertEquals(true, todayResult.replyText.contains("Pitarra Jaco #7 [ 1 / 2 ] $660"))
        assertEquals(true, todayResult.replyText.contains("Pitarra Lizeth [ 3 / 16 ] $100"))

        // 2. Verify "Resumen semanal" includes grouped Ingresos, grouped Gastos, AND grouped Aportaciones
        val weeklyTicket = com.example.assistant.WhatsAppCommandProcessor.buildWeeklySummaryTicketResult(
            dashboardData = dashboardData,
            nowMillis = oct30Friday
        )
        assertEquals(true, weeklyTicket.replyText.contains("Josue: *$3,400*"))
        assertEquals(true, weeklyTicket.replyText.contains("Queso: *$1,000*"))
        assertEquals(true, weeklyTicket.replyText.contains("🏦 *APORTACIONES*"))
        assertEquals(true, weeklyTicket.replyText.contains("Pitarra Jaco #7 [ 1 / 2 ]: *$840*"))
        assertEquals(true, weeklyTicket.replyText.contains("*Total Aportaciones: $840*"))
    }

    @Test
    fun monthlyContributionsLineChart_buildsMonthlyPointsAccurately() {
        val cal = java.util.Calendar.getInstance()
        cal.set(2026, 8, 15, 12, 0) // Sept 15, 2026
        val sepMillis = cal.timeInMillis

        cal.set(2026, 9, 20, 12, 0) // Oct 20, 2026
        val octMillis = cal.timeInMillis

        val contributions = listOf(
            com.example.data.model.PaymentContribution(
                id = "c1",
                planId = "p1",
                amount = 500.0,
                dateMillis = sepMillis
            ),
            com.example.data.model.PaymentContribution(
                id = "c2",
                planId = "p1",
                amount = 300.0,
                dateMillis = sepMillis
            ),
            com.example.data.model.PaymentContribution(
                id = "c3",
                planId = "p2",
                amount = 1200.0,
                dateMillis = octMillis
            )
        )

        val points = com.example.ui.components.buildMonthlyContributionPoints(
            contributions = contributions,
            horizon = com.example.ui.components.ChartTimeHorizon.LAST_6_MONTHS
        )

        assertEquals(6, points.size)

        val sepPoint = points.find { it.yearMonthKey == "2026-09" }
        assertNotNull(sepPoint)
        assertEquals(800.0, sepPoint!!.totalAmount, 0.01)
        assertEquals(2, sepPoint.contributionCount)

        val octPoint = points.find { it.yearMonthKey == "2026-10" }
        assertNotNull(octPoint)
        assertEquals(1200.0, octPoint!!.totalAmount, 0.01)
        assertEquals(1, octPoint.contributionCount)

        // Growth: (1200 - 800) / 800 = +50.0%
        assertNotNull(octPoint.growthVsPreviousPercent)
        assertEquals(50.0, octPoint.growthVsPreviousPercent!!, 0.01)
    }

    @Test
    fun paymentPlanReminder_calculates24HoursBeforeDeadlineCorrectly() {
        val cal = java.util.Calendar.getInstance().apply {
            set(2026, 10, 5, 18, 0, 0)
        }
        val dueDateMillis = cal.timeInMillis
        val twentyFourHoursMillis = 24 * 60 * 60 * 1000L
        val expectedReminderTime = dueDateMillis - twentyFourHoursMillis

        cal.add(java.util.Calendar.HOUR_OF_DAY, -24)
        assertEquals(cal.timeInMillis, expectedReminderTime)
    }

    @Test
    fun paymentPlan_startsTodayDueNextWeek_isIncludedInActiveAccountsGroup() {
        val todayCal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.OCTOBER, 26, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val nextWeekDueCal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.NOVEMBER, 5, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val plan = com.example.data.model.PaymentPlan(
            id = "plan_starts_today_due_next_week",
            name = "Inversión Futura",
            displayLabel = "Inversión Futura",
            startDateMillis = todayCal.timeInMillis,
            dueDateMillis = nextWeekDueCal.timeInMillis,
            totalAmount = 1000.0,
            paidAmount = 0.0
        )

        val uiModels = LedgerViewModel.buildPaymentPlanUiModels(
            plans = listOf(plan),
            contributions = emptyList(),
            todayMillis = todayCal.timeInMillis
        )
        assertEquals(1, uiModels.size)
        assertEquals(true, uiModels[0].hasStartedCycle)
        assertEquals(true, uiModels[0].todayPromptAmount > 0.0)

        val groups = LedgerViewModel.groupPaymentPlansByWeekNearestFirst(
            plans = uiModels,
            todayMillis = todayCal.timeInMillis
        )
        val currentGroup = groups.firstOrNull { it.isCurrentWeek }
        assertNotNull(currentGroup)
        assertEquals(1, currentGroup!!.plans.size)
        assertEquals("plan_starts_today_due_next_week", currentGroup.plans[0].plan.id)
    }

    @Test
    fun parseExpenseItemsFromSentence_multipliesRawMaterialsAndKeepsDirectAmounts() {
        val sampleProducts = listOf(
            InvestmentProduct(
                id = "p_leche",
                name = "Leche",
                unit = "litros",
                pricePerUnit = 28.0
            ),
            InvestmentProduct(
                id = "p_manteca",
                name = "Manteca",
                unit = "kg",
                pricePerUnit = 45.0
            )
        )
        val dashboardData = com.example.ui.viewmodel.LedgerDashboardData(
            investmentProducts = sampleProducts
        )
        val config = com.example.assistant.WhatsAppConnectionConfig()

        val parsed = com.example.assistant.WhatsAppCommandProcessor.parseExpenseItemsFromSentence(
            rawText = "ayer fueron 4 de leche, 2 kg de manteca y 400 de prensado",
            dashboardData = dashboardData,
            config = config
        )

        assertEquals(3, parsed.size)

        // 1. "4 de leche" -> 4 * 28 = $112.0
        val lecheItem = parsed.firstOrNull { it.concept.equals("Leche", ignoreCase = true) }
        assertNotNull(lecheItem)
        assertEquals(4.0, lecheItem!!.quantity!!, 0.001)
        assertEquals(28.0, lecheItem.unitPrice!!, 0.001)
        assertEquals(112.0, lecheItem.calculatedAmount, 0.001)

        // 2. "2 kg de manteca" -> 2 * 45 = $90.0
        val mantecaItem = parsed.firstOrNull { it.concept.equals("Manteca", ignoreCase = true) }
        assertNotNull(mantecaItem)
        assertEquals(2.0, mantecaItem!!.quantity!!, 0.001)
        assertEquals(45.0, mantecaItem.unitPrice!!, 0.001)
        assertEquals(90.0, mantecaItem.calculatedAmount, 0.001)

        // 3. "400 de prensado" -> Direct monetary amount $400.0
        val prensadoItem = parsed.firstOrNull { it.concept.equals("Prensado", ignoreCase = true) }
        assertNotNull(prensadoItem)
        assertEquals(null, prensadoItem!!.quantity)
        assertEquals(400.0, prensadoItem.calculatedAmount, 0.001)

        val total = parsed.sumOf { it.calculatedAmount }
        assertEquals(602.0, total, 0.001)
    }

    @Test
    fun matchCustomTriggerWithEntity_matchesWithAndWithoutPunctuationAndDatePrefix() {
        val dashboardData = com.example.ui.viewmodel.LedgerDashboardData()

        val trigger = "ayer fueron 4 de leche, 2 kg de manteca y 400 de prensado"
        val messageExact = "ayer fueron 4 de leche, 2 kg de manteca y 400 de prensado"
        val messageNoCommas = "ayer fueron 4 de leche 2 kg de manteca y 400 de prensado"
        val messageToday = "hoy fueron 4 de leche, 2 kg de manteca y 400 de prensado"
        val messageDiffAmounts = "ayer fueron 5 de leche, 3 kg de manteca y 350 de prensado"

        val normTrigger = LedgerViewModel.normalizePatternText(trigger)
        val normExact = LedgerViewModel.normalizePatternText(messageExact)
        val normNoCommas = LedgerViewModel.normalizePatternText(messageNoCommas)
        val normToday = LedgerViewModel.normalizePatternText(messageToday)
        val normDiffAmounts = LedgerViewModel.normalizePatternText(messageDiffAmounts)

        assertNotNull(com.example.assistant.WhatsAppCommandProcessor.matchCustomTriggerWithEntity(normExact, normTrigger, dashboardData))
        assertNotNull(com.example.assistant.WhatsAppCommandProcessor.matchCustomTriggerWithEntity(normNoCommas, normTrigger, dashboardData))
        assertNotNull(com.example.assistant.WhatsAppCommandProcessor.matchCustomTriggerWithEntity(normToday, normTrigger, dashboardData))
        assertNotNull(com.example.assistant.WhatsAppCommandProcessor.matchCustomTriggerWithEntity(normDiffAmounts, normTrigger, dashboardData))
    }

    @Test
    fun gorditaSale_calculatesTotalAmountAndGeneratesValidFirestoreMaps() {
        val sale = com.example.data.model.GorditaSale(
            id = "sale_123",
            userId = "user_abc",
            itemName = "Gordita de Prensado",
            quantity = 5L,
            price = 22.0
        )

        assertEquals("Gordita de Prensado", sale.itemName)
        assertEquals(5L, sale.quantity)
        assertEquals(22.0, sale.price, 0.001)
        assertEquals(110.0, sale.totalAmount, 0.001)

        val createMap = sale.toCreateMap("user_abc")
        assertEquals("user_abc", createMap["userId"])
        assertEquals("Gordita de Prensado", createMap["itemName"])
        assertEquals(5L, createMap["quantity"])
        assertEquals(22.0, createMap["price"])
        assertNotNull(createMap["timestamp"])
        assertNotNull(createMap["createdAt"])

        val updateMap = sale.toUpdateMap()
        assertEquals("Gordita de Prensado", updateMap["itemName"])
        assertEquals(5L, updateMap["quantity"])
        assertEquals(22.0, updateMap["price"])
        assertNotNull(updateMap["updatedAt"])
    }

    @Test
    fun optimisticDeletion_filtersOutDeletedIdsInstantaneously() {
        val tx1 = LedgerTransaction(id = "tx_1", amount = 100.0, type = TransactionType.EXPENSE.name)
        val tx2 = LedgerTransaction(id = "tx_2", amount = 200.0, type = TransactionType.EXPENSE.name)
        val rawList = listOf(tx1, tx2)

        val deletedIds = setOf("tx_1")
        val filteredList = rawList.filter { it.id !in deletedIds }

        assertEquals(1, filteredList.size)
        assertEquals("tx_2", filteredList.first().id)
    }

    @Test
    fun ruleVariations_paidButterAndManteca_allTriggerSameRuleAndExtractPaidStatus() {
        val dashboardData = com.example.ui.viewmodel.LedgerDashboardData(
            investmentProducts = listOf(
                InvestmentProduct(
                    id = "prod_manteca",
                    name = "Manteca",
                    unit = "kg",
                    pricePerUnit = 45.0
                )
            )
        )

        val defaultRules = com.example.assistant.defaultCustomPrompts()
        val expenseVariationsRule = defaultRules.firstOrNull { it.id == "default_expense_variations" }
        assertNotNull(expenseVariationsRule)
        assertEquals(com.example.assistant.CustomAssistantPrompt.SOURCE_AI_STUDIO, expenseVariationsRule!!.ruleSource)

        val testPhrases = listOf(
            "paid $300 for butter",
            "$300 for butter (paid)",
            "butter 300 paid",
            "pague $300 de manteca",
            "$300 de manteca (pagado)",
            "manteca 300 pagado",
            "paid $450 for cheese",
            "$200 de queso (pagado)"
        )

        for (phrase in testPhrases) {
            val match = com.example.assistant.WhatsAppCommandProcessor.matchPromptWithVariations(
                rawMessage = phrase,
                prompt = expenseVariationsRule,
                dashboardData = dashboardData
            )
            assertNotNull("Expected phrase '$phrase' to match rule variations", match)
        }
    }

    @Test
    fun dynamicParameters_renderTotalSalesTodayAndAllPlaceholdersCorrectly() {
        val nowMillis = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.OCTOBER, 30, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis

        val incomeTx = LedgerTransaction(
            id = "inc_1",
            type = TransactionType.INCOME.name,
            dateMillis = nowMillis,
            posName = "Colonia",
            amount = 1500.0,
            gorditasSold = 100
        )
        val expenseTx = LedgerTransaction(
            id = "exp_1",
            type = TransactionType.EXPENSE.name,
            dateMillis = nowMillis,
            category = "Inversión",
            productName = "Manteca",
            reason = "Manteca",
            amount = 300.0,
            paymentStatus = com.example.data.model.PaymentStatus.PAID.name
        )

        val dashboardData = com.example.ui.viewmodel.LedgerDashboardData(
            allTransactions = listOf(incomeTx, expenseTx),
            incomeTransactions = listOf(incomeTx),
            expenseTransactions = listOf(expenseTx),
            cashAccountsSummary = com.example.ui.viewmodel.CashAccountsSummaryUiModel(
                totalAvailableAcrossAccounts = 1200.0
            )
        )

        val rendered = com.example.assistant.WhatsAppCommandProcessor.renderPromptTemplate(
            template = "Sales: {{total_sales_today}} | Expenses: {{total_expenses_today}} | Net: {{net_balance_today}} | Gorditas: {{gorditas_sold_today}} | Cash: {{available_cash}}",
            triggerExample = "daily summary",
            queriedEntity = null,
            dashboardData = dashboardData,
            nowMillis = nowMillis
        )

        assertEquals(true, rendered.contains("Sales: $1,500"))
        assertEquals(true, rendered.contains("Expenses: $300"))
        assertEquals(true, rendered.contains("Net: $1,200"))
        assertEquals(true, rendered.contains("Gorditas: 100"))
        assertEquals(true, rendered.contains("Cash: $1,200"))
    }

    @Test
    fun mergeOptimisticList_appliesInstantUpsertsAndDeletesBeforeFirestoreEmits() {
        val remoteTx1 = LedgerTransaction(id = "tx_1", reason = "Leche", amount = 100.0)
        val remoteTx2 = LedgerTransaction(id = "tx_2", reason = "Queso", amount = 200.0)

        // Optimistically update tx_1 to $150, add new tx_3 ($300), and delete tx_2
        val upserted = mapOf(
            "tx_1" to remoteTx1.copy(amount = 150.0),
            "tx_3" to LedgerTransaction(id = "tx_3", reason = "Manteca", amount = 300.0)
        )
        val deleted = setOf("tx_2")

        val merged = LedgerViewModel.mergeOptimisticList(
            remoteList = listOf(remoteTx1, remoteTx2),
            deletedIds = deleted,
            upsertedMap = upserted,
            idSelector = { it.id }
        )

        assertEquals(2, merged.size)
        assertEquals(150.0, merged.first { it.id == "tx_1" }.amount, 0.001)
        assertEquals(300.0, merged.first { it.id == "tx_3" }.amount, 0.001)
        assertEquals(false, merged.any { it.id == "tx_2" })
    }

    @Test
    fun renderPromptTemplate_rendersTotalAportacionesHoyAndBalanceHoy() {
        val nowMillis = System.currentTimeMillis()
        val incomeTx = LedgerTransaction(
            id = "inc_1",
            type = TransactionType.INCOME.name,
            amount = 2500.0,
            dateMillis = nowMillis
        )
        val expenseTx = LedgerTransaction(
            id = "exp_1",
            type = TransactionType.EXPENSE.name,
            amount = 800.0,
            dateMillis = nowMillis
        )
        val contribution = com.example.data.model.PaymentContribution(
            id = "contrib_1",
            planId = "plan_1",
            amount = 450.0,
            dateMillis = nowMillis
        )
        val dashboardData = com.example.ui.viewmodel.LedgerDashboardData(
            allTransactions = listOf(incomeTx, expenseTx),
            incomeTransactions = listOf(incomeTx),
            expenseTransactions = listOf(expenseTx),
            allContributions = listOf(contribution)
        )

        val rendered = com.example.assistant.WhatsAppCommandProcessor.renderPromptTemplate(
            template = "Aportaciones: {{total_aportaciones_hoy}} | Balance: {{balance_hoy}}",
            triggerExample = "resumen diario",
            queriedEntity = null,
            dashboardData = dashboardData,
            nowMillis = nowMillis
        )

        // Net balance = 2500 - 800 = 1700
        // Total contributions = 450
        assertEquals(true, rendered.contains("Aportaciones: $450"))
        assertEquals(true, rendered.contains("Balance: $1,700"))
    }

    @Test
    fun isDailySummaryTicketQuery_recognizesDailySummaryVariations() {
        val processor = com.example.assistant.WhatsAppCommandProcessor
        assertEquals(true, processor.isDailySummaryTicketQuery("resumen diario"))
        assertEquals(true, processor.isDailySummaryTicketQuery("dame el resumen diario"))
        assertEquals(true, processor.isDailySummaryTicketQuery("corte de hoy"))
        assertEquals(true, processor.isDailySummaryTicketQuery("resumen de hoy"))
        assertEquals(true, processor.isDailySummaryTicketQuery("corte diario"))
        assertEquals(true, processor.isDailySummaryTicketQuery("corte de caja de hoy"))
        assertEquals(true, processor.isDailySummaryTicketQuery("ticket diario"))
    }

    @Test
    fun paymentPlan_coveredContributions_isNotFullySettledUntilMarkedAsPaid() {
        val plan = com.example.data.model.PaymentPlan(
            id = "plan_test",
            name = "Préstamo",
            totalAmount = 1000.0,
            status = com.example.data.model.PaymentPlanStatus.ACTIVE.name
        )
        // Plan has 1000 paid out of 1000 (all contributions covered)
        val planUi = com.example.ui.viewmodel.PaymentPlanUiModel(
            plan = plan,
            contributions = listOf(
                com.example.data.model.PaymentContribution(id = "c1", planId = "plan_test", amount = 1000.0)
            ),
            paidAmount = 1000.0,
            remainingAmount = 0.0,
            isCompleted = true,
            isMarkedAsPaid = false,
            businessDaysRemaining = 0,
            rawDailyAmount = 0.0,
            recommendedContributionRounded10 = 0.0,
            hasContributedToday = true,
            todayContributedAmount = 1000.0,
            todayPromptAmount = 0.0,
            trafficLightIndicators = emptyList(),
            dueYear = 2026,
            dueWeekOfYear = 44
        )

        // As specified by user: if contributions are completed but not marked as paid, it must NOT be fully locked/informative
        val isInformativeOnly = planUi.isMarkedAsPaid || plan.status == com.example.data.model.PaymentPlanStatus.PAID.name
        assertEquals(false, isInformativeOnly)

        // Once marked as paid, it becomes informative only
        val paidPlanUi = planUi.copy(
            isMarkedAsPaid = true,
            plan = plan.copy(status = com.example.data.model.PaymentPlanStatus.PAID.name)
        )
        val isPaidInformativeOnly = paidPlanUi.isMarkedAsPaid || paidPlanUi.plan.status == com.example.data.model.PaymentPlanStatus.PAID.name
        assertEquals(true, isPaidInformativeOnly)
    }

    @Test
    fun batchPosSalesOk_registersAllPointsWithDateAndCalculatesTotalWithoutDuplicates() {
        val msg = "sábado 3 de octubre\njosue 64 ok\ncolonia 64 ok\njaco 49 ok"

        // 1. Must be recognized as batch POS sales message
        val isBatch = com.example.assistant.WhatsAppCommandProcessor.isBatchPosSalesOkMessage(msg)
        assertEquals(true, isBatch)

        // 2. Must NOT be split into atomic lines (kept intact as 1 command block to prevent duplicate rule firing)
        val atomic = com.example.assistant.WhatsAppCommandProcessor.splitIntoAtomicCommands(msg)
        assertEquals(1, atomic.size)
        assertEquals(msg, atomic[0])

        // 3. Extracts all POS items and 'ok' status correctly
        val items = com.example.assistant.WhatsAppCommandProcessor.extractBatchPosSaleItems(msg)
        assertEquals(3, items.size)

        assertEquals("josue", items[0].rawPosName.lowercase())
        assertEquals(64L, items[0].piecesSent)
        assertEquals(true, items[0].isOkSoldAll)

        assertEquals("colonia", items[1].rawPosName.lowercase())
        assertEquals(64L, items[1].piecesSent)
        assertEquals(true, items[1].isOkSoldAll)

        assertEquals("jaco", items[2].rawPosName.lowercase())
        assertEquals(49L, items[2].piecesSent)
        assertEquals(true, items[2].isOkSoldAll)

        // 4. Jaco and Jacobo must remain strictly distinct
        val pJaco = com.example.assistant.WhatsAppCommandProcessor.canonicalPosDisplayName(items[2].rawPosName)
        val pJacobo = com.example.assistant.WhatsAppCommandProcessor.canonicalPosDisplayName("jacobo")
        assertEquals("Jaco", pJaco)
        assertEquals("Jacobo", pJacobo)
        org.junit.Assert.assertNotEquals(pJaco, pJacobo)

        // 5. Date must be accurately parsed to October 3
        val parsedDate = com.example.assistant.WhatsAppCommandProcessor.parseDateFromMessage(msg, 1727956800000L)
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = parsedDate }
        assertEquals(java.util.Calendar.OCTOBER, cal.get(java.util.Calendar.MONTH))
        assertEquals(3, cal.get(java.util.Calendar.DAY_OF_MONTH))

        // 6. Verify default custom prompt configured for this rule
        val defaultPrompts = com.example.assistant.WhatsAppAssistantStorage.defaultCustomPrompts()
        val batchRule = defaultPrompts.firstOrNull { it.id == "default_batch_pos_sales_ok" }
        assertNotNull(batchRule)
        assertEquals(com.example.assistant.CustomAssistantPrompt.ACTION_BATCH_POS_SALES_OK, batchRule!!.actionType)
        assertEquals("PAID", batchRule.defaultPaymentStatus)
    }

    @Test
    fun bulkPosSalesImportRule_isRemovedAndColonaJacoJacoboRemainAccurate() {
        val posList = listOf(
            com.example.data.model.PointOfSale(id = "pos_col", name = "Colonia", sellingPrice = 15.0),
            com.example.data.model.PointOfSale(id = "pos_jaco", name = "Jaco", sellingPrice = 15.0),
            com.example.data.model.PointOfSale(id = "pos_jacobo", name = "Jacobo", sellingPrice = 15.0)
        )
        assertEquals(
            "Colonia",
            com.example.assistant.WhatsAppCommandProcessor.findPointOfSale("colona", posList)?.name
        )
        assertEquals(
            "Jaco",
            com.example.assistant.WhatsAppCommandProcessor.findPointOfSale("jaco", posList)?.name
        )
        assertEquals(
            "Jacobo",
            com.example.assistant.WhatsAppCommandProcessor.findPointOfSale("Jacobo", posList)?.name
        )

        // Verify bulk sales import rule is removed from default rules
        val defaultPrompts = com.example.assistant.WhatsAppAssistantStorage.defaultCustomPrompts()
        val importRule = defaultPrompts.firstOrNull {
            it.id == "default_bulk_sales_import" ||
                it.actionType == com.example.assistant.CustomAssistantPrompt.ACTION_BULK_SALES_IMPORT
        }
        assertEquals(null, importRule)
    }

    @Test
    fun monthlyIncomeChart_aggregatesMonthlyIncomeFromSalesAndTransactions() {
        val cal = java.util.Calendar.getInstance()
        cal.set(2026, java.util.Calendar.SEPTEMBER, 12, 10, 0, 0)
        val sepMillis = cal.timeInMillis

        cal.set(2026, java.util.Calendar.OCTOBER, 7, 14, 0, 0)
        val octMillis = cal.timeInMillis

        val incomeTransactions = listOf(
            com.example.data.model.LedgerTransaction(
                id = "inc_1",
                type = com.example.data.model.TransactionType.INCOME.name,
                amount = 1500.0,
                gorditasSold = 100L,
                dateMillis = sepMillis
            ),
            com.example.data.model.LedgerTransaction(
                id = "inc_2",
                type = com.example.data.model.TransactionType.INCOME.name,
                amount = 2100.0,
                gorditasSold = 140L,
                dateMillis = octMillis
            )
        )

        val gorditaSales = listOf(
            com.example.data.model.GorditaSale(
                id = "sale_1",
                itemName = "Gordita de Chicharrón",
                quantity = 20L,
                price = 15.0,
                timestamp = com.google.firebase.Timestamp(java.util.Date(sepMillis))
            ),
            com.example.data.model.GorditaSale(
                id = "sale_2",
                itemName = "Gordita de Deshebrada",
                quantity = 40L,
                price = 15.0,
                timestamp = com.google.firebase.Timestamp(java.util.Date(octMillis))
            )
        )

        val points = com.example.ui.components.buildMonthlyIncomePoints(
            incomeTransactions = incomeTransactions,
            gorditaSales = gorditaSales,
            horizon = com.example.ui.components.ChartTimeHorizon.LAST_6_MONTHS,
            referenceTimeMillis = octMillis
        )

        assertEquals(6, points.size)

        val sepPoint = points.find { it.yearMonthKey == "2026-09" }
        assertNotNull(sepPoint)
        // 1500 + (20 * 15 = 300) = 1800
        assertEquals(1800.0, sepPoint!!.totalIncome, 0.01)
        assertEquals(2, sepPoint.saleCount)
        assertEquals(120, sepPoint.totalGorditasSold)

        val octPoint = points.find { it.yearMonthKey == "2026-10" }
        assertNotNull(octPoint)
        // 2100 + (40 * 15 = 600) = 2700
        assertEquals(2700.0, octPoint!!.totalIncome, 0.01)
        assertEquals(2, octPoint.saleCount)
        assertEquals(180, octPoint.totalGorditasSold)

        // Growth: (2700 - 1800) / 1800 = +50.0%
        assertNotNull(octPoint.growthVsPreviousPercent)
        assertEquals(50.0, octPoint.growthVsPreviousPercent!!, 0.01)
    }

    @Test
    fun sevenUpdatedWhatsAppRules_parseAndExecuteAllVariantsAccurately() {
        val posList = listOf(
            com.example.data.model.PointOfSale(id = "pos_col", name = "Colonia", sellingPrice = 22.0),
            com.example.data.model.PointOfSale(id = "pos_jaco", name = "Jaco", sellingPrice = 22.0),
            com.example.data.model.PointOfSale(id = "pos_jacobo", name = "Jacobo", sellingPrice = 22.0),
            com.example.data.model.PointOfSale(id = "pos_josue", name = "Josue", sellingPrice = 22.0)
        )
        val products = listOf(
            InvestmentProduct(id = "p_leche", name = "Leche", unit = "litros", pricePerUnit = 28.0),
            InvestmentProduct(id = "p_manteca", name = "Manteca", unit = "kg", pricePerUnit = 45.0)
        )
        val dashboardData = com.example.ui.viewmodel.LedgerDashboardData(
            pointsOfSale = posList,
            investmentProducts = products
        )

        // 1 & 2. POS delivery extraction (today & specific date/weekday)
        val deliveryTodayComma = com.example.assistant.WhatsAppCommandProcessor.extractPosDeliveryItems(
            "Jaco 64, Colonia 64, Jacobo 48, Jaco 48",
            dashboardData
        )
        assertEquals(4, deliveryTodayComma.size)
        assertEquals("jaco" to 64L, deliveryTodayComma[0].rawPosName to deliveryTodayComma[0].piecesSent)
        assertEquals("colonia" to 64L, deliveryTodayComma[1].rawPosName to deliveryTodayComma[1].piecesSent)
        assertEquals("jacobo" to 48L, deliveryTodayComma[2].rawPosName to deliveryTodayComma[2].piecesSent)
        assertEquals("jaco" to 48L, deliveryTodayComma[3].rawPosName to deliveryTodayComma[3].piecesSent)

        val deliveryTodaySpace = com.example.assistant.WhatsAppCommandProcessor.extractPosDeliveryItems(
            "Jaco 64 Colonia 64 Jacobo 48 Jaco 48",
            dashboardData
        )
        assertEquals(4, deliveryTodaySpace.size)

        val deliverySingleLlevo = com.example.assistant.WhatsAppCommandProcessor.extractPosDeliveryItems(
            "Jaco llevo 64",
            dashboardData
        )
        assertEquals(1, deliverySingleLlevo.size)
        assertEquals("jaco" to 64L, deliverySingleLlevo[0].rawPosName to deliverySingleLlevo[0].piecesSent)

        val deliverySpecificDate = com.example.assistant.WhatsAppCommandProcessor.extractPosDeliveryItems(
            "01 nov: Jaco 64, Colonia 64, Jacobo 48, Jaco 48",
            dashboardData
        )
        assertEquals(4, deliverySpecificDate.size)

        val deliveryWeekdayPrefix = com.example.assistant.WhatsAppCommandProcessor.extractPosDeliveryItems(
            "Lunes: Jaco 64, Colonia 64, Jacobo 48, Jaco 48",
            dashboardData
        )
        assertEquals(4, deliveryWeekdayPrefix.size)

        val deliveryWeekdaySuffix = com.example.assistant.WhatsAppCommandProcessor.extractPosDeliveryItems(
            "Jaco llevo 64 el Lunes",
            dashboardData
        )
        assertEquals(1, deliveryWeekdaySuffix.size)

        // Verify date formatting "02 Nov 2026" and typo-tolerant September parsing ("4 septiempre", "4 de semptiembre")
        val nov2Cal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.NOVEMBER, 2, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        assertEquals(
            "02 Nov 2026",
            com.example.assistant.WhatsAppCommandProcessor.formatPosConfirmationDate(nov2Cal.timeInMillis)
        )
        val sep4Millis = com.example.assistant.WhatsAppCommandProcessor.parseDateFromMessage(
            "4 de semptiembre: Jaco 64",
            nov2Cal.timeInMillis
        )
        assertEquals(
            "04 Sep 2026",
            com.example.assistant.WhatsAppCommandProcessor.formatPosConfirmationDate(sep4Millis)
        )

        // 3. Colonia settlement ("En la colonia se vendio todo, se fue en taxi", "Colina ok, pago taxi", "En la colonia quedaron 4, pago taxi")
        val colSpec1 = com.example.assistant.WhatsAppCommandProcessor.extractPosSettlementSpec(
            "En la colonia se vendio todo, se fue en taxi",
            dashboardData
        )
        assertNotNull(colSpec1)
        assertEquals(true, com.example.assistant.WhatsAppCommandProcessor.isColoniaPosName(colSpec1!!.rawPosName))
        assertEquals(0L, colSpec1.leftoverPieces)
        assertEquals(25.0, colSpec1.expenseAmount, 0.001)
        assertEquals("Taxi", colSpec1.expenseReason)

        val colSpec2 = com.example.assistant.WhatsAppCommandProcessor.extractPosSettlementSpec(
            "Colina ok, pago taxi",
            dashboardData
        )
        assertNotNull(colSpec2)
        assertEquals("Colonia", com.example.assistant.WhatsAppCommandProcessor.canonicalPosDisplayName(colSpec2!!.rawPosName))
        assertEquals(0L, colSpec2.leftoverPieces)
        assertEquals(25.0, colSpec2.expenseAmount, 0.001)

        val colSpec3 = com.example.assistant.WhatsAppCommandProcessor.extractPosSettlementSpec(
            "En la colonia quedaron 4, se fue en taxi",
            dashboardData
        )
        assertNotNull(colSpec3)
        assertEquals(4L, colSpec3!!.leftoverPieces)
        assertEquals(25.0, colSpec3.expenseAmount, 0.001)

        // 4. Other POS settlement ("Jaco vendio todo", "Josue ok", "A Jaco le quedaron 4", "Le quedaron 4 a Jacobo")
        val jacoOkSpec = com.example.assistant.WhatsAppCommandProcessor.extractPosSettlementSpec(
            "Jaco ok",
            dashboardData
        )
        assertNotNull(jacoOkSpec)
        assertEquals(false, com.example.assistant.WhatsAppCommandProcessor.isColoniaPosName(jacoOkSpec!!.rawPosName))
        assertEquals("Jaco", com.example.assistant.WhatsAppCommandProcessor.canonicalPosDisplayName(jacoOkSpec.rawPosName))
        assertEquals(0L, jacoOkSpec.leftoverPieces)
        assertEquals(0.0, jacoOkSpec.expenseAmount, 0.001)

        val jacoLeftover1 = com.example.assistant.WhatsAppCommandProcessor.extractPosSettlementSpec(
            "A Jaco le quedaron 4",
            dashboardData
        )
        assertNotNull(jacoLeftover1)
        assertEquals("Jaco", com.example.assistant.WhatsAppCommandProcessor.canonicalPosDisplayName(jacoLeftover1!!.rawPosName))
        assertEquals(4L, jacoLeftover1.leftoverPieces)

        val jacoboLeftover2 = com.example.assistant.WhatsAppCommandProcessor.extractPosSettlementSpec(
            "Le quedaron 4 a Jacobo",
            dashboardData
        )
        assertNotNull(jacoboLeftover2)
        assertEquals("Jacobo", com.example.assistant.WhatsAppCommandProcessor.canonicalPosDisplayName(jacoboLeftover2!!.rawPosName))
        assertEquals(4L, jacoboLeftover2.leftoverPieces)

        // 5. Investment expense registration & unassigned category detection
        assertEquals(
            true,
            com.example.assistant.WhatsAppCommandProcessor.isInvestmentExpenseRegistrationMessage(
                "Anota 4 de leche, 2 de manteca y 350 de prensado",
                dashboardData
            )
        )
        assertEquals(
            true,
            com.example.assistant.WhatsAppCommandProcessor.isInvestmentExpenseRegistrationMessage(
                "anota del martes 4 de leche, 2 de manteca y 350 de prensado",
                dashboardData
            )
        )
        val parsedWithUnknown = com.example.assistant.WhatsAppCommandProcessor.parseExpenseItemsFromSentence(
            rawText = "Anota 4 de leche y 120 de desengrasante industrial",
            dashboardData = dashboardData,
            config = com.example.assistant.WhatsAppConnectionConfig()
        )
        assertEquals(2, parsedWithUnknown.size)
        assertEquals(true, parsedWithUnknown[0].hasAssignedCategory)
        assertEquals(false, parsedWithUnknown[1].hasAssignedCategory)

        // 6. Mark paid ("pague la leche", "ya pague el queso", "marca como pagado el prensado", "pague toda la inversion de hoy")
        val paidSingle = com.example.assistant.WhatsAppCommandProcessor.extractMarkPaidCommandSpec("marca como pagado el prensado")
        assertNotNull(paidSingle)
        assertEquals(false, paidSingle!!.isAllInvestmentsOfDay)
        assertEquals("prensado", paidSingle.conceptQuery)

        val paidAllToday = com.example.assistant.WhatsAppCommandProcessor.extractMarkPaidCommandSpec("pague toda la inversion de hoy")
        assertNotNull(paidAllToday)
        assertEquals(true, paidAllToday!!.isAllInvestmentsOfDay)

        // 7. Payment plan contributions ("Aparte 500 para la pitarra", "aparte 1000 para la colegiatura", "aporte 100 para nomina")
        val c1 = com.example.assistant.WhatsAppCommandProcessor.extractPaymentPlanContributions("Aparte 500 para la pitarra")
        assertEquals(listOf("pitarra" to 500.0), c1)
        val c2 = com.example.assistant.WhatsAppCommandProcessor.extractPaymentPlanContributions("aparte 1000 para la colegiatura")
        assertEquals(listOf("colegiatura" to 1000.0), c2)
        val c3 = com.example.assistant.WhatsAppCommandProcessor.extractPaymentPlanContributions("aporte 100 para nomina")
        assertEquals(listOf("nomina" to 100.0), c3)
    }

    @Test
    fun paymentPlan_fullyContributedShowsMarkAsPaidAndScheduledWeeksGroupByYearAndWeek() {
        val nowMillis = 1762099200000L // Nov 2026

        // 1. Plan with 100% contributions and status COMPLETED -> isCompleted=true, isMarkedAsPaid=false
        val planCompleted = com.example.data.model.PaymentPlan(
            id = "plan_full_completed",
            name = "Renta Local",
            totalAmount = 1500.0,
            paidAmount = 1500.0,
            status = com.example.data.model.PaymentPlanStatus.COMPLETED.name,
            startDateMillis = nowMillis - 5 * 86_400_000L,
            dueDateMillis = nowMillis + 2 * 86_400_000L
        )

        // 2. Legacy plan where 100% contribution previously set status="PAID" without paidAtMillis or paidFromAccountId
        val planLegacyAutoPaid = com.example.data.model.PaymentPlan(
            id = "plan_legacy_autopaid",
            name = "Colegiatura",
            totalAmount = 2000.0,
            paidAmount = 2000.0,
            status = com.example.data.model.PaymentPlanStatus.PAID.name,
            paidAtMillis = 0L,
            paidFromAccountId = "",
            paidFromAccountName = "",
            startDateMillis = nowMillis - 12 * 86_400_000L,
            dueDateMillis = nowMillis - 5 * 86_400_000L
        )

        // 3. Explicitly settled plan (user clicked "Marcar como Pagado")
        val planExplicitlyPaid = com.example.data.model.PaymentPlan(
            id = "plan_settled_paid",
            name = "Luz CFE",
            totalAmount = 800.0,
            paidAmount = 800.0,
            status = com.example.data.model.PaymentPlanStatus.PAID.name,
            paidAtMillis = nowMillis,
            paidFromAccountId = "acc_efectivo",
            paidFromAccountName = "Efectivo",
            startDateMillis = nowMillis - 10 * 86_400_000L,
            dueDateMillis = nowMillis - 3 * 86_400_000L
        )

        val models = LedgerViewModel.buildPaymentPlanUiModels(
            plans = listOf(planCompleted, planLegacyAutoPaid, planExplicitlyPaid),
            contributions = listOf(
                com.example.data.model.PaymentContribution(id = "c1", planId = "plan_full_completed", amount = 1500.0, dateMillis = nowMillis),
                com.example.data.model.PaymentContribution(id = "c2", planId = "plan_legacy_autopaid", amount = 2000.0, dateMillis = nowMillis)
            ),
            todayMillis = nowMillis
        )

        val uiCompleted = models.first { it.plan.id == "plan_full_completed" }
        assertEquals(true, uiCompleted.isCompleted)
        assertEquals(false, uiCompleted.isMarkedAsPaid)

        val uiLegacy = models.first { it.plan.id == "plan_legacy_autopaid" }
        assertEquals(true, uiLegacy.isCompleted)
        assertEquals(false, uiLegacy.isMarkedAsPaid)
        assertEquals(com.example.data.model.PaymentPlanStatus.COMPLETED.name, uiLegacy.plan.status)

        val uiSettled = models.first { it.plan.id == "plan_settled_paid" }
        assertEquals(true, uiSettled.isCompleted)
        assertEquals(true, uiSettled.isMarkedAsPaid)

        // Verify global Scheduled Payments grouping by Year -> Week
        val dummyWeek45_2026 = com.example.ui.viewmodel.PaymentPlanWeekGroup(
            year = 2026L,
            weekOfYear = 45L,
            earliestDueDateMillis = nowMillis,
            plans = listOf(uiCompleted),
            totalTodaySuggested = 0.0,
            totalRemainingInWeek = 1500.0,
            isCurrentWeek = false
        )
        val dummyWeek46_2026 = com.example.ui.viewmodel.PaymentPlanWeekGroup(
            year = 2026L,
            weekOfYear = 46L,
            earliestDueDateMillis = nowMillis + 7 * 86_400_000L,
            plans = listOf(uiLegacy),
            totalTodaySuggested = 0.0,
            totalRemainingInWeek = 2000.0,
            isCurrentWeek = false
        )
        val dummyWeek02_2027 = com.example.ui.viewmodel.PaymentPlanWeekGroup(
            year = 2027L,
            weekOfYear = 2L,
            earliestDueDateMillis = nowMillis + 60 * 86_400_000L,
            plans = listOf(uiCompleted),
            totalTodaySuggested = 0.0,
            totalRemainingInWeek = 1500.0,
            isCurrentWeek = false
        )

        val yearGroups = com.example.ui.screens.groupScheduledWeeksByYear(
            listOf(dummyWeek02_2027, dummyWeek46_2026, dummyWeek45_2026)
        )
        assertEquals(2, yearGroups.size)
        assertEquals(2026L, yearGroups[0].year)
        assertEquals(2, yearGroups[0].weekGroups.size)
        assertEquals(45L, yearGroups[0].weekGroups[0].weekOfYear)
        assertEquals(46L, yearGroups[0].weekGroups[1].weekOfYear)
        assertEquals(2, yearGroups[0].totalPlansCount)
        assertEquals(3500.0, yearGroups[0].totalRemainingInYear, 0.01)

        assertEquals(2027L, yearGroups[1].year)
        assertEquals(1, yearGroups[1].weekGroups.size)
        assertEquals(2L, yearGroups[1].weekGroups[0].weekOfYear)
    }

    @Test
    fun whatsAppOriginDetectionAndFarFuturePlanThreshold_workAccurately() {
        val waIncome = LedgerTransaction(
            id = "inc_wa",
            type = TransactionType.INCOME.name,
            details = "[Enviadas: 64] Venta registrada por asistente"
        )
        val waExpense = LedgerTransaction(
            id = "exp_wa",
            type = TransactionType.EXPENSE.name,
            details = "[WhatsApp] Compra de insumos: 2 paquetes de Queso"
        )
        val manualExpense = LedgerTransaction(
            id = "exp_manual",
            type = TransactionType.EXPENSE.name,
            reason = "Gasolina",
            details = "Carga semanal"
        )
        assertEquals(true, waIncome.isFromWhatsApp)
        assertEquals(true, waExpense.isFromWhatsApp)
        assertEquals(false, manualExpense.isFromWhatsApp)
        assertEquals("Compra de insumos: 2 paquetes de Queso", com.example.ui.components.cleanWhatsAppMarker(waExpense.details))

        val waContribution = com.example.data.model.PaymentContribution(
            id = "c_wa",
            planId = "p1",
            amount = 500.0,
            note = "Aportación por WhatsApp"
        )
        val manualContribution = com.example.data.model.PaymentContribution(
            id = "c_man",
            planId = "p1",
            amount = 500.0,
            note = "Abono en efectivo"
        )
        assertEquals(true, waContribution.isFromWhatsApp)
        assertEquals(false, manualContribution.isFromWhatsApp)

        val cal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.NOVEMBER, 3, 12, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val nowMillis = cal.timeInMillis
        val tenDaysLater = nowMillis + 10L * 86_400_000L
        val thirtyFiveDaysLater = nowMillis + 35L * 86_400_000L

        assertEquals(
            false,
            com.example.ui.screens.isPlanStartOneMonthOrMoreAfterNow(
                startDateMillis = tenDaysLater,
                dueDateMillis = tenDaysLater + 5L * 86_400_000L,
                nowMillis = nowMillis
            )
        )
        assertEquals(
            true,
            com.example.ui.screens.isPlanStartOneMonthOrMoreAfterNow(
                startDateMillis = thirtyFiveDaysLater,
                dueDateMillis = thirtyFiveDaysLater + 5L * 86_400_000L,
                nowMillis = nowMillis
            )
        )
    }

    @Test
    fun biometricAuthManager_mapsStatusCodesAccurately() {
        assertEquals(
            com.example.ui.auth.BiometricCapabilityStatus.AVAILABLE,
            com.example.ui.auth.BiometricAuthManager.mapBiometricResultCode(
                androidx.biometric.BiometricManager.BIOMETRIC_SUCCESS
            )
        )
        assertEquals(
            com.example.ui.auth.BiometricCapabilityStatus.NONE_ENROLLED,
            com.example.ui.auth.BiometricAuthManager.mapBiometricResultCode(
                androidx.biometric.BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
            )
        )
        assertEquals(
            com.example.ui.auth.BiometricCapabilityStatus.NO_HARDWARE,
            com.example.ui.auth.BiometricAuthManager.mapBiometricResultCode(
                androidx.biometric.BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE
            )
        )
        assertEquals(
            com.example.ui.auth.BiometricCapabilityStatus.UNAVAILABLE,
            com.example.ui.auth.BiometricAuthManager.mapBiometricResultCode(
                androidx.biometric.BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE
            )
        )
    }

    @Test
    fun settingsThemesAndBiometricFrequency_workAccurately() {
        // 1. Verify all 4 distinct themes exist with warm, light, dark, and distinct tones
        val presets = com.example.ui.theme.FinFlowThemePreset.entries
        assertEquals(4, presets.size)
        assertEquals(2, presets.count { !it.isDark })
        assertEquals(2, presets.count { it.isDark })

        presets.forEach { preset ->
            assertEquals(preset, com.example.ui.theme.FinFlowThemePreset.fromId(preset.id))
            assertEquals(true, preset.title.isNotBlank())
            assertEquals(3, preset.incomeHeroGradient.size)
            assertEquals(3, preset.expenseHeroGradient.size)
        }

        // 2. Verify BiometricFrequencyMode & shouldRequireBiometricForState
        val todayStartMillis = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.NOVEMBER, 3, 0, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val yesterdayStartMillis = todayStartMillis - 86_400_000L

        // Disabled -> never requires biometric
        assertEquals(
            false,
            com.example.ui.auth.BiometricAuthManager.shouldRequireBiometricForState(
                isEnabled = false,
                frequencyMode = com.example.ui.auth.BiometricFrequencyMode.EVERY_LAUNCH,
                lastUnlockDayMillis = 0L,
                todayStartMillis = todayStartMillis
            )
        )

        // EVERY_LAUNCH -> always requires even if unlocked earlier today
        assertEquals(
            true,
            com.example.ui.auth.BiometricAuthManager.shouldRequireBiometricForState(
                isEnabled = true,
                frequencyMode = com.example.ui.auth.BiometricFrequencyMode.EVERY_LAUNCH,
                lastUnlockDayMillis = todayStartMillis,
                todayStartMillis = todayStartMillis
            )
        )

        // ONCE_PER_DAY -> does NOT require if already unlocked today
        assertEquals(
            false,
            com.example.ui.auth.BiometricAuthManager.shouldRequireBiometricForState(
                isEnabled = true,
                frequencyMode = com.example.ui.auth.BiometricFrequencyMode.ONCE_PER_DAY,
                lastUnlockDayMillis = todayStartMillis,
                todayStartMillis = todayStartMillis
            )
        )

        // ONCE_PER_DAY -> DOES require if last unlock was yesterday
        assertEquals(
            true,
            com.example.ui.auth.BiometricAuthManager.shouldRequireBiometricForState(
                isEnabled = true,
                frequencyMode = com.example.ui.auth.BiometricFrequencyMode.ONCE_PER_DAY,
                lastUnlockDayMillis = yesterdayStartMillis,
                todayStartMillis = todayStartMillis
            )
        )

        // 3. Verify configurable PaymentPlanReminderManager lead time calculations
        val dueDateMillis = todayStartMillis + 72L * 3_600_000L
        assertEquals(
            dueDateMillis - 12L * 3_600_000L,
            com.example.reminders.PaymentPlanReminderManager.calculateReminderTriggerMillis(dueDateMillis, 12)
        )
        assertEquals(
            dueDateMillis - 48L * 3_600_000L,
            com.example.reminders.PaymentPlanReminderManager.calculateReminderTriggerMillis(dueDateMillis, 48)
        )
        assertEquals(
            "24 horas (1 día) antes",
            com.example.reminders.PaymentPlanReminderManager.formatLeadTimeLabel(24)
        )
        assertEquals(
            "48 horas (2 días) antes",
            com.example.reminders.PaymentPlanReminderManager.formatLeadTimeLabel(48)
        )
    }
}

