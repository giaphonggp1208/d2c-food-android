package com.d2cfood.app.domain

import com.d2cfood.app.data.DefaultMapRepository
import com.d2cfood.app.data.MockShippingProvider
import com.d2cfood.app.data.demo.DemoOrderRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ShippingAndOrderTest {

    @Test
    fun haversineSamePointIsZero() {
        val p = GeoPoint(21.0285, 105.8542)
        assertEquals(0.0, HaversineCalculator.distanceKm(p, p), 0.01)
    }

    @Test
    fun haversineCalculatesKnownDistanceInHanoi() {
        val hoanKiem = GeoPoint(21.0285, 105.8542)
        val cauGiay = GeoPoint(21.0368, 105.7824)
        val km = HaversineCalculator.distanceKm(hoanKiem, cauGiay)
        assertTrue("Expected ~7.5km, got $km", km in 6.5..8.5)
    }

    @Test
    fun shippingQuoteUsesManualKmWhenProvided() {
        val store = Store("s1", "s1", "Quán", "Hà Nội", fallbackPerKmFee = 5000)
        val quote = ShippingQuoteService.estimateQuote(
            store = store,
            customerLocation = GeoPoint(21.0285, 105.8542),
            manualDistanceKm = 3.2,
            provider = "Lalamove (Mock)",
        )
        assertEquals("Lalamove (Mock)", quote.provider)
        assertEquals(3.2, quote.distanceKm, 0.01)
        assertEquals(30000L, quote.fee)
    }

    @Test
    fun mapRepositoryInterpolatesDriverPosition() {
        val map = DefaultMapRepository()
        val a = GeoPoint(21.0, 105.0)
        val b = GeoPoint(22.0, 106.0)
        val mid = map.interpolateDriverPosition(a, b, 0.5f)
        assertEquals(21.5, mid.lat, 0.001)
        assertEquals(105.5, mid.lng, 0.001)
    }

    @Test
    fun fullOrderAndShippingLifecycleCompletesOrder() = runBlocking {
        val repo = DemoOrderRepository()
        val shipper = MockShippingProvider(repo)
        val placed = repo.placeOrder(
            Order(id = "ord-1", userId = "u1", storeId = "s1", total = 100000),
            emptyList(),
        ).getOrThrow()

        repo.acceptOrder(placed.id)
        repo.markOrderReady(placed.id)
        shipper.callShipperAndSimulate(placed.id, autoAdvance = false)
        repo.assignDriver(placed.id, DriverInfo("An", "0901", "29A"))
        repo.updateShippingProgress(placed.id, ShippingStatus.ARRIVED_AT_STORE)
        repo.updateShippingProgress(placed.id, ShippingStatus.PICKED_UP)
        repo.updateShippingProgress(placed.id, ShippingStatus.DELIVERING)
        repo.updateShippingProgress(placed.id, ShippingStatus.DELIVERED)

        val finalOrder = repo.ordersForCustomer("u1").first().first()
        assertEquals(OrderStatus.COMPLETED, finalOrder.orderStatus)
        assertEquals(ShippingStatus.DELIVERED, finalOrder.shippingStatus)
        assertEquals("An", finalOrder.driver?.name)
    }

    @Test
    fun prepaidOrderRefundsWhenRejected() = runBlocking {
        val repo = DemoOrderRepository()
        val placed = repo.placeOrder(
            Order(id = "ord-2", userId = "u1", storeId = "s1", paymentMethod = PaymentMethod.PREPAID_MOCK, total = 80000),
            emptyList(),
        ).getOrThrow()
        assertEquals(PaymentStatus.PAID, placed.paymentStatus)

        repo.rejectOrder(placed.id, "Hết chả cá")
        val updated = repo.ordersForCustomer("u1").first().first()
        assertEquals(OrderStatus.REJECTED, updated.orderStatus)
        assertEquals(PaymentStatus.REFUNDED, updated.paymentStatus)
    }
}
