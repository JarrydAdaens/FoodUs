package com.maksimowiczm.foodyou.mcp

import android.app.*
import android.content.Intent
import android.os.IBinder
import kotlinx.coroutines.*

internal const val MCP_CHANNEL = "foodus_mcp"
private const val NOTIFICATION_ID = 41042
private const val STOP = "mcp.stop"

class McpService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val manager by lazy { requireNotNull(getSystemService(NotificationManager::class.java)) }
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP) {
            mcpController.stop()
            if (!mcpController.background || mcpController.state.value.status != "Stopping") stopSelf()
            return START_NOT_STICKY
        }
        try {
            manager.createNotificationChannel(
                NotificationChannel(MCP_CHANNEL, "MCP Server", NotificationManager.IMPORTANCE_LOW)
            )
            startForeground(NOTIFICATION_ID, notification(mcpController.state.value))
            mcpController.attached(this)
            scope.launch {
                mcpController.state.collect { state ->
                    if (state.enabled) {
                        try {
                            manager.notify(NOTIFICATION_ID, notification(state))
                        } catch (_: SecurityException) {
                            // The user can still stop from settings when notifications are denied.
                        }
                    }
                }
            }
        } catch (_: Exception) {
            mcpController.stop("Android could not start the foreground service.")
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun notification(state: McpState): Notification {
        val open = Intent(this, McpActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val stop = Intent(this, McpService::class.java).setAction(STOP)
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        return Notification.Builder(this, MCP_CHANNEL)
            .setSmallIcon(android.R.drawable.stat_notify_sync)
            .setContentTitle(if (state.endpoint != null) "FoodUs MCP server running" else "FoodUs MCP server")
            .setContentText(state.endpoint ?: state.status)
            .setContentIntent(PendingIntent.getActivity(this, 0, open, flags))
            .addAction(Notification.Action.Builder(null, "Stop MCP Server",
                PendingIntent.getService(this, 1, stop, flags)).build())
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .build()
    }

    override fun onDestroy() {
        scope.cancel()
        mcpController.detached(this)
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
