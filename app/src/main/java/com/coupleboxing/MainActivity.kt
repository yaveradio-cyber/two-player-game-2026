package com.coupleboxing

import android.Manifest
import android.app.Activity
import android.content.*
import android.content.pm.PackageManager
import android.net.wifi.p2p.*
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import java.io.*
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private lateinit var manager: WifiP2pManager
    private lateinit var channel: WifiP2pManager.Channel
    private lateinit var status: TextView
    private lateinit var peers: ListView
    private lateinit var adapter: ArrayAdapter<String>
    private val devices = mutableListOf<WifiP2pDevice>()
    private var receiver: BroadcastReceiver? = null
    private var socket: Socket? = null
    private var writer: PrintWriter? = null
    private var server: ServerSocket? = null
    private var game: FightView? = null
    private var isHost = false
    private var connectionStarted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        manager = getSystemService(WIFI_P2P_SERVICE) as WifiP2pManager
        channel = manager.initialize(this, mainLooper, null)
        showLobby()
        requestNeededPermissions()
    }

    private fun requestNeededPermissions() {
        val p = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 33) {
            p += Manifest.permission.NEARBY_WIFI_DEVICES
        } else if (Build.VERSION.SDK_INT >= 23) {
            p += Manifest.permission.ACCESS_FINE_LOCATION
        }
        val missing = p.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), 7)
    }

    private fun showLobby() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; setPadding(28, 20, 28, 20)
            setBackgroundColor(0xff101b3b.toInt())
        }
        status = TextView(this).apply { text = "مشت‌زنی دونفره\nهر دو گوشی را نزدیک هم نگه دارید"; textSize = 22f; gravity = Gravity.CENTER; setTextColor(-1) }
        val host = Button(this).apply { text = "ساخت مسابقه"; setOnClickListener { createRoom() } }
        val join = Button(this).apply { text = "پیوستن به مسابقه"; setOnClickListener { discoverAndJoin() } }
        peers = ListView(this).apply { dividerHeight = 8 }
        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, mutableListOf())
        peers.adapter = adapter
        peers.setOnItemClickListener { _, _, position, _ -> if (position in devices.indices) connect(devices[position]) }
        layout.addView(status); layout.addView(host); layout.addView(join)
        layout.addView(peers, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(layout)
        registerP2pReceiver()
    }

    private fun registerP2pReceiver() {
        if (receiver != null) return
        val filter = IntentFilter().apply {
            addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
        }
        receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> {
                        manager.requestPeers(channel) { list ->
                            devices.clear(); devices.addAll(list.deviceList)
                            adapter.clear(); devices.forEach { adapter.add(it.deviceName.ifBlank { it.deviceAddress }) }
                        }
                    }
                    WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> manager.requestConnectionInfo(channel) { info ->
                        if (info.groupFormed) {
                            status.text = "اتصال برقرار شد؛ در حال آماده‌سازی رینگ..."
                            if (!connectionStarted) {
                                connectionStarted = true
                                if (info.isGroupOwner) startServer() else connectClient(info.groupOwnerAddress.hostAddress)
                            }
                        }
                    }
                }
            }
        }
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(receiver, filter, RECEIVER_EXPORTED) else registerReceiver(receiver, filter)
    }

    private fun createRoom() {
        isHost = true
        connectionStarted = false
        devices.clear()
        adapter.clear()
        status.text = "در حال ساخت اتاق آفلاین..."
        manager.createGroup(channel, object : WifiP2pManager.ActionListener {
            override fun onSuccess() { status.text = "اتاق ساخته شد؛ در گوشی دوم «پیوستن به مسابقه» را بزنید." }
            override fun onFailure(reason: Int) { status.text = "ساخت اتاق ناموفق بود: $reason. Wi-Fi را روشن و دوباره امتحان کنید." }
        })
    }

    private fun discoverAndJoin() {
        isHost = false
        connectionStarted = false
        devices.clear()
        adapter.clear()
        status.text = "در حال جست‌وجوی اتاق‌های نزدیک..."
        manager.discoverPeers(channel, object : WifiP2pManager.ActionListener {
            override fun onSuccess() { status.text = "جست‌وجو فعال شد؛ وقتی گوشی میزبان ظاهر شد، آن را انتخاب کنید." }
            override fun onFailure(reason: Int) { status.text = "جست‌وجو ناموفق بود: $reason. مجوز دستگاه‌های نزدیک را بررسی کنید." }
        })
    }

    private fun connect(device: WifiP2pDevice) {
        val config = WifiP2pConfig().apply { deviceAddress = device.deviceAddress }
        status.text = "در حال اتصال به ${device.deviceName}..."
        manager.connect(channel, config, object : WifiP2pManager.ActionListener {
            override fun onSuccess() {}
            override fun onFailure(reason: Int) { status.text = "اتصال ناموفق بود: $reason" }
        })
    }

    private fun startServer() {
        if (server != null) return
        thread {
            try {
                server = ServerSocket(8988)
                val s = server!!.accept()
                socket = s
                onConnected(s, true)
            } catch (_: Exception) { runOnUiThread { status.text = "اتصال بازیکن دوم برقرار نشد." } }
        }
    }

    private fun connectClient(host: String) {
        if (socket?.isConnected == true) return
        thread {
            try {
                val s = Socket(host, 8988)
                socket = s
                onConnected(s, false)
            } catch (_: Exception) { runOnUiThread { status.text = "اتصال بازی ناموفق بود؛ دوباره تلاش کنید." } }
        }
    }

    private fun onConnected(s: Socket, host: Boolean) {
        writer = PrintWriter(BufferedWriter(OutputStreamWriter(s.getOutputStream())), true)
        runOnUiThread {
            game = FightView(this, host, { message ->
                // Socket writes must never run on Android's UI thread.
                thread(name = "game-send") {
                    try { synchronized(this@MainActivity) { writer?.println(message) } }
                    catch (_: Exception) { runOnUiThread { status.text = "ارتباط بازی قطع شد؛ دوباره متصل شوید." } }
                }
            }) { finish() }
            setContentView(game)
        }
        thread {
            try {
                val input = BufferedReader(InputStreamReader(s.getInputStream()))
                while (true) {
                    val line = input.readLine() ?: break
                    runOnUiThread { game?.receive(line) }
                }
            } catch (_: Exception) {}
        }
    }

    override fun onDestroy() {
        try { receiver?.let { unregisterReceiver(it) } } catch (_: Exception) {}
        try { socket?.close(); server?.close() } catch (_: Exception) {}
        try {
            manager.removeGroup(channel, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {}
                override fun onFailure(reason: Int) {}
            })
        } catch (_: Exception) {}
        super.onDestroy()
    }
}
