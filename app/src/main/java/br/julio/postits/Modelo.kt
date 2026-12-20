package br.julio.postits

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.UUID

/**
 * Um post-it = um processo acompanhado.
 *
 * etapaAtual é o índice (base 0) em [etapas]; -1 = nenhuma marcada.
 * Etapas antes da atual contam como feitas; depois dela, como futuras.
 * data é ISO (aaaa-mm-dd): a data da última mudança.
 * subtitulo aparece como "Instrumento" (o nome usado no programa do computador).
 */
data class Postit(
    val id: String = UUID.randomUUID().toString(),
    val numero: String = "",
    val subtitulo: String = "",
    val etapas: List<String> = emptyList(),
    val etapaAtual: Int = -1,
    val tramite: String = "",
    val data: String = hojeIso(),
    val cor: String = Cores.AMARELO,
    /** Id de cada etapa, pelo nome: mantém os ids que vieram do programa do computador. */
    val idsEtapas: Map<String, String> = emptyMap(),
    /** Id da pasta (grupo) em que o post-it está, ou null = sem grupo. */
    val grupo: String? = null,
    /** Ids dos marcadores (bandeirinhas) colados neste post-it. */
    val marcadores: List<String> = emptyList(),
    /** Campos que o app não usa mas devolve intactos na exportação (ex.: "fixado"), em JSON. */
    val extras: String = "",
    /** Quando mudou pela última vez (ms desde 1970), aqui ou noutro aparelho; 0 = ainda sem data. Ver SINCRONIZACAO. */
    val mod: Long = 0,
) {
    /** Índice válido da etapa atual, ou -1. */
    val atualSeguro: Int get() = if (etapaAtual in etapas.indices) etapaAtual else -1
}

object Cores {
    const val AMARELO = "#ffe873"

    /** Paleta pronta de cores de post-it (nome, hex): a mesma do programa do computador. */
    val PALETA = listOf(
        "Amarelo" to AMARELO,
        "Laranja" to "#ffc078",
        "Rosa" to "#ffb3c7",
        "Lilás" to "#d7bdf5",
        "Azul" to "#a8d8f5",
        "Menta" to "#b2f0d8",
        "Verde" to "#c8ec9c",
    )

    /** Cores da paleta antiga do celular (1.0 e 1.1) → a equivalente do computador. */
    val ANTIGAS = mapOf(
        "#ffc074" to "#ffc078", "#ffa9c6" to "#ffb3c7", "#d3b8ff" to "#d7bdf5",
        "#a6d6ff" to "#a8d8f5", "#bdeb8f" to "#c8ec9c", "#9fead3" to "#b2f0d8",
    )

    /** Fita das pastas: mais vivas que o papel, para destacar na pasta parda. */
    const val FITA = "#f2b632"
    val FITAS = listOf(
        "Azul" to "#5aa9e6", "Coral" to "#f4845f", "Mostarda" to FITA, "Verde" to "#6cc08b",
        "Lilás" to "#b48ee0", "Rosa" to "#ef6f9a", "Cinza" to "#8d99ae",
    )

    /** Cores das bandeirinhas (marcadores). */
    const val MARCADOR = "#e03131"
    val MARCADORES = listOf(
        "#e03131", "#f08c00", "#1c7ed6", "#7048e8", "#2f9e44", "#0c8599", "#c2255c", "#5c940d",
    )

    fun nome(hex: String, paleta: List<Pair<String, String>> = PALETA): String =
        paleta.firstOrNull { it.second.equals(hex, true) }?.first ?: "Cor livre"

    /** "#rrggbb" válido? (a regra do computador; o resto vira a cor padrão) */
    fun valida(hex: String?): Boolean = hex != null && Regex("^#[0-9a-fA-F]{6}$").matches(hex)

    fun parse(hex: String): Int = runCatching {
        android.graphics.Color.parseColor(normalizar(hex))
    }.getOrDefault(android.graphics.Color.parseColor(AMARELO))

    /** Aceita "ffe873", "#FFE873", "#fe7" e devolve "#ffe873". Inválido → amarelo. */
    fun normalizar(hex: String?, padrao: String = AMARELO): String {
        var h = (hex ?: "").trim().removePrefix("#").lowercase()
        if (h.length == 3) h = h.map { "$it$it" }.joinToString("")
        if (h.length == 8) h = h.substring(2) // descarta alfa (aarrggbb)
        return if (h.length == 6 && h.all { it in "0123456789abcdef" }) "#$h" else padrao
    }

    fun paraHex(cor: Int): String = String.format("#%06x", cor and 0xFFFFFF)
}

const val FORMATO_DATA_ISO = "yyyy-MM-dd"
private val FMT_CURTO = DateTimeFormatter.ofPattern("dd/MM")
private val FMT_LONGO = DateTimeFormatter.ofPattern("dd/MM/yyyy")

fun hojeIso(): String = LocalDate.now().toString()

fun dataCurta(iso: String): String = runCatching { LocalDate.parse(iso).format(FMT_CURTO) }.getOrDefault(iso)
fun dataLonga(iso: String): String = runCatching { LocalDate.parse(iso).format(FMT_LONGO) }.getOrDefault(iso)

