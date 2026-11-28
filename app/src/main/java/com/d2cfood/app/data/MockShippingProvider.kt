package com.d2cfood.app.data

import com.d2cfood.app.domain.DriverInfo
import com.d2cfood.app.domain.GeoPoint
import com.d2cfood.app.domain.Order
import com.d2cfood.app.domain.ShippingLifecycle
import com.d2cfood.app.domain.ShippingStatus
import kotlinx.coroutines.delay

class DefaultMapRepository : MapRepository {
    override fun interpolateDriverPosition(store: GeoPoint, customer: GeoPoint, progress: Float): GeoPoint {
        val t = progress.coerceIn(0f, 1f).toDouble()
        return GeoPoint(
            lat = store.lat + (customer.lat - store.lat) * t,
            lng = store.lng + (customer.lng - store.lng) * t,
        )
    }
}

class MockShippingProvider(
    private val orderRepository: OrderRepository,
) {
    private val drivers = listOf(
        DriverInfo("Nguyễn Văn An", "0901 234 567", "29E2-686.88"),
        DriverInfo("Trần Minh Tuấn", "0912 345 678", "29B1-456.79"),
        DriverInfo("Lê Hoàng Nam", "0988 776 554", "29D1-999.12"),
    )

    suspend fun callShipperAndSimulate(orderId: String, autoAdvance: Boolean = true): Result<Unit> {
        val req = orderRepository.requestShipper(orderId)
        if (req.isFailure) return req

        if (!autoAdvance) return Result.success(Unit)

        delay(1200L)
        val driver = drivers.random()
        orderRepository.assignDriver(orderId, driver).onFailure { return Result.failure(it) }

        val steps = listOf(
            ShippingStatus.ARRIVED_AT_STORE,
            ShippingStatus.PICKED_UP,
            ShippingStatus.DELIVERING,
            ShippingStatus.DELIVERED,
        )
        for (step in steps) {
            delay(2500L)
            orderRepository.updateShippingProgress(orderId, step).onFailure { return Result.failure(it) }
        }
        return Result.success(Unit)
    }

    suspend fun advanceOneStep(order: Order): Result<Unit> {
        val next = ShippingLifecycle.nextStatus(order.shippingStatus) ?: return Result.success(Unit)
        return when (next) {
            ShippingStatus.SEARCHING_DRIVER -> orderRepository.requestShipper(order.id)
            ShippingStatus.DRIVER_ASSIGNED -> orderRepository.assignDriver(order.id, drivers.random())
            else -> orderRepository.updateShippingProgress(order.id, next)
        }
    }
}
