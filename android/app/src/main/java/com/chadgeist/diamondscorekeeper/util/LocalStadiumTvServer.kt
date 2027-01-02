package com.chadgeist.diamondscorekeeper.util

import com.chadgeist.diamondscorekeeper.domain.BroadcastScorebugSkin
import com.chadgeist.diamondscorekeeper.domain.DerivedGameState
import com.chadgeist.diamondscorekeeper.domain.GameModel
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.max

/**
 * v27.0.0 Wave 10: Offline Local Hotspot / Wi-Fi Stadium Scoreboard TV Server.
 * Serves a 1080p/4K LED Stadium Scoreboard webpage directly from the Pixel 10 Pro XL over
 * local Wi-Fi or Pixel Mobile Hotspot (`http://<pixel-ip>:8088`) to any Smart TV, iPad,
 * Chromebook, or press-box laptop at the field — 100% offline with zero internet required!
 */
object LocalStadiumTvServer {

    const val DEFAULT_PORT = 8088

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    var boundPort: Int = 0
        private set

    val isRunning: Boolean
        get() = serverSocket != null && serverSocket?.isClosed == false && boundPort > 0

    @Volatile
    var activeBroadcastSkin: String = BroadcastScorebugSkin.EMERALD_CLASSIC

    // v28.0.0 Major Wave 5: Offline Local Hotspot 2-Camera Dugout Switcher (Angle 1 Dugout + Angle 2 Backstop)
    private val latestCam2JpegRef = AtomicReference<ByteArray?>(null)

    @Volatile
    var latestCam2FrameEpochMs: Long = 0L
        private set

    @Volatile
    var cam2HighlightTriggerSeq: Int = 0
        private set

    @Volatile
    var cam2HighlightTriggerLabel: String = ""
        private set

    fun peekLatestCam2Jpeg(): ByteArray? {
        val ageMs = System.currentTimeMillis() - latestCam2FrameEpochMs
        return if (ageMs in 0..12_000L) latestCam2JpegRef.get() else null
    }

    fun isCam2Connected(): Boolean =
        latestCam2JpegRef.get() != null && (System.currentTimeMillis() - latestCam2FrameEpochMs) in 0..12_000L

    fun triggerSyncedCam2Highlight(label: String): Int {
        cam2HighlightTriggerSeq += 1
        cam2HighlightTriggerLabel = label
        return cam2HighlightTriggerSeq
    }

    private val latestJsonRef = AtomicReference(buildIdleJson())
    private var acceptThread: Thread? = null
    private var workerPool = Executors.newCachedThreadPool()

    private fun buildIdleJson(): String = JSONObject().apply {
        put("ok", true)
        put("aS", "VIS")
        put("aN", "Visitors")
        put("aC", "#1E3A8A")
        put("aR", 0)
        put("aH", 0)
        put("aE", 0)
        put("hS", "HOME")
        put("hN", "Home")
        put("hC", "#183829")
        put("hR", 0)
        put("hH", 0)
        put("hE", 0)
        put("inn", 1)
        put("hlf", "top")
        put("b", 0)
        put("s", 0)
        put("o", 0)
        put("over", false)
        put("bat", "Waiting on First Pitch")
        put("pit", "—")
        put("innings", JSONArray())
        put("log", JSONArray())
        put("fplays", JSONArray())
        put("skin", activeBroadcastSkin)
    }.toString()

    fun buildTvLiveJson(
        game: GameModel,
        st: DerivedGameState,
        skin: String = activeBroadcastSkin,
    ): String {
        val base = GamedayCastPublisher.buildFullCastJson(game, st)
        val totalCols = max(st.maxInning, st.regInnings)
        val innArr = JSONArray()
        for (inn in 1..totalCols) {
            val awayTxt = when {
                st.away.inningRuns.containsKey(inn) -> st.away.inningRuns[inn].toString()
                inn < st.inning -> "0"
                else -> "·"
            }
            val homeTxt = when {
                st.home.inningRuns.containsKey(inn) -> st.home.inningRuns[inn].toString()
                inn < st.inning || (inn == st.inning && st.half == "bottom" && st.home.inningRuns.containsKey(inn)) -> "0"
                else -> "·"
            }
            innArr.put(
                JSONObject().apply {
                    put("num", inn)
                    put("a", awayTxt)
                    put("h", homeTxt)
                }
            )
        }
        base.put("innings", innArr)
        base.put("skin", BroadcastScorebugSkin.normalize(skin))
        base.put("ok", true)
        return base.toString()
    }

