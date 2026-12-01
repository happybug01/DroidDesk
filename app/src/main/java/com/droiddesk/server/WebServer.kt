package com.droiddesk.server

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.hardware.display.DisplayManager
import android.net.Uri
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.droiddesk.R
import com.droiddesk.display.DisplayMonitor
import com.droiddesk.session.SessionRepository
import com.droiddesk.util.AppList
import com.droiddesk.util.PhoneFiles
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.KeyStore
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext

object WebServer {

    private const val DEFAULT_PORT = 8080
    private const val DEFAULT_HTTPS_PORT = 8443
    private const val MDNS_NAME = "dd"
    private const val KEYSTORE_PASSWORD = "droiddesk"

    @Volatile
    var running: Boolean = false
        private set

    @Volatile
    var url: String? = null
        private set

    @Volatile
    var urls: List<String> = emptyList()
        private set

    private val sockets = mutableListOf<ServerSocket>()
    private var nsdManager: NsdManager? = null
    private var registrationListener: NsdManager.RegistrationListener? = null

    fun start(context: Context, token: String) {
        if (running) return
        val app = context.applicationContext
        val any = InetAddress.getByName("0.0.0.0")
        var httpSocket: ServerSocket? = null
        var httpPort = DEFAULT_PORT
        while (httpSocket == null && httpPort < DEFAULT_PORT + 10) {
            try {
                httpSocket = ServerSocket(httpPort, 50, any)
            } catch (_: Exception) {
                httpPort++
            }
        }
        val sslCtx = sslContext(app)
        var httpsSocket: ServerSocket? = null
        var httpsPort = DEFAULT_HTTPS_PORT
        if (sslCtx != null) {
            while (httpsSocket == null && httpsPort < DEFAULT_HTTPS_PORT + 10) {
                try {
                    httpsSocket = sslCtx.serverSocketFactory.createServerSocket(httpsPort, 50, any)
                } catch (_: Exception) {
                    httpsPort++
                }
            }
        }
        if (httpSocket == null && httpsSocket == null) return
        httpSocket?.let { sockets.add(it) }
        httpsSocket?.let { sockets.add(it) }
        running = true
        val addresses = collectAddresses()
        urls = buildList {
            if (httpsSocket != null) {
                add("https://$MDNS_NAME.local:$httpsPort/$token")
            }
            if (httpSocket != null) {
                add("http://$MDNS_NAME.local:$httpPort/$token")
            }
            addresses.forEach { a ->
                if (httpsSocket != null) add("https://${a.hostAddress}:$httpsPort/$token")
                if (httpSocket != null) add("http://${a.hostAddress}:$httpPort/$token")
            }
        }
        url = urls.first()
        registerMdns(app, httpsSocket?.localPort ?: httpSocket!!.localPort)
        sockets.forEach { socket -> acceptLoop(socket, app, token) }
    }

    fun stop() {
        running = false
        try {
            registrationListener?.let { nsdManager?.unregisterService(it) }
        } catch (_: Exception) {
        }
        nsdManager = null
        registrationListener = null
        sockets.forEach {
            try {
                it.close()
            } catch (_: Exception) {
            }
        }
        sockets.clear()
        url = null
        urls = emptyList()
    }

    private fun acceptLoop(socket: ServerSocket, app: Context, token: String) {
        Thread {
            while (running) {
                try {
                    val client = socket.accept()
                    Thread { handleSafely(client, app, token) }.apply { isDaemon = true }.start()
                } catch (_: Exception) {
                    if (!running) break
                }
            }
        }.apply { isDaemon = true; start() }
    }

    private fun sslContext(context: Context): SSLContext? {
        return try {
            val ks = KeyStore.getInstance("PKCS12")
            context.resources.openRawResource(R.raw.droiddesk).use {
                ks.load(it, KEYSTORE_PASSWORD.toCharArray())
            }
            val kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
            kmf.init(ks, KEYSTORE_PASSWORD.toCharArray())
            val ctx = SSLContext.getInstance("TLS")
            ctx.init(kmf.keyManagers, null, null)
            ctx
        } catch (_: Exception) {
            null
        }
    }

