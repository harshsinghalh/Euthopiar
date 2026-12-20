package com.euthopiar.desktop

import com.euthopiar.core.model.StreamContainer
import com.euthopiar.core.streams.StreamParser
import com.sun.jna.Library
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.StringArray
import java.lang.reflect.Proxy
import java.nio.file.Path

internal interface LibMpv : Library {
    fun mpv_client_api_version(): com.sun.jna.NativeLong
    fun mpv_create(): Pointer?
    fun mpv_initialize(handle: Pointer): Int
    fun mpv_set_option_string(handle: Pointer, name: String, value: String): Int
    fun mpv_set_property_string(handle: Pointer, name: String, value: String): Int
    fun mpv_get_property_string(handle: Pointer, name: String): Pointer?
    fun mpv_command(handle: Pointer, args: StringArray): Int
    fun mpv_wait_event(handle: Pointer, timeout: Double): Pointer
    fun mpv_free(value: Pointer)
    fun mpv_terminate_destroy(handle: Pointer)
}

internal fun compatibleMpv(platform: Platform, version: Long): Boolean {
    val major = version ushr 16
    val minor = version and 65535
    // Jammy ships mpv 0.34.1 with client API 1.109.
    return major == 2L || (platform == Platform.Linux && major == 1L && minor >= 109)
}

// mpv 0.34.1 uses BT.2390 by default and rejects the later "auto" option.
internal fun mpvToneMapping(apiVersion: Long): String =
    if (apiVersion ushr 16 == 1L) "bt.2390" else "auto"

// All sessions share JNA's process-wide DLL. Release it on the last caller's
// thread after mpv_terminate_destroy, before Windows begins JVM process teardown.
private object MpvBindings {
    private fun load(platform: Platform): LibMpv {
        fun open(name: String) = Native.load(name, LibMpv::class.java,
            mapOf(Library.OPTION_STRING_ENCODING to "UTF-8"))
        val runtime = try {
            open(platform.runtimeLibrary())
        } catch (missing: UnsatisfiedLinkError) {
            if (platform != Platform.Linux) throw missing
            System.err.println("event=media_abi_fallback primary=libmpv.so.2 alternate=libmpv.so.1")
            try {
                open("libmpv.so.1")
            } catch (unavailable: UnsatisfiedLinkError) {
                unavailable.addSuppressed(missing)
                throw unavailable
            }
        }
        val version = runtime.mpv_client_api_version().toLong()
        if (!compatibleMpv(platform, version)) throw UnsatisfiedLinkError("Unsupported libmpv client API $version")
        System.err.println("event=media_abi_ready major=${version ushr 16} minor=${version and 65535}")
        return runtime
    }

    private var active: LibMpv? = null
    private var users = 0

    @Synchronized
    fun acquire(platform: Platform): LibMpv {
        val library = active ?: load(platform).also { active = it }
        users++
        return library
    }

    @Synchronized
    fun release(library: LibMpv, platform: Platform) {
        check(library === active && users > 0)
        users--
        if (users == 0 && platform == Platform.Windows) {
            active = null
            val handler = Proxy.getInvocationHandler(library) as Library.Handler
            handler.nativeLibrary.close()
        }
    }
}

/** One handle per playback session. All native calls run on the owning playback thread. */
class Mpv(private val platform: Platform, private val windowId: Long? = null, private val headless: Boolean = false) : MediaEngine {
    private val lib = MpvBindings.acquire(platform)
    private var closed = false
    private var context: Pointer? = null
    private var lastDecoder: String? = null
    private var loaded = false
    private var finished = false
    private var retryUrl: String? = null
    private var subtitle: String? = null
    private val handle get() = checkNotNull(context)

    private fun option(key: String, value: String) {
        val status = lib.mpv_set_option_string(handle, key, value)
        check(status >= 0) { "libmpv rejected $key ($status)" }
    }

    private fun property(key: String): String? {
        val ptr = lib.mpv_get_property_string(handle, key) ?: return null
        return try { ptr.getString(0, "UTF-8") } finally { lib.mpv_free(ptr) }
    }

    internal fun captionOption(key: String) = property("options/$key")

    private val captionRenderer = NativeCaptions(::captionOption) { name, value ->
        lib.mpv_set_property_string(handle, name, value)
    }

    override fun captions(style: CaptionPreferences?) = captionRenderer.apply(style)

    private fun command(vararg args: String) {
        val status = lib.mpv_command(handle, StringArray(args, "UTF-8"))
        check(status >= 0) { "libmpv command ${args.first()} failed ($status)" }
    }

    private val disabledHelpers = mutableSetOf<String>()

