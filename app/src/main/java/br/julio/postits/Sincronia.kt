package br.julio.postits

import org.json.JSONArray
import org.json.JSONObject

/**
 * As regras da sincronização pelo Google Drive (SINCRONIZACAO.md, comum ao programa do
 * computador): marcar o que mudou a cada salvamento e juntar o arquivo local com o do Drive.
 * Só lógica, sem Android e sem rede: é o que os testes de unidade cobrem.
 */
object Sincronia {
    const val DIA = 24L * 60 * 60 * 1000
    /** Entradas de "apagados" mais velhas que isso são descartadas. */
    const val GUARDAR_APAGADOS = 90 * DIA

    // ------------------------------------------------------------ marcar mudanças

    /**
     * Compara [depois] com a foto do último salvamento ([antes]) e carimba o que mudou com [agora]:
     * item novo ou com texto diferente → mod; id que sumiu → apagados; fluxo → fluxoMod;
     * ids que já existiam trocaram de ordem → ordemMod da lista.
     */
    fun marcar(antes: Dados, depois: Dados, agora: Long): Dados {
        val apagados = HashMap(depois.apagados)
        val ordem = HashMap(depois.ordemMod)

        fun <T> lista(nome: String, a: List<T>, d: List<T>, id: (T) -> String, json: (T) -> JSONObject, carimbar: (T) -> T): List<T> {
            val fotos = a.associate { id(it) to assinatura(json(it)) }
            val idsDepois = d.map(id).toSet()
            a.forEach { if (id(it) !in idsDepois) apagados[id(it)] = agora }
            val comuns = a.map(id).filter { it in idsDepois }
            if (comuns != d.map(id).filter { it in fotos }) ordem[nome] = agora
            return d.map { item ->
                val foto = fotos[id(item)]
                if (foto == null || foto != assinatura(json(item))) carimbar(item) else item
            }
        }

        val postits = lista("postits", antes.postits, depois.postits, { it.id }, FormatoJson::escreverItem) { it.copy(mod = agora) }
        val grupos = lista("grupos", antes.grupos, depois.grupos, { it.id }, FormatoJson::escreverGrupo) { it.copy(mod = agora) }
        val marcadores = lista("marcadores", antes.marcadores, depois.marcadores, { it.id }, FormatoJson::escreverMarcador) { it.copy(mod = agora) }
        // o que existe não está apagado; e o que é velho demais sai do mapa
        (postits.map { it.id } + grupos.map { it.id } + marcadores.map { it.id }).forEach { apagados.remove(it) }
        apagados.entries.removeAll { it.value < agora - GUARDAR_APAGADOS }

        return depois.copy(
            postits = postits, grupos = grupos, marcadores = marcadores,
            fluxoMod = if (antes.fluxoPadrao != depois.fluxoPadrao) agora else depois.fluxoMod,
            apagados = apagados, ordemMod = ordem,
        )
    }

    /** Primeira abertura com esta versão: o que não tem mod recebe [quando] (a data do arquivo local). */
    fun preencherMod(d: Dados, quando: Long): Dados {
        if (d.fluxoMod > 0 && d.postits.all { it.mod > 0 } && d.grupos.all { it.mod > 0 } && d.marcadores.all { it.mod > 0 }) return d
        return d.copy(
            postits = d.postits.map { if (it.mod > 0) it else it.copy(mod = quando) },
            grupos = d.grupos.map { if (it.mod > 0) it else it.copy(mod = quando) },
            marcadores = d.marcadores.map { if (it.mod > 0) it else it.copy(mod = quando) },
            fluxoMod = d.fluxoMod.takeIf { it > 0 } ?: quando,
        )
    }

    // ------------------------------------------------------------ juntar

    class Juntado(
        /** O arquivo local depois da junção (com config e fixado deste aparelho). */
        val json: JSONObject,
        /** Post-its que adotaram o id do Drive na primeira ligação: id antigo → novo. */
        val trocas: Map<String, String>,
    )

