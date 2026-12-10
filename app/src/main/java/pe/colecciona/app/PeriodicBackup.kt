package pe.colecciona.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CancellationException
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val PREFS = "periodic_backup"
private const val WORK = "colecciona_periodic_backup"

/** Creates a new versioned file; it never overwrites an earlier backup. */
class PeriodicBackupWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val folder = prefs.getString("folder", null) ?: return Result.success()
        var created: DocumentFile? = null
        return try {
            val snapshot = CollectionDatabase.get(applicationContext).counts().observeCounts().first().sortedBy { it.coinId }
            val json = BackupFormat.encode(snapshot)
            val digest = MessageDigest.getInstance("SHA-256").digest(json.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 0xff) }
            if (prefs.getString("digest", null) == digest) return Result.success()
            val tree = DocumentFile.fromTreeUri(applicationContext, Uri.parse(folder)) ?: return Result.retry()
            val name = "colecciona-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(8)}.json"
            created = tree.createFile("application/json", name) ?: return Result.retry()
            val stream = applicationContext.contentResolver.openOutputStream(created.uri, "w") ?: error("No se pudo abrir el archivo")
            stream.bufferedWriter(Charsets.UTF_8).use { it.write(json) }
            // Folder may have been changed while the worker was running: don't mark the new folder as backed up.
            if (prefs.getString("folder", null) == folder) prefs.edit().putString("digest", digest).putLong("last_saved", System.currentTimeMillis()).apply()
            Result.success()
        } catch (cancelled: CancellationException) {
            runCatching { created?.delete() }
            throw cancelled
        } catch (_: Exception) {
            runCatching { created?.delete() }
            Result.retry()
        }
    }
}

@Composable
fun PeriodicBackupControls() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var enabled by remember { mutableStateOf(prefs.getString("folder", null) != null) }
    var message by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                prefs.edit().putString("folder", uri.toString()).remove("digest").remove("last_saved").apply()
                val request = PeriodicWorkRequestBuilder<PeriodicBackupWorker>(15, TimeUnit.MINUTES).build()
                WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
                enabled = true
                message = "Carpeta seleccionada. El sistema hará copias cuando detecte cambios. Comprueba que tu proveedor haya terminado de subirlas."
            } catch (_: Exception) { message = "No se pudo habilitar la carpeta. Elige una que permita guardar archivos." }
        }
    }
    Text("Copias periódicas", style = MaterialTheme.typography.titleMedium)
    Text("Elige una carpeta del teléfono o de un proveedor de nube. Se crean archivos nuevos cuando cambia la colección; puedes restaurar uno desde Copia de seguridad. El horario depende de Android y la subida depende del proveedor. No sincroniza cambios entre dispositivos.", style = MaterialTheme.typography.bodyMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { picker.launch(null) }) { Text(if (enabled) "Cambiar carpeta" else "Elegir carpeta") }
        if (enabled) TextButton(onClick = {
            WorkManager.getInstance(context).cancelUniqueWork(WORK)
            prefs.edit().clear().apply()
            enabled = false
            message = "Copias periódicas desactivadas. Los archivos creados permanecen en la carpeta."
        }) { Text("Desactivar") }
    }
    Text(if (enabled) "Activadas · copias locales o en nube según la carpeta" else "Desactivadas", style = MaterialTheme.typography.labelMedium)
    message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
}
