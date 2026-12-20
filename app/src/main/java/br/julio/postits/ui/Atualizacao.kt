package br.julio.postits.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import br.julio.postits.BuildConfig
import br.julio.postits.atualizacao.Atualizador
import java.text.DateFormat
import java.util.Date

/** "Atualizações": versão instalada, ligar e desligar, permissão do Android e instalar já. */
@Composable
fun DialogoAtualizacao(
    estado: Atualizador.Estado,
    aoLigar: (Boolean) -> Unit,
    aoPermitir: () -> Unit,
    aoProcurar: () -> Unit,
    aoInstalar: () -> Unit,
    fechar: () -> Unit,
) {
    val pronta = estado.pronta
    AlertDialog(
        onDismissRequest = fechar,
        title = { Text("Atualizações") },
        text = {
            Column {
                Text("Versão instalada: ${BuildConfig.VERSION_NAME}")
                Text(
                    when {
                        estado.rodando -> "Procurando…"
                        pronta != null -> "A versão ${pronta.nome} já foi baixada."
                        estado.ultima > 0 -> "Está em dia. Última consulta: " +
                            DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(estado.ultima))
                        else -> "Ainda não consultei o GitHub."
                    },
                )
                estado.erro?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth().toggleable(estado.automatica, role = Role.Switch, onValueChange = aoLigar),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Atualizar sozinho", Modifier.weight(1f))
                    Switch(checked = estado.automatica, onCheckedChange = null)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (!estado.permitido)
                        "Falta uma permissão, que se dá uma vez só: toque em Permitir e ligue “Permitir desta fonte” para o Post-its."
                    else "As versões novas são instaladas com o app fechado. Seus post-its e widgets continuam como estão.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            when {
                !estado.permitido -> TextButton(onClick = aoPermitir) { Text("Permitir") }
                pronta != null -> TextButton(onClick = aoInstalar) { Text("Atualizar agora") }
                else -> TextButton(onClick = aoProcurar, enabled = !estado.rodando) { Text("Procurar agora") }
            }
        },
        dismissButton = { TextButton(onClick = fechar) { Text("Fechar") } },
    )
}
