package br.julio.postits.ui

import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import br.julio.postits.*
import kotlinx.coroutines.delay
import java.time.LocalDate

val LocalPreferencias = compositionLocalOf { Preferencias() }
val LocalAlterar = staticCompositionLocalOf<(Preferencias) -> Unit> { {} }
val LocalEscuro = compositionLocalOf { false }

@Composable
fun hoje(): LocalDate {
    val data by produceState(LocalDate.now()) {
        while (true) {
            delay(60_000)
            value = LocalDate.now()
        }
    }
    return data
}

@Composable
fun ComPreferencias(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("aparencia", Context.MODE_PRIVATE) }
    var atual by remember {
        mutableStateOf(
            Preferencias(
                modo = Modo.entries.find { it.name == prefs.getString("modo", null) } ?: Modo.LISTA,
                tema = Tema.entries.find { it.name == prefs.getString("tema", null) } ?: Tema.SISTEMA,
            )
        )
    }
    val salvar: (Preferencias) -> Unit = remember {
        { nova ->
            atual = nova
            prefs.edit().putString("modo", nova.modo.name).putString("tema", nova.tema.name)
                // o modo vidro saiu na 1.2: apaga o que restou dele
                .remove("vidro").remove("fundo").remove("transparencia").remove("desfoque").apply()
        }
    }
    CompositionLocalProvider(LocalPreferencias provides atual, LocalAlterar provides salvar) {
        TemaPostits(content)
    }
}