    fun updateLiveSnapshot(
        game: GameModel,
        st: DerivedGameState,
        skin: String = activeBroadcastSkin,
    ) {
        activeBroadcastSkin = BroadcastScorebugSkin.normalize(skin)
        latestJsonRef.set(buildTvLiveJson(game, st, activeBroadcastSkin))
    }

    @Synchronized
    fun start(
        initialGame: GameModel? = null,
        initialDerived: DerivedGameState? = null,
        preferredPort: Int = DEFAULT_PORT,
    ): Result<Int> = runCatching {
        if (initialGame != null && initialDerived != null) {
            updateLiveSnapshot(initialGame, initialDerived)
        }
        if (isRunning) return@runCatching boundPort

        if (workerPool.isShutdown) {
            workerPool = Executors.newCachedThreadPool()
        }

        val candidates = if (preferredPort == 0) {
            listOf(0)
        } else {
            (preferredPort..(preferredPort + 7)).toList() + listOf(0)
        }

        var opened: ServerSocket? = null
        var lastErr: Throwable? = null
        for (portCandidate in candidates) {
            try {
                val ss = ServerSocket()
                ss.reuseAddress = true
                ss.bind(InetSocketAddress(portCandidate))
                opened = ss
                break
            } catch (t: Throwable) {
                lastErr = t
            }
        }
        val activeSocket = opened ?: throw (lastErr ?: IllegalStateException("Unable to bind local TV port"))
        serverSocket = activeSocket
        boundPort = activeSocket.localPort

        acceptThread = Thread(
            {
                while (!Thread.currentThread().isInterrupted && !activeSocket.isClosed) {
                    try {
                        val client = activeSocket.accept()
                        workerPool.execute { handleClient(client) }
                    } catch (_: Throwable) {
                        if (activeSocket.isClosed) break
                    }
                }
            },
            "Diamond-StadiumTvServer",
        ).apply {
            isDaemon = true
            start()
        }

        boundPort
    }

    @Synchronized
    fun stop() {
        runCatching { serverSocket?.close() }
        serverSocket = null
        boundPort = 0
        acceptThread?.interrupt()
        acceptThread = null
    }