    private fun configureEmbeddedPlayer() {
        option("config", "no")
        option("load-scripts", "no")
        option("tone-mapping", mpvToneMapping(lib.mpv_client_api_version().toLong()))
        // mp_load_builtin_scripts runs independently of the user scripts directory.
        // LuaJIT on Windows ARM64 can raise 0xe24c4a02 in those native threads.
        val helpers = listOf("osc", "ytdl", "load-stats-overlay", "load-console", "load-osd-console",
            "load-auto-profiles", "load-select", "load-positioning", "load-commands",
            "load-context-menu", "d3d11-exclusive-fs")
        for (name in helpers) {
            if (name == "load-osd-console" && "load-console" in disabledHelpers) continue
            val status = lib.mpv_set_option_string(handle, name, "no")
            // MPV_ERROR_OPTION_NOT_FOUND indicates an older release or a build
            // without this helper. All other option errors abort initialization.
            if (status == -5) continue
            check(status >= 0) { "libmpv rejected $name ($status)" }
            disabledHelpers.add(name)
        }
    }

    internal fun checkEmbeddedPlayer() {
        check(disabledHelpers.all { property("options/$it") == "no" }) {
            "libmpv unexpectedly enabled an embedded script or exclusive fullscreen"
        }
    }

    fun probe(): String {
        check(!closed && headless && context == null)
        context = checkNotNull(lib.mpv_create())
        configureEmbeddedPlayer()
        option("vo", "null")
        option("ao", "null")
        check(lib.mpv_initialize(handle) >= 0)
        checkEmbeddedPlayer()
        return checkNotNull(property("mpv-version")) + " FFmpeg " + checkNotNull(property("ffmpeg-version"))
    }

    override fun play(request: PlaybackRequest) {
        if (request.offline) {
            val file = Path.of(request.url)
            require(file.fileName.toString().matches(Regex("[0-9a-f-]{36}[.]media")))
            require(file.isAbsolute && java.nio.file.Files.isRegularFile(file, java.nio.file.LinkOption.NOFOLLOW_LINKS))
            require(request.headers.isEmpty() && request.subtitle == null)
            return start(request)
        }
        val url = checkedUrl(request.url)
        request.subtitle?.let(::checkedUrl)
        validateStreamHeaders(request.headers)
        val container = request.container.takeUnless { it == StreamContainer.AUTO }
            ?: StreamParser.detectContainer(url.toString(), null).second
        val adaptive = when (container) {
            StreamContainer.HLS -> "hls"
            StreamContainer.DASH -> "dash"
            else -> null
        }
        start(request, adaptive)
    }

    fun playLocal(file: Path) {
        require(file.isAbsolute && java.nio.file.Files.isRegularFile(file))
        start(PlaybackRequest(file.toString()))
    }

    private fun start(request: PlaybackRequest, adaptive: String? = null) {
        check(!closed && context == null)
        context = checkNotNull(lib.mpv_create()) { "Cannot create a libmpv context" }
        try {
            configureEmbeddedPlayer()
            option("input-terminal", "no")
            option("terminal", "no")
            option("input-default-bindings", "no")
            option("input-vo-keyboard", "no")
            option("osd-level", "0")
            option("network-timeout", "15")
            option("tls-verify", "yes")
            option("sub-auto", "no")
            option("audio-file-auto", "no")
            if (adaptive == null) {
                option("access-references", "no")
            } else {
                // Permit media segments for these two demuxers only. Do not let a
                // network manifest reference a file, pipe or other local protocol.
                option("demuxer", "lavf")
                option("demuxer-lavf-format", adaptive)
                option("demuxer-lavf-o", "protocol_whitelist=[http,https,tcp,tls,crypto]")
            }
            option("keep-open", "yes")
            if (headless) {
                option("vo", "null")
                option("ao", "null")
                option("hwdec", "no")
            } else {
                if (windowId != null) {
                    option("wid", windowId.toString())
                    // SDL ignores the parent XID and opens a separate window that takes
                    // focus. Both of these outputs can render into the supplied Canvas.
                    if (platform == Platform.Linux) option("vo", "gpu,x11")
                }
                val candidates = platform.decoders.joinToString(",")
                if (lib.mpv_set_option_string(handle, "hwdec", candidates) < 0) {
                    System.err.println("event=decoder_fallback reason=unsupported_list selected=software")
                    option("hwdec", "no")
                }
            }
            if (request.positionMs > 0) option("start", (request.positionMs / 1000.0).toString())
            val headers = request.headers.filterKeys { !it.equals("User-Agent", true) }
            val explicitAgent = request.headers.entries.firstOrNull { it.key.equals("User-Agent", true) }?.value
            option("user-agent", explicitAgent ?: "Euthopiar/1.9.2")
            // A provider may bind its session to an agent. Never rotate a supplied
            // agent, a cookie or an authenticated request. Local files never retry.
            if (!request.offline && explicitAgent == null &&
                headers.keys.none { it.equals("Cookie", true) || it.equals("Authorization", true) } &&
                (request.url.startsWith("https://", true) || request.url.startsWith("http://", true))) {
                retryUrl = request.url
            }
            if (headers.isNotEmpty()) option("http-header-fields", headers.entries.joinToString(",") {
                "${it.key}: ${it.value}".replace("\\", "\\\\").replace(",", "\\,")
            })
            check(lib.mpv_initialize(handle) >= 0) { "Cannot initialize libmpv" }
            checkEmbeddedPlayer()
            loaded = false
            finished = false
            lastDecoder = null
            subtitle = request.subtitle
            command("loadfile", request.url, "replace")
        } catch (failure: Exception) {
            close()
            throw failure
        }
    }

