package br.julio.postits

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * As contas do widget de resumo: o que está aberto, há quanto tempo cada processo está
 * parado, quantos há em cada etapa e qual pede atenção primeiro. Só lógica, sem Android.
 */
object Resumo {
    /** A partir de quantos dias sem mudança um processo conta como parado. */
    const val DIAS_PARADO = 7

    /** Na última etapa do próprio fluxo = concluído. */
    fun concluido(p: Postit) = p.etapas.isNotEmpty() && p.atualSeguro == p.etapas.lastIndex

    /** Dias desde a última mudança ([Postit.data]); data inválida conta como hoje. */
    fun dias(p: Postit, hoje: LocalDate): Int =
        runCatching { ChronoUnit.DAYS.between(LocalDate.parse(p.data), hoje).toInt() }.getOrDefault(0).coerceAtLeast(0)

    fun urgente(d: Dados, p: Postit) =
        d.marcadoresDe(p).any { it.id == "m-urgente" || it.nome.trim().equals("urgente", ignoreCase = true) }

    /** Uma coluna da esteira: uma etapa do fluxo padrão (ou "Outras"). */
    class Coluna(val nome: String, val postits: List<Postit>, val fim: Boolean)

    class Visao(
        /** Os post-its considerados (todos ou só de uma pasta), na ordem do app. */
        val todos: List<Postit>,
        val abertos: List<Postit>,
        val concluidos: Int,
        val parados: List<Postit>,
        val urgentes: List<Postit>,
        /** Abertos, do mais parado para o menos. */
        val maisParados: List<Postit>,
        /** O que mais pede atenção: urgente primeiro, depois o mais parado. */
        val destaque: Postit?,
        val colunas: List<Coluna>,
        private val diasDe: Map<String, Int>,
    ) {
        fun dias(p: Postit) = diasDe[p.id] ?: 0
        fun parado(p: Postit) = !concluido(p) && dias(p) >= DIAS_PARADO
    }

    fun calcular(d: Dados, grupo: String?, hoje: LocalDate = LocalDate.now()): Visao {
        val todos = if (grupo == null) d.postits else d.postits.filter { it.grupo == grupo }
        val dias = todos.associate { it.id to dias(it, hoje) }
        val abertos = todos.filter { !concluido(it) }
        val parados = abertos.filter { (dias[it.id] ?: 0) >= DIAS_PARADO }
        val urgentes = abertos.filter { urgente(d, it) }
        val maisParados = abertos.sortedByDescending { dias[it.id] ?: 0 }
        val destaque = abertos.sortedWith(
            compareByDescending<Postit> { urgente(d, it) }.thenByDescending { dias[it.id] ?: 0 },
        ).firstOrNull()

        val fluxo = d.fluxoPadrao
        val naEtapa = todos.groupBy { it.etapas.getOrNull(it.atualSeguro) }
        val colunas = fluxo.mapIndexed { i, nome ->
            Coluna(nome, naEtapa[nome].orEmpty(), fim = i == fluxo.lastIndex)
        }.toMutableList()
        val outras = todos.filter { it.etapas.getOrNull(it.atualSeguro) !in fluxo }
        if (outras.isNotEmpty()) colunas += Coluna("Outras", outras, fim = false)

        return Visao(todos, abertos, todos.size - abertos.size, parados, urgentes, maisParados, destaque, colunas, dias)
    }

    /** "12.345/2026" → "12.345/26", para caber num papel pequeno. */
    fun numeroCurto(numero: String): String = numero.replace(Regex("""/(?:19|20)(\d\d)\b"""), "/$1")

    /** "3.210/2026" → "3.210": para quando nem a forma curta cabe. Textos sem número ficam como estão. */
    fun numeroSemAno(numero: String): String =
        if (Regex("""^[\d.\-]+/\d{2,4}$""").matches(numero.trim())) numero.trim().substringBefore('/') else numero

    fun diasTexto(n: Int, longo: Boolean = false): String = when {
        n == 0 -> "hoje"
        longo && n >= DIAS_PARADO -> "parado há $n dias"
        longo -> if (n == 1) "há 1 dia na etapa" else "há $n dias na etapa"
        else -> "$n d"
    }
}
