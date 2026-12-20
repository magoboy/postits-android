package br.julio.postits

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * O formato do programa de post-its do computador (~/.config/postits/dados.json).
 * A exportação do celular pode substituir aquele arquivo diretamente, e o app
 * abre o arquivo do computador sem conversão. Ver FORMATO-JSON.md.
 *
 * {
 *   "versao": 1,
 *   "fluxoPadrao": ["Protocolo", "Análise", "Ajustes", "Assinatura", "Fim"],
 *   "config": { … },                       // do computador; o celular só preserva
 *   "grupos": [ { "id": "g…", "nome": "Contratos 2026", "cor": "#5aa9e6", "recolhido": false } ],
 *   "marcadores": [ { "id": "m-urgente", "nome": "Urgente", "cor": "#e03131" }, … ],
 *   "postits": [
 *     { "id": "pmxouc6wz4sp5c", "titulo": "12.345/2026", "subtitulo": "…",
 *       "data": "2026-12-15", "cor": "#ffe873",
 *       "etapas": [ { "id": "emx…", "nome": "Protocolo" }, … ],
 *       "atual": "emx…",                    // id da etapa atual (ou null)
 *       "tramite": "…",
 *       "grupo": "g…",                      // id da pasta (ou null)
 *       "marcadores": ["m-urgente"],        // ids das bandeirinhas
 *       "fixado": null }                    // do computador; preservado
 *   ]
 * }
 *
 * A leitura também é tolerante com outros formatos: lista solta na raiz, nomes de
 * campo em inglês, "numero", etapas como texto, etapa atual por índice ou nome,
 * datas "dd/mm/aaaa".
 */
object FormatoJson {
    const val VERSAO = 1

    /**
     * O que vem de um arquivo. Os "tem…" dizem se o arquivo trazia aquela parte:
     * sem ela, a importação mesclada mantém a que já estava no celular.
     */
    class Arquivo(
        val dados: Dados,
        val temFluxo: Boolean = true,
        val temGrupos: Boolean = true,
        val temMarcadores: Boolean = true,
    ) {
        val postits: List<Postit> get() = dados.postits
        val raiz: String get() = dados.raiz
    }

    class ErroFormato(msg: String) : Exception(msg)

    // Campos do post-it que o app entende (todas as variantes aceitas na leitura).
    private val CAMPOS_NUMERO = arrayOf("titulo", "título", "numero", "número", "processo", "number", "title")
    private val CAMPOS_SUBTITULO = arrayOf("subtitulo", "subtítulo", "instrumento", "descricao", "descrição", "subtitle", "description")
    private val CAMPOS_TRAMITE = arrayOf("tramite", "trâmite", "status", "situacao", "situação", "note", "nota")
    private val CAMPOS_DATA = arrayOf("data", "date", "atualizadoEm", "updatedAt", "modificadoEm")
    private val CAMPOS_COR = arrayOf("cor", "color", "colour")
    private val CAMPOS_ETAPAS = arrayOf("etapas", "steps", "stages", "fluxo")
    private val CAMPOS_ATUAL = arrayOf("atual", "etapaAtual", "current", "currentStep", "currentIndex")
    private val CONHECIDOS: Set<String> = (
        listOf("id", "uuid", "grupo", "marcadores", "mod") + CAMPOS_NUMERO + CAMPOS_SUBTITULO + CAMPOS_TRAMITE +
            CAMPOS_DATA + CAMPOS_COR + CAMPOS_ETAPAS + CAMPOS_ATUAL
        ).toSet()
    private val RAIZ_PROPRIA = setOf(
        "versao", "postits", "formato", "exportadoEm", "fluxoPadrao", "grupos", "marcadores",
        "fluxoMod", "apagados", "ordemMod",
    )
    /** As listas que a sincronização junta item a item (chaves de "ordemMod"). */
    val LISTAS = listOf("postits", "grupos", "marcadores")

    // ------------------------------------------------------------------ escrita

