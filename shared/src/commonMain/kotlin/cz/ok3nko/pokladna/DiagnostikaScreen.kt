package cz.ok3nko.pokladna

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.LoadedCertificate
import cz.ok3nko.eet.crypto.P12Loader
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.eet.model.TrzbaData
import cz.ok3nko.eet.model.TrzbaHlavicka
import cz.ok3nko.eet.odesilani.Priprava
import cz.ok3nko.eet.odesilani.ktorEetOdesilacFactory
import cz.ok3nko.eet.vzory.EetDiagnostika
import cz.ok3nko.eet.xml.EetXml
import cz.ok3nko.pokladna.printing.BlePrinter
import cz.ok3nko.pokladna.printing.EscPos
import cz.ok3nko.pokladna.printing.FoundDevice
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.name
import io.github.vinceglb.filekit.readBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.TimeSource

/**
 * SPIKE – diagnostická obrazovka pro ověření dvou rizik na skutečném zařízení:
 *  1. import legacy .p12 od CA EET a podpis RSA-SHA256 (Android KeyStore / iOS Security),
 *  2. tisk ESC/POS na 58mm tiskárnu přes BLE (Android i iPhone).
 * Plus odeslání testovací tržby na playground FS.
 *
 * R22 / docs/20 kap. 7.3 (O12 A): v release jen ověřovací mód (`overeni=true`), ostrý mód na playground jen
 * v debug. Heslo k .p12 se nikdy nevypisuje do logu.
 */
// SPIKE (docs/09): jedna dlouhá obrazovka záměrně; s `internal` (docs/27) se změnila signatura v baseline detektu.
@Suppress("LongMethod", "CyclomaticComplexMethod")
@Composable
internal fun DiagnostikaScreen() {
    val jeLadici = koinInject<SestaveniInfo>().jeLadici
    val scope = rememberCoroutineScope()
    val log = remember { mutableStateListOf<String>() }
    fun say(s: String) {
        log.add(0, s)
    }

    var p12Bytes by remember { mutableStateOf<ByteArray?>(null) }
    var p12Name by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var cert by remember { mutableStateOf<LoadedCertificate?>(null) }
    var busy by remember { mutableStateOf(false) }
    val devices = remember { mutableStateListOf<FoundDevice>() }

    fun run(label: String, block: suspend () -> Unit) {
        if (busy) return
        busy = true
        scope.launch {
            val mark = TimeSource.Monotonic.markNow()
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                say("✖ $label: ${e::class.simpleName}: ${e.message}")
            } finally {
                say("· $label – ${mark.elapsedNow().inWholeMilliseconds} ms")
                busy = false
            }
        }
    }

    // Bez filtru přípon: Android převádí přípony na MIME typy a .p12/.pfx by mohly být nevybratelné.
    val picker = rememberFilePickerLauncher(
        type = FileKitType.File(),
        onError = { say("✖ Výběr souboru: ${it.message}") },
    ) { file ->
        if (file != null) {
            run("Načtení souboru") {
                val bytes = file.readBytes()
                p12Bytes = bytes
                p12Name = file.name
                say("Vybrán ${file.name} (${bytes.size} B)")
                if (!file.name.lowercase().let { it.endsWith(".p12") || it.endsWith(".pfx") }) {
                    say("⚠ Soubor nemá příponu .p12/.pfx")
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Stánková pokladna – diagnostika", style = MaterialTheme.typography.headlineSmall)
        Text(platformName(), style = MaterialTheme.typography.bodySmall)

        Section("1. Pokladní certifikát (.p12)") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { picker.launch() }) { Text("Vybrat .p12") }
                Text(p12Name.ifEmpty { "nevybráno" }, modifier = Modifier.padding(top = 12.dp))
            }
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Heslo k .p12") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
            )
            Button(enabled = !busy && p12Bytes != null, onClick = {
                run("Import .p12") {
                    // heslo ze stavu hned pryč – po úspěchu, chybě i zrušení (nezůstane v UI ani ve stavu)
                    val heslo = password
                    password = ""
                    val loaded = withContext(Dispatchers.Default) { P12Loader.load(p12Bytes!!, heslo) }
                    cert = loaded
                    say(
                        "✔ Import OK: ${loaded.subject}\n  EIČ: ${loaded.eic}, platnost do: ${loaded.notAfter ?: "?"}\n  úložiště: ${loaded.storage}",
                    )
                }
            }) { Text("Importovat") }
            cert?.let { Text("Načteno: ${it.eic ?: it.subject}", style = MaterialTheme.typography.bodySmall) }
        }

        Section("2. Golden test podpisu (vzor FS)") {
            Text(
                "Podepíše vzorovou zprávu FS a porovná SignatureValue. Funguje s testovacími " +
                    "certifikáty z CAEET_Playground_2026_v1.zip (CZ00000019, CZ683555118, CZ8551015704).",
                style = MaterialTheme.typography.bodySmall,
            )
            Button(enabled = !busy && cert != null, onClick = {
                run("Golden test") {
                    val c = cert!!
                    val v = withContext(Dispatchers.Default) { EetDiagnostika.goldenTest(c) }
                        ?: error("Certifikát ${c.eic} není testovací certifikát ze vzorů FS")
                    say(
                        (if (v.shoda) "✔ SHODA se vzorem FS" else "✖ NESHODA") +
                            " (digest ${if (v.digestOk) "OK" else "chyba"}, podpis ${if (v.podpisOk) "OK" else "chyba"})",
                    )
                }
            }) { Text("Spustit golden test") }
        }

        Section("3. Playground FS") {
            Text(
                "Odešle testovací tržbu 1,00 Kč. POK z playgroundu končí -ff a není platný.",
                style = MaterialTheme.typography.bodySmall,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (jeLadici) {
                    Button(enabled = !busy && cert != null, onClick = {
                        run("Playground – ostrý mód") { sendToPlayground(cert!!, false, jeLadici, ::say) }
                    }) {
                        Text("Ostrý mód")
                    }
                }
                OutlinedButton(enabled = !busy && cert != null, onClick = {
                    run("Playground – ověřovací mód") { sendToPlayground(cert!!, true, jeLadici, ::say) }
                }) {
                    Text("Ověřovací mód")
                }
            }
        }

        Section("4. Tiskárna (Bluetooth LE)") {
            Button(enabled = !busy, onClick = {
                run("Hledání BLE") {
                    devices.clear()
                    val result = BlePrinter.scan(8_000) { list ->
                        devices.clear()
                        devices.addAll(list)
                    }
                    say("Nalezeno ${result.size} BLE zařízení")
                }
            }) { Text("Hledat tiskárny (8 s)") }
            devices.forEach { d ->
                Text(
                    "${d.name}  (${d.rssi} dBm)\n${d.id}",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !busy) {
                            run("Tisk na ${d.name}") {
                                BlePrinter.print(d, EscPos.testReceipt(384, platformName())) { say(it) }
                            }
                        }
                        .padding(vertical = 6.dp),
                )
                HorizontalDivider()
            }
            if (devices.isNotEmpty()) {
                Text(
                    "Klepnutím na zařízení vytisknete testovací účtenku.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        Section("Log") {
            log.take(60).forEach { Text(it, fontFamily = FontFamily.Monospace, fontSize = 12.sp) }
        }
        Spacer(Modifier.height(24.dp))
    }
}

