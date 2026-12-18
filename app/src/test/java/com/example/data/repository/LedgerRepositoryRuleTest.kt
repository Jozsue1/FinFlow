package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.CategoryType
import com.example.data.model.LedgerTransaction
import com.example.data.model.PaymentStatus
import com.example.data.model.TransactionType
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.robolectric.annotation.Config
import java.util.UUID

@Config(sdk = [36])
class LedgerRepositoryRuleTest : FirestoreEmulatorTestBase() {

    @Test
    fun addPosIncomeWithExpense_createsBothIncomeAndSyncedExpenseInFirestore() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val repository = LedgerRepository(firestore)

        val posIdResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.addPointOfSale("Central Market", 20.0)
        }
        assertTrue(posIdResult.isSuccess)
        val posId = posIdResult.getOrThrow()

        val txId = "pos_inc_${UUID.randomUUID()}"
        val posIncome = LedgerTransaction(
            id = txId,
            userId = uid,
            type = TransactionType.INCOME.name,
            dateMillis = 1761480000000L,
            year = 2026L,
            weekOfYear = 44L,
            category = "Central Market",
            categoryType = CategoryType.POS.name,
            amount = 850.0, // Net: 1000 - 150
            grossAmount = 1000.0,
            deductedExpenseAmount = 150.0,
            gorditasSold = 50L,
            posId = posId,
            posName = "Central Market",
            posUnitPrice = 20.0,
            linkedExpenseReason = "Gas and bags",
            paymentStatus = PaymentStatus.PAID.name,
            reason = "Gorditas sales at Central Market",
            details = "50 gorditas @ $20.00 - $150.00 expense"
        )

        val createResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.addTransactionWithSync(posIncome)
        }
        assertTrue(createResult.isSuccess)

        val emitted = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeTransactions(uid).first { list ->
                list.any { it.id == txId } && list.any { it.linkedExpenseId == txId }
            }
        }
        val savedIncome = emitted.first { it.id == txId }
        val savedSyncedExpense = emitted.first { it.linkedExpenseId == txId }
        assertEquals(850.0, savedIncome.amount, 0.01)
        assertEquals(150.0, savedSyncedExpense.amount, 0.01)
        assertEquals(TransactionType.EXPENSE.name, savedSyncedExpense.type)
    }

    @Test
    fun updatePosIncome_addingDeductedExpense_createsSyncedExpenseWithoutPermissionError() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val repository = LedgerRepository(firestore)

        val posId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.addPointOfSale("Puesto Sur", 25.0).getOrThrow()
        }

        // 1. Initial POS income with $0 deduction
        val txId = "pos_inc_${UUID.randomUUID()}"
        val initialIncome = LedgerTransaction(
            id = txId,
            userId = uid,
            type = TransactionType.INCOME.name,
            dateMillis = 1761480000000L,
            year = 2026L,
            weekOfYear = 44L,
            category = "Puesto Sur",
            categoryType = CategoryType.POS.name,
            amount = 1000.0,
            grossAmount = 1000.0,
            deductedExpenseAmount = 0.0,
            gorditasSold = 40L,
            posId = posId,
            posName = "Puesto Sur",
            posUnitPrice = 25.0,
            linkedExpenseReason = "",
            linkedExpenseId = "",
            paymentStatus = PaymentStatus.PENDING.name,
            reason = "Venta Puesto Sur",
            details = "40 gorditas @ $25.00"
        )
        val createRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.addTransactionWithSync(initialIncome)
        }
        assertTrue("Initial POS income creation should succeed", createRes.isSuccess)

        // 2. User edits the income card to add a $120 Taxi expense
        val updatedIncome = initialIncome.copy(
            amount = 880.0,
            deductedExpenseAmount = 120.0,
            linkedExpenseReason = "Taxi al punto",
            linkedExpenseId = UUID.randomUUID().toString()
        )
        val updateRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.updateTransaction(updatedIncome)
        }
        assertTrue("Updating POS income with deducted expense must succeed without permission error", updateRes.isSuccess)

        // 3. Verify in Firestore that synced expense was created and income was updated
        val transactions = withTimeout(FLOW_TIMEOUT_MS) {
            repository.observeTransactions(uid).first { list ->
                list.any { it.id == txId && it.deductedExpenseAmount == 120.0 } &&
                list.any { it.type == TransactionType.EXPENSE.name && it.amount == 120.0 }
            }
        }
        val savedIncome = transactions.first { it.id == txId }
        val syncedExpense = transactions.first { it.type == TransactionType.EXPENSE.name && it.amount == 120.0 }

        assertEquals(880.0, savedIncome.amount, 0.01)
        assertEquals(120.0, savedIncome.deductedExpenseAmount, 0.01)
        assertTrue(savedIncome.linkedExpenseId.isNotBlank())
        assertEquals(savedIncome.linkedExpenseId, syncedExpense.id)
        assertEquals(120.0, syncedExpense.amount, 0.01)
        assertEquals("Transporte", syncedExpense.category)
    }

    @Test
    fun investmentExpense_pendingStatus_canBeMarkedAsPaid() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val repository = LedgerRepository(firestore)

        val prodId = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.addInvestmentProduct("Cheese", "kg", 100.0).getOrThrow()
        }

        val invTxId = "inv_exp_${UUID.randomUUID()}"
        val pendingInvestment = LedgerTransaction(
            id = invTxId,
            userId = uid,
            type = TransactionType.EXPENSE.name,
            dateMillis = 1761480000000L,
            year = 2026L,
            weekOfYear = 44L,
            category = "Investment",
            categoryType = CategoryType.INVESTMENT.name,
            amount = 150.0,
            grossAmount = 150.0,
            productId = prodId,
            productName = "Cheese",
            productUnit = "kg",
            productQuantity = 1.5,
            productUnitPrice = 100.0,
            paymentStatus = PaymentStatus.PENDING.name,
            reason = "Cheese (1.5 kg)",
            details = "1.5 kg @ $100.00/kg"
        )

        val addRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.addTransactionWithSync(pendingInvestment)
        }
        assertTrue(addRes.isSuccess)

        val markPaidRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.markInvestmentAsPaid(invTxId)
        }
        assertTrue(markPaidRes.isSuccess)

        val updated = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.getTransactionById(uid, invTxId).getOrThrow()
        }
        assertNotNull(updated)
        assertEquals(PaymentStatus.PAID.name, updated?.paymentStatus)
    }

    @Test
    fun getTransactionById_crossUserAccess_failsWithPermissionDenied() = runBlocking {
        val aliceUid = signInTestUser(ALICE_EMAIL)
        val repository = LedgerRepository(firestore)
        val txId = "alice_tx_${UUID.randomUUID()}"
        withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.addTransactionWithSync(
                LedgerTransaction(
                    id = txId,
                    userId = aliceUid,
                    type = TransactionType.INCOME.name,
                    dateMillis = 1761480000000L,
                    year = 2026L,
                    weekOfYear = 44L,
                    category = "Catering",
                    categoryType = CategoryType.CUSTOM.name,
                    amount = 500.0,
                    grossAmount = 500.0,
                    reason = "Event order",
                    details = "Weekend catering"
                )
            ).getOrThrow()
        }

        signInTestUser(BOB_EMAIL)
        val bobReadResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.getTransactionById(aliceUid, txId)
        }
        assertTrue(bobReadResult.isFailure)
        val ex = bobReadResult.exceptionOrNull()?.unwrapFirestoreException()
        assertNotNull(ex)
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, ex?.code)
    }

    @Test
    fun observeTransactions_unauthenticatedUser_failsWithPermissionDenied() = runBlocking {
        auth.signOut()
        val repository = LedgerRepository(firestore)
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                repository.observeTransactions("unauth_user").first()
            }
            fail("Expected PERMISSION_DENIED exception for unauthenticated user")
        } catch (e: Exception) {
            val firestoreEx = checkNotNull(e.unwrapFirestoreException()) {
                "Expected nested FirebaseFirestoreException, got $e"
            }
            assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreEx.code)
        }
    }

    @Test
    fun paymentPlanAndContribution_lifecycle_succeedsInFirestore() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val repository = LedgerRepository(firestore)

        // Verify "liters" unit works in repository + security rules
        val oilProdRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.addInvestmentProduct("Aceite", "liters", 42.0)
        }
        assertTrue(oilProdRes.isSuccess)

        val planId = "plan_${UUID.randomUUID()}"
        val plan = com.example.data.model.PaymentPlan(
            id = planId,
            userId = uid,
            name = "Renta",
            displayLabel = "Renta [ 1 / 2 ]",
            groupId = "grp_renta",
            startDateMillis = 1761480000000L,
            dueDateMillis = 1762084800000L,
            isRecurring = true,
            frequency = com.example.data.model.PaymentPlanFrequency.WEEKLY.name,
            installmentNumber = 1L,
            totalInstallments = 2L,
            totalAmount = 1200.0,
            paidAmount = 0.0
        )

        val batchRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.createPaymentPlansBatch(listOf(plan))
        }
        assertTrue(batchRes.isSuccess)

        val contribRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.addPaymentContribution(
                plan = plan,
                amount = 1200.0,
                dateMillis = 1761480000000L,
                note = "Aporte completo",
                newTotalPaid = 1200.0
            )
        }
        assertTrue(contribRes.isSuccess)

        val markPaidPlanRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.markPaymentPlanAsPaid(
                plan = plan.copy(paidAmount = 1200.0),
                paidFromAccountId = "acc_cash",
                paidFromAccountName = "Efectivo"
            )
        }
        assertTrue(markPaidPlanRes.isSuccess)
    }

    @Test
    fun spanishProductUnitsAndFinancialAccounts_succeedInFirestore() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val repository = LedgerRepository(firestore)

        // Verify Spanish measurement units ("unidades", "litros", "paquetes") succeed in security rules
        val unitsProdRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.addInvestmentProduct("Servilletas", "unidades", 25.0)
        }
        assertTrue("Expected 'unidades' unit to succeed", unitsProdRes.isSuccess)

        val litersProdRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.addInvestmentProduct("Leche", "litros", 28.0)
        }
        assertTrue("Expected 'litros' unit to succeed", litersProdRes.isSuccess)

        // Verify custom expense status update (PENDING -> PAID) succeeds
        val customExpId = "cust_exp_${UUID.randomUUID()}"
        val customExp = LedgerTransaction(
            id = customExpId,
            userId = uid,
            type = TransactionType.EXPENSE.name,
            dateMillis = 1761480000000L,
            year = 2026L,
            weekOfYear = 44L,
            category = "Servicios",
            categoryType = CategoryType.CUSTOM.name,
            amount = 300.0,
            grossAmount = 300.0,
            paymentStatus = PaymentStatus.PENDING.name,
            reason = "Gas LP",
            details = "Recarga cilindro"
        )
        assertTrue(withTimeout(DEFAULT_TIMEOUT_MS) { repository.addTransactionWithSync(customExp) }.isSuccess)
        assertTrue(withTimeout(DEFAULT_TIMEOUT_MS) { repository.markInvestmentAsPaid(customExpId) }.isSuccess)

        // Verify FinancialAccount and AccountTransfer operations succeed
        val cashAccountId = "acc_cash_${UUID.randomUUID()}"
        val bbvaAccountId = "acc_bbva_${UUID.randomUUID()}"
        val cashAccount = com.example.data.model.FinancialAccount(
            id = cashAccountId,
            userId = uid,
            name = "Efectivo",
            accountType = com.example.data.model.FinancialAccountType.CASH.name,
            initialBalance = 500.0,
            isDefault = true,
            sortOrder = 0L
        )
        val saveAccRes = withTimeout(DEFAULT_TIMEOUT_MS) { repository.saveFinancialAccount(cashAccount) }
        assertTrue("saveFinancialAccount failed with: ${saveAccRes.exceptionOrNull()?.message}", saveAccRes.isSuccess)

        val transferRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repository.addAccountTransfer(
                fromAccountId = cashAccountId,
                fromAccountName = "Efectivo",
                toAccountId = bbvaAccountId,
                toAccountName = "BBVA",
                amount = 200.0,
                dateMillis = 1761480000000L,
                note = "Depósito bancario"
            )
        }
        assertTrue(transferRes.isSuccess)
    }

    @Test
    fun productionPresets_employees_and_payrollRecords_succeedInFirestore() = runBlocking {
        val uid = signInTestUser(ALICE_EMAIL)
        val repository = LedgerRepository(firestore)

        // 1. ProductionPreset
        val presetId = "preset_${UUID.randomUUID()}"
        val preset = com.example.data.model.ProductionPreset(
            id = presetId,
            userId = uid,
            pointOfSale = "COLO",
            presentation = "64",
            distribution = mapOf("Rajas" to 5L, "Prensado" to 16L, "Queso" to 5L)
        )
        val savePresetRes = withTimeout(DEFAULT_TIMEOUT_MS) { repository.saveProductionPreset(preset) }
        assertTrue("saveProductionPreset failed: ${savePresetRes.exceptionOrNull()?.message}", savePresetRes.isSuccess)

        // 2. EmployeeRecord
        val empId = "emp_${UUID.randomUUID()}"
        val emp = com.example.data.model.EmployeeRecord(
            id = empId,
            userId = uid,
            name = "María López",
            role = "Cocinera",
            phone = "8711234567",
            assignedPointOfSale = "COLO",
            baseSalary = 2100.0,
            dailySalary = 350.0,
            paymentFrequency = "WEEKLY",
            isActive = true,
            attendance = mapOf("LUN" to "PRESENT", "MAR" to "PRESENT"),
            bonuses = 150.0,
            deductions = 0.0,
            notes = "Puntual",
            hireDateMillis = 1761480000000L
        )
        val saveEmpRes = withTimeout(DEFAULT_TIMEOUT_MS) { repository.saveEmployee(emp) }
        assertTrue("saveEmployee failed: ${saveEmpRes.exceptionOrNull()?.message}", saveEmpRes.isSuccess)

        // 3. PayrollRecord
        val payrollId = "pay_${UUID.randomUUID()}"
        val payroll = com.example.data.model.PayrollRecord(
            id = payrollId,
            userId = uid,
            employeeId = empId,
            employeeName = "María López",
            employeeRole = "Cocinera",
            periodStartMillis = 1761480000000L,
            periodEndMillis = 1762084800000L,
            daysWorked = 6.0,
            basePay = 2100.0,
            bonuses = 150.0,
            deductions = 0.0,
            netPay = 2250.0,
            paymentStatus = PaymentStatus.PAID.name,
            paidAtMillis = 1762084800000L,
            notes = "Pago semanal completo"
        )
        val savePayRes = withTimeout(DEFAULT_TIMEOUT_MS) { repository.savePayrollRecord(payroll) }
        assertTrue("savePayrollRecord failed: ${savePayRes.exceptionOrNull()?.message}", savePayRes.isSuccess)
    }

    private companion object {
        const val ALICE_EMAIL = "alice@test.com"
        const val BOB_EMAIL = "bob@test.com"
        const val DEFAULT_TIMEOUT_MS = 5000L
        const val FLOW_TIMEOUT_MS = 3000L
    }
}

