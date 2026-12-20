package br.julio.postits

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class Modo(val titulo: String) {
    LISTA("Lista"), ETAPAS("Por etapa"), MURAL("Mural"), TEMPO("Por tempo"),
    COMPACTA("Compacta"), PAINEL("Painel")
}

enum class Tema(val titulo: String) { CLARO("Claro"), ESCURO("Escuro"), SISTEMA("Automático") }
data class Preferencias(
    val modo: Modo = Modo.LISTA,
    val tema: Tema = Tema.SISTEMA,
)

fun Postit.etapa() = etapas.getOrNull(atualSeguro)?.trim().orEmpty().ifBlank { "Sem etapa" }

fun Postit.dias(hoje: LocalDate): Long = runCatching {
    ChronoUnit.DAYS.between(LocalDate.parse(data), hoje)
}.getOrDefault(0L)

fun tempo(dias: Long) = when {
    dias < 0 -> "Data futura"
    dias == 0L -> "Hoje"
    dias == 1L -> "Ontem"
    else -> "$dias dias"
}

fun porTempo(lista: List<Postit>, hoje: LocalDate) = lista.sortedByDescending { it.dias(hoje) }

fun porEtapa(lista: List<Postit>, fluxo: List<String> = Fluxos.PADRAO): Map<String, List<Postit>> {
    // Os ids pertencem a cada processo. Compare nomes sem mudar os originais.
    val grupos = lista.groupBy { it.etapa().lowercase() }
    val ordem = fluxo.map { it.trim().lowercase() }
    return grupos.values.sortedBy {
        val nome = it.first().etapa().lowercase()
        when (nome) {
            "sem etapa" -> Int.MAX_VALUE
            "fim" -> Int.MAX_VALUE - 1
            else -> ordem.indexOf(nome).takeIf { i -> i >= 0 } ?: ordem.size
        }
    }.associateBy { it.first().etapa() }
}