    fun detectLocalLanUrls(port: Int = boundPort): List<String> {
        if (port <= 0) return emptyList()
        val urls = linkedSetOf<String>()
        runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
            while (interfaces.hasMoreElements()) {
                val nif = interfaces.nextElement()
                if (!nif.isUp || nif.isLoopback) continue
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val ip = addr.hostAddress.orEmpty()
                        if (ip.isNotBlank() && !ip.startsWith("169.254.")) {
                            // Prioritize Wi-Fi / Hotspot LAN ranges (192.168.x.x, 10.x.x.x, 172.16-31.x.x)
                            if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                                urls.add("http://$ip:$port")
                            }
                        }
                    }
                }
            }
        }
        if (urls.isEmpty()) {
            urls.add("http://192.168.43.1:$port")
        }
        return urls.toList()
    }

    private fun readAsciiLine(ins: BufferedInputStream): String {
        val baos = ByteArrayOutputStream(128)
        while (true) {
            val b = ins.read()
            if (b < 0) break
            if (b == '\n'.code) break
            if (b != '\r'.code) baos.write(b)
            if (baos.size() > 8192) break
        }
        return baos.toString("UTF-8")
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            client.soTimeout = 4000
            val ins = BufferedInputStream(client.getInputStream())
            val requestLine = readAsciiLine(ins)
            val parts = requestLine.split(" ")
            val method = parts.getOrNull(0)?.uppercase().orEmpty()
            val path = parts.getOrNull(1)?.substringBefore("?").orEmpty()

            var contentLength = 0
            while (true) {
                val hdr = readAsciiLine(ins)
                if (hdr.isEmpty()) break
                if (hdr.startsWith("Content-Length:", ignoreCase = true)) {
                    contentLength = hdr.substringAfter(":").trim().toIntOrNull()?.coerceIn(0, 2_500_000) ?: 0
                }
            }

            val reqBody = if (contentLength > 0) {
                val buf = ByteArray(contentLength)
                var readTotal = 0
                while (readTotal < contentLength) {
                    val r = ins.read(buf, readTotal, contentLength - readTotal)
                    if (r <= 0) break
                    readTotal += r
                }
                if (readTotal == contentLength) buf else buf.copyOf(readTotal)
            } else ByteArray(0)

            val (status, contentType, bodyBytes) = when {
                path == "/api/live" -> Triple(
                    "200 OK",
                    "application/json; charset=utf-8",
                    latestJsonRef.get().toByteArray(Charsets.UTF_8),
                )
                path == "/cam2" -> Triple(
                    "200 OK",
                    "text/html; charset=utf-8",
                    BACKSTOP_CAM2_HTML.toByteArray(Charsets.UTF_8),
                )
                path == "/obs" -> Triple(
                    "200 OK",
                    "text/html; charset=utf-8",
                    OBS_TRANSPARENT_OVERLAY_HTML.toByteArray(Charsets.UTF_8),
                )
                path == "/api/cam2/frame" && method == "POST" -> {
                    if (reqBody.size > 256) {
                        latestCam2JpegRef.set(reqBody)
                        latestCam2FrameEpochMs = System.currentTimeMillis()
                    }
                    val resp = JSONObject()
                        .put("ok", true)
                        .put("bytes", reqBody.size)
                        .put("clipSeq", cam2HighlightTriggerSeq)
                        .put("clipLabel", cam2HighlightTriggerLabel)
                        .toString()
                    Triple("200 OK", "application/json; charset=utf-8", resp.toByteArray(Charsets.UTF_8))
                }
                path == "/api/cam2/latest.jpg" -> {
                    val jpg = peekLatestCam2Jpeg()
                    if (jpg != null) {
                        Triple("200 OK", "image/jpeg", jpg)
                    } else {
                        Triple("204 No Content", "text/plain; charset=utf-8", ByteArray(0))
                    }
                }
                path == "/api/cam2/status" -> {
                    val stJson = JSONObject()
                        .put("ok", true)
                        .put("connected", isCam2Connected())
                        .put("lastFrameMs", latestCam2FrameEpochMs)
                        .put("clipSeq", cam2HighlightTriggerSeq)
                        .put("clipLabel", cam2HighlightTriggerLabel)
                        .toString()
                    Triple("200 OK", "application/json; charset=utf-8", stJson.toByteArray(Charsets.UTF_8))
                }
                path == "/health" -> Triple(
                    "200 OK",
                    "application/json; charset=utf-8",
                    """{"ok":true,"app":"Diamond Scorekeeper","mode":"local-stadium-tv-2cam"}""".toByteArray(Charsets.UTF_8),
                )
                else -> Triple(
                    "200 OK",
                    "text/html; charset=utf-8",
                    STADIUM_TV_HTML.toByteArray(Charsets.UTF_8),
                )
            }

            val headers = buildString {
                append("HTTP/1.1 $status\r\n")
                append("Content-Type: $contentType\r\n")
                append("Content-Length: ${bodyBytes.size}\r\n")
                append("Cache-Control: no-store, no-cache, must-revalidate\r\n")
                append("Access-Control-Allow-Origin: *\r\n")
                append("Connection: close\r\n\r\n")
            }.toByteArray(Charsets.UTF_8)

            val out = client.getOutputStream()
            out.write(headers)
            out.write(bodyBytes)
            out.flush()
        }
    }

    private val STADIUM_TV_HTML = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8"/>
