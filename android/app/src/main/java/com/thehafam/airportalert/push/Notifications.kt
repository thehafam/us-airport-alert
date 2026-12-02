package com.thehafam.airportalert.push

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.thehafam.airportalert.MainActivity
import com.thehafam.airportalert.R

object Notifications {
    /** 서버 notifier.ts의 android.notification.channelId와 동일해야 함 */
    const val CHANNEL_ID = "airport_alerts"
    const val EXTRA_CODE = "airport_code"

    fun createChannel(ctx: Context) {
        val ch = NotificationChannel(CHANNEL_ID, "Airport alerts", NotificationManager.IMPORTANCE_HIGH)
            .apply { description = "Delays, ground stops and closures at your airports" }
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    fun canPost(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** 포그라운드 수신용. tag=공항코드 → 같은 공항 알림은 덮어쓰기(서버 tag와 동일 규칙) */
    @SuppressLint("MissingPermission")
    fun show(ctx: Context, code: String, title: String, body: String) {
        if (!canPost(ctx)) return
        val intent = Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(EXTRA_CODE, code)
        val pi = PendingIntent.getActivity(
            ctx, code.hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_plane)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        NotificationManagerCompat.from(ctx).notify(code, 1, n)
    }
}
