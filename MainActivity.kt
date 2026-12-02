package com.phonepad

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.bluetooth.*
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.*

@SuppressLint("MissingPermission")
class MainActivity : Activity() {
    private var hid: BluetoothHidDevice? = null
    private var host: BluetoothDevice? = null
    private lateinit var status: TextView

    // Standard HID gamepad: 4 axes, hat, 12 buttons. Report ID 1 (7 bytes)
    private val descriptor = byteArrayOf(
        0x05, 0x01, 0x09, 0x05, 0xA1.toByte(), 0x01, 0x85.toByte(), 0x01,
        0x09, 0x30, 0x09, 0x31, 0x09, 0x32, 0x09, 0x35,
        0x15, 0x81.toByte(), 0x25, 0x7F, 0x75, 0x08, 0x95.toByte(), 0x04, 0x81.toByte(), 0x02,
        0x09, 0x39, 0x15, 0x00, 0x25, 0x07, 0x35, 0x00, 0x46, 0x3B, 0x01, 0x65, 0x14,
        0x75, 0x04, 0x95.toByte(), 0x01, 0x81.toByte(), 0x42,
        0x75, 0x04, 0x95.toByte(), 0x01, 0x81.toByte(), 0x03,
        0x05, 0x09, 0x19, 0x01, 0x29, 0x0C, 0x15, 0x00, 0x25, 0x01, 0x75, 0x01, 0x95.toByte(), 0x0C, 0x81.toByte(), 0x02,
        0x75, 0x01, 0x95.toByte(), 0x04, 0x81.toByte(), 0x03,
        0xC0.toByte()
    )

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val pad = GamepadView(this)
        status = TextView(this).apply { setTextColor(0xFFFFFFFF.toInt()); textSize = 12f; text = "Not connected" }
        val btn = Button(this).apply { text = "Connect to TV"; setOnClickListener { showDevices() } }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER; addView(btn); addView(status) }
        val root = FrameLayout(this).apply {
            addView(pad)
            addView(bar, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        }
        setContentView(root)
        pad.onState = { lx, ly, rx, ry, hat, mask ->
            val d = host
            if (d != null) {
                val rep = byteArrayOf(lx.toByte(), ly.toByte(), rx.toByte(), ry.toByte(),
                    hat.toByte(), (mask and 0xFF).toByte(), ((mask shr 8) and 0x0F).toByte())
                hid?.sendReport(d, 1, rep)
            }
        }
        if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_ADVERTISE), 1)
        else startHid()
    }

    override fun onRequestPermissionsResult(c: Int, p: Array<out String>, r: IntArray) { startHid() }

    private fun startHid() {
        val ad = (getSystemService(BLUETOOTH_SERVICE) as BluetoothManager).adapter ?: return
        ad.getProfileProxy(this, object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                val h = proxy as BluetoothHidDevice; hid = h
                val sdp = BluetoothHidDeviceAppSdpSettings("PhonePad", "Gamepad", "PhonePad",
                    BluetoothHidDevice.SUBCLASS2_GAMEPAD, descriptor)
                h.registerApp(sdp, null, null, mainExecutor, object : BluetoothHidDevice.Callback() {
                    override fun onConnectionStateChanged(d: BluetoothDevice, s: Int) {
                        runOnUiThread {
                            if (s == BluetoothProfile.STATE_CONNECTED) { host = d; status.text = "  Connected: ${d.name}" }
                            else if (s == BluetoothProfile.STATE_DISCONNECTED) { host = null; status.text = "  Not connected" }
                        }
                    }
                })
            }
            override fun onServiceDisconnected(profile: Int) { hid = null }
        }, BluetoothProfile.HID_DEVICE)
    }

    private fun showDevices() {
        val ad = (getSystemService(BLUETOOTH_SERVICE) as BluetoothManager).adapter
        val list = ad.bondedDevices.toList()
        val names = (list.map { it.name ?: it.address } + "Make phone discoverable (pair from TV)").toTypedArray()
        AlertDialog.Builder(this).setTitle("Choose your TV").setItems(names) { _, i ->
            if (i < list.size) { status.text = "  Connecting..."; hid?.connect(list[i]) }
            else startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE)
                .putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 300))
        }.show()
    }
}
