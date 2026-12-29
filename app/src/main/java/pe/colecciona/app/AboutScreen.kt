package pe.colecciona.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pe.colecciona.app.ui.theme.Tone

internal object AppInfo {
    const val PRIVACY = "https://github.com/cponce123com-create/colecciona.pe/blob/main/docs/PRIVACIDAD.md"
    private fun info(context: Context) = context.packageManager.getPackageInfo(context.packageName, 0)
    fun code(context: Context): Long = PackageInfoCompat.getLongVersionCode(info(context))
    fun name(context: Context): String = info(context).versionName.orEmpty()
}

/** Quién hace la app, de dónde salen los datos y qué pasa con la información del usuario. */
@Composable
internal fun AboutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    fun open(address: String) { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(address))) } }
    val privacy by produceState(emptyList<String>()) { value = withContext(Dispatchers.IO) { runCatching { context.assets.open("privacidad.md").bufferedReader().use { it.readLines() }.filter { it.isNotBlank() } }.getOrDefault(emptyList()) } }
    Column(Modifier.page().statusBarsPadding()) {
        Heading("Acerca de la app", onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 32.dp)) {
            Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.colecciona_logo), null, Modifier.size(64.dp).clip(CircleShape))
                Column(Modifier.padding(start = 16.dp)) {
                    Text("Colecciona.pe", style = MaterialTheme.typography.titleLarge)
                    Text("Versión ${remember { AppInfo.name(context) }}", style = MaterialTheme.typography.bodySmall, color = Tone.Soft)
                }
            }
            Part("App independiente")
            Body("Colecciona.pe no pertenece al Banco Central de Reserva del Perú ni a ninguna entidad del Estado, y no los representa. Los datos de cada moneda se toman de sus publicaciones oficiales; en cada ficha está el enlace.")
            TextButton({ open("https://www.bcrp.gob.pe/") }) { Text("Página oficial del BCRP") }
            Part("El escáner")
            Body("Ayuda a identificar el diseño de una moneda. Puede equivocarse, y no sirve para saber si una moneda es auténtica ni cuánto vale.")
            Part("Imágenes y letras")
            Body("Las imágenes del catálogo vienen de publicaciones del BCRP, Colecciones chéveres, Medallas del Perú y fotos propias. El crédito está en la ficha de cada moneda. Las letras Gabarito e Instrument Sans se usan con licencia SIL Open Font.")
            privacy.forEach { line ->
                when { line.startsWith("# ") -> Part(line.drop(2)); line.startsWith("## ") -> Text(line.drop(3), Modifier.padding(top = 14.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall); else -> Body(line) }
            }
            TextButton({ open(AppInfo.PRIVACY) }) { Text("Ver esta política en internet") }
        }
    }
}

@Composable private fun Part(text: String) = Text(text, Modifier.padding(top = 24.dp).semantics { heading() }, style = MaterialTheme.typography.titleMedium)
@Composable private fun Body(text: String) = Text(text, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.bodyMedium, color = Tone.Soft)

/** Primera vez que se abre la app: qué se puede hacer y por dónde empezar. */
@Composable
internal fun WelcomeScreen(onScan: () -> Unit, onAlbum: () -> Unit, onRestore: () -> Unit, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val short = LocalConfiguration.current.screenHeightDp < 700
    Cloth(Modifier.fillMaxSize()) {
        Column(Modifier.page().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 20.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
                Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                    Row(horizontalArrangement = Arrangement.spacedBy((-34).dp)) { listOf("fau-03", "rop-06", "muj-03").forEach { CoinImage(it, Modifier.size(if (short) 92.dp else 128.dp), own = false, described = false) } }
                }
                Text("Tus monedas del Perú, en un álbum", Modifier.fillMaxWidth().padding(top = 8.dp).semantics { heading() }, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                Column(Modifier.padding(top = 22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    Tip(CoinIcons.Scan, "Escanea", "Apunta a tus monedas de colección de un sol y la app te dice cuál es cada una.")
                    Tip(CoinIcons.Gap, "Mira cuáles te faltan", "Cada serie se va llenando, y sabes cuáles tienes repetidas.")
                    Tip(Icons.Default.Share, "Comparte y canjea", "Crea un álbum en imágenes para tus redes.")
                }
            }
            MainButton("Escanear mi primera moneda", Modifier.fillMaxWidth().padding(top = 14.dp), onClick = onScan)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), Arrangement.SpaceEvenly) {
                TextButton(onAlbum) { Text("Ver el álbum") }
                TextButton(onRestore) { Text("Tengo una copia") }
            }
        }
    }
}

@Composable
private fun Tip(icon: ImageVector, title: String, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Hollow(Modifier.size(54.dp)) { Icon(icon, null, tint = Tone.Corn, modifier = Modifier.size(26.dp)) }
        Column(Modifier.padding(start = 16.dp)) { Text(title, style = MaterialTheme.typography.titleSmall); Text(text, style = MaterialTheme.typography.bodyMedium, color = Tone.Soft) }
    }
}
