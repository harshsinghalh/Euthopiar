package com.euthopiar.desktop

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.euthopiar.ui.theme.*
import kotlinx.coroutines.*

@Composable
internal fun CastBar(s: Session) {
    val current = s.dlna.active ?: return
    val scope = rememberCoroutineScope()
    Surface(Modifier.fillMaxWidth(), color = SurfaceMid) {
        Row(Modifier.padding(horizontal = 32.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(current.device.name + "   ·   " + current.title, Modifier.weight(1f),
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            TextButton({
                scope.launch { s.task("The TV did not confirm playback. Check the TV or try again.") { s.dlna.pauseOrResume() } }
            }, enabled = !s.busy) { Text(if (current.paused) "Resume" else "Pause") }
            TextButton({
                scope.launch { s.task("Stop was not confirmed. Try again or stop playback on the TV.") { s.dlna.stop() } }
            }, enabled = !s.busy) { Text("Stop casting", color = GoldAccent) }
        }
    }
}

@Composable
internal fun CastPicker(s: Session, selection: Selection, dismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var networks by remember { mutableStateOf<List<Lan>>(emptyList()) }
    var network by remember { mutableStateOf<Lan?>(null) }
    var devices by remember { mutableStateOf<List<Renderer>>(emptyList()) }
    var working by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun discover(readNetworks: Boolean) {
        working = true
        devices = emptyList()
        error = null
        try {
            if (readNetworks || network == null) {
                networks = Lan.choices()
                network = networks.singleOrNull()
                if (networks.isEmpty()) error = "No multicast interface found. Check Wi-Fi or Ethernet and try again."
                return
            }
            devices = s.dlna.scan(requireNotNull(network))
            if (devices.isEmpty()) error = "No renderer answered. Check the network, TV sharing and private firewall rules."
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: Exception) {
            System.err.println("event=dlna_discovery_failed cause=" + failure.javaClass.simpleName)
            error = "Discovery failed. Check your connection and select a private network."
            network = null
        } finally { working = false }
    }
    LaunchedEffect(Unit) { discover(true) }
    AlertDialog(onDismissRequest = { if (!s.busy) dismiss() },
        title = { Text("Cast to a TV") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Select a trusted private network. Choosing a TV sends it the title and full stream link, which may contain private tokens.", color = TextSecondary)
                for (lan in networks) {
                    FilterChip(network == lan, { network = lan; devices = emptyList(); error = null },
                        { Text(lan.name + "   ·   " + lan.address.hostAddress) }, enabled = !working && !s.busy)
                }
                if (working || s.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Accent)
                error?.let { Text(it, color = GoldAccent) }
                for (tv in devices) {
                    OutlinedButton({
                        scope.launch {
                            s.task("The TV did not confirm playback. It may not support this stream or codec.") {
                                check(s.canCast(selection))
                                s.dlna.play(tv, selection.item.title, selection.source)
                            }
                            dismiss()
                        }
                    }, enabled = !s.busy, modifier = Modifier.fillMaxWidth()) {
                        Text(tv.name + "   ·   " + tv.endpoint.host, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = {
            Button({ scope.launch { discover(false) } },
                enabled = !working && !s.busy && (network != null || networks.isEmpty())) {
                Text(if (networks.isEmpty()) "Refresh networks" else "Find TVs", color = LocalContentColor.current)
            }
        },
        dismissButton = { TextButton(dismiss, enabled = !s.busy) { Text("Cancel") } })
}
