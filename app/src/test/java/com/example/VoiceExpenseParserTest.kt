package com.example

import com.example.data.model.InvestmentProduct
import com.example.data.model.PaymentStatus
import com.example.ui.components.VoiceExpenseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceExpenseParserTest {

    private val sampleProducts = listOf(
        InvestmentProduct(id = "p1", name = "Prensado", unit = "kg", pricePerUnit = 210.0, category = "Inversión"),
        InvestmentProduct(id = "p2", name = "Leche", unit = "litro", pricePerUnit = 24.0, category = "Inversión"),
        InvestmentProduct(id = "p3", name = "Manteca", unit = "kg", pricePerUnit = 65.0, category = "Inversión"),
        InvestmentProduct(id = "p4", name = "Queso", unit = "kg", pricePerUnit = 140.0, category = "Inversión")
    )

    @Test
    fun parsesExactUserMultiExpensePhraseWithoutCommas() {
        val result = VoiceExpenseParser.parseMultiple(
            rawTranscript = "300 de prensado 4.5 de leche y 2 kg de manteca",
            investmentProducts = sampleProducts
        )

        assertEquals(3, result.size)

        // 1) 300 de prensado -> monetary ($300), 300/210 = 1.43 kg, Pending
        assertEquals("Prensado", result[0].matchedProduct?.name)
        assertEquals(300.0, result[0].amount, 0.01)
        assertEquals(1.43, result[0].quantity, 0.01)
        assertEquals(PaymentStatus.PENDING, result[0].paymentStatus)

        // 2) 4.5 de leche -> quantity (4.5 litros × $24 = $108), Pending
        assertEquals("Leche", result[1].matchedProduct?.name)
        assertEquals(4.5, result[1].quantity, 0.01)
        assertEquals(108.0, result[1].amount, 0.01)
        assertEquals(PaymentStatus.PENDING, result[1].paymentStatus)

        // 3) 2 kg de manteca -> quantity (2 kg × $65 = $130), Pending
        assertEquals("Manteca", result[2].matchedProduct?.name)
        assertEquals(2.0, result[2].quantity, 0.01)
        assertEquals(130.0, result[2].amount, 0.01)
        assertEquals(PaymentStatus.PENDING, result[2].paymentStatus)
    }

    @Test
    fun stripsHeyGoogleWrapperAndParsesMultipleItems() {
        val result = VoiceExpenseParser.parseMultiple(
            rawTranscript = "pon 300 de prensado, 4.5 de leche y 2 kg de manteca en FinFlow",
            investmentProducts = sampleProducts
        )

        assertEquals(3, result.size)
        assertEquals(300.0, result[0].amount, 0.01)
        assertEquals(108.0, result[1].amount, 0.01)
        assertEquals(130.0, result[2].amount, 0.01)
    }

    @Test
    fun preservesCompoundHalfQuantitiesWhenSplittingMultipleItems() {
        val result = VoiceExpenseParser.parseMultiple(
            rawTranscript = "2 kilos y medio de queso y 4 de leche",
            investmentProducts = sampleProducts
        )

        assertEquals(2, result.size)
        assertEquals("Queso", result[0].matchedProduct?.name)
        assertEquals(2.5, result[0].quantity, 0.01)
        assertEquals(350.0, result[0].amount, 0.01)

        assertEquals("Leche", result[1].matchedProduct?.name)
        assertEquals(4.0, result[1].quantity, 0.01)
        assertEquals(96.0, result[1].amount, 0.01)
    }

    @Test
    fun splitsProductFirstContinuousDictation() {
        val result = VoiceExpenseParser.parseMultiple(
            rawTranscript = "prensado 300 leche 4.5 manteca 2 kg",
            investmentProducts = sampleProducts
        )

        assertEquals(3, result.size)
        assertEquals("Prensado", result[0].matchedProduct?.name)
        assertEquals(300.0, result[0].amount, 0.01)
        assertEquals("Leche", result[1].matchedProduct?.name)
        assertEquals(4.5, result[1].quantity, 0.01)
        assertEquals("Manteca", result[2].matchedProduct?.name)
        assertEquals(2.0, result[2].quantity, 0.01)
    }

    @Test
    fun keepsSingleItemWithPricePrepositionIntact() {
        val result = VoiceExpenseParser.parseMultiple(
            rawTranscript = "una coca de 25",
            investmentProducts = sampleProducts
        )

        assertEquals(1, result.size)
        assertTrue(result[0].amount > 0.0)
    }
}
