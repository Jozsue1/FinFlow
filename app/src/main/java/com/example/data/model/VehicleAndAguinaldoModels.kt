package com.example.data.model

import androidx.annotation.Keep
import androidx.compose.runtime.Immutable
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import java.text.Normalizer
import java.util.Calendar
import kotlin.math.round

private fun normalizeVehicleLookupText(raw: String): String {
    if (raw.isBlank()) return ""
    val decomposed = Normalizer.normalize(raw.lowercase().trim(), Normalizer.Form.NFD)
    return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        .replace(Regex("[^a-z0-9\\s]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}

@Keep
@Immutable
@IgnoreExtraProperties
data class VehicleRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val make: String = "",
    val model: String = "",
    val year: Int = 2025,
    val financingName: String = "",
    val linkedPlanKeyword: String = "",
    val linkedPlanGroupId: String = "",
    val imageUrl: String = "",
    @get:PropertyName("isPrimary")
    @PropertyName("isPrimary")
    val isPrimary: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val displayTitle: String
        get() = listOf(make.trim(), model.trim(), year.toString())
            .filter { it.isNotBlank() }
            .joinToString(" ")

    val shortTitle: String
        get() = listOf(model.trim().ifBlank { make.trim() }, year.toString())
            .filter { it.isNotBlank() }
            .joinToString(" ")

    fun normalized(): VehicleRecord {
        val cleanMake = make.trim().ifBlank { "Auto" }.take(60)
        val cleanModel = model.trim().ifBlank { "Modelo" }.take(80)
        val cleanYear = year.coerceIn(1950, 2050)
        val cleanFinancing = financingName.trim().take(80)
        val cleanKeyword = linkedPlanKeyword.trim().take(80)
        val cleanGroupId = linkedPlanGroupId.trim().take(128)
        val cleanImage = imageUrl.trim().take(800)
        return copy(
            make = cleanMake,
            model = cleanModel,
            year = cleanYear,
            financingName = cleanFinancing,
            linkedPlanKeyword = cleanKeyword,
            linkedPlanGroupId = cleanGroupId,
            imageUrl = cleanImage
        )
    }

    fun toCreateMap(authenticatedUserId: String): Map<String, Any> {
        val norm = normalized()
        return mapOf(
            "userId" to authenticatedUserId,
            "make" to norm.make,
            "model" to norm.model,
            "year" to norm.year,
            "financingName" to norm.financingName,
            "linkedPlanKeyword" to norm.linkedPlanKeyword,
            "linkedPlanGroupId" to norm.linkedPlanGroupId,
            "imageUrl" to norm.imageUrl,
            "isPrimary" to norm.isPrimary,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun toUpdateMap(): Map<String, Any> {
        val norm = normalized()
        return mapOf(
            "make" to norm.make,
            "model" to norm.model,
            "year" to norm.year,
            "financingName" to norm.financingName,
            "linkedPlanKeyword" to norm.linkedPlanKeyword,
            "linkedPlanGroupId" to norm.linkedPlanGroupId,
            "imageUrl" to norm.imageUrl,
            "isPrimary" to norm.isPrimary,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    companion object {
        const val DEFAULT_AVEO_ID = "veh_aveo_sedan_2025"

        private val FUEL_KEYWORDS = listOf(
            "gasolina",
            "gasolinera",
            "combustible",
            "fuel",
            "magna",
            "premium",
            "diesel",
            "pemex",
            "nafta",
            "carga de gas"
        )

        fun defaultAveo2025(userId: String): VehicleRecord = VehicleRecord(
            id = DEFAULT_AVEO_ID,
            userId = userId,
            make = "Chevrolet",
            model = "Aveo Sedán",
            year = 2025,
            financingName = "SUAUTO",
            linkedPlanKeyword = "suauto",
            linkedPlanGroupId = "",
            imageUrl = "",
            isPrimary = true
        )

        fun isFuelExpense(
            category: String,
            reason: String,
            productName: String = "",
            details: String = ""
        ): Boolean {
            val combined = normalizeVehicleLookupText("$category $reason $productName $details")
            if (combined.isBlank()) return false
            if (FUEL_KEYWORDS.any { combined.contains(it) }) return true
            // Match standalone word "gas" only if not "gas lp" / "tanque de gas" / "cilindro"
            val hasStandaloneGas = Regex("\\bgas\\b").containsMatchIn(combined)
            val isCookingGas = combined.contains("lp") ||
                combined.contains("cilindro") ||
                combined.contains("estufa") ||
                combined.contains("cocina") ||
                combined.contains("tortill")
            return hasStandaloneGas && !isCookingGas && (
                combined.contains("auto") ||
                    combined.contains("carro") ||
                    combined.contains("coche") ||
                    combined.contains("transporte") ||
                    combined.contains("aveo")
                )
        }

        fun isFuelTransaction(tx: LedgerTransaction): Boolean {
            if (!tx.type.equals(TransactionType.EXPENSE.name, ignoreCase = true)) return false
            if (tx.vehicleId.isNotBlank()) return true
            return isFuelExpense(
                category = tx.category,
                reason = tx.reason,
                productName = tx.productName,
                details = tx.details
            )
        }

        fun matchesPaymentPlan(vehicle: VehicleRecord, plan: PaymentPlan): Boolean {
            if (vehicle.linkedPlanGroupId.isNotBlank()) {
                if (plan.groupId == vehicle.linkedPlanGroupId || plan.id == vehicle.linkedPlanGroupId) {
                    return true
                }
            }
            val planText = normalizeVehicleLookupText("${plan.name} ${plan.displayLabel}")
            if (planText.isBlank()) return false

            val explicitKeyword = normalizeVehicleLookupText(vehicle.linkedPlanKeyword)
            if (explicitKeyword.length >= 3 && planText.contains(explicitKeyword)) {
                return true
            }

            val lenderKeyword = normalizeVehicleLookupText(vehicle.financingName)
            if (lenderKeyword.length >= 3 && planText.contains(lenderKeyword)) {
                return true
            }

            // Fallback match on distinctive model tokens (e.g. "aveo", "versa", "civic")
            val ignoredTokens = setOf("sedan", "hatchback", "coupe", "auto", "carro", "coche", "plus", "sport", "turbo")
            val modelTokens = normalizeVehicleLookupText(vehicle.model)
                .split(" ")
                .filter { it.length >= 4 && it !in ignoredTokens }
            return modelTokens.any { token -> planText.contains(token) }
        }

        fun matchesFuelTransaction(
            vehicle: VehicleRecord,
            tx: LedgerTransaction,
            totalVehicleCount: Int
        ): Boolean {
            if (!isFuelTransaction(tx)) return false
            if (tx.vehicleId.isNotBlank()) {
                return tx.vehicleId == vehicle.id
            }
            // When only 1 vehicle exists, attribute all fuel loads (including legacy ones) to it
            if (totalVehicleCount <= 1) return true
            // When multiple vehicles exist, fall back to vehicleName or primary vehicle only if explicitly named
            val normTxText = normalizeVehicleLookupText("${tx.vehicleName} ${tx.reason} ${tx.details}")
            val normModel = normalizeVehicleLookupText(vehicle.model)
            if (normModel.length >= 3 && normTxText.contains(normModel)) return true
            return vehicle.isPrimary && tx.vehicleName.isBlank()
        }
    }
}

@Keep
@Immutable
@IgnoreExtraProperties
data class AguinaldoContribution(
    @DocumentId val id: String = "",
    val userId: String = "",
    val employeeId: String = "",
    val employeeName: String = "",
    val year: Int = defaultTargetYear(),
    val weekOfYear: Int = 1,
    val weeklySalarySnapshot: Double = 0.0,
    val percentageApplied: Double = DEFAULT_WEEKLY_PERCENTAGE,
    val amount: Double = 0.0,
    val dateMillis: Long = 0L,
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun normalized(): AguinaldoContribution {
        val cleanEmpId = employeeId.trim().ifBlank { "emp" }.take(128)
        val cleanEmpName = employeeName.trim().ifBlank { "Empleado" }.take(120)
        val cleanYear = year.coerceIn(2020, 2100)
        val cleanWeek = weekOfYear.coerceIn(1, 54)
        val cleanSalary = round(weeklySalarySnapshot.coerceAtLeast(0.0) * 100.0) / 100.0
        val cleanPct = round(percentageApplied.coerceIn(0.5, 100.0) * 100.0) / 100.0
        val cleanAmount = round(amount.coerceAtLeast(0.01) * 100.0) / 100.0
        val cleanDate = dateMillis.coerceAtLeast(0L)
        val cleanNote = note.trim().take(200)
        return copy(
            employeeId = cleanEmpId,
            employeeName = cleanEmpName,
            year = cleanYear,
            weekOfYear = cleanWeek,
            weeklySalarySnapshot = cleanSalary,
            percentageApplied = cleanPct,
            amount = cleanAmount,
            dateMillis = cleanDate,
            note = cleanNote
        )
    }

    fun toCreateMap(authenticatedUserId: String): Map<String, Any> {
        val norm = normalized()
        return mapOf(
            "userId" to authenticatedUserId,
            "employeeId" to norm.employeeId,
            "employeeName" to norm.employeeName,
            "year" to norm.year,
            "weekOfYear" to norm.weekOfYear,
            "weeklySalarySnapshot" to norm.weeklySalarySnapshot,
            "percentageApplied" to norm.percentageApplied,
            "amount" to norm.amount,
            "dateMillis" to norm.dateMillis,
            "note" to norm.note,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun toUpdateMap(): Map<String, Any> {
        val norm = normalized()
        return mapOf(
            "employeeId" to norm.employeeId,
            "employeeName" to norm.employeeName,
            "year" to norm.year,
            "weekOfYear" to norm.weekOfYear,
            "weeklySalarySnapshot" to norm.weeklySalarySnapshot,
            "percentageApplied" to norm.percentageApplied,
            "amount" to norm.amount,
            "dateMillis" to norm.dateMillis,
            "note" to norm.note,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    companion object {
        const val DEFAULT_WEEKLY_PERCENTAGE = 10.0
        const val TARGET_WEEKS_PER_YEAR = 52

        fun defaultTargetYear(): Int {
            val currentYear = Calendar.getInstance().get(Calendar.YEAR)
            return if (currentYear <= 2026) 2027 else currentYear
        }

        fun resolveEmployeeWeeklySalary(employee: EmployeeRecord): Double {
            return when {
                employee.paymentFrequency.equals("BIWEEKLY", ignoreCase = true) && employee.baseSalary > 0.0 ->
                    round((employee.baseSalary / 2.0) * 100.0) / 100.0
                employee.baseSalary > 0.0 ->
                    round(employee.baseSalary * 100.0) / 100.0
                employee.dailySalary > 0.0 ->
                    round((employee.dailySalary * 6.0) * 100.0) / 100.0
                else -> 0.0
            }
        }

        fun computeWeeklyContribution(weeklySalary: Double, percentage: Double): Double {
            if (weeklySalary <= 0.0 || percentage <= 0.0) return 0.0
            return round((weeklySalary * (percentage / 100.0)) * 100.0) / 100.0
        }

        fun computeAnnualTarget(weeklySalary: Double, percentage: Double, weeks: Int = TARGET_WEEKS_PER_YEAR): Double {
            return round((computeWeeklyContribution(weeklySalary, percentage) * weeks) * 100.0) / 100.0
        }
    }
}
