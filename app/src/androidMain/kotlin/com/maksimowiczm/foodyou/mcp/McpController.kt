package com.maksimowiczm.foodyou.mcp

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.*
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import com.maksimowiczm.foodyou.app.infrastructure.android.FoodYouApplication
import java.net.Inet4Address
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val CLOSE_ERROR = "Could not confirm listener shutdown. Restart FoodUs before reconnecting."

internal val Context.mcpController get() = (applicationContext as FoodYouApplication).mcp

internal data class McpState(
    val status: String = "Off",
    val endpoint: String? = null,
    val enabled: Boolean = false,
    val error: String? = null,
)

/** All state transitions run on main. Listener shutdown and startup are serialized off main. */
internal class McpController(private val app: Application) : Application.ActivityLifecycleCallbacks {
    private val prefs = app.getSharedPreferences("mcp", Context.MODE_PRIVATE)
    val port get() = prefs.getInt("port", 8080)
    val background get() = prefs.getBoolean("background", true)
    private val mutable = MutableStateFlow(McpState(error =
        if (prefs.getBoolean("restoreFailed", false)) "Restore failed. Check the original data before trying again." else null
    ))
    val state = mutable.asStateFlow()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val transition = Mutex()
    private var generation = 0L
    private var boundNetwork: Network? = null
    private var health: Job? = null
    private var listener: McpListener? = null
    private var tools: McpTools? = null
    private val exportDir = java.io.File(app.noBackupFilesDir, "mcp-exports")
    val restore by lazy {
        val koin = org.koin.core.context.GlobalContext.get()
        McpRestore(app, McpArchive(koin.get()), koin.get())
    }
    private val cleanup = scope.launch(Dispatchers.IO) {
        exportDir.listFiles()?.forEach { it.delete() }
        restore.clear()
    }
    val exports by lazy {
        val koin = org.koin.core.context.GlobalContext.get()
        McpExports(exportDir, koin.get(), McpArchive(koin.get()), { state.value.endpoint })
    }
    private var expiry: Job? = null
    private var shutdownFailed = false
    private var service: McpService? = null
    private var visible = 0
    private var observing = false
    private val network by lazy { requireNotNull(app.getSystemService(ConnectivityManager::class.java)) }
    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = refresh()
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = refresh()
        override fun onLinkPropertiesChanged(network: Network, properties: LinkProperties) = refresh()
        override fun onLost(network: Network) {
            if (network == boundNetwork) refresh(lost = network) else refresh()
        }
    }

    fun configure(port: Int, background: Boolean) {
        require(!state.value.enabled && port in 1024..65535)
        prefs.edit().putInt("port", port).putBoolean("background", background).apply()
    }

    var externalAllowed = false
        private set

    fun start(allowExternal: Boolean = false) {
        if (visible == 0 || state.value.enabled || state.value.status in setOf("Stopping", "Shutdown incomplete", "Restoring")) return
        externalAllowed = allowExternal
        mutable.value = McpState("Starting", enabled = true)
        try {
            network.registerDefaultNetworkCallback(callback, Handler(Looper.getMainLooper()))
            observing = true
            if (background) app.startForegroundService(Intent(app, McpService::class.java))
            else refresh()
        } catch (_: Exception) {
            stop("Unable to start. Check network and foreground service permissions.")
        }
    }

    fun attached(owner: McpService) {
        if (!state.value.enabled || !background) {
            owner.stopSelf()
            return
        }
        service = owner
        refresh()
    }

    fun detached(owner: McpService) {
        if (owner == service) {
            service = null
            stop("Background service ended.")
        }
    }

    private fun address(active: Network): String? {
        val caps = network.getNetworkCapabilities(active) ?: return null
        if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return null
        if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
            !caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return null
        return network.getLinkProperties(active)?.linkAddresses
            ?.map { it.address }?.filterIsInstance<Inet4Address>()
            ?.firstOrNull { it.isSiteLocalAddress }?.hostAddress
    }

    private fun refresh(lost: Network? = null, force: Boolean = false) {
        if (!state.value.enabled || (background && service == null)) return
        val paused = !background && visible == 0
        val active: Network?
        val host = try {
            active = if (paused) null else network.activeNetwork?.takeUnless { it == lost }
            active?.let(::address)
        } catch (_: SecurityException) {
            return stop("Network access denied.")
        }
        val url = host?.let { "http://$it:$port/mcp" }
        if (!force && url != null && state.value.endpoint == url && active == boundNetwork) return
        health?.cancel()
        boundNetwork = active
        val ticket = ++generation
        listener?.revoke()
        val status = when {
            paused -> "Paused"
            host == null -> "Waiting for network"
            else -> "Starting"
        }
        mutable.value = McpState(status, enabled = true)
        scope.launch {
            transition.withLock {
                if (ticket != generation) return@withLock
                if (!closeListener()) {
                    stop(CLOSE_ERROR)
                    return@withLock
                }
                if (ticket != generation || host == null) return@withLock
                try {
                    cleanup.join()
                    if (expiry == null) expiry = scope.launch(Dispatchers.IO) {
                        while (isActive) {
                            delay(30_000)
                            exports.prune()
                        }
                    }
                    val session = McpTools(org.koin.core.context.GlobalContext.get(), externalAllowed)
                    tools = session
                    val next = McpListener(host, port, session.protocol(this@McpController), exports, restore) { true }
                    listener = next
                    withContext(Dispatchers.IO) { withTimeout(10_000) { next.start() } }
                    if (ticket == generation) {
                        check(next.reachable())
                        if (ticket != generation) return@withLock
                        mutable.value = McpState("Running", url, true)
                        // Android can discard a bound socket even when DHCP returns the same address.
                        health = scope.launch {
                            while (ticket == generation) {
                                delay(10_000)
                                if (!next.reachable() && ticket == generation) {
                                    refresh(force = true)
                                    break
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                    if (ticket == generation) stop("Could not bind. Check LAN access or try another port.")
                }
            }
        }
    }

    private suspend fun closeListener(): Boolean {
        val tasks = tools?.tasks
        tasks?.close()
        tools = null
        val old = listener
        listener = null
        return withContext(Dispatchers.IO) {
            try {
                old?.stop()
                !shutdownFailed
            } catch (_: Exception) {
                shutdownFailed = true
                false
            } finally {
                tasks?.join()
            }
        }
    }

    fun remoteStop(owner: McpTools) {
        scope.launch { if (owner === tools) stop() }
    }

    fun stop(error: String? = null, restoreHash: String? = null) {
        if (!state.value.enabled) return
        ++generation
        health?.cancel()
        boundNetwork = null
        externalAllowed = false
        mutable.value = McpState("Stopping")
        listener?.revoke()
        if (observing) {
            observing = false
            try { network.unregisterNetworkCallback(callback) } catch (_: IllegalArgumentException) { /* Already removed. */ }
        }
        scope.launch {
            transition.withLock {
                val failure = if (closeListener()) error else CLOSE_ERROR
                expiry?.cancelAndJoin()
                expiry = null
                cleanup.join()
                withContext(Dispatchers.IO) { exports.clear() }
                service?.stopSelf()
                service = null
                if (restoreHash != null && failure == null) {
                    mutable.value = McpState("Restoring", enabled = false)
                    withContext(Dispatchers.IO) {
                        val success = runCatching { restore.replace(restoreHash) }.isSuccess
                        prefs.edit().putBoolean("restoreFailed", !success).commit()
                        android.os.Process.killProcess(android.os.Process.myPid())
                    }
                    return@withLock
                }
                withContext(Dispatchers.IO) { restore.clear() }
                mutable.value = when (failure) {
                    null -> McpState()
                    CLOSE_ERROR -> McpState("Shutdown incomplete", error = failure)
                    else -> McpState("Stopped", error = failure)
                }
            }
        }
    }

    override fun onActivityStarted(activity: Activity) {
        if (++visible == 1 && !background) refresh()
    }
    override fun onActivityStopped(activity: Activity) {
        if (--visible == 0 && !background) refresh()
    }
    override fun onActivityCreated(activity: Activity, state: Bundle?) = Unit
    override fun onActivityResumed(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) = Unit
}
