package com.d2cfood.app.domain

import org.junit.Assert.*
import org.junit.Test

class VoucherAndCartTest {

    private fun sampleVoucher(
        type: VoucherType = VoucherType.PERCENT,
        value: Long = 10,
        minOrderAmount: Long = 50000,
        validFrom: Long = 0,
        validTo: Long = 0,
        maxUses: Int = 10,
        usedCount: Int = 0,
        active: Boolean = true,
    ) = Voucher(
        id = "v1",
        storeId = "s1",
        code = "TEST",
        type = type,
        value = value,
        minOrderAmount = minOrderAmount,
        validFrom = validFrom,
        validTo = validTo,
        maxUses = maxUses,
        usedCount = usedCount,
        active = active,
    )

    @Test
    fun percentVoucherCalculatesDiscountCorrectly() {
        val result = VoucherValidator.validate(sampleVoucher(VoucherType.PERCENT, 10), subtotal = 100000)
        assertTrue(result is VoucherValidationResult.Valid)
        assertEquals(10000L, (result as VoucherValidationResult.Valid).discountAmount)
    }

    @Test
    fun fixedVoucherClampsToSubtotalAndNeverReducesShipping() {
        val result = VoucherValidator.validate(sampleVoucher(VoucherType.FIXED, 200000, minOrderAmount = 0), subtotal = 80000)
        assertTrue(result is VoucherValidationResult.Valid)
        val discount = (result as VoucherValidationResult.Valid).discountAmount
        assertEquals(80000L, discount)
        val quote = PricingCalculator.calculate(subtotal = 80000, discount = discount, shipping = 15000)
        assertEquals(15000L, quote.total)
    }

    @Test
    fun rejectsWhenBelowMinOrderAmount() {
        val result = VoucherValidator.validate(sampleVoucher(minOrderAmount = 100000), subtotal = 90000)
        assertTrue(result is VoucherValidationResult.Invalid)
    }

    @Test
    fun rejectsWhenOutOfUsesOrExpiredOrInactive() {
        assertTrue(VoucherValidator.validate(sampleVoucher(maxUses = 5, usedCount = 5), 100000) is VoucherValidationResult.Invalid)
        assertTrue(VoucherValidator.validate(sampleVoucher(validTo = 1000), 100000, nowMillis = 2000) is VoucherValidationResult.Invalid)
        assertTrue(VoucherValidator.validate(sampleVoucher(validFrom = 5000), 100000, nowMillis = 2000) is VoucherValidationResult.Invalid)
        assertTrue(VoucherValidator.validate(sampleVoucher(active = false), 100000) is VoucherValidationResult.Invalid)
    }

    @Test
    fun cartLineSignatureSeparatesDifferentNotesAndOptions() {
        val noOnion = CartItem("1", "u1", "s1", "bun", "Bún", 45000, 1, listOf(Option("Tô thường", 0)), "không hành", 45000)
        val extraOnion = CartItem("2", "u1", "s1", "bun", "Bún", 45000, 1, listOf(Option("Tô thường", 0)), "nhiều hành", 45000)
        val largeBowl = CartItem("3", "u1", "s1", "bun", "Bún", 45000, 1, listOf(Option("Tô lớn", 10000)), "không hành", 55000)

        assertNotEquals(noOnion.lineSignature(), extraOnion.lineSignature())
        assertNotEquals(noOnion.lineSignature(), largeBowl.lineSignature())
    }
}