    /**
     * Junta o arquivo [local] com o do [drive], como em "Como juntar". [primeiraVez]: este aparelho
     * nunca sincronizou, então post-its com o mesmo número adotam o id do Drive antes de juntar.
     * Não altera os objetos recebidos.
     */
    fun juntar(local: JSONObject, drive: JSONObject, primeiraVez: Boolean): Juntado {
        val loc = JSONObject(local.toString())
        val trocas = LinkedHashMap<String, String>()
        if (primeiraVez) adotarIds(loc, drive, trocas)

        val apagados = HashMap<String, Long>()
        for (fonte in listOf(loc, drive)) {
            val a = fonte.optJSONObject("apagados") ?: continue
            a.keys().forEach { k -> val t = a.optLong(k, 0); if (t > (apagados[k] ?: Long.MIN_VALUE)) apagados[k] = t }
        }

        val res = JSONObject(loc.toString())
        val ordemMod = JSONObject()
        for (nome in FormatoJson.LISTAS) {
            val l = objetos(loc, nome)
            val d = objetos(drive, nome)
            val ids = LinkedHashSet<String>().apply { addAll(l.keys); addAll(d.keys) }
            val ficam = LinkedHashMap<String, JSONObject>()
            for (id in ids) {
                val li = l[id]
                val di = d[id]
                val escolhido = when {
                    li == null -> di!!
                    di == null -> li
                    mod(li) > mod(di) -> li
                    mod(di) > mod(li) -> di
                    assinatura(li) >= assinatura(di) -> li
                    else -> di
                }
                val apagado = apagados[id]
                if (apagado != null) {
                    if (apagado >= mod(escolhido)) continue
                    apagados.remove(id)
                }
                val item = JSONObject(escolhido.toString())
                if (nome == "postits") item.put("fixado", li?.opt("fixado") ?: JSONObject.NULL)
                ficam[id] = item
            }
            val oL = loc.optJSONObject("ordemMod")?.optLong(nome, 0) ?: 0
            val oD = drive.optJSONObject("ordemMod")?.optLong(nome, 0) ?: 0
            val (base, outro) = if (oL > oD) l.keys to d.keys else d.keys to l.keys
            val ordem = base.filter { it in ficam } + outro.filter { it in ficam && it !in base }
            res.put(nome, JSONArray().apply { ordem.forEach { put(ficam[it]) } })
            ordemMod.put(nome, maxOf(oL, oD))
        }
        res.put("ordemMod", ordemMod)
        res.put("apagados", JSONObject().apply { apagados.forEach { (k, v) -> put(k, v) } })

        val fL = loc.optLong("fluxoMod", 0)
        val fD = drive.optLong("fluxoMod", 0)
        val fluxo = if (fL > fD || drive.optJSONArray("fluxoPadrao") == null) loc.optJSONArray("fluxoPadrao")
        else drive.optJSONArray("fluxoPadrao")
        if (fluxo != null) res.put("fluxoPadrao", JSONArray(fluxo.toString()))
        res.put("fluxoMod", maxOf(fL, fD))

        arrumar(res)
        return Juntado(res, trocas)
    }