object Fluxos {
    /** Fluxo padrão quando o arquivo não traz um: o mesmo do computador (o usuário pode trocar no editor). */
    val PADRAO = listOf("Protocolo", "Análise", "Ajustes", "Assinatura", "Fim")
}

/** Id curto no estilo do programa do computador: prefixo + tempo + acaso, em base 36. */
fun novoId(prefixo: String): String =
    prefixo + java.lang.Long.toString(System.currentTimeMillis(), 36) +
        java.lang.Long.toString((Math.random() * 36.0 * 36 * 36 * 36).toLong(), 36)

/** Uma pasta: agrupa post-its, com o nome escrito numa fita colorida. */
data class Grupo(
    val id: String = novoId("g"),
    val nome: String = "Novo grupo",
    val cor: String = Cores.FITA,
    val recolhido: Boolean = false,
    val extras: String = "",
    val mod: Long = 0,
)

/** Uma bandeirinha adesiva que se cola nos post-its (Urgente, Prazo…). */
data class Marcador(
    val id: String = novoId("m"),
    val nome: String = "Novo marcador",
    val cor: String = Cores.MARCADOR,
    val extras: String = "",
    val mod: Long = 0,
)

object Marcadores {
    const val MAX_NOME = 30
    val PADRAO = listOf(
        Marcador("m-urgente", "Urgente", "#e03131"),
        Marcador("m-prazo", "Prazo", "#f08c00"),
        Marcador("m-aguardando", "Aguardando", "#1c7ed6"),
        Marcador("m-importante", "Importante", "#7048e8"),
        Marcador("m-revisar", "Revisar", "#2f9e44"),
    )
}

/** Tudo o que fica guardado: o mesmo conteúdo do dados.json do computador. */
data class Dados(
    val postits: List<Postit> = emptyList(),
    val grupos: List<Grupo> = emptyList(),
    val marcadores: List<Marcador> = Marcadores.PADRAO,
    val fluxoPadrao: List<String> = Fluxos.PADRAO,
    /** Outros campos da raiz (config do computador e o que vier no futuro), em JSON. */
    val raiz: String = "",
    /** Quando [fluxoPadrao] mudou (ms). */
    val fluxoMod: Long = 0,
    /** Itens apagados: id → quando (ms). Post-its, pastas e marcadores dividem o mapa (prefixos diferentes). */
    val apagados: Map<String, Long> = emptyMap(),
    /** Quando a ordem de cada lista ("postits", "grupos", "marcadores") mudou (ms). */
    val ordemMod: Map<String, Long> = emptyMap(),
) {
    fun grupo(id: String?): Grupo? = id?.let { i -> grupos.firstOrNull { it.id == i } }
    fun marcadoresDe(p: Postit): List<Marcador> = marcadores.filter { it.id in p.marcadores }

    /** As regras do programa do computador: pasta e marcadores precisam existir. */
    fun normalizada(): Dados {
        val idsG = grupos.map { it.id }.toSet()
        val idsM = marcadores.map { it.id }.toSet()
        return copy(postits = postits.map { p ->
            val g = p.grupo?.takeIf { it in idsG }
            val m = p.marcadores.distinct().filter { it in idsM }
            if (g == p.grupo && m == p.marcadores) p else p.copy(grupo = g, marcadores = m)
        })
    }
}

/** Dados de partida, usados só na primeira abertura do app: os mesmos exemplos fictícios do computador. */
fun dadosIniciais(): List<Postit> {
    val d = hojeIso()
    val fluxo = Fluxos.PADRAO
    return listOf(
        Postit(
            numero = "12.345/2026", subtitulo = "1º Termo Aditivo ao Contrato 018/2026",
            etapas = listOf("Protocolo", "Jurídico", "Assinaturas", "Fim"), etapaAtual = 1,
            tramite = "Em análise no Jurídico", data = d,
        ),
        Postit(
            numero = "3.210/2026", subtitulo = "Contrato de Manutenção 007/2026",
            etapas = fluxo, etapaAtual = fluxo.indexOf("Ajustes"),
            tramite = "Corrigido, falta enviar para assinatura", data = d,
        ),
        Postit(
            numero = "3.457/2026", subtitulo = "Convênio de Cooperação 002/2026",
            etapas = fluxo, etapaAtual = fluxo.indexOf("Ajustes"),
            tramite = "Corrigido, falta enviar para assinatura", data = d,
        ),
        Postit(
            numero = "2.981/2026", subtitulo = "Ata de Registro de Preços 011/2026",
            etapas = fluxo, etapaAtual = fluxo.indexOf("Assinatura"),
            tramite = "Aguardando assinatura das partes", data = d,
        ),
        Postit(
            numero = "27.604/2025", subtitulo = "2º Termo Aditivo ao Contrato 044/2025",
            etapas = fluxo, etapaAtual = fluxo.indexOf("Protocolo"),
            tramite = "Aguardando análise jurídica", data = d,
        ),
    )
}
