package br.julio.postits.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import br.julio.postits.drive.Sincronizador
import java.text.DateFormat
import java.util.Date

/** "Sincronizar com Google Drive": entrar, sincronizar agora, sair e a hora da última vez. */
@Composable
fun DialogoSincronia(
    estado: Sincronizador.Estado,
    aoEntrar: () -> Unit,
    aoSincronizar: () -> Unit,
    aoSair: () -> Unit,
    fechar: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text("Sincronizar com Google Drive") },
        text = {
            Column {
                if (!estado.ligado) {
                    Text(
                        "Os post-its ficam guardados numa pasta escondida do seu Google Drive, que só o Post-its " +
                            "acessa, e as mudanças do celular e do computador se juntam sozinhas.\n\n" +
                            "O app pede permissão só para essa pasta: não vê os outros arquivos do seu Drive.",
                    )
                } else {
                    Text(estado.conta?.let { "Conta: $it" } ?: "Ligado à sua conta do Google.")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        when {
                            estado.rodando -> "Sincronizando…"
                            estado.ultima > 0 -> "Última sincronização: " +
                                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(estado.ultima))
                            else -> "Ainda não sincronizou."
                        },
                    )
                    estado.erro?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it, color = MaterialTheme.colorScheme.error)
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Sincroniza ao abrir o app, logo depois de cada mudança e a cada 15 minutos quando há internet.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            if (!estado.ligado) {
                Row {
                    TextButton(onClick = fechar) { Text("Agora não") }
                    TextButton(onClick = aoEntrar) { Text("Entrar com o Google") }
                }
            } else {
                Row {
                    TextButton(onClick = aoSair) { Text("Sair", color = MaterialTheme.colorScheme.error) }
                    if (estado.erro?.contains("Entrar") == true) TextButton(onClick = aoEntrar) { Text("Entrar") }
                    TextButton(onClick = aoSincronizar, enabled = !estado.rodando) { Text("Sincronizar agora") }
                }
            }
        },
        dismissButton = if (estado.ligado) ({ TextButton(onClick = fechar) { Text("Fechar") } }) else null,
    )
}