    fun escrever(dados: Dados): String {
        val d = dados.normalizada()
        val extra = objeto(d.raiz)
        val raiz = JSONObject()
            .put("versao", VERSAO)
            .put("fluxoPadrao", JSONArray(d.fluxoPadrao.ifEmpty { Fluxos.PADRAO }))
            .put("config", extra.optJSONObject("config") ?: JSONObject())
        if (d.fluxoMod > 0) raiz.put("fluxoMod", d.fluxoMod)
        extra.keys().forEach { k -> if (k !in RAIZ_PROPRIA && !raiz.has(k)) raiz.put(k, extra.get(k)) }
        // mesma ordem do programa do computador: postits, grupos, marcadores
        raiz.put("postits", JSONArray().apply { d.postits.forEach { put(escreverItem(it)) } })
        raiz.put("grupos", JSONArray().apply { d.grupos.forEach { put(escreverGrupo(it)) } })
        raiz.put("marcadores", JSONArray().apply { d.marcadores.forEach { put(escreverMarcador(it)) } })
        // campos da sincronização: só aparecem quando há algo (um arquivo sem eles volta igual)
        if (d.apagados.isNotEmpty()) raiz.put("apagados", JSONObject().apply { d.apagados.forEach { (id, t) -> put(id, t) } })
        if (d.ordemMod.values.any { it > 0 }) raiz.put("ordemMod", JSONObject().apply { LISTAS.forEach { put(it, d.ordemMod[it] ?: 0L) } })
        // org.json escreve "\/"; a barra pura é JSON válido e mais legível
        return raiz.toString(2).replace("\\/", "/")
    }

    fun escreverGrupo(g: Grupo): JSONObject {
        val o = JSONObject().put("id", g.id).put("nome", g.nome)
            .put("cor", Cores.normalizar(g.cor, Cores.FITA)).put("recolhido", g.recolhido)
        if (g.mod > 0) o.put("mod", g.mod)
        return comExtras(o, g.extras)
    }

    fun escreverMarcador(m: Marcador): JSONObject {
        val o = JSONObject().put("id", m.id).put("nome", m.nome.take(Marcadores.MAX_NOME))
            .put("cor", Cores.normalizar(m.cor, Cores.MARCADOR))
        if (m.mod > 0) o.put("mod", m.mod)
        return comExtras(o, m.extras)
    }

    fun escreverItem(p: Postit): JSONObject {
        val ids = idsDasEtapas(p)
        val etapas = JSONArray()
        p.etapas.forEachIndexed { i, nome -> etapas.put(JSONObject().put("id", ids[i]).put("nome", nome)) }
        val o = JSONObject()
            .put("id", p.id)
            .put("titulo", p.numero)
            .put("subtitulo", p.subtitulo)
            .put("data", p.data)
            .put("cor", Cores.normalizar(p.cor))
            .put("etapas", etapas)
            .put("atual", if (p.atualSeguro >= 0) ids[p.atualSeguro] else JSONObject.NULL)
            .put("tramite", p.tramite)
            .put("grupo", p.grupo ?: JSONObject.NULL)
            .put("marcadores", JSONArray(p.marcadores))
        if (p.mod > 0) o.put("mod", p.mod)
        val extras = objeto(p.extras)
        extras.keys().forEach { k -> if (k !in CONHECIDOS) o.put(k, extras.get(k)) }
        if (!o.has("fixado")) o.put("fixado", JSONObject.NULL)
        return o
    }

    private fun comExtras(o: JSONObject, extras: String): JSONObject {
        val e = objeto(extras)
        e.keys().forEach { k -> if (!o.has(k)) o.put(k, e.get(k)) }
        return o
    }

    /** Reaproveita o id que a etapa já tinha (pelo nome); etapa nova ganha um id estável. */
    fun idsDasEtapas(p: Postit): List<String> {
        val usados = HashSet<String>()
        return p.etapas.mapIndexed { i, nome ->
            val antigo = p.idsEtapas[nome]
            if (antigo != null && usados.add(antigo)) antigo
            else {
                var n = 0
                var novo: String
                do {
                    novo = "e" + Integer.toUnsignedString("${p.id}|$nome|$i|$n".hashCode(), 36)
                    n++
                } while (!usados.add(novo))
                novo
            }
        }
    }

    private fun objeto(json: String): JSONObject =
        if (json.isBlank()) JSONObject() else runCatching { JSONObject(json) }.getOrElse { JSONObject() }