<meta name="viewport" content="width=device-width,initial-scale=1"/>
<title>Diamond Scorekeeper • Stadium Scoreboard TV</title>
<style>
  :root { color-scheme: dark; }
  * { box-sizing: border-box; margin: 0; padding: 0; }
  body {
    font-family: system-ui, -apple-system, Segoe UI, Roboto, sans-serif;
    background: radial-gradient(circle at 50% 0%, #123828 0%, #06150E 62%, #020806 100%);
    color: #fff;
    min-height: 100vh;
    padding: 20px 26px;
    display: flex;
    flex-direction: column;
    gap: 16px;
  }
  .topbar {
    display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 12px;
  }
  .pill {
    background: #F3BE58; color: #071912; font-weight: 900; padding: 6px 16px;
    border-radius: 999px; font-size: 1.05rem; letter-spacing: 0.5px;
  }
  .meta { color: #AED4C1; font-size: 1rem; font-weight: 700; }
  .fs-btn {
    background: rgba(255,255,255,0.14); color: #fff; border: 1px solid rgba(243,190,88,0.5);
    padding: 8px 16px; border-radius: 999px; font-weight: 800; cursor: pointer;
  }
  .board {
    background: rgba(5, 17, 12, 0.88);
    border: 2.5px solid rgba(243, 190, 88, 0.65);
    border-radius: 28px;
    padding: 22px 26px;
    box-shadow: 0 18px 46px rgba(0,0,0,0.55);
  }
  .teams-grid {
    display: grid; grid-template-columns: 1fr auto; gap: 14px; align-items: center; margin-bottom: 18px;
  }
  .team-row { display: flex; align-items: center; gap: 16px; }
  .crest {
    min-width: 82px; text-align: center; padding: 12px 16px; border-radius: 16px;
    font-weight: 900; font-size: 1.5rem; letter-spacing: 1px; border: 2px solid rgba(255,255,255,0.3);
  }
  .team-name { font-size: 2.2rem; font-weight: 900; }
  .team-sub { font-size: 1rem; color: #AED4C1; font-weight: 700; }
  .big-runs { font-size: 4.4rem; font-weight: 900; color: #F3BE58; line-height: 1; }
  table.linescore {
    width: 100%; border-collapse: collapse; margin-top: 8px; font-size: 1.2rem; text-align: center;
  }
  table.linescore th {
    color: #AED4C1; padding: 8px 10px; border-bottom: 2px solid rgba(255,255,255,0.18);
  }
  table.linescore td {
    padding: 10px; font-weight: 800; border-bottom: 1px solid rgba(255,255,255,0.1);
  }
  table.linescore .rhe { color: #F3BE58; font-weight: 900; font-size: 1.4rem; }
  .lower {
    display: grid; grid-template-columns: 320px 1fr 1fr; gap: 18px; align-items: stretch;
  }
  @media (max-width: 960px) { .lower { grid-template-columns: 1fr; } }
  .panel {
    background: rgba(5, 17, 12, 0.84); border: 1.5px solid rgba(255,255,255,0.16);
    border-radius: 24px; padding: 18px;
  }
  .panel-title { color: #F3BE58; font-size: 0.9rem; font-weight: 900; letter-spacing: 1px; margin-bottom: 10px; }
  .led-row { display: flex; gap: 22px; align-items: center; margin-bottom: 12px; font-size: 1.25rem; font-weight: 900; }
  .bulb { display: inline-block; width: 16px; height: 16px; border-radius: 50%; margin-left: 5px; background: rgba(255,255,255,0.18); }
  .match-big { font-size: 1.45rem; font-weight: 800; margin-bottom: 8px; }
  .play-item { padding: 8px 0; border-bottom: 1px solid rgba(255,255,255,0.1); font-size: 1.02rem; }
  body[data-skin="retro_1980s"] {
    font-family: "Courier New", Consolas, monospace;
    background: linear-gradient(180deg, #06133B 0%, #030920 100%);
  }
  body[data-skin="retro_1980s"] .board, body[data-skin="retro_1980s"] .panel {
    background: #0B1E5B; border: 3px solid #FFE600; border-radius: 4px;
  }
  body[data-skin="retro_1980s"] .pill { background: #FFE600; color: #06133B; border-radius: 4px; }
  body[data-skin="retro_1980s"] .big-runs, body[data-skin="retro_1980s"] .rhe, body[data-skin="retro_1980s"] .panel-title { color: #FFE600; }
  body[data-skin="varsity_network"] {
    background: linear-gradient(180deg, #E2E8F0 0%, #CBD5E1 100%); color: #0F172A;
  }
  body[data-skin="varsity_network"] .board, body[data-skin="varsity_network"] .panel {
    background: #FFFFFF; border: 2px solid #1E293B; color: #0F172A; border-radius: 14px;
  }
  body[data-skin="varsity_network"] .meta, body[data-skin="varsity_network"] .team-sub, body[data-skin="varsity_network"] table.linescore th { color: #334155; }
  body[data-skin="varsity_network"] .big-runs, body[data-skin="varsity_network"] .rhe, body[data-skin="varsity_network"] .panel-title { color: #B91C1C; }
  body[data-skin="varsity_network"] .crest { color: #FFFFFF; }
  body[data-skin="varsity_network"] .fs-btn { background: #0F172A; color: #FFFFFF; }
  body[data-skin="compact_pill"] .lower { display: none; }
  body[data-skin="compact_pill"] .board { border-radius: 999px; padding: 16px 34px; }
  body[data-skin="compact_pill"] table.linescore { display: none; }
</style>
</head>
<body>
  <div class="topbar">
    <div style="display:flex;align-items:center;gap:12px;flex-wrap:wrap;">
      <span class="pill" id="tv-status">▲ TOP 1</span>
      <span class="meta" id="tv-meta">Diamond Local Wi-Fi Stadium TV • Offline Ready</span>
    </div>
    <div style="display:flex;align-items:center;gap:8px;">
      <select id="skin-override" class="fs-btn" onchange="applySkin()">
        <option value="auto">🎨 Sync Phone Skin</option>
        <option value="emerald_classic">Emerald Classic</option>
        <option value="retro_1980s">1980s Retro Cable</option>
        <option value="varsity_network">Varsity Network</option>
        <option value="compact_pill">Compact Corner Pill</option>
      </select>
      <button class="fs-btn" onclick="document.documentElement.requestFullscreen?.()">⛶ Fullscreen TV</button>
    </div>
  </div>

  <div class="board">
    <div class="teams-grid">
      <div class="team-row">
        <div class="crest" id="away-crest" style="background:#1E3A8A;">VIS</div>
        <div>
          <div class="team-name" id="away-name">Visitors</div>
          <div class="team-sub" id="away-he">0 H • 0 E</div>
        </div>
      </div>
      <div class="big-runs" id="away-runs">0</div>

      <div class="team-row">
        <div class="crest" id="home-crest" style="background:#183829;">HOME</div>
        <div>
          <div class="team-name" id="home-name">Home</div>
          <div class="team-sub" id="home-he">0 H • 0 E</div>
        </div>
      </div>
      <div class="big-runs" id="home-runs">0</div>
    </div>

    <table class="linescore" id="linescore-tbl"></table>
  </div>

  <div class="lower">
    <div class="panel" style="display:flex;flex-direction:column;align-items:center;justify-content:center;">
      <div class="led-row" id="bso-leds"></div>
      <svg id="diamond-svg" width="260" height="175" viewBox="0 0 240 162" style="background:#071911;border-radius:18px;"></svg>
    </div>

    <div class="panel">
      <div class="panel-title">LIVE MATCHUP &amp; FIELDCAST</div>
      <div class="match-big" id="tv-batter">AT BAT: —</div>
      <div class="match-big" style="color:#AED4C1;font-size:1.25rem;" id="tv-pitcher">PITCHING: —</div>
      <div id="tv-lastplay" style="margin-top:14px;padding:12px;border-radius:14px;background:rgba(243,190,88,0.12);font-size:1.1rem;font-weight:700;">Waiting on pitch...</div>
    </div>

    <div class="panel">
      <div class="panel-title">RECENT PLAY-BY-PLAY</div>
      <div id="tv-log"></div>
    </div>
  </div>

<script>
function esc(s){return String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));}
function bulbs(n,tot,col){let h='';for(let i=0;i<tot;i++)h+='<span class="bulb" style="background:'+(i<n?col:'rgba(255,255,255,0.18)')+'"></span>';return h;}
let serverSkin='emerald_classic';
function applySkin(){
  const sel=document.getElementById('skin-override').value;
  document.body.setAttribute('data-skin', sel==='auto'?(serverSkin||'emerald_classic'):sel);
}
async function poll(){
  try{
    const res=await fetch('/api/live',{cache:'no-store'});
    if(!res.ok)return;
    const s=await res.json();
    serverSkin=s.skin||'emerald_classic';
    applySkin();
    document.getElementById('tv-status').textContent=s.over?(s.rsn||'FINAL').toUpperCase():((s.hlf==='top'?'▲ TOP ':'▼ BOT ')+(s.inn||1));
    const meta=[s.loc,s.tag,s.wx].filter(Boolean).join(' • ');
    document.getElementById('tv-meta').textContent=meta||'Diamond Local Wi-Fi Stadium TV • Live';
    document.getElementById('away-crest').textContent=s.aS||'VIS';
    document.getElementById('away-crest').style.background=s.aC||'#1E3A8A';
    document.getElementById('away-name').textContent=s.aN||s.aS||'Visitors';
    document.getElementById('away-he').textContent=(s.aH||0)+' H • '+(s.aE||0)+' E';
    document.getElementById('away-runs').textContent=s.aR??0;
    document.getElementById('home-crest').textContent=s.hS||'HOME';
    document.getElementById('home-crest').style.background=s.hC||'#183829';
    document.getElementById('home-name').textContent=s.hN||s.hS||'Home';
    document.getElementById('home-he').textContent=(s.hH||0)+' H • '+(s.hE||0)+' E';
    document.getElementById('home-runs').textContent=s.hR??0;

    const inns=Array.isArray(s.innings)?s.innings:[];
    document.getElementById('linescore-tbl').innerHTML=
      '<thead><tr><th style="text-align:left;">CLUB</th>'+inns.map(i=>'<th>'+i.num+'</th>').join('')+'<th class="rhe">R</th><th class="rhe">H</th><th class="rhe">E</th></tr></thead>'+
      '<tbody><tr><td style="text-align:left;">'+esc(s.aS)+'</td>'+inns.map(i=>'<td>'+esc(i.a)+'</td>').join('')+'<td class="rhe">'+(s.aR??0)+'</td><td>'+(s.aH??0)+'</td><td>'+(s.aE??0)+'</td></tr>'+
      '<tr><td style="text-align:left;">'+esc(s.hS)+'</td>'+inns.map(i=>'<td>'+esc(i.h)+'</td>').join('')+'<td class="rhe">'+(s.hR??0)+'</td><td>'+(s.hH??0)+'</td><td>'+(s.hE??0)+'</td></tr></tbody>';

    document.getElementById('bso-leds').innerHTML=
      '<span>B'+bulbs(s.b||0,3,'#22C55E')+'</span><span>S'+bulbs(s.s||0,2,'#F59E0B')+'</span><span>O'+bulbs(s.o||0,2,'#EF4444')+'</span>';

    const fp=(Array.isArray(s.fplays)&&s.fplays[0])||null;
    const dx=fp?Math.round(24+Number(fp.sx||0.5)*192):120;
    const dy=fp?Math.round(14+Number(fp.sy||0.4)*130):88;
    const isHr=fp&&fp.code==='HR';
    const isHit=fp&&['1B','BUNT1B','2B','3B','HR'].includes(fp.code);
    const col=isHr?'#F3BE58':(isHit?'#22C55E':'#EF4444');
    const cy=isHr?Math.min(8,dy-46):Math.min(dy,96)-24;
    const path='M 120 142 Q '+((120+dx)/2)+' '+cy+' '+dx+' '+dy;
    document.getElementById('diamond-svg').innerHTML=
      '<path d="M 120 142 L 22 54 A 132 132 0 0 1 218 54 Z" fill="#15422E" stroke="rgba(255,255,255,0.4)" stroke-width="1.5"/>'+
      '<polygon points="120,142 164,98 120,54 76,98" fill="#8C5832" stroke="rgba(255,255,255,0.5)" stroke-width="1.2"/>'+
      '<circle cx="120" cy="99" r="6" fill="#A66B3F"/>'+
      '<rect x="113" y="47" width="14" height="14" transform="rotate(45 120 54)" fill="'+(s.b2?'#F3BE58':'#fff')+'"/>'+
      '<rect x="157" y="91" width="14" height="14" transform="rotate(45 164 98)" fill="'+(s.b1?'#F3BE58':'#fff')+'"/>'+
      '<rect x="69" y="91" width="14" height="14" transform="rotate(45 76 98)" fill="'+(s.b3?'#F3BE58':'#fff')+'"/>'+
      '<polygon points="115,138 125,138 125,142 120,147 115,142" fill="#fff"/>'+
      (fp?'<path d="'+path+'" fill="none" stroke="'+col+'" stroke-width="3"/><circle cx="'+dx+'" cy="'+dy+'" r="5" fill="#fff" stroke="'+col+'" stroke-width="2"/>':'');

    document.getElementById('tv-batter').textContent='AT BAT: '+(s.bat||'—');
    document.getElementById('tv-pitcher').textContent='PITCHING: '+(s.pit||'—');
    const logs=Array.isArray(s.log)?s.log:[];
    document.getElementById('tv-lastplay').textContent=logs[0]||'Live ballpark feed connected';
    document.getElementById('tv-log').innerHTML=logs.slice(0,6).map(l=>'<div class="play-item">'+esc(l)+'</div>').join('')||'<div class="play-item">Waiting for plays...</div>';
  }catch(e){}
}
poll();
setInterval(poll,1200);
</script>
</body>
</html>
""".trimIndent()

    private val BACKSTOP_CAM2_HTML = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8"/>
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no"/>
<title>Diamond Scorekeeper • Angle 2 Backstop Camera</title>
<style>
  * { box-sizing: border-box; margin: 0; padding: 0; }
  body { background: #040D09; color: #fff; font-family: system-ui, sans-serif; height: 100vh; display: flex; flex-direction: column; }
  .bar { padding: 12px 16px; background: #0B2319; border-bottom: 2px solid #F3BE58; display: flex; justify-content: space-between; align-items: center; gap: 10px; flex-wrap: wrap; }
  .badge { background: #22C55E; color: #05160E; font-weight: 900; padding: 5px 12px; border-radius: 999px; font-size: 0.85rem; }
  .btn { background: #F3BE58; color: #071912; border: none; font-weight: 900; padding: 8px 16px; border-radius: 999px; cursor: pointer; }
  .stage { flex: 1; position: relative; display: flex; align-items: center; justify-content: center; overflow: hidden; background: #000; }
  video { width: 100%; height: 100%; object-fit: cover; }
  .tally { position: absolute; bottom: 16px; left: 16px; right: 16px; background: rgba(7,22,16,0.86); border: 1.5px solid #F3BE58; border-radius: 16px; padding: 10px 14px; font-weight: 800; font-size: 0.9rem; }
</style>
</head>
<body>
  <div class="bar">
    <div>
      <span class="badge" id="statusBadge">ANGLE 2 • BACKSTOP CAM</span>
      <span id="fpsLabel" style="margin-left:8px;color:#AED4C1;font-size:0.85rem;font-weight:700;">Tap Start Camera</span>
    </div>
    <button class="btn" id="startBtn" onclick="startBackstopStream()">▶ Start Backstop Feed</button>
  </div>
  <div class="stage">
    <video id="vid" autoplay playsinline muted></video>
    <canvas id="cap" width="640" height="360" style="display:none;"></canvas>
    <div class="tally" id="tallyBox">Offline Local Hotspot 2-Cam Switcher • Zero cell data required. Mount on backstop fence and tap Start.</div>
  </div>
<script>
let streaming = false;
let lastClipSeq = 0;
async function startBackstopStream() {
  try {
    const stream = await navigator.mediaDevices.getUserMedia({
      video: { facingMode: { ideal: 'environment' }, width: { ideal: 960 }, height: { ideal: 540 } },
      audio: false
    });
    const vid = document.getElementById('vid');
    vid.srcObject = stream;
    document.getElementById('startBtn').textContent = '● STREAMING TO DUGOUT';
    document.getElementById('statusBadge').textContent = '● ON AIR (CAM 2)';
    streaming = true;
    pumpFrames();
  } catch (e) {
    document.getElementById('tallyBox').textContent = 'Camera permission note: ' + e.message + ' (On non-HTTPS LAN IPs, allow camera or enable insecure origins treated as secure in Chrome flags, or use Dugout Wi-Fi preview).';
  }
}
async function pumpFrames() {
  const vid = document.getElementById('vid');
  const cap = document.getElementById('cap');
  const ctx = cap.getContext('2d');
  while (streaming) {
    if (vid.readyState >= 2) {
      ctx.drawImage(vid, 0, 0, cap.width, cap.height);
      const blob = await new Promise(r => cap.toBlob(r, 'image/jpeg', 0.56));
      if (blob) {
        try {
          const res = await fetch('/api/cam2/frame', { method: 'POST', body: blob });
          const j = await res.json();
          document.getElementById('fpsLabel').textContent = Math.round(blob.size / 1024) + ' KB/frame • Linked';
          if (j.clipSeq && j.clipSeq !== lastClipSeq) {
            lastClipSeq = j.clipSeq;
            document.getElementById('tallyBox').textContent = '★ SYNCED HIGHLIGHT MARKED FROM DUGOUT (#' + j.clipSeq + '): ' + (j.clipLabel || 'Clip');
          }
        } catch (_) {}
      }
    }
    await new Promise(r => setTimeout(r, 240));
  }
}
</script>
</body>
</html>
""".trimIndent()

    // v29.0.0 Major Wave 10.6: Chroma-Free Transparent 1080p OBS / YouTube Live Browser Source Overlay
    val OBS_TRANSPARENT_OVERLAY_HTML = """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8"/>
<meta name="viewport" content="width=1920,height=1080,initial-scale=1"/>
<title>Diamond Scorekeeper • OBS Transparent Broadcast Overlay</title>
<style>
  html, body {
    margin: 0; padding: 0; width: 100%; height: 100%;
    background: transparent !important;
    background-color: rgba(0,0,0,0) !important;
    overflow: hidden;
    font-family: system-ui, -apple-system, Segoe UI, Roboto, sans-serif;
    color: #fff;
  }
  .bug {
    position: fixed; top: 34px; left: 42px;
    display: flex; align-items: stretch; gap: 0;
    background: rgba(6, 21, 14, 0.92);
    border: 2px solid #F3BE58;
    border-radius: 18px;
    overflow: hidden;
    box-shadow: 0 12px 32px rgba(0,0,0,0.62);
  }
  .bug.retro_1980s { background: rgba(12, 28, 74, 0.94); border-color: #FBBF24; border-radius: 4px; font-family: monospace; }
  .bug.varsity_network { background: rgba(248, 250, 252, 0.95); color: #0F172A; border-color: #1E293B; }
  .bug.compact_pill { border-radius: 999px; padding: 0 10px; }
  .teams { display: flex; flex-direction: column; min-width: 245px; }
  .trow {
    display: flex; justify-content: space-between; align-items: center;
    padding: 8px 14px; font-weight: 900; font-size: 1.25rem;
    border-bottom: 1px solid rgba(255,255,255,0.12);
  }
  .trow:last-child { border-bottom: none; }
  .swatch { display: inline-block; width: 10px; height: 20px; border-radius: 4px; margin-right: 10px; vertical-align: middle; }
  .runs { font-size: 1.45rem; font-weight: 900; color: #F3BE58; margin-left: 18px; }
  .bug.varsity_network .runs { color: #0F172A; }
  .state {
    display: flex; align-items: center; gap: 16px;
    padding: 10px 18px;
    border-left: 2px solid rgba(243,190,88,0.35);
    font-weight: 800;
  }
  .inn { font-size: 1.25rem; color: #F3BE58; }
  .bug.varsity_network .inn { color: #1D4ED8; }
  .cnt { font-size: 1.15rem; letter-spacing: 0.5px; }
  .outs { font-size: 0.95rem; opacity: 0.9; }
  .lower-third {
    position: fixed; bottom: 38px; left: 42px;
    background: linear-gradient(90deg, rgba(6,21,14,0.94) 0%, rgba(16,46,32,0.88) 100%);
    border-left: 6px solid #F3BE58;
    border-radius: 12px;
    padding: 10px 22px;
    box-shadow: 0 10px 28px rgba(0,0,0,0.55);
  }
  .lt-bat { font-size: 1.15rem; font-weight: 900; color: #FFFFFF; }
  .lt-pit { font-size: 0.92rem; font-weight: 700; color: #A7F3D0; margin-top: 2px; }
</style>
</head>
<body>
  <div class="bug" id="bugRoot">
    <div class="teams">
      <div class="trow"><div><span class="swatch" id="aSw" style="background:#1E3A8A;"></span><span id="aShort">VIS</span></div><span class="runs" id="aRuns">0</span></div>
      <div class="trow"><div><span class="swatch" id="hSw" style="background:#183829;"></span><span id="hShort">HOME</span></div><span class="runs" id="hRuns">0</span></div>
    </div>
    <div class="state">
      <div>
        <div class="inn" id="innTxt">▲ 1</div>
        <div class="outs" id="outTxt">0 OUT</div>
      </div>
      <div class="cnt" id="cntTxt">0-0</div>
      <svg width="54" height="54" viewBox="0 0 60 60">
        <polygon id="b2" points="30,6 40,16 30,26 20,16" fill="none" stroke="#F3BE58" stroke-width="2.5"/>
        <polygon id="b3" points="14,22 24,32 14,42 4,32" fill="none" stroke="#F3BE58" stroke-width="2.5"/>
        <polygon id="b1" points="46,22 56,32 46,42 36,32" fill="none" stroke="#F3BE58" stroke-width="2.5"/>
      </svg>
    </div>
  </div>

  <div class="lower-third">
    <div class="lt-bat" id="batTxt">AB: Waiting on First Pitch</div>
    <div class="lt-pit" id="pitTxt">P: —</div>
  </div>

<script>
async function pollObs() {
  try {
    const r = await fetch('/api/live', { cache: 'no-store' });
    const d = await r.json();
    const bug = document.getElementById('bugRoot');
    bug.className = 'bug ' + (d.skin || 'emerald_classic');
    document.getElementById('aShort').textContent = d.aS || 'VIS';
    document.getElementById('hShort').textContent = d.hS || 'HOME';
    document.getElementById('aRuns').textContent = d.aR ?? 0;
    document.getElementById('hRuns').textContent = d.hR ?? 0;
    document.getElementById('aSw').style.background = d.aC || '#1E3A8A';
    document.getElementById('hSw').style.background = d.hC || '#183829';
    const arrow = (d.hlf === 'bottom') ? '▼ ' : '▲ ';
    document.getElementById('innTxt').textContent = d.over ? 'FINAL' : (arrow + (d.inn || 1));
    document.getElementById('outTxt').textContent = (d.o ?? 0) + ' OUT';
    document.getElementById('cntTxt').textContent = (d.b ?? 0) + '-' + (d.s ?? 0);
    document.getElementById('b1').setAttribute('fill', d.b1 ? '#F3BE58' : 'none');
    document.getElementById('b2').setAttribute('fill', d.b2 ? '#F3BE58' : 'none');
    document.getElementById('b3').setAttribute('fill', d.b3 ? '#F3BE58' : 'none');
    document.getElementById('batTxt').textContent = 'AB: ' + (d.bat || '—');
    document.getElementById('pitTxt').textContent = 'P: ' + (d.pit || '—');
  } catch (_) {}
}
setInterval(pollObs, 800);
pollObs();
</script>
</body>
</html>
""".trimIndent()
}