    private fun registerMdns(context: Context, port: Int) {
        try {
            val nsd = context.getSystemService(NsdManager::class.java) ?: return
            val listener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(info: NsdServiceInfo) {}
                override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {}
                override fun onServiceUnregistered(info: NsdServiceInfo) {}
                override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) {}
            }
            val info = NsdServiceInfo().apply {
                serviceName = "dd"
                serviceType = "_http._tcp."
                this.port = port
            }
            nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
            nsdManager = nsd
            registrationListener = listener
        } catch (_: Exception) {
        }
    }

    private fun collectAddresses(): List<InetAddress> {
        val wifi = mutableListOf<InetAddress>()
        val others = mutableListOf<InetAddress>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val n = interfaces.nextElement()
                if (!n.isUp || n.isLoopback) continue
                val addrs = n.inetAddresses
                while (addrs.hasMoreElements()) {
                    val a = addrs.nextElement()
                    if (!a.isLoopbackAddress && a is Inet4Address) {
                        if (n.name.contains("wlan", ignoreCase = true) || n.name.contains("ap", ignoreCase = true)) {
                            wifi.add(a)
                        } else {
                            others.add(a)
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }
        return wifi + others
    }

    private fun handleSafely(client: Socket, app: Context, token: String) {
        try {
            client.soTimeout = 15000
            handle(client, app, token)
        } catch (_: Exception) {
        } finally {
            try {
                client.close()
            } catch (_: Exception) {
            }
        }
    }

    private fun handle(client: Socket, app: Context, token: String) {
        val input = client.getInputStream()
        val headerBytes = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        var headerEnd = -1
        while (headerEnd < 0) {
            val n = input.read(buf)
            if (n < 0) return
            headerBytes.write(buf, 0, n)
            val data = headerBytes.toByteArray()
            headerEnd = indexOf(data, "\r\n\r\n".toByteArray())
            if (data.size > 65536) return
        }
        val head = String(headerBytes.toByteArray(), 0, headerEnd)
        val lines = head.split("\r\n")
        val parts = lines.firstOrNull()?.split(" ") ?: return
        if (parts.size < 2) return
        val method = parts[0]
        val rawTarget = parts[1]
        val headers = mutableMapOf<String, String>()
        for (i in 1 until lines.size) {
            val idx = lines[i].indexOf(':')
            if (idx > 0) {
                headers[lines[i].substring(0, idx).trim().lowercase()] =
                    lines[i].substring(idx + 1).trim()
            }
        }
        val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
        val body = ByteArray(contentLength.coerceAtMost(256 * 1024 * 1024))
        var read = 0
        while (read < body.size) {
            val n = input.read(body, read, body.size - read)
            if (n < 0) break
            read += n
        }

        val qIndex = rawTarget.indexOf('?')
        val path = if (qIndex >= 0) rawTarget.substring(0, qIndex) else rawTarget
        val query = parseQuery(if (qIndex >= 0) rawTarget.substring(qIndex + 1) else "")
        var qToken = query["token"] ?: query["t"]
        if (qToken == null && path.startsWith("/") && path.substring(1) == token) {
            qToken = token
        }
        if (qToken != token && headers["x-droiddesk-token"] != token) {
            respond(client, 401, "text/plain; charset=utf-8", "unauthorized".toByteArray())
            return
        }

        when {
            path == "/" -> respond(
                client,
                200,
                "text/html; charset=utf-8",
                PAGE.replace("__TOKEN__", token).toByteArray()
            )

            path == "/api/status" -> {
                val dm = app.getSystemService(DisplayManager::class.java)
                val displays = DisplayMonitor.presentationDisplays(dm)
                    .map { it.name ?: "Display ${it.displayId}" }
                val sessionCount = runBlocking {
                    SessionRepository(app).loadAll().values.sumOf { it.size }
                }
                val status = JSONObject().apply {
                    put("url", url ?: "")
                    put("urls", JSONArray(urls))
                    put("displays", JSONArray(displays))
                    put("sessionCount", sessionCount)
                }
                respond(client, 200, "application/json; charset=utf-8", status.toString().toByteArray())
            }

            path == "/api/apps" -> {
                val apps = AppList.launchableApps(app, excludePackage = app.packageName)
                val arr = JSONArray()
                apps.forEach { a ->
                    arr.put(JSONObject().put("label", a.label).put("packageName", a.packageName))
                }
                respond(client, 200, "application/json; charset=utf-8", arr.toString().toByteArray())
            }

            path == "/api/launch" && method == "POST" -> {
                val pkg = query["pkg"].orEmpty()
                val intent = app.packageManager.getLaunchIntentForPackage(pkg)
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    val dm = app.getSystemService(DisplayManager::class.java)
                    val display = DisplayMonitor.presentationDisplays(dm).firstOrNull()
                    if (display != null) {
                        val options = ActivityOptions.makeBasic()
                        options.launchDisplayId = display.displayId
                        app.startActivity(intent, options.toBundle())
                    } else {
                        app.startActivity(intent)
                    }
                }
                respond(
                    client,
                    200,
                    "application/json; charset=utf-8",
                    JSONObject().put("ok", intent != null).toString().toByteArray()
                )
            }

            path == "/api/files" -> {
                val arr = JSONArray()
                PhoneFiles.list(app).forEach { f ->
                    arr.put(
                        JSONObject().apply {
                            put("name", f.name)
                            put("size", f.size)
                            put("mime", f.mime ?: JSONObject.NULL)
                            put("uri", f.uri)
                            put("dateModified", f.dateModified)
                        }
                    )
                }
                respond(client, 200, "application/json; charset=utf-8", arr.toString().toByteArray())
            }

            path == "/api/file" -> {
                val uri = query["uri"].orEmpty()
                if (!uri.startsWith("content://")) {
                    respond(client, 400, "text/plain; charset=utf-8", "bad uri".toByteArray())
                    return
                }
                try {
                    val u = Uri.parse(uri)
                    val mime = app.contentResolver.getType(u) ?: "application/octet-stream"
                    val bytes = app.contentResolver.openInputStream(u)?.use { it.readBytes() }
                    if (bytes != null) {
                        respond(client, 200, mime, bytes)
                    } else {
                        respond(client, 404, "text/plain; charset=utf-8", "not found".toByteArray())
                    }
                } catch (_: Exception) {
                    respond(client, 500, "text/plain; charset=utf-8", "error".toByteArray())
                }
            }

            path == "/api/upload" && method == "POST" -> {
                val name = query["name"].orEmpty().replace(Regex("[/\\\\]"), "_").ifEmpty { "fichier.bin" }
                val uri = PhoneFiles.upload(app, name, body.copyOf(read))
                respond(
                    client,
                    200,
                    "application/json; charset=utf-8",
                    JSONObject()
                        .put("ok", uri != null)
                        .put("uri", uri ?: JSONObject.NULL)
                        .toString()
                        .toByteArray()
                )
            }

            path == "/api/session" -> {
                val all = runBlocking { SessionRepository(app).loadAll() }
                val obj = JSONObject()
                all.forEach { (id, wins) ->
                    val arr = JSONArray()
                    wins.forEach { w -> arr.put(w.toJson()) }
                    obj.put(id.toString(), arr)
                }
                respond(client, 200, "application/json; charset=utf-8", obj.toString().toByteArray())
            }

            else -> respond(client, 404, "text/plain; charset=utf-8", "not found".toByteArray())
        }
    }

    private fun indexOf(data: ByteArray, pattern: ByteArray): Int {
        outer@ for (i in 0..data.size - pattern.size) {
            for (j in pattern.indices) {
                if (data[i + j] != pattern[j]) continue@outer
            }
            return i
        }
        return -1
    }

    private fun parseQuery(q: String): Map<String, String> {
        if (q.isEmpty()) return emptyMap()
        return q.split("&").mapNotNull {
            val i = it.indexOf('=')
            if (i <= 0) null
            else URLDecoder.decode(it.substring(0, i), "UTF-8") to
                URLDecoder.decode(it.substring(i + 1), "UTF-8")
        }.toMap()
    }

    private fun respond(client: Socket, code: Int, contentType: String, body: ByteArray) {
        val reason = when (code) {
            200 -> "OK"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            404 -> "Not Found"
            else -> "Error"
        }
        val out = client.getOutputStream()
        val head = "HTTP/1.1 $code $reason\r\nContent-Type: $contentType\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
        out.write(head.toByteArray())
        out.write(body)
        out.flush()
    }

    private val PAGE = """
<!doctype html>
<html lang="fr">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>DroidDesk</title>
<style>
body{font-family:system-ui,sans-serif;background:#0d1526;color:#fff;margin:0;padding:16px}
h1{font-size:20px;margin:8px 0}
h2{font-size:15px;color:#7c6cf6;margin:24px 0 0;text-transform:uppercase;letter-spacing:.05em}
.card{background:#121a2e;border-radius:12px;padding:12px;margin-top:8px}
button{background:#7c6cf6;color:#fff;border:0;border-radius:8px;padding:8px 12px;margin:3px;cursor:pointer;font-size:13px}
button:hover{background:#8f82f8}
table{width:100%;border-collapse:collapse;font-size:13px}
td,th{padding:7px 6px;text-align:left;border-bottom:1px solid #22304f}
th{color:#8fa0c0;font-weight:600}
a{color:#9db4ff}
input{background:#0d1526;color:#fff;border:1px solid #22304f;border-radius:8px;padding:8px}
.muted{color:#8fa0c0;font-size:12px;margin-top:6px}
</style>
</head>
<body>
<h1>DroidDesk — accès depuis un PC</h1>
<div class="card" id="status">Chargement…</div>
<h2>Applications</h2>
<div class="card" id="apps"></div>
<h2>Fichiers du téléphone</h2>
<div class="card">
  <input type="file" id="upfile">
  <button onclick="upload()">Envoyer vers Téléchargements</button>
  <div class="muted" id="upmsg"></div>
</div>
<div class="card">
  <table>
    <thead><tr><th>Nom</th><th>Taille</th><th></th></tr></thead>
    <tbody id="files"></tbody>
  </table>
</div>
<script>
const TOKEN='__TOKEN__';
const H={'X-DroidDesk-Token':TOKEN};
async function j(u){const r=await fetch(u,{headers:H});return r.json();}
function fmt(b){if(b>=1e9)return (b/1e9).toFixed(1)+' Go';if(b>=1e6)return (b/1e6).toFixed(1)+' Mo';if(b>=1e3)return (b/1e3).toFixed(1)+' Ko';return b+' o';}
async function loadStatus(){
  try{
    const s=await j('/api/status');
    document.getElementById('status').textContent='Écrans externes : '+(s.displays.join(', ')||'aucun')+' — session en cours : '+s.sessionCount+' fenêtre(s)';
  }catch(e){document.getElementById('status').textContent='Erreur de statut';}
}
async function loadApps(){
  const a=await j('/api/apps');
  const el=document.getElementById('apps');el.textContent='';
  a.forEach(function(x){
    const b=document.createElement('button');b.textContent=x.label;
    b.onclick=function(){fetch('/api/launch?pkg='+encodeURIComponent(x.packageName),{method:'POST',headers:H});};
    el.appendChild(b);
  });
}
async function loadFiles(){
  const f=await j('/api/files');
  const tb=document.getElementById('files');tb.textContent='';
  f.forEach(function(x){
    const tr=document.createElement('tr');
    const td1=document.createElement('td');td1.textContent=x.name;
    const td2=document.createElement('td');td2.textContent=fmt(x.size);
    const td3=document.createElement('td');
    const a=document.createElement('a');a.textContent='télécharger';
    a.href='/api/file?uri='+encodeURIComponent(x.uri)+'&t='+TOKEN;
    td3.appendChild(a);
    tr.appendChild(td1);tr.appendChild(td2);tr.appendChild(td3);
    tb.appendChild(tr);
  });
}
async function upload(){
  const f=document.getElementById('upfile').files[0];if(!f)return;
  document.getElementById('upmsg').textContent='Envoi en cours…';
  const r=await fetch('/api/upload?name='+encodeURIComponent(f.name)+'&t='+TOKEN,{method:'POST',headers:H,body:f});
  const res=await r.json();
  document.getElementById('upmsg').textContent=res.ok?'Envoyé dans Téléchargements.':'Erreur d\'envoi';
  loadFiles();
}
loadStatus();loadApps();loadFiles();
</script>
</body>
</html>
"""
}
