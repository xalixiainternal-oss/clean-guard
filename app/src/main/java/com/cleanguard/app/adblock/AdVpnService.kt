package com.cleanguard.app.adblock

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnService
import android.os.Build
import android.os.Process
import android.system.OsConstants
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.cleanguard.app.MainActivity
import com.cleanguard.app.R
import com.cleanguard.app.adblock.core.Dns
import com.cleanguard.app.adblock.core.IpPacket
import com.cleanguard.app.adblock.core.UdpDatagram
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.InetAddress
import java.net.InetSocketAddress
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

@AndroidEntryPoint
class AdVpnService : VpnService() {
    @Inject lateinit var settings: AdBlockSettings
    @Inject lateinit var lists: BlocklistRepository
    @Inject lateinit var stats: StatsRecorder
    @Inject lateinit var log: DnsLog

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var jobs: Job? = null
    private var loop: TunLoop? = null
    private var forwarder: DnsForwarder? = null
    private val appNames = ConcurrentHashMap<Int, String>()

    private val networks = ConcurrentHashMap<Network, LinkProperties>()
    @Volatile private var upstream = Upstream(null, FALLBACK_DNS)
    private var callbackRegistered = false
    private val connectivity by lazy { getSystemService(ConnectivityManager::class.java) }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onLinkPropertiesChanged(network: Network, lp: LinkProperties) { networks[network] = lp; pickUpstream() }
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = pickUpstream()
        override fun onLost(network: Network) { networks.remove(network); pickUpstream() }
    }

    private fun pickUpstream() {
        val best = networks.entries.maxByOrNull { (n, _) ->
            val c = connectivity.getNetworkCapabilities(n)
            (if (c?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true) 4 else 0) +
                (if (c?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == false) 2 else 0)
        }
        upstream = Upstream(best?.key, best?.value?.dnsServers?.takeIf { it.isNotEmpty() } ?: FALLBACK_DNS)
        val privateDns = if (Build.VERSION.SDK_INT >= 28) best?.value?.privateDnsServerName else null
        VpnController.update { it.copy(privateDns = privateDns) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            settings.change { it.copy(wantOn = false) }
            shutdown()
            return START_NOT_STICKY
        }
        // Start ulang oleh sistem (intent null) hanya bila pengguna memang menyalakannya.
        if (intent == null && !settings.config.value.wantOn) { stopSelf(); return START_NOT_STICKY }
        try {
            ServiceCompat.startForeground(
                this, NOTIFICATION_ID, notification(false),
                if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED else 0,
            )
        } catch (e: Exception) {
            fail("Layanan tidak bisa dimulai: ${e.message}")
            return START_NOT_STICKY
        }
        if (prepare(this) != null) {
            fail("Izin VPN belum diberikan atau diambil aplikasi VPN lain.")
            return START_NOT_STICKY
        }
        settings.change { it.copy(wantOn = true) }
        if (jobs == null) startEngine()
        return START_STICKY
    }

    private fun startEngine() {
        forwarder = DnsForwarder(this) { upstream }
        if (!callbackRegistered) {
            // Request bawaan sudah mensyaratkan NOT_VPN.
            val request = NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build()
            connectivity.registerNetworkCallback(request, networkCallback)
            callbackRegistered = true
        }
        val job = SupervisorJob(scope.coroutineContext[Job])
        jobs = job
        scope.launch(job) {
            settings.config.distinctUntilChangedBy { it.onlySelected to it.apps }.collectLatest { establish() }
        }
        scope.launch(job) {
            settings.config.distinctUntilChangedBy { it.packs }.collectLatest { lists.load() }
        }
        scope.launch(job) {
            settings.config.distinctUntilChangedBy { it.window }.drop(1).collectLatest { refreshNotification() }
        }
        scope.launch(job) {
            while (isActive) {
                delay(10_000)
                stats.flush()
                refreshNotification()
            }
        }
    }

    private fun establish() {
        val cfg = settings.config.value
        loop?.close()
        loop = null
        try {
            val builder = Builder()
                .setSession("CleanGuard")
                .setMtu(4096)
                .setBlocking(true)
                .addAddress("10.111.222.1", 32)
                .addDnsServer(DNS4)
                .addRoute(DNS4, 32)
                .addAddress("fd00:c1ea:9a4d::1", 128)
                .addDnsServer(DNS6)
                .addRoute(DNS6, 128)
                .allowFamily(OsConstants.AF_INET)
                .allowFamily(OsConstants.AF_INET6)
            if (Build.VERSION.SDK_INT >= 29) builder.setMetered(false)
            if (cfg.onlySelected) {
                val added = cfg.apps.count { runCatching { builder.addAllowedApplication(it) }.isSuccess }
                // Daftar kosong berarti "semua aplikasi" bagi Android, jadi ditolak.
                if (added == 0) return fail("Mode \"hanya yang dipilih\" butuh minimal satu aplikasi.")
            } else {
                cfg.apps.forEach { runCatching { builder.addDisallowedApplication(it) } }
            }
            val tun = builder.establish() ?: return fail("Sistem menolak membuat VPN.")
            loop = TunLoop(tun, ::handleQuery)
            VpnController.update { it.copy(running = true, error = null) }
            VpnController.refreshTile(this)
            refreshNotification()
        } catch (e: Exception) {
            fail("VPN gagal dibuat: ${e.message}")
        }
    }

    /** Berjalan di thread TUN. */
    private fun handleQuery(tun: TunLoop, d: UdpDatagram, query: ByteArray) {
        val q = Dns.parseQuestion(query, 0, query.size) ?: return
        val cfg = settings.config.value
        val name = q.name.lowercase()
        val active = isScheduleActive()
        if (name in DOH_HOSTS && !VpnController.status.value.dohSeen) VpnController.update { it.copy(dohSeen = true) }
        // Canary Firefox: NXDOMAIN mematikan DoH otomatisnya.
        if (active && name == "use-application-dns.net") {
            tun.write(IpPacket.buildUdpReply(d, Dns.blocked(q, com.cleanguard.app.adblock.core.BlockMode.NXDOMAIN)))
            return
        }
        val category = if (active) lists.matcher.match(name, cfg.whitelist, cfg.custom) else null
        val app = ownerOf(d)
        log.add(name, category != null, app)
        if (category != null) {
            stats.blocked(app, category)
            tun.write(IpPacket.buildUdpReply(d, Dns.blocked(q, cfg.blockMode)))
        } else {
            forwarder?.submit(query, q) { reply, len -> tun.write(IpPacket.buildUdpReply(d, reply, len)) }
        }
    }

    /**
     * Nama paket pemilik socket. Di Android, DNS umumnya dikirim resolver sistem atas nama aplikasi,
     * sehingga hasilnya sering "tidak diketahui". Itu batasan platform, bukan ditebak.
     */
    private fun ownerOf(d: UdpDatagram): String {
        if (Build.VERSION.SDK_INT < 29) return UNKNOWN
        val uid = runCatching {
            connectivity.getConnectionOwnerUid(
                OsConstants.IPPROTO_UDP,
                InetSocketAddress(InetAddress.getByAddress(d.src), d.srcPort),
                InetSocketAddress(InetAddress.getByAddress(d.dst), d.dstPort),
            )
        }.getOrDefault(Process.INVALID_UID)
        if (uid < Process.FIRST_APPLICATION_UID) return UNKNOWN
        return appNames.getOrPut(uid) { packageManager.getPackagesForUid(uid)?.firstOrNull() ?: UNKNOWN }
    }

    private fun isScheduleActive(): Boolean {
        val window = settings.config.value.window
        if (!window.enabled) return true
        val now = LocalDateTime.now()
        return window.isActive(now.dayOfWeek.value, now.hour * 60 + now.minute)
    }

    private fun refreshNotification() {
        if (loop == null) return
        val outside = !isScheduleActive()
        VpnController.update { it.copy(outsideSchedule = outside) }
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(outside))
    }

    private fun notification(outside: Boolean): Notification {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "Pemblokir iklan", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(
            this, 1, Intent(this, AdVpnService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_clean)
            .setContentTitle(if (outside) "Di luar jadwal: tidak memblokir" else "Pemblokir iklan aktif")
            .setContentText("Filter DNS lokal CleanGuard")
            .setContentIntent(open)
            .addAction(0, "Matikan", stop)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    private fun fail(message: String) {
        VpnController.update { it.copy(error = message) }
        shutdown()
    }

    private fun release() {
        jobs?.cancel()
        jobs = null
        loop?.close()
        loop = null
        forwarder?.close()
        forwarder = null
        if (callbackRegistered) runCatching { connectivity.unregisterNetworkCallback(networkCallback) }
        callbackRegistered = false
        networks.clear()
        stats.flush()
        VpnController.update { it.copy(running = false, dohSeen = false, outsideSchedule = false, privateDns = null) }
        VpnController.refreshTile(this)
    }

    private fun shutdown() {
        release()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onRevoke() {
        settings.change { it.copy(wantOn = false) }
        fail("VPN dicabut oleh sistem atau diganti VPN lain.")
    }

    override fun onDestroy() {
        release()
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.cleanguard.app.VPN_STOP"
        const val UNKNOWN = "Sistem / tidak diketahui"
        private const val CHANNEL = "adblock"
        private const val NOTIFICATION_ID = 2001
        private const val DNS4 = "10.111.222.2"
        private const val DNS6 = "fd00:c1ea:9a4d::2"
        private val FALLBACK_DNS: List<InetAddress> =
            listOf(InetAddress.getByAddress(byteArrayOf(9, 9, 9, 9)))
        private val DOH_HOSTS = setOf(
            "dns.google", "cloudflare-dns.com", "mozilla.cloudflare-dns.com", "chrome.cloudflare-dns.com",
            "dns.quad9.net", "dns.adguard-dns.com", "doh.opendns.com", "dns.nextdns.io",
        )
    }
}
