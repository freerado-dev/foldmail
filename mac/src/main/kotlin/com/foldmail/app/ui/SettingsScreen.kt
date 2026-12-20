package com.foldmail.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import com.foldmail.app.platform.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.foldmail.app.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.foldmail.app.data.AppSettings
import com.foldmail.app.data.NotificationSounds
import com.foldmail.app.data.Notifier
import com.foldmail.app.data.Signature
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.draw.clip

@Composable
fun SettingsScreen(onBack: () -> Unit, modifier: Modifier = Modifier, accounts: List<com.foldmail.app.Account> = emptyList()) {
    val context = LocalContext.current
    val settings = remember(context) { AppSettings.get(context) }
    val dark by settings.dark.collectAsState()
    val notifications by settings.notifications.collectAsState()
    val sound by settings.sound.collectAsState()
    val preview by settings.notificationPreview.collectAsState()
    val remoteImages by settings.remoteImages.collectAsState()
    val senderPhotos by settings.senderPhotos.collectAsState()
    val syncMinutes by settings.syncMinutes.collectAsState()
    var sigAccount by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(-1L) }
    val sigId = accounts.firstOrNull { it.id == sigAccount }?.id ?: accounts.firstOrNull()?.id ?: -1L
    var photoVersion by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var sigOn by remember(sigId) { mutableStateOf(Signature.enabled(context, sigId)) }
    var sigText by remember(sigId) { mutableStateOf(Signature.text(context, sigId)) }
    var sigReplies by remember(sigId) { mutableStateOf(Signature.onReplies(context, sigId)) }
    val photoBitmap = remember(photoVersion, sigId) {
        Signature.photoFile(context, sigId).takeIf { it.exists() }?.let { com.foldmail.app.platform.Img.decodeFile(it) }
    }
    fun pickSigPhoto() {
        val f = com.foldmail.app.platform.Files.pickImage("Fotka do podpisu") ?: return
        if (Signature.savePhoto(context, sigId, f)) photoVersion++
        else com.foldmail.app.platform.Toast.makeText(context, "Fotku sa nepodarilo načítať", com.foldmail.app.platform.Toast.LENGTH_SHORT).show()
    }
    fun setNotifications(on: Boolean) { settings.setNotifications(on) }

    Column(modifier.background(MaterialTheme.colorScheme.background).safeTop()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Späť") }
            Text("Nastavenia", Modifier.padding(start = 4.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding()) {
            Header("Vzhľad")
            ChoiceRow("Svetlá téma", selected = !dark) { settings.setDark(false) }
            ChoiceRow("Tmavá téma", selected = dark) { settings.setDark(true) }
            val soft by settings.soft.collectAsState()
            SwitchRow("Mäkký 3D štýl", "Vypuklé prvky s jemnými tieňmi, chladné sivé plochy a modré bubliny s žiarou.", soft) { settings.setSoft(it) }

            HorizontalDivider(Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.surfaceVariant)
            Header("Gmail (prihlásenie cez Google)")
            Text(
                "Na pridanie Gmail účtu treba vlastný „Desktop“ OAuth klient z Google Cloud Console (Credentials → Create credentials → OAuth client ID → Desktop app). Najjednoduchšie: stiahni jeho JSON súbor a načítaj ho tlačidlom nižšie. Prípadne skopíruj Client ID a Client Secret ručne.",
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            var gId by remember { mutableStateOf(settings.googleClientId.value) }
            var gSecret by remember { mutableStateOf(settings.googleClientSecret.value) }
            androidx.compose.material3.OutlinedTextField(
                gId, { gId = it; settings.setGoogleClient(gId, gSecret) }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                label = { Text("Client ID") }, singleLine = true,
            )
            androidx.compose.material3.OutlinedTextField(
                gSecret, { gSecret = it; settings.setGoogleClient(gId, gSecret) }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                label = { Text("Client Secret") }, singleLine = true,
            )
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.OutlinedButton(onClick = {
                    // The JSON Google offers to download for a Desktop client: {"installed": {"client_id": …, "client_secret": …}}
                    val f = com.foldmail.app.platform.Files.pick(multiple = false, title = "Vyberte JSON súbor z Google Cloud").firstOrNull()
                    val parsed = if (f == null) null else try {
                        val o = org.json.JSONObject(f.readText())
                        val inner = o.optJSONObject("installed") ?: o.optJSONObject("web") ?: o
                        inner.optString("client_id") to inner.optString("client_secret")
                    } catch (_: Exception) { "" to "" }
                    if (parsed == null) {
                        // Cancelled.
                    } else if (parsed.first.isBlank() || parsed.second.isBlank()) {
                        com.foldmail.app.platform.Toast.makeText(context, "V súbore som nenašiel client_id a client_secret", com.foldmail.app.platform.Toast.LENGTH_LONG).show()
                    } else {
                        gId = parsed.first; gSecret = parsed.second
                        settings.setGoogleClient(gId, gSecret)
                        com.foldmail.app.platform.Toast.makeText(context, "Google klient uložený. Teraz pridaj Google účet v bočnom paneli.", com.foldmail.app.platform.Toast.LENGTH_LONG).show()
                    }
                }) { Text("Načítať JSON súbor…") }
                androidx.compose.material3.TextButton(onClick = {
                    com.foldmail.app.platform.Files.openUrl("https://console.cloud.google.com/apis/credentials")
                }) { Text("Otvoriť Google Cloud") }
            }

            HorizontalDivider(Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.surfaceVariant)
            Header("Fotky účtov")
            accounts.forEach { acc -> AccountPhotoRow(acc.name.ifBlank { acc.email }, acc.email) }
            HorizontalDivider(Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.surfaceVariant)
            Header("Podpis (pre každý účet zvlášť)")
            if (accounts.isEmpty()) {
                Text("Najprv pridaj emailový účet.", Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                accounts.forEach { acc ->
                    ChoiceRow(acc.email + if (Signature.enabled(context, acc.id) && acc.id != sigId) "  ✓" else "", selected = acc.id == sigId) { sigAccount = acc.id }
                }
                SwitchRow("Pridávať podpis k odoslaným emailom", null, sigOn) { sigOn = it; Signature.setEnabled(context, sigId, it) }
                if (sigOn) {
                    androidx.compose.material3.OutlinedTextField(
                        sigText, { sigText = it; Signature.setText(context, sigId, it) },
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        label = { Text("Text podpisu") }, minLines = 3, maxLines = 8,
                    )
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (photoBitmap != null) {
                            androidx.compose.foundation.Image(
                                photoBitmap, "Fotka v podpise",
                                Modifier.height(56.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp)),
                            )
                            Spacer(Modifier.width(12.dp))
                        }
                        androidx.compose.material3.OutlinedButton(onClick = { pickSigPhoto() }) {
                            Text(if (photoBitmap == null) "Pridať fotku" else "Zmeniť fotku")
                        }
                        if (photoBitmap != null) {
                            androidx.compose.material3.TextButton(onClick = { Signature.removePhoto(context, sigId); photoVersion++ }) { Text("Odstrániť") }
                        }
                    }
                    SwitchRow("Podpis aj v odpovediach", "Vypni, ak chceš podpis len v nových emailoch.", sigReplies) { sigReplies = it; Signature.setOnReplies(context, sigId, it) }
                }
            }

            HorizontalDivider(Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.surfaceVariant)
            Header("Čítanie emailov")
            SwitchRow("Fotky a ikony odosielateľov", "Profilová fotka (Gravatar) alebo ikona webu firmy namiesto písmena. Na vyhľadanie sa posiela adresa odosielateľa.", senderPhotos) { settings.setSenderPhotos(it) }
            SwitchRow("Načítavať obrázky z internetu", "Vypnutím sa skryjú aj sledovacie pixely; obrázky v prílohách ostanú.", remoteImages) { settings.setRemoteImages(it) }

            HorizontalDivider(Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.surfaceVariant)
            Header("Kontrola pošty")
            listOf(15, 30, 60, 120).forEach { m ->
                ChoiceRow(if (m < 60) "Každých $m minút" else if (m == 60) "Každú hodinu" else "Každé 2 hodiny", selected = syncMinutes == m) {
                    settings.setSyncMinutes(m)
                }
            }

            HorizontalDivider(Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.surfaceVariant)
            Header("Upozornenia")
            val viaScript by settings.notifyViaScript.collectAsState()
            SwitchRow(
                "Upozornenia cez Script Editor",
                "Zapni, ak sa upozornenia FoldMail nezobrazujú. Vždy sa ukážu, ale klik na ne otvorí Script Editor namiesto FoldMail.",
                viaScript,
            ) { settings.setNotifyViaScript(it) }
            SwitchRow("Ukázať náhľad správy v upozornení", "Vypnuté: upozornenie len oznámi nový email, bez odosielateľa a textu na zamknutej obrazovke.", preview) { settings.setNotificationPreview(it) }
            Row(
                Modifier.fillMaxWidth().clickable { setNotifications(!notifications) }.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Upozorniť na nový email")
                    Text(
                        "Pošta sa kontroluje na pozadí v intervale podľa nastavenia vyššie.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = notifications, onCheckedChange = { setNotifications(it) })
            }


            Header("Zvuk upozornenia")
            NotificationSounds.forEach { s ->
                ChoiceRow(s.label, selected = s.key == sound) {
                    settings.setSound(s.key)
                    Notifier.preview(context, s)
                }
            }
            // Installed version, the same number for the Android and Mac apps.
            Text(
                "FoldMail ${System.getProperty("foldmail.version") ?: System.getProperty("jpackage.app-version") ?: "?"}",
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 20.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SwitchRow(title: String, detail: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title)
            if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun Header(text: String) {
    Text(
        text, Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
        style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold,
    )
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, Modifier.padding(start = 4.dp))
    }
}

@Composable
private fun AccountPhotoRow(name: String, email: String) {
    val context = LocalContext.current
    val ver by com.foldmail.app.data.AvatarImages.version.collectAsState()
    fun pick() {
        val f = com.foldmail.app.platform.Files.pickImage("Fotka účtu") ?: return
        if (!com.foldmail.app.data.AvatarImages.saveCustom(context, email, f)) {
            com.foldmail.app.platform.Toast.makeText(context, "Fotku sa nepodarilo načítať", com.foldmail.app.platform.Toast.LENGTH_SHORT).show()
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(name, size = 40.dp, address = email)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(name, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        androidx.compose.material3.OutlinedButton(onClick = { pick() }) {
            Text(if (com.foldmail.app.data.AvatarImages.hasCustom(context, email) || ver < 0) "Zmeniť" else "Pridať")
        }
        if (com.foldmail.app.data.AvatarImages.hasCustom(context, email)) {
            androidx.compose.material3.TextButton(onClick = { com.foldmail.app.data.AvatarImages.removeCustom(context, email) }) { Text("Odstrániť") }
        }
    }
}
