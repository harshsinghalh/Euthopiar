package com.euthopiar.desktop

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.euthopiar.data.profile.ProfileType
import com.euthopiar.ui.icons.LucideIcons
import com.euthopiar.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.skia.Image as SkiaImage

private val avatarColors = listOf(Accent, Color(0xFF00E5FF), Color(0xFFFF9100), Color(0xFFE040FB),
    Color(0xFF00E676), Color(0xFFFFD700), Color(0xFF3D5AFE), Color(0xFFFF4081))

@Composable
private fun ProfileAvatar(id: String, size: Dp, selected: Boolean = false) {
    val image = remember(id) {
        val bytes = checkNotNull(DesktopProfile::class.java.getResourceAsStream("/$id.webp")).use { it.readBytes() }
        SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap()
    }
    val border = if (selected) Modifier.border(2.dp, TextPrimary, CircleShape).padding(4.dp) else Modifier
    Image(image, null, Modifier.size(size).then(border).clip(CircleShape), contentScale = ContentScale.Crop)
}

@Composable
fun ProfileButton(s: Session) {
    var menu by remember { mutableStateOf(false) }
    Box {
        IconButton({ menu = true }, enabled = !s.busy) { ProfileAvatar(s.profile.avatarId, 34.dp) }
        DropdownMenu(menu, { menu = false }) {
            Text(s.profile.name, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = AppTypography.titleSmall)
            if (s.canManage) DropdownMenuItem(text = { Text("Manage profiles") }, onClick = {
                menu = false
                s.manage()
            })
            DropdownMenuItem(text = { Text("Lock and switch profile") }, onClick = {
                menu = false
                s.lock()
            }, leadingIcon = { Icon(LucideIcons.Lock, null) })
        }
    }
}

private fun TextFieldState.validPin() = text.length == 4 && text.all { it in '0'..'9' }

@Composable
private fun PinPrompt(s: Session, target: DesktopProfile, close: () -> Unit) {
    val gate = checkNotNull(s.profiles.gate(target.id))
    val pin = remember { TextFieldState() }
    val scope = rememberCoroutineScope()
    val focus = remember { FocusRequester() }
    var seconds by remember { mutableStateOf(s.profiles.secondsRemaining(target.id)) }
    var wrong by remember { mutableStateOf(false) }
    LaunchedEffect(gate.retryAt) {
        seconds = s.profiles.secondsRemaining(target.id)
        while (seconds > 0) {
            delay(500)
            seconds = s.profiles.secondsRemaining(target.id)
        }
        focus.requestFocus()
    }
    fun submit() {
        if (!pin.validPin() || s.busy || seconds > 0L) return
        scope.launch {
            s.task("Unable to open this profile. Check the vault and try again.") {
                try {
                    wrong = !s.host.enter(s, target.id, pin.text.toString())
                } finally {
                    pin.clearText()
                }
            }
        }
    }
    AlertDialog(onDismissRequest = { if (!s.busy) close() },
        title = { Text("Unlock ${target.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(if (target.id == gate.id) "Enter your four-digit PIN." else "Enter the Master PIN to leave Kids mode.")
                OutlinedSecureTextField(pin, Modifier.fillMaxWidth().focusRequester(focus).onPreviewKeyEvent {
                    if (it.key == Key.Enter && it.type == KeyEventType.KeyDown) { submit(); true } else false
                }, enabled = seconds == 0L, label = { Text("PIN") })
                when {
                    seconds > 0L -> Text("Try again in $seconds seconds.", color = GoldAccent)
                    wrong -> Text("Incorrect PIN. Try again.", color = GoldAccent)
                    pin.text.isNotEmpty() && !pin.validPin() -> Text("Use four digits from 0 to 9.", color = TextSecondary)
                }
                s.warning?.let { Text(it, color = GoldAccent) }
            }
        },
        confirmButton = { Button(::submit, enabled = pin.validPin() && !s.busy && seconds == 0L) { Text("Unlock", color = LocalContentColor.current) } },
        dismissButton = { TextButton(close, enabled = !s.busy) { Text("Cancel") } })
}

