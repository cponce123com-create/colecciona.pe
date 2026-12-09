package pe.colecciona.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = CollectionDatabase.get(applicationContext).counts()
        setContent { MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF365B4B), secondary = Color(0xFF8B642A), surface = Color(0xFFF9F7F0))) { Colecciona(dao) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Colecciona(dao: CollectionDao) {
    val records by dao.observeCounts().collectAsStateWithLifecycle(initialValue = emptyList())
    val counts = remember(records) { records.associate { it.coinId to it.quantity } }
    val scope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("Todas") }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = Catalog.coins.find { it.id == selectedId }
    val owned = Catalog.coins.count { (counts[it.id] ?: 0) > 0 }
    val total = counts.values.sum()
    Scaffold(
        topBar = { TopAppBar(title = { Text(if (selected == null) "Colecciona.pe" else "Detalle de moneda", fontWeight = FontWeight.Bold) }, navigationIcon = {
            if (selected != null) IconButton(onClick = { selectedId = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver") }
        }) }
    ) { padding ->
        if (selected != null) {
            CoinDetail(selected, counts[selected.id] ?: 0, Modifier.padding(padding),
                add = { scope.launch { dao.add(selected.id) } }, remove = { scope.launch { dao.remove(selected.id) } })
        } else {
            val visible = Catalog.coins.filter { coin ->
                val matches = listOf(coin.name, coin.region, coin.year.toString(), coin.number.toString()).any { it.contains(query.trim(), ignoreCase = true) }
                val qty = counts[coin.id] ?: 0
                matches && when (filter) { "Tengo" -> qty > 0; "Me faltan" -> qty == 0; "Repetidas" -> qty > 1; else -> true }
            }
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFE5EDE5)), shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.fillMaxWidth().padding(18.dp)) {
                            Text("TU ÁLBUM PERUANO", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(5.dp))
                            Text(Catalog.series, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text("$owned de ${Catalog.coins.size} diseños  ·  $total monedas")
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(progress = { owned.toFloat() / Catalog.coins.size }, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(6.dp))
                            Text("Tu colección se guarda en este dispositivo", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item { OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Buscar moneda, región o año") }, leadingIcon = { Icon(Icons.Default.Search, null) }) }
                item {
                    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf("Todas", "Tengo", "Me faltan", "Repetidas")) { label -> FilterChip(selected = filter == label, onClick = { filter = label }, label = { Text(label) }) }
                    }
                }
                item { Text("${visible.size} diseños", style = MaterialTheme.typography.labelLarge) }
                if (visible.isEmpty()) item { Text("No encontramos monedas con esos filtros.") }
                items(visible, key = { it.id }) { coin ->
                    val quantity = counts[coin.id] ?: 0
                    Card(Modifier.fillMaxWidth().clickable { selectedId = coin.id }) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text("N.º ${coin.number} · ${coin.year}", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                                Text(coin.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(coin.region, style = MaterialTheme.typography.bodyMedium)
                            }
                            Column { Text(if (quantity > 0) "Tienes $quantity" else "Te falta", color = MaterialTheme.colorScheme.primary); Text("Ver ficha ›", style = MaterialTheme.typography.labelMedium) }
                        }
                    }
                }
                item { Text("Catálogo inicial: Riqueza y Orgullo del Perú. Se incorporarán más series.", style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

@Composable
private fun CoinDetail(coin: Coin, quantity: Int, modifier: Modifier = Modifier, add: () -> Unit, remove: () -> Unit) {
    val context = LocalContext.current
    Column(modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("MONEDA ${coin.number} DE 26", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        Text(coin.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(Catalog.series, style = MaterialTheme.typography.titleMedium)
        HorizontalDivider()
        Text("Región: ${coin.region}\nAño de emisión: ${coin.year}\nDenominación: S/ 1\nMaterial: alpaca\nDiámetro: 25,50 mm\nPeso: 7,32 g\nCanto: estriado", style = MaterialTheme.typography.bodyLarge)
        Text("Imagen de la moneda pendiente de incorporación.", style = MaterialTheme.typography.bodySmall)
        HorizontalDivider()
        Text("En mi colección", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            OutlinedButton(onClick = remove, enabled = quantity > 0) { Text("−") }
            Text("$quantity", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 8.dp))
            Button(onClick = add) { Text("+ Agregar") }
        }
        TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Catalog.source))) }) { Text("Consultar fuente BCRP ↗") }
    }
}
