package com.foldmail.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.foldmail.app.data.AppSettings
import com.foldmail.app.data.MailSyncWorker
import com.foldmail.app.data.NotificationSounds
import com.foldmail.app.data.Notifier
import com.foldmail.app.data.Signature
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.launch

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
        Signature.photoFile(context, sigId).takeIf { it.exists() }?.let { android.graphics.BitmapFactory.decodeFile(it.path) }
    }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            if (Signature.savePhoto(context, sigId, uri)) photoVersion++
            else android.widget.Toast.makeText(context, "Fotku sa nepodarilo načítať", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun setNotifications(on: Boolean) {
        settings.setNotifications(on)
        MailSyncWorker.schedule(context, on)
        if (on && Build.VERSION.SDK_INT >= 33 && !Notifier.hasPermission(context)) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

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
                                photoBitmap.asImageBitmap(), "Fotka v podpise",
                                Modifier.height(56.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp)),
                            )
                            Spacer(Modifier.width(12.dp))
                        }
                        androidx.compose.material3.OutlinedButton(onClick = { pickPhoto.launch("image/*") }) {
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
            Header("Kontrola pošty na pozadí")
            listOf(15, 30, 60, 120).forEach { m ->
                ChoiceRow(if (m < 60) "Každých $m minút" else if (m == 60) "Každú hodinu" else "Každé 2 hodiny", selected = syncMinutes == m) {
                    settings.setSyncMinutes(m)
                    if (notifications) MailSyncWorker.schedule(context, true, m)
                }
            }

            HorizontalDivider(Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.surfaceVariant)
            MorningDigestSection()

            HorizontalDivider(Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.surfaceVariant)
            Header("Upozornenia")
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

            Row(
                Modifier.fillMaxWidth().clickable {
                    try {
                        context.startActivity(
                            android.content.Intent(
                                android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                android.net.Uri.parse("package:" + context.packageName),
                            ),
                        )
                    } catch (_: Exception) {
                        context.startActivity(android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                    }
                }.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Povoliť prácu na pozadí")
                    Text(
                        "Bez toho Samsung môže kontrolu pošty pozdržať, keď je apka zatvorená. V nastaveniach batérie ju tiež nedávaj medzi „spiace aplikácie“.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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
                "FoldMail ${try { context.packageManager.getPackageInfo(context.packageName, 0).versionName } catch (_: Exception) { "?" }}",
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
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && !com.foldmail.app.data.AvatarImages.saveCustom(context, email, uri)) {
            android.widget.Toast.makeText(context, "Fotku sa nepodarilo načítať", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(name, size = 40.dp, address = email)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(name, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        androidx.compose.material3.OutlinedButton(onClick = { pick.launch("image/*") }) {
            Text(if (com.foldmail.app.data.AvatarImages.hasCustom(context, email) || ver < 0) "Zmeniť" else "Pridať")
        }
        if (com.foldmail.app.data.AvatarImages.hasCustom(context, email)) {
            androidx.compose.material3.TextButton(onClick = { com.foldmail.app.data.AvatarImages.removeCustom(context, email) }) { Text("Odstrániť") }
        }
    }
}

/** "Ranný súhrn pre Claude": a daily Google Doc on Drive with what needs attention in all mailboxes. */
@Composable
private fun MorningDigestSection() {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    remember(context) { com.foldmail.app.data.MorningDigest.load(context) }
    val digest = com.foldmail.app.data.MorningDigest
    val account by digest.account.collectAsState()
    val status by digest.status.collectAsState()
    val hour by digest.hour.collectAsState()
    val minute by digest.minute.collectAsState()
    var pending by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    fun toast(t: String) = android.widget.Toast.makeText(context, t, android.widget.Toast.LENGTH_LONG).show()

    val consent = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        val email = pending
        if (r.resultCode == android.app.Activity.RESULT_OK && email != null) {
            digest.setAccount(context, email); digest.runNow(context)
        } else toast("Prístup k Google Drive nebol povolený")
        pending = null
    }
    fun authorize(email: String) {
        pending = email
        scope.launch {
            try {
                val r = com.foldmail.app.data.GoogleAuth.authorize(context, email, com.foldmail.app.data.GoogleAuth.DRIVE_FILE_SCOPE)
                val pi = r.pendingIntent
                if (r.hasResolution() && pi != null) {
                    consent.launch(androidx.activity.result.IntentSenderRequest.Builder(pi.intentSender).build())
                } else {
                    digest.setAccount(context, email); digest.runNow(context); pending = null
                }
            } catch (e: Exception) {
                toast("Pripojenie zlyhalo: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringExtra(android.accounts.AccountManager.KEY_ACCOUNT_NAME)?.let { authorize(it) }
    }

    Header("Ranný súhrn pre Claude")
    Text(
        "Každé ráno prejde všetky účty a uloží na tvoj Google Drive dokument „${com.foldmail.app.data.MorningDigest.FILE_NAME}“: " +
            "na čo treba odpovedať, neprečítané, na čo čakáš ty. Claude z neho spraví ranný prehľad. " +
            "Apka vidí na Drive len tento jeden súbor; heslá k účtom z telefónu neodchádzajú.",
        Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (account == null) {
        androidx.compose.material3.OutlinedButton(
            onClick = {
                try {
                    picker.launch(
                        com.google.android.gms.common.AccountPicker.newChooseAccountIntent(
                            com.google.android.gms.common.AccountPicker.AccountChooserOptions.Builder()
                                .setAllowableAccountsTypes(listOf("com.google")).setAlwaysShowAccountPicker(true).build(),
                        ),
                    )
                } catch (e: Exception) { toast("Výber účtu zlyhal: ${e.message ?: e.javaClass.simpleName}") }
            },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        ) { Text("Pripojiť Google Drive") }
    } else {
        Text("Google Drive: $account", Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        listOf(7 to 0, 7 to 30, 7 to 55, 8 to 15).forEach { (h, m) ->
            ChoiceRow("Každý deň o $h:${m.toString().padStart(2, '0')}", selected = hour == h && minute == m) { digest.setTime(context, h, m) }
        }
        if (status.isNotEmpty()) {
            Text(status, Modifier.padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall,
                color = if (status.startsWith("Chyba")) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            androidx.compose.material3.TextButton(onClick = { digest.runNow(context) }) { Text("Odoslať teraz") }
            androidx.compose.material3.TextButton(onClick = { digest.setAccount(context, null); digest.record(context, "") }) { Text("Vypnúť") }
        }
    }
}