    override fun control(action: Control) = when (action) {
        Control.Pause -> command("cycle", "pause")
        Control.Forward -> command("seek", "10", "relative")
        Control.Back -> command("seek", "-10", "relative")
        Control.Louder -> command("add", "volume", "5")
        Control.Quieter -> command("add", "volume", "-5")
        Control.Mute -> command("cycle", "mute")
        Control.Subtitle -> command("cycle", "sub")
        Control.Audio -> command("cycle", "audio")
        Control.Faster -> command("add", "speed", "0.1")
        Control.Slower -> command("add", "speed", "-0.1")
        Control.EarlierAudio -> command("add", "audio-delay", "-0.05")
        Control.LaterAudio -> command("add", "audio-delay", "0.05")
        Control.EarlierSubtitle -> command("add", "sub-delay", "-0.05")
        Control.LaterSubtitle -> command("add", "sub-delay", "0.05")
    }

    override fun adjust(change: Adjust) {
        val value = change.value
        when (change.parameter) {
            Parameter.SeekMs -> command("seek", (value.coerceAtLeast(0.0) / 1000).toString(), "absolute+exact")
            Parameter.Rate -> command("set", "speed", value.coerceIn(0.25, 4.0).toString())
            Parameter.Volume -> command("set", "volume", (value.coerceIn(0.0, 1.0) * 100).toString())
            Parameter.Paused -> command("set", "pause", if (value > 0.0) "yes" else "no")
        }
    }

    override fun poll(): PlaybackState {
        // mpv_event begins with event_id, error, reply_userdata and data on both 64-bit ABIs.
        while (true) {
            val event = lib.mpv_wait_event(handle, 0.0)
            when (event.getInt(0)) {
                0 -> break
                1 -> finished = true
                7 -> {
                    val end = event.getPointer(16)
                    if (end != null && end.getInt(0) == 4) {
                        val status = end.getInt(4)
                        val url = retryUrl
                        // Only MPV_ERROR_LOADING_FAILED before FILE_LOADED qualifies.
                        // Clear eligibility first, including when a command fails.
                        if (status != -13 || loaded || url == null) error("Playback failed ($status)")
                        retryUrl = null
                        System.err.println("event=media_agent_retry attempt=2 cause=load_failed")
                        command("set", "user-agent", "mpv")
                        command("loadfile", url, "replace")
                        continue
                    }
                    finished = true
                }
                8 -> {
                    loaded = true
                    retryUrl = null
                    subtitle?.let { command("sub-add", it, "select") }
                    subtitle = null
                }
            }
        }
        val decoder = if (loaded) property("hwdec-current") else null
        if (decoder != null && decoder != lastDecoder) {
            val output = property("current-vo") ?: "pending"
            System.err.println("event=decoder_selected decoder=$decoder order=${platform.decoders} output=$output")
            lastDecoder = decoder
        }
        fun ms(key: String) = ((property(key)?.toDoubleOrNull() ?: 0.0) * 1000).toLong()
        return PlaybackState(ms("time-pos"), ms("duration"), property("pause") == "yes",
            decoder, finished || property("eof-reached") == "yes",
            property("speed")?.toDoubleOrNull() ?: 1.0,
            if (property("mute") == "yes") 0.0 else (property("volume")?.toDoubleOrNull() ?: 100.0) / 100,
            property("seekable") == "yes")
    }

    override fun close() {
        if (closed) return
        closed = true
        context?.let { lib.mpv_terminate_destroy(it) }
        context = null
        MpvBindings.release(lib, platform)
    }
}
