package app.atelier.maitres.ui.settings

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.atelier.maitres.R
import app.atelier.maitres.data.Career
import app.atelier.maitres.ui.studio.MusicVolumeSlider
import app.atelier.maitres.ui.theme.CartelStyle
import app.atelier.maitres.ui.theme.Fraunces
import app.atelier.maitres.ui.theme.LocalPlayColors
import app.atelier.maitres.ui.theme.Play

/**
 * Tous les réglages du jeu au même endroit, ouverts depuis l'accueil, les toiles ou l'atelier :
 * bruits du pinceau, musique et son volume, visite guidée, contact et confidentialité.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(career: Career, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val colors = LocalPlayColors.current
    val soundOn by career.soundFlow.collectAsState()
    val musicOn by career.musicFlow.collectAsState()
    var about by remember { mutableStateOf(false) }
    val tourDone = stringResource(R.string.settings_tour_done)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.background,
    ) {
        Column(Modifier.padding(horizontal = 22.dp).padding(bottom = 28.dp)) {
            Text(
                stringResource(R.string.settings),
                fontFamily = Fraunces,
                fontWeight = FontWeight.Black,
                fontSize = 24.sp,
                color = colors.ink,
                modifier = Modifier.padding(bottom = 6.dp).semantics { heading() },
            )
            SwitchRow(Icons.AutoMirrored.Outlined.VolumeUp, stringResource(R.string.settings_sound), soundOn) { career.soundOn = it }
            SettingsDivider()
            SwitchRow(Icons.Outlined.MusicNote, stringResource(R.string.settings_music), musicOn) { on ->
                career.musicOn = on
                // Demander la musique, c'est aussi vouloir du son.
                if (on && !career.soundOn) career.soundOn = true
            }
            MusicVolumeSlider(career, Modifier.padding(start = 36.dp, bottom = 4.dp), showTitle = false)
            SettingsDivider()
            LinkRow(Icons.AutoMirrored.Outlined.HelpOutline, stringResource(R.string.settings_tour)) {
                career.tourRequested = true
                Toast.makeText(context, tourDone, Toast.LENGTH_LONG).show()
                onDismiss()
            }
            SettingsDivider()
            LinkRow(Icons.Outlined.MailOutline, stringResource(R.string.report_problem)) {
                runCatching { uriHandler.openUri(SUPPORT_URL) }
            }
            SettingsDivider()
            LinkRow(Icons.Outlined.Info, stringResource(R.string.settings_about)) { about = true }
        }
    }
    if (about) AboutDialog(onDismiss = { about = false })
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(color = LocalPlayColors.current.dots)
}

@Composable
private fun SwitchRow(icon: ImageVector, label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val colors = LocalPlayColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Switch) { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = colors.kraft, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = colors.ink, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(checkedTrackColor = Play.Coral, checkedThumbColor = androidx.compose.ui.graphics.Color.White),
        )
    }
}

@Composable
private fun LinkRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    val colors = LocalPlayColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
    ) {
        Icon(icon, contentDescription = null, tint = colors.kraft, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = colors.ink, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = colors.kraft)
    }
}

/** Version, confidentialité, contact et crédits : ce qu'un utilisateur (et la Play Console) s'attend à trouver. */
@Composable
fun AboutDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }
    fun open(url: String) {
        runCatching { uriHandler.openUri(url) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Outlined.Palette, contentDescription = null) },
        title = { Text(stringResource(R.string.app_name)) },
        text = {
            Column {
                if (version.isNotEmpty()) {
                    Text(stringResource(R.string.version, version), style = CartelStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.padding(top = 12.dp))
                }
                Text(
                    stringResource(R.string.about_text),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.padding(top = 8.dp))
                TextButton(onClick = { open(PRIVACY_URL) }) { Text(stringResource(R.string.privacy_policy)) }
                TextButton(onClick = { open(SUPPORT_URL) }) { Text(stringResource(R.string.report_problem)) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

private const val PRIVACY_URL = "https://github.com/loucoumepixel/atelier-des-maitres/blob/main/docs/confidentialite.md"

// Une adresse e-mail plutôt que la page GitHub : pas de compte à créer, ni de site réservé
// aux plus de 13 ans derrière le bouton (règles Google Play Familles).
private const val SUPPORT_URL = "mailto:loucoumeinteractive@gmail.com?subject=Atelier%20des%20Ma%C3%AEtres"