@Composable
private fun ProfileEditor(s: Session, original: DesktopProfile?, close: () -> Unit) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(original?.name.orEmpty()) }
    var role by remember { mutableStateOf(original?.type ?: ProfileType.STANDARD) }
    var avatar by remember { mutableStateOf(original?.avatarId ?: "default3") }
    var removePin by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    val pin = remember { TextFieldState() }
    val confirmation = remember { TextFieldState() }
    val changing = pin.text.isNotEmpty() || confirmation.text.isNotEmpty()
    val validPin = !changing || (pin.validPin() && pin.text.contentEquals(confirmation.text))
    val needsMaster = role == ProfileType.KIDS && s.profiles.profile(PRIMARY_ID).pinHash == null
    val canSave = name.isNotBlank() && !needsMaster && validPin && !s.busy
    Column(Modifier.widthIn(max = 510.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)) {
        Text(if (original == null) "Add profile" else "Edit profile", style = AppTypography.displayHero)
        OutlinedTextField(name, { if (it.length <= 20 && it.none(Char::isISOControl)) name = it }, Modifier.fillMaxWidth(),
            singleLine = true, label = { Text("Name") }, suffix = { Text("${name.length}/20") })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            for (i in 1..8) {
                val id = "default$i"
                Box(Modifier.clip(CircleShape).clickable(onClickLabel = "Choose avatar $i") { avatar = id }) {
                    ProfileAvatar(id, 52.dp, avatar == id)
                }
            }
        }
        if (original == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (kind in ProfileType.entries.filterNot { it == ProfileType.ADMIN }) {
                    FilterChip(role == kind, { role = kind }, { Text(kind.displayName) })
                }
            }
        }
        Text("${role.displayName}  ·  ${role.description}", color = TextSecondary)
        if (needsMaster) Text("Set a PIN on the Master profile first. This keeps adult profiles locked.", color = GoldAccent)
        if (original?.pinHash != null && !(original.administrator && s.profiles.hasKids)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(removePin, { removePin = it; pin.clearText(); confirmation.clearText() })
                Text("Remove PIN")
            }
        }
        if (!removePin) {
            Text(if (original?.pinHash != null) "Leave both fields empty to keep the current PIN." else "Optional four-digit PIN",
                color = TextSecondary)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedSecureTextField(pin, Modifier.weight(1f), label = { Text("New PIN") })
                OutlinedSecureTextField(confirmation, Modifier.weight(1f), label = { Text("Confirm PIN") })
            }
            if (!validPin) Text("Enter the same four digits in both fields.", color = GoldAccent)
        }
        s.warning?.let { Text(it, color = GoldAccent) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (original != null && !original.administrator) {
                TextButton({ deleting = true }, enabled = !s.busy) { Text("Delete", color = GoldAccent) }
            }
            Spacer(Modifier.weight(1f))
            TextButton(close, enabled = !s.busy) { Text("Cancel") }
            Button({
                scope.launch {
                    s.task("Could not save this profile. Check the vault and try again.") {
                        check(s.canManage)
                        val draft = ProfileDraft(name, role, avatar, pin.text.toString().ifEmpty { null }, removePin)
                        s.profiles.save(s.profileId, original?.id, draft)
                        pin.clearText()
                        confirmation.clearText()
                        close()
                    }
                }
            }, enabled = canSave) { Text("Save profile", color = LocalContentColor.current) }
        }
    }
    if (deleting && original != null) AlertDialog(onDismissRequest = { deleting = false },
        title = { Text("Delete ${original.name}?") },
        text = { Text("This removes the profile and its saved settings and keys. Its library will no longer be accessible. Local files, including downloads, stay on disk.") },
        confirmButton = {
            Button({
                scope.launch {
                    s.task("Could not delete the profile.") {
                        check(s.canManage)
                        s.profiles.delete(s.profileId, original.id)
                        close()
                    }
                }
            }, enabled = !s.busy) { Text("Delete", color = LocalContentColor.current) }
        },
        dismissButton = { TextButton({ deleting = false }) { Text("Cancel") } })
}

@Composable
fun ProfileStudio(s: Session) {
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<DesktopProfile?>(null) }
    val manage = s.managing && s.canManage
    val accent = avatarColors[s.profile.avatarId.last().digitToInt() - 1]
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(accent.copy(alpha = .08f), Background))),
        contentAlignment = Alignment.Center) {
        if (editing && manage) {
            ProfileEditor(s, selected) { editing = false; selected = null; s.warning = null }
        } else {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(36.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Text("EUTHOPIAR", fontWeight = FontWeight.Bold, letterSpacing = 4.sp, fontSize = 16.sp, color = TextSecondary)
                Text(if (manage) "Manage profiles" else "Who's watching?", style = AppTypography.displayHero)
                FlowRow(Modifier.widthIn(max = 1000.dp), horizontalArrangement = Arrangement.Center,
                    verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    for (p in s.profiles.rows) key(p.id) {
                        val interaction = remember { MutableInteractionSource() }
                        val hovered by interaction.collectIsHoveredAsState()
                        val zoom by animateFloatAsState(if (hovered) 1.05f else 1f, spring(.84f, 445f))
                        Column(Modifier.width(176.dp).scale(zoom).clip(ShapeCard).hoverable(interaction)
                            .clickable(enabled = !s.busy) {
                                s.warning = null
                                when {
                                    manage -> { selected = p; editing = true }
                                    s.profiles.gate(p.id) != null -> selected = p
                                    else -> scope.launch {
                                        s.task("Could not load this profile.") { check(s.host.enter(s, p.id, "")) }
                                    }
                                }
                            }.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            ProfileAvatar(p.avatarId, 124.dp, hovered)
                            Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = AppTypography.titleSmall)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                if (s.profiles.gate(p.id) != null) Icon(LucideIcons.Lock, "PIN protected", Modifier.size(14.dp), tint = TextSecondary)
                                Text(p.type.displayName, color = TextSecondary)
                            }
                        }
                    }
                }
                if (manage) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton({ selected = null; editing = true }, enabled = !s.busy) {
                        Icon(LucideIcons.Plus, null)
                        Text("Add profile")
                    }
                    TextButton(s::lock, enabled = !s.busy) { Text("Lock and switch") }
                    Button(s::back, enabled = !s.busy) { Text("Done", color = LocalContentColor.current) }
                }
                if (s.busy) LinearProgressIndicator(color = Accent)
                s.warning?.let { Text(it, color = GoldAccent) }
            }
            selected?.let { p ->
                if (!manage) PinPrompt(s, p) { selected = null; s.warning = null }
            }
        }
    }
}