    /** O que vai para o Drive: o arquivo sem o que é de cada aparelho (config e fixado). */
    fun paraDrive(json: JSONObject): JSONObject {
        val r = JSONObject(json.toString())
        r.remove("config")
        r.optJSONArray("postits")?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.remove("fixado") }
        return r
    }

    /** Post-it local cujo id não está no Drive, mas o número (titulo) sim, passa a usar o id do Drive. */
    private fun adotarIds(loc: JSONObject, drive: JSONObject, trocas: MutableMap<String, String>) {
        val doLocal = objetos(loc, "postits")
        val doDrive = objetos(drive, "postits")
        val porTitulo = LinkedHashMap<String, String>()
        doDrive.forEach { (id, o) ->
            val t = o.optString("titulo").trim()
            if (t.isNotEmpty() && id !in doLocal && t !in porTitulo) porTitulo[t] = id
        }
        val arr = loc.optJSONArray("postits") ?: return
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            if (id in doDrive) continue
            val novo = porTitulo.remove(o.optString("titulo").trim()) ?: continue
            o.put("id", novo)
            trocas[id] = novo
        }
    }

    /** Arrumação final: pasta que não existe → null; só marcadores que existem. Não muda mod. */
    private fun arrumar(res: JSONObject) {
        val grupos = objetos(res, "grupos").keys
        val marcadores = objetos(res, "marcadores").keys
        val arr = res.optJSONArray("postits") ?: return
        for (i in 0 until arr.length()) {
            val p = arr.optJSONObject(i) ?: continue
            val g = p.opt("grupo")
            if (g != null && g != JSONObject.NULL && g.toString() !in grupos) p.put("grupo", JSONObject.NULL)
            val m = p.optJSONArray("marcadores") ?: continue
            val ok = (0 until m.length()).map { m.opt(it) }.filter { it.toString() in marcadores }.distinct()
            if (ok.size != m.length()) p.put("marcadores", JSONArray(ok))
        }
    }

    /** id → objeto, na ordem da lista; itens sem id (ou repetidos) ficam de fora. */
    private fun objetos(raiz: JSONObject, nome: String): LinkedHashMap<String, JSONObject> {
        val r = LinkedHashMap<String, JSONObject>()
        val a = raiz.optJSONArray(nome) ?: return r
        for (i in 0 until a.length()) {
            val o = a.optJSONObject(i) ?: continue
            val id = o.opt("id")?.takeIf { it is String || it is Number }?.toString() ?: continue
            if (id.isNotEmpty() && id !in r) r[id] = o
        }
        return r
    }

    private fun mod(o: JSONObject): Long = o.optLong("mod", 0)

    /** O texto do item para comparar: JSON canônico sem mod e sem fixado. */
    fun assinatura(o: JSONObject): String {
        val c = JSONObject(o.toString())
        c.remove("mod")
        c.remove("fixado")
        return Canonico.texto(c)
    }
}

/**
 * JSON canônico, para os dois aparelhos compararem textos e chegarem ao mesmo resultado:
 * sem espaços, chaves em ordem (comparação simples de texto, em todos os níveis) e os
 * mesmos escapes de JSON.stringify do JavaScript.
 */
object Canonico {
    fun texto(v: Any?): String = StringBuilder().also { escrever(it, v) }.toString()

    private fun escrever(sb: StringBuilder, v: Any?) {
        when (v) {
            null, JSONObject.NULL -> sb.append("null")
            is JSONObject -> {
                sb.append('{')
                v.keys().asSequence().toList().sorted().forEachIndexed { i, k ->
                    if (i > 0) sb.append(',')
                    texto(sb, k); sb.append(':'); escrever(sb, v.opt(k))
                }
                sb.append('}')
            }
            is JSONArray -> {
                sb.append('[')
                for (i in 0 until v.length()) { if (i > 0) sb.append(','); escrever(sb, v.opt(i)) }
                sb.append(']')
            }
            is String -> texto(sb, v)
            is Boolean, is Int, is Long, is Short, is Byte, is java.math.BigInteger -> sb.append(v.toString())
            is Number -> {
                val d = v.toDouble()
                if (d.isFinite() && d == Math.rint(d) && Math.abs(d) < 1e15) sb.append(d.toLong()) else sb.append(v.toString())
            }
            else -> texto(sb, v.toString())
        }
    }

    private fun texto(sb: StringBuilder, s: String) {
        sb.append('"')
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c == '"' -> sb.append("\\\"")
                c == '\\' -> sb.append("\\\\")
                c == '\b' -> sb.append("\\b")
                c == '\u000C' -> sb.append("\\f")
                c == '\n' -> sb.append("\\n")
                c == '\r' -> sb.append("\\r")
                c == '\t' -> sb.append("\\t")
                c < ' ' -> sb.append(String.format("\\u%04x", c.code))
                Character.isHighSurrogate(c) && i + 1 < s.length && Character.isLowSurrogate(s[i + 1]) -> {
                    sb.append(c).append(s[i + 1]); i++
                }
                Character.isSurrogate(c) -> sb.append(String.format("\\u%04x", c.code))
                else -> sb.append(c)
            }
            i++
        }
        sb.append('"')
    }
}