private suspend fun sendToPlayground(
    cert: LoadedCertificate,
    overeni: Boolean,
    jeLadici: Boolean,
    say: (String) -> Unit,
) {
    // R22 (O12 A): ostrý mód na playground jen v debug, v release jen ověřovací zprávy
    check(overeni || jeLadici) { "Ostrý mód je jen v ladicím sestavení" }
    val now = epochSecondsNow()
    val data = TrzbaData(
        eicPopl = cert.eic ?: "CZ00000019",
        idJednotky = 181,
        idPokl = "SPIKE1",
        poradCis = "S$now",
        datTrzby = now,
        celkTrzbaHalere = 100,
    )
    val dataElement = EetXml.dataElement(EetXml.dataAttributes(data)) // Data serializuje spike sám (docs/20 kap. 7.3)
    val hlavicka = TrzbaHlavicka.prvni(now, overeni = if (overeni) true else null)
    val odesilac = SpikeEet.odesilac
    val priprava = withContext(Dispatchers.Default) { odesilac.priprav(cert.signer, hlavicka, dataElement) }
    when (priprava) {
        is Priprava.Chyba -> say("✖ Příprava: ${priprava.druh}: ${priprava.popis}")

        is Priprava.Ok -> {
            val pokus = odesilac.odesli(priprava.zprava, 10_000)
            say("Výsledek (${pokus.durationMillis} ms, ${pokus.requestBytes} B): ${pokus.result}")
        }
    }
}

/** Jeden odesílač playgroundu pro spike (klient EET je v `eet` jeden na proces). */
private object SpikeEet {
    val odesilac by lazy { ktorEetOdesilacFactory(setOf(EetEnvironment.PLAYGROUND)).vytvor(EetEnvironment.PLAYGROUND) }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
