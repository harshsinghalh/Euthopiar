package com.euthopiar.desktop

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.euthopiar.core.debrid.DebridProviderType
import com.euthopiar.data.tv.*
import com.euthopiar.ui.icons.LucideIcons
import com.euthopiar.ui.theme.*
import java.awt.FileDialog
import java.awt.Frame
import kotlin.math.abs
import kotlinx.coroutines.*

@Composable
internal fun TvPanel(s: Session, pending: TvHandoffPayload?, close: () -> Unit, sent: () -> Unit) {
    val scope = rememberCoroutineScope()
    val status by s.tv.status.collectAsState()
    val link = s.settings.pairedTv
    var tab by remember { mutableStateOf("Remote") }
    var result by remember { mutableStateOf<String?>(null) }
    var networks by remember { mutableStateOf<List<Lan>>(emptyList()) }
    var selected by remember { mutableStateOf<Lan?>(null) }
    fun dismiss() { if (!s.busy) close() }
    LaunchedEffect(Unit) {
        s.warning = null
        try {
            networks = Lan.choices().filter { it.privateNetwork() }
            selected = networks.singleOrNull()
        } catch (failure: java.net.SocketException) {
            System.err.println("event=tv_networks_unavailable cause=" + failure.javaClass.simpleName)
            s.warning = "Network list unavailable. Enter the TV address manually."
        }
    }
    Dialog(onDismissRequest = ::dismiss) {
        Surface(Modifier.widthIn(max = 530.dp).fillMaxWidth().padding(vertical = 16.dp),
            shape = ShapeM, color = SurfaceLow) {
            Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(LucideIcons.Tv, null, Modifier.size(24.dp))
                    Text("TV Companion", Modifier.weight(1f).padding(start = 12.dp), style = AppTypography.titleLarge)
                    IconButton(::dismiss, enabled = !s.busy) { Icon(LucideIcons.Close, "Close") }
                }
                if (s.canManage && s.playing == null) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (name in listOf("Remote", "Share setup", "Receive")) {
                        FilterChip(tab == name, { tab = name; result = null; s.warning = null },
                            { Text(name) }, enabled = !s.busy)
                    }
                }
                if (s.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Accent)
                (s.warning ?: result ?: status.error)?.let { Text(it, color = GoldAccent) }
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (tab == "Receive") {
                        if (s.receiver == null) ChooseNetwork(networks, selected) { selected = it }
                        ReceiverControls(s, selected)
                    } else if (link == null) {
                        if (tab == "Share setup") Text("Pair a TV to share this profile’s setup.")
                        var browse by remember { mutableStateOf(false) }
                        TextButton({ browse = !browse }) {
                            Text(if (browse) "Hide network list" else "Find a TV on the network")
                        }
                        if (browse) ChooseNetwork(networks, selected) { selected = it }
                        PairControls(s, selected.takeIf { browse })
                    } else {
                        Text(link.device.name + "   ·   " + link.device.host + "   ·   " +
                            status.state.name.lowercase().replaceFirstChar(Char::uppercase),
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (tab == "Share setup") {
                            ShareControls(s, status.state == TvConnectionState.CONNECTED) { result = it }
                        } else {
                            if (pending != null) {
                                Text(if (pending.streamUrl == null) "The TV will find its own stream for this title."
                                    else "The TV receives the full stream link, headers and any selected subtitle. Use only on a trusted network.",
                                    color = TextSecondary)
                                Button({
                                    scope.launch {
                                        s.task("The TV did not accept the handoff. Local playback is unchanged.") {
                                            val current = s.tvPlayback
                                            s.tv.handoff(if (current == null) pending else pending.copy(
                                                positionMs = current.positionMs, durationMs = current.durationMs))
                                            sent()
                                            close()
                                        }
                                    }
                                }, enabled = !s.busy && status.state == TvConnectionState.CONNECTED) {
                                    Text("Send “${pending.title}” to TV", maxLines = 1,
                                        overflow = TextOverflow.Ellipsis, color = LocalContentColor.current)
                                }
                            }
                            if (!link.disconnected && status.state != TvConnectionState.ERROR) {
                                RemoteControls(s, status.now)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                val reconnect = link.disconnected || status.state == TvConnectionState.ERROR
                                OutlinedButton({
                                    scope.launch {
                                        s.task("Could not update the TV connection.") {
                                            if (reconnect) s.tv.reconnect() else s.tv.disconnect(false)
                                        }
                                    }
                                }, enabled = !s.busy) { Text(if (reconnect) "Reconnect" else "Disconnect") }
                                TextButton({
                                    scope.launch { s.task("Could not remove this pairing.") { s.tv.disconnect(true) } }
                                }, enabled = !s.busy) { Text("Forget TV", color = GoldAccent) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChooseNetwork(choices: List<Lan>, selected: Lan?, select: (Lan) -> Unit) {
    if (choices.isEmpty()) Text("No private multicast network found.", color = TextSecondary)
    for (network in choices) {
        FilterChip(network == selected, { select(network) },
            { Text(network.name + "   ·   " + network.address.hostAddress, maxLines = 2) })
    }
}

@Composable
private fun PairControls(s: Session, network: Lan?) {
    val scope = rememberCoroutineScope()
    val pin = remember { TextFieldState() }
    var address by remember { mutableStateOf("") }
    var devices by remember(network) { mutableStateOf<List<TvDevice>>(emptyList()) }
    var scanning by remember(network) { mutableStateOf(false) }
    fun fill(data: TvPairUriData) {
        address = data.host + ":" + data.port
        pin.setTextAndPlaceCursorAtEnd(data.pin)
    }
    Text("Use a trusted private network. Pairing and commands travel over unencrypted LAN connections.",
        color = TextSecondary)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (network != null) OutlinedButton({
            scope.launch {
                scanning = true
                s.warning = null
                try {
                    devices = discoverTvs(network)
                    if (devices.isEmpty()) s.warning = "No TV answered. Enter its address or use its pairing QR image."
                } finally { scanning = false }
            }
        }, enabled = !scanning && !s.busy) { Text(if (scanning) "Searching…" else "Find TVs") }
        OutlinedButton({
            val chooser = FileDialog(null as Frame?, "Select TV pairing QR image", FileDialog.LOAD)
            try {
                chooser.isVisible = true
                chooser.files.firstOrNull()?.let { image ->
                    scope.launch {
                        s.task("No valid TV pairing QR found in this image.") {
                            fill(withContext(Dispatchers.IO) { readPairingImage(image) })
                        }
                    }
                }
            } finally { chooser.dispose() }
        }, enabled = !s.busy) { Text("Open QR image") }
    }
    for (tv in devices) {
        TextButton({ address = tv.host + ":" + tv.port; pin.clearText() }) {
            Text(tv.name + "   ·   " + tv.host, maxLines = 2)
        }
    }
    OutlinedTextField(address, {
        if (it.trim().startsWith("euthopiar-tv:", true)) {
            try {
                fill(tvPairUri(it))
                s.warning = null
            } catch (failure: Exception) {
                address = ""
                pin.clearText()
                s.warning = "Invalid pairing link. Copy the whole link from the TV."
            }
        } else if (it.length <= 64) address = it
    }, Modifier.fillMaxWidth(), label = { Text("TV IPv4 address or pairing link") }, singleLine = true)
    OutlinedSecureTextField(pin, Modifier.fillMaxWidth(), label = { Text("Six-digit PIN") })
    Button({
        scope.launch {
            s.task("Pairing failed. Check the address, network and six-digit PIN.") {
                s.tv.pair(address, pin.text.toString())
                pin.clearText()
            }
        }
    }, enabled = !s.busy && address.isNotBlank() && tvPin(pin.text.toString())) {
        Text("Pair TV", color = LocalContentColor.current)
    }
}

@Composable
private fun RemoteControls(s: Session, status: TvNowPlayingState?) {
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var touchpad by remember { mutableStateOf(false) }
    fun command(name: String, ms: Long? = null, value: String? = null) {
        scope.launch {
            try {
                s.tv.send(TvRemoteCommand(name, valueMs = ms, text = value))
                if (name == "text_input" && text == value) text = ""
            } catch (failure: CancellationException) {
                throw failure
            } catch (failure: Exception) {
                System.err.println("event=remote_send_failed cause=" + failure.javaClass.simpleName)
                s.warning = "Could not send command. Check the TV connection."
            }
        }
    }
    status?.title?.let { title ->
        val tag = TvCompanionProtocol.formatEpisodeTag(status.seasonNumber, status.episodeNumber)
        Text(listOfNotNull(title, tag, status.episodeTitle).joinToString("   ·   "), maxLines = 2)
        if (status.durationMs > 0)
            LinearProgressIndicator({ (status.positionMs.toFloat() / status.durationMs).coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        TextButton({ command("prev_episode") }) { Text("Prev") }
        TextButton({ command("seek_relative", -10000L) }) { Text("−10s") }
        TextButton({ command("stop") }) { Text("Stop") }
        TextButton({ command("seek_relative", 10000L) }) { Text("+10s") }
        TextButton({ command("next_episode") }) { Text("Next") }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        FilterChip(!touchpad, { touchpad = false }, { Text("D-pad") })
        Spacer(Modifier.width(12.dp))
        FilterChip(touchpad, { touchpad = true }, { Text("Touchpad") })
    }
    if (touchpad) {
        Box(Modifier.fillMaxWidth().height(155.dp).background(SurfaceMid, ShapeM)
            .clickable { command("dpad_center") }.pointerInput(Unit) {
                var distance = Offset.Zero
                detectDragGestures(onDragStart = { distance = Offset.Zero }) { change, movement ->
                    change.consume()
                    distance += movement
                    if (distance.getDistance() > 42.dp.toPx()) {
                        if (abs(distance.x) > abs(distance.y)) command(if (distance.x > 0) "dpad_right" else "dpad_left")
                        else command(if (distance.y > 0) "dpad_down" else "dpad_up")
                        distance = Offset.Zero
                    }
                }
            }, contentAlignment = Alignment.Center) { Text("Swipe to move   ·   Tap to select", color = TextSecondary) }
    } else {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            OutlinedButton({ command("dpad_up") }) { Text("Up") }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton({ command("dpad_left") }) { Text("Left") }
                Button({ command("dpad_center") }) { Text("OK", color = LocalContentColor.current) }
                OutlinedButton({ command("dpad_right") }) { Text("Right") }
            }
            OutlinedButton({ command("dpad_down") }) { Text("Down") }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        TextButton({ command("back") }) { Text("Back") }
        TextButton({ command("home") }) { Text("Home") }
        TextButton({ command(if (status?.isPlaying == true) "pause" else "play") }) {
            Text(if (status?.isPlaying == true) "Pause" else "Play")
        }
        IconButton({ command("volume_down") }) { Icon(LucideIcons.VolumeDown, "Volume down") }
        IconButton({ command("volume_up") }) { Icon(LucideIcons.VolumeUp, "Volume up") }
        TextButton({ command("menu") }) { Text("Menu") }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(text, { if (it.length <= 2048) text = it }, Modifier.weight(1f), singleLine = true,
            label = { Text(status?.currentInputHint ?: "Type on TV", maxLines = 1) })
        TextButton({ command("text_input", value = text) }, enabled = text.isNotEmpty()) { Text("Send") }
    }
}

@Composable
private fun ShareControls(s: Session, connected: Boolean, report: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var sendAddons by remember { mutableStateOf(false) }
    var provider by remember { mutableStateOf<DebridProviderType?>(null) }
    val repository = remember { TextFieldState() }
    val eligible = s.settings.addons.count { remoteLink(it) != null }
    Text("Share only with your own TV on a trusted network. Setup links can contain private tokens. These transfers are unencrypted.",
        color = GoldAccent)
    Text("TV repository links", style = AppTypography.titleSmall)
    Text("The TV can install these repositories. Desktop stores the links for sharing only.", color = TextSecondary)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedSecureTextField(repository, Modifier.weight(1f), label = { Text("HTTPS repository URL") })
        TextButton({
            scope.launch {
                s.task("Enter a valid HTTPS repository address.") {
                    val url = requireNotNull(remoteLink(repository.text.toString().trim()))
                    require(checkedUrl(url).isHttps)
                    s.update { it.copy(tvRepositories = (it.tvRepositories + url).distinct()) }
                    repository.clearText()
                }
            }
        }, enabled = repository.text.isNotBlank() && !s.busy) { Text("Add") }
    }
    for (url in s.settings.tvRepositories) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(checkedUrl(url).host, Modifier.weight(1f))
            TextButton({
                scope.launch { s.task("Could not remove the address.") {
                    s.update { it.copy(tvRepositories = it.tvRepositories - url) }
                } }
            }, enabled = !s.busy) { Text("Remove") }
        }
    }
    val total = eligible + s.settings.tvRepositories.size
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(sendAddons && total > 0, { sendAddons = it }, enabled = total > 0)
        Text("Send $eligible addons and ${s.settings.tvRepositories.size} repositories")
    }
    if (s.settings.debrid.isNotEmpty()) {
        Text("Select the active TV provider to send all stored Debrid keys.", color = TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (entry in s.settings.debrid.keys) {
                FilterChip(provider == entry, { provider = if (provider == entry) null else entry },
                    { Text(entry.displayName) })
            }
        }
    }
    Button({
        scope.launch { s.task("The TV did not accept the setup. Check its sharing permissions.") {
            val config = s.settings.tvConfig(sendAddons && total > 0, provider)
            val result = s.tv.push(config)
            report("TV accepted setup. Added ${result.addonsAdded} addons and ${result.reposAdded} repositories." +
                if (result.debridUpdated) " Debrid settings updated." else "")
            provider = null
            sendAddons = false
        } }
    }, enabled = connected && !s.busy && ((sendAddons && total > 0) || provider != null)) {
        Text("Send setup", color = LocalContentColor.current)
    }
}

@Composable
private fun ReceiverControls(s: Session, network: Lan?) {
    val server = s.receiver
    val scope = rememberCoroutineScope()
    Text("Pair a phone to control this desktop. Use only on a trusted network. Other devices can see the service and LAN traffic is unencrypted.",
        color = TextSecondary)
    if (server != null) Text("Close this panel to allow remote control.", color = GoldAccent)
    if (server == null) {
        if (network != null) Button({
            scope.launch { s.task("Cannot start the receiver. Check port 47831 and the network adapter.") {
                s.startReceiver(network)
            } }
        }, enabled = !s.busy) { Text("Start receiver", color = LocalContentColor.current) }
    } else {
        val pin by server.pin.collectAsState()
        val clients by server.connected.collectAsState()
        val host = server.lan.address.hostAddress
        val matrix = remember(pin, server) { pairingMatrix(host, server.info.port, pin) }
        Text("$host:${server.info.port}   ·   $clients connected", style = AppTypography.titleSmall)
        if (server.unavailable.isNotEmpty())
            Text("${server.unavailable.joinToString()} unavailable. Use the address or QR code.", color = GoldAccent)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Canvas(Modifier.size(152.dp).background(Color.White)) {
                val scale = (size.width / matrix.width).toInt().coerceAtLeast(1).toFloat()
                val offset = ((size.width - matrix.width * scale) / 2).toInt().toFloat()
                for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
                    if (matrix[x, y]) drawRect(Color.Black, Offset(offset + x * scale, offset + y * scale), Size(scale, scale))
                }
            }
            Column {
                Text(pin, style = AppTypography.titleLarge)
                Text("Valid for five minutes", color = TextSecondary)
                TextButton({ scope.launch { server.rotatePin() } }) { Text("New PIN") }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(s.allowTvConfig, { s.allowTvConfig = it })
            Text("Allow the next setup transfer, including addons and account keys")
        }
        OutlinedButton({
            scope.launch { s.task("Receiver shutdown failed.") { s.stopReceiver() } }
        }, enabled = !s.busy) { Text("Stop receiver") }
    }
    for (controller in s.settings.tvControllers) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(controller.name, Modifier.weight(1f), maxLines = 1)
            TextButton({
                scope.launch { s.task("Could not revoke access.") {
                    s.update { it.copy(tvControllers = it.tvControllers - controller) }
                } }
            }, enabled = !s.busy) { Text("Revoke", color = GoldAccent) }
        }
    }
}
