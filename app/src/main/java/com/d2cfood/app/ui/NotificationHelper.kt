package com.d2cfood.app.ui

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

class NotificationHelper(private val context: Context) {

    companion object {
        private const val CHANNEL_CUSTOMER = "d2c_customer_updates"
        private const val CHANNEL_STORE = "d2c_store_alerts"
    }

    private val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        val customerChannel = NotificationChannel(
            CHANNEL_CUSTOMER,
            "Cập nhật đơn hàng",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Thông báo tiến độ quán & tài xế"
            enableVibration(true)
        }
        val storeChannel = NotificationChannel(
            CHANNEL_STORE,
            "Đơn mới tại quán",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Chuông báo khi có đơn hàng mới"
            enableVibration(true)
        }
        manager.createNotificationChannel(customerChannel)
        manager.createNotificationChannel(storeChannel)
    }

    fun notifyCustomer(title: String, message: String, id: Int = System.currentTimeMillis().toInt()) {
        post(CHANNEL_CUSTOMER, title, message, id)
    }

    fun notifyStore(title: String, message: String, id: Int = System.currentTimeMillis().toInt()) {
        post(CHANNEL_STORE, title, message, id)
    }

    private fun post(channelId: String, title: String, message: String, id: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val notification = android.app.Notification.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .build()
        manager.notify(id, notification)
    }
}
