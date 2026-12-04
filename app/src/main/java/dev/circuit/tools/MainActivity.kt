package dev.circuit.tools

import android.app.Activity
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiInputPort
import android.media.midi.MidiManager
import android.media.midi.MidiReceiver
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var mm: MidiManager
    private val h = Handler(Looper.getMainLooper())
    private val devs = HashMap<String, MidiDevice>()
    private val sendPorts = HashMap<String, MidiInputPort>()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        mm = getSystemService(MIDI_SERVICE) as MidiManager
        web = WebView(this)
        setContentView(web)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.webChromeClient = WebChromeClient()
        web.addJavascriptInterface(Bridge(), "AndroidMidi")
        val html = assets.open("index.html").bufferedReader().readText()
        val shim = assets.open("shim.js").bufferedReader().readText()
        val page = html.replaceFirst("<head>", "<head><script>" + shim + "</script>")
        web.loadDataWithBaseURL("https://circuit.local/", page, "text/html", "utf-8", null)

        mm.registerDeviceCallback(object : MidiManager.DeviceCallback() {
            override fun onDeviceAdded(info: MidiDeviceInfo) { openDev(info) }
            override fun onDeviceRemoved(info: MidiDeviceInfo) { closeDev(info.id.toString()); notifyJs() }
        }, h)
        @Suppress("DEPRECATION")
        mm.devices.forEach { openDev(it) }
    }

    private fun devName(i: MidiDeviceInfo): String =
        i.properties.getString(MidiDeviceInfo.PROPERTY_NAME) ?: ("MIDI device " + i.id)

    private fun openDev(info: MidiDeviceInfo) {
        val id = info.id.toString()
        if (devs.containsKey(id)) return
        mm.openDevice(info, { d ->
            if (d == null) return@openDevice
            devs[id] = d
            if (info.inputPortCount > 0) d.openInputPort(0)?.let { sendPorts[id] = it }
            if (info.outputPortCount > 0) {
                d.openOutputPort(0)?.connect(object : MidiReceiver() {
                    override fun onSend(data: ByteArray, offset: Int, count: Int, ts: Long) {
                        val a = (offset until offset + count).joinToString(",") { (data[it].toInt() and 0xFF).toString() }
                        h.post { web.evaluateJavascript("window.__midiIn&&window.__midiIn('$id',[$a])", null) }
                    }
                })
            }
            notifyJs()
        }, h)
    }

    private fun closeDev(id: String) {
        sendPorts.remove(id)?.close()
        devs.remove(id)?.close()
    }

    private fun notifyJs() {
        h.post { web.evaluateJavascript("window.__midiChanged&&window.__midiChanged()", null) }
    }

    override fun onDestroy() {
        devs.keys.toList().forEach { closeDev(it) }
        super.onDestroy()
    }

    @Deprecated("Back closes the page history first")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    inner class Bridge {
        @JavascriptInterface
        fun list(): String {
            val arr = JSONArray()
            @Suppress("DEPRECATION")
            mm.devices.forEach { i ->
                arr.put(JSONObject().put("id", i.id.toString()).put("name", devName(i))
                    .put("out", i.inputPortCount > 0).put("inp", i.outputPortCount > 0))
            }
            return arr.toString()
        }

        @JavascriptInterface
        fun send(id: String, bytes: String) {
            val p = sendPorts[id] ?: return
            val b = bytes.split(",").map { it.trim().toInt().toByte() }.toByteArray()
            p.send(b, 0, b.size)
        }
    }
}