    // ------------------------------------------------------------------ leitura

    fun ler(texto: String): Arquivo {
        val t = texto.trim().removePrefix("\uFEFF")
        var raizExtra = ""
        var raiz = JSONObject()
        val itens: JSONArray = when {
            t.startsWith("[") -> JSONArray(t)
            t.startsWith("{") -> {
                raiz = JSONObject(t)
                val chave = listOf("postits", "postIts", "notas", "notes", "itens", "items", "processos", "cards")
                    .firstOrNull { raiz.optJSONArray(it) != null }
                    ?: throw ErroFormato("Não encontrei a lista de post-its no arquivo.")
                val resto = JSONObject()
                raiz.keys().forEach { k -> if (k != chave && k !in RAIZ_PROPRIA) resto.put(k, raiz.get(k)) }
                if (resto.length() > 0) raizExtra = resto.toString()
                raiz.getJSONArray(chave)
            }
            else -> throw ErroFormato("O arquivo não é JSON.")
        }
        val vistos = HashSet<String>()
        val postits = (0 until itens.length()).mapNotNull { i ->
            itens.optJSONObject(i)?.let { lerItem(it) }
        }.map { p -> if (!vistos.add(p.id)) p.copy(id = Postit().id) else p }

        val fluxo = raiz.optJSONArray("fluxoPadrao")?.let { a ->
            (0 until a.length()).mapNotNull { i -> a.opt(i)?.takeIf { it != JSONObject.NULL }?.toString() }
        }?.takeIf { it.isNotEmpty() }
        val grupos = raiz.optJSONArray("grupos")?.let { a ->
            val ids = HashSet<String>()
            (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { o ->
                Grupo(
                    id = o.texto("id")?.takeIf { it.isNotBlank() && ids.add(it) } ?: novoId("g"),
                    nome = o.texto("nome").orEmpty(),
                    cor = o.texto("cor").takeIf { Cores.valida(it) } ?: Cores.FITA,
                    recolhido = o.optBoolean("recolhido", false),
                    extras = resto(o, "id", "nome", "cor", "recolhido", "mod"),
                    mod = o.tempo("mod"),
                )
            }
        }
        val marcadores = raiz.optJSONArray("marcadores")?.let { a ->
            val ids = HashSet<String>()
            (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { o ->
                Marcador(
                    id = o.texto("id")?.takeIf { it.isNotBlank() && ids.add(it) } ?: novoId("m"),
                    nome = o.texto("nome").orEmpty().take(Marcadores.MAX_NOME),
                    cor = o.texto("cor").takeIf { Cores.valida(it) } ?: Cores.MARCADOR,
                    extras = resto(o, "id", "nome", "cor", "mod"),
                    mod = o.tempo("mod"),
                )
            }
        }
        val dados = Dados(
            postits = postits,
            grupos = grupos ?: emptyList(),
            marcadores = marcadores ?: Marcadores.PADRAO,
            fluxoPadrao = fluxo ?: Fluxos.PADRAO,
            raiz = raizExtra,
            fluxoMod = raiz.tempo("fluxoMod"),
            apagados = tempos(raiz.optJSONObject("apagados")),
            ordemMod = tempos(raiz.optJSONObject("ordemMod")).filterKeys { it in LISTAS },
        ).normalizada()
        return Arquivo(dados, temFluxo = fluxo != null, temGrupos = grupos != null, temMarcadores = marcadores != null)
    }

    private fun resto(o: JSONObject, vararg conhecidos: String): String {
        val r = JSONObject()
        o.keys().forEach { k -> if (k !in conhecidos) r.put(k, o.get(k)) }
        return if (r.length() > 0) r.toString() else ""
    }

    /** Um tempo em ms (número; texto com número também serve). Ausente ou inválido → 0. */
    private fun JSONObject.tempo(chave: String): Long = when (val v = opt(chave)) {
        is Number -> v.toLong().coerceAtLeast(0)
        is String -> v.trim().toLongOrNull()?.coerceAtLeast(0) ?: 0
        else -> 0
    }

    private fun tempos(o: JSONObject?): Map<String, Long> {
        if (o == null) return emptyMap()
        val r = LinkedHashMap<String, Long>()
        o.keys().forEach { k -> o.tempo(k).takeIf { it > 0 }?.let { r[k] = it } }
        return r
    }

    private fun JSONObject.texto(vararg chaves: String): String? {
        for (k in chaves) if (has(k) && !isNull(k)) {
            val v = opt(k)
            if (v is String || v is Number) return v.toString()
        }
        return null
    }

    private class Etapa(val nome: String, val id: String?, val marcadaAtual: Boolean)

    private fun lerItem(o: JSONObject): Postit {
        val etapas = lerEtapas(o)
        val extras = JSONObject()
        o.keys().forEach { k -> if (k !in CONHECIDOS) extras.put(k, o.get(k)) }
        val ids = LinkedHashMap<String, String>()
        etapas.forEach { e -> if (e.id != null && e.nome !in ids) ids[e.nome] = e.id }
        return Postit(
            id = o.texto("id", "uuid")?.takeIf { it.isNotBlank() } ?: Postit().id,
            numero = o.texto(*CAMPOS_NUMERO).orEmpty(),
            subtitulo = o.texto(*CAMPOS_SUBTITULO).orEmpty(),
            etapas = etapas.map { it.nome },
            etapaAtual = lerAtual(o, etapas),
            tramite = o.texto(*CAMPOS_TRAMITE).orEmpty(),
            data = lerData(o.texto(*CAMPOS_DATA)),
            cor = Cores.normalizar(o.texto(*CAMPOS_COR)),
            idsEtapas = ids,
            grupo = o.texto("grupo")?.takeIf { it.isNotBlank() },
            marcadores = o.optJSONArray("marcadores")?.let { a ->
                (0 until a.length()).mapNotNull { i -> a.opt(i)?.takeIf { it is String || it is Number }?.toString() }
            }.orEmpty(),
            extras = if (extras.length() > 0) extras.toString() else "",
            mod = o.tempo("mod"),
        )
    }

    private fun lerEtapas(o: JSONObject): List<Etapa> {
        val arr = CAMPOS_ETAPAS.firstNotNullOfOrNull { o.optJSONArray(it) } ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            when (val v = arr.opt(i)) {
                is String -> Etapa(v.trim(), null, false)
                is JSONObject -> Etapa(
                    nome = (v.texto("nome", "name", "label", "titulo", "title") ?: "").trim(),
                    id = v.texto("id")?.takeIf { it.isNotBlank() },
                    marcadaAtual = v.optBoolean("atual") || v.optBoolean("current") ||
                        v.optString("status").lowercase() in setOf("atual", "current"),
                )
                else -> null
            }
        }
    }

    private fun lerAtual(o: JSONObject, etapas: List<Etapa>): Int {
        // 1) campo explícito: id da etapa (computador), índice ou nome
        for (k in CAMPOS_ATUAL) {
            if (!o.has(k) || o.isNull(k)) continue
            when (val v = o.opt(k)) {
                is Number -> return v.toInt().takeIf { it in etapas.indices } ?: -1
                is String -> {
                    val s = v.trim()
                    etapas.indexOfFirst { it.id == s }.takeIf { it >= 0 }?.let { return it }
                    s.toIntOrNull()?.let { return it.takeIf { i -> i in etapas.indices } ?: -1 }
                    etapas.indexOfFirst { it.nome.equals(s, ignoreCase = true) }.takeIf { it >= 0 }?.let { return it }
                }
            }
        }
        // 2) etapa marcada com "atual": true / "status": "atual"
        return etapas.indexOfFirst { it.marcadaAtual }
    }

    private fun lerData(v: String?): String {
        if (v.isNullOrBlank()) return hojeIso()
        val s = v.trim()
        runCatching { return LocalDate.parse(s.take(10)).toString() }
        val m = Regex("""^(\d{1,2})/(\d{1,2})(?:/(\d{2,4}))?""").find(s)
        if (m != null) {
            val (d, mes, a) = m.destructured
            val ano = when {
                a.isEmpty() -> LocalDate.now().year
                a.length == 2 -> 2000 + a.toInt()
                else -> a.toInt()
            }
            runCatching { return LocalDate.of(ano, mes.toInt(), d.toInt()).toString() }
        }
        return hojeIso()
    }
}
