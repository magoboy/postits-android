package br.julio.postits

/**
 * As mesmas ações do programa do computador, como funções puras sobre [Dados]
 * (o Repositorio grava o resultado). Testadas em AcoesTest.
 */
object Acoes {

    /** Insere ou substitui (pelo id). Novos vão para o fim. */
    fun salvarPostit(d: Dados, p: Postit): Dados =
        if (d.postits.any { it.id == p.id }) d.copy(postits = d.postits.map { if (it.id == p.id) p else it })
        else d.copy(postits = d.postits + p)

    fun apagarPostit(d: Dados, id: String): Dados = d.copy(postits = d.postits.filterNot { it.id == id })

    /** Troca de lugar com o vizinho mais próximo da mesma pasta (dir = -1 sobe, 1 desce). */
    fun mover(d: Dados, id: String, dir: Int): Dados {
        val l = d.postits.toMutableList()
        val i = l.indexOfFirst { it.id == id }
        if (i < 0 || dir == 0) return d
        val passo = if (dir < 0) -1 else 1
        val g = l[i].grupo
        var j = i + passo
        while (j in l.indices && l[j].grupo != g) j += passo
        if (j !in l.indices) return d
        l[i] = l[j].also { l[j] = l[i] }
        return d.copy(postits = l)
    }

    /** Toque numa bolinha da linha do tempo: aquela vira a etapa atual, e a data vira hoje. */
    fun marcarEtapa(d: Dados, id: String, etapa: Int, hoje: String = hojeIso()): Dados {
        val p = d.postits.firstOrNull { it.id == id } ?: return d
        if (etapa !in p.etapas.indices || etapa == p.atualSeguro) return d
        return salvarPostit(d, p.copy(etapaAtual = etapa, data = hoje))
    }

    // ------------------------------------------------------------------ pastas

    /** Cria a pasta no fim; se [postitId] vier, o post-it já entra nela. */
    fun criarGrupo(d: Dados, g: Grupo, postitId: String? = null): Dados {
        val n = d.copy(grupos = d.grupos + g)
        return if (postitId == null) n else postitGrupo(n, postitId, g.id)
    }

    fun salvarGrupo(d: Dados, g: Grupo): Dados =
        d.copy(grupos = d.grupos.map { if (it.id == g.id) g else it })

    /** Os post-its ficam; só saem da pasta. */
    fun apagarGrupo(d: Dados, id: String): Dados = d.copy(
        grupos = d.grupos.filterNot { it.id == id },
        postits = d.postits.map { if (it.grupo == id) it.copy(grupo = null) else it },
    )

    fun moverGrupo(d: Dados, id: String, dir: Int): Dados {
        val l = d.grupos.toMutableList()
        val i = l.indexOfFirst { it.id == id }
        val j = i + dir
        if (i < 0 || j !in l.indices) return d
        l[i] = l[j].also { l[j] = l[i] }
        return d.copy(grupos = l)
    }

    fun recolher(d: Dados, id: String, recolhido: Boolean): Dados =
        d.copy(grupos = d.grupos.map { if (it.id == id) it.copy(recolhido = recolhido) else it })

    fun postitGrupo(d: Dados, postitId: String, grupo: String?): Dados {
        val g = grupo?.takeIf { id -> d.grupos.any { it.id == id } }
        return d.copy(postits = d.postits.map { if (it.id == postitId) it.copy(grupo = g) else it })
    }

    // ------------------------------------------------------------------ marcadores e fluxo

    /** Troca a lista inteira; quem foi apagado sai de todos os post-its. */
    fun salvarMarcadores(d: Dados, lista: List<Marcador>): Dados =
        d.copy(marcadores = lista.map { it.copy(nome = it.nome.take(Marcadores.MAX_NOME)) }).normalizada()

    fun alternarMarcador(d: Dados, postitId: String, marcador: String): Dados {
        val p = d.postits.firstOrNull { it.id == postitId } ?: return d
        val m = if (marcador in p.marcadores) p.marcadores - marcador else p.marcadores + marcador
        return salvarPostit(d, p.copy(marcadores = m)).normalizada()
    }

    fun salvarFluxo(d: Dados, fluxo: List<String>): Dados {
        val f = fluxo.map { it.trim() }.filter { it.isNotEmpty() }
        return if (f.isEmpty()) d else d.copy(fluxoPadrao = f)
    }

    /** Post-it novo, como o do computador: etapas do fluxo padrão, na primeira (ou na [etapa]). */
    fun novoPostit(d: Dados, modelo: Postit = Postit(), etapa: Int = 0): Postit {
        val fluxo = d.fluxoPadrao
        return modelo.copy(
            etapas = modelo.etapas.ifEmpty { fluxo },
            etapaAtual = if (modelo.etapas.isEmpty()) etapa.coerceIn(0, (fluxo.size - 1).coerceAtLeast(0)) else modelo.etapaAtual,
        )
    }

    // ------------------------------------------------------------------ importação

    /** Resultado de uma importação: os dados novos e os ids que mudaram (daqui → do arquivo). */
    class Importacao(val dados: Dados, val trocaPostits: Map<String, String>, val trocaGrupos: Map<String, String>)

    private fun chave(s: String) = s.filterNot { it.isWhitespace() }.lowercase()

    /**
     * Junta duas listas: cada item do arquivo corresponde a um daqui pelo id ou, se
     * o id não bater, pela mesma [nome] (o computador e o celular criam ids diferentes
     * para as mesmas coisas). O correspondente é trocado pelo do arquivo; os novos vão
     * para o fim; os daqui sem correspondente ficam.
     */
    private fun <T> juntar(
        atual: List<T>, doArquivo: List<T>, id: (T) -> String, nome: (T) -> String,
    ): Pair<List<T>, Map<String, String>> {
        val livres = atual.toMutableList()
        val troca = HashMap<String, String>()
        val substitui = HashMap<String, T>()
        val novos = ArrayList<T>()
        for (n in doArquivo) {
            val par = livres.firstOrNull { id(it) == id(n) }
                ?: livres.firstOrNull { chave(nome(it)).isNotEmpty() && chave(nome(it)) == chave(nome(n)) }
            if (par == null) { novos += n; continue }
            livres.remove(par)
            substitui[id(par)] = n
            if (id(par) != id(n)) troca[id(par)] = id(n)
        }
        return (atual.map { substitui[id(it)] ?: it } + novos) to troca
    }

    /**
     * substituir = true: fica só o que veio no arquivo (o que o arquivo não trouxer,
     * como o fluxo padrão ou os marcadores de um arquivo antigo, continua o daqui).
     * substituir = false (mesclar): post-its, pastas e marcadores correspondentes são
     * atualizados com os do arquivo, os novos entram e os demais ficam como estão.
     */
    fun importar(atual: Dados, arq: FormatoJson.Arquivo, substituir: Boolean): Importacao {
        val f = arq.dados
        val (postits, trocaP) = juntar(atual.postits, f.postits, { it.id }, { it.numero })
        if (substituir) {
            // atual.copy: os dados da sincronização (apagados, ordemMod, fluxoMod) continuam os deste aparelho
            val d = atual.copy(
                postits = f.postits,
                grupos = if (arq.temGrupos) f.grupos else emptyList(),
                marcadores = if (arq.temMarcadores) f.marcadores else atual.marcadores,
                fluxoPadrao = if (arq.temFluxo) f.fluxoPadrao else atual.fluxoPadrao,
                raiz = f.raiz.ifBlank { atual.raiz },
            )
            return Importacao(d.normalizada(), trocaP, emptyMap())
        }
        val (grupos, trocaG) = if (arq.temGrupos) juntar(atual.grupos, f.grupos, { it.id }, { it.nome })
        else atual.grupos to emptyMap()
        val (marcadores, trocaM) = if (arq.temMarcadores) juntar(atual.marcadores, f.marcadores, { it.id }, { it.nome })
        else atual.marcadores to emptyMap()
        // os post-its que ficaram daqui passam a apontar para as pastas e marcadores do arquivo
        val idsDoArquivo = f.postits.map { it.id }.toSet()
        val ajustados = postits.map { p ->
            if (p.id in idsDoArquivo) p
            else p.copy(grupo = p.grupo?.let { trocaG[it] ?: it }, marcadores = p.marcadores.map { trocaM[it] ?: it })
        }
        val d = atual.copy(
            postits = ajustados,
            grupos = grupos,
            marcadores = marcadores,
            fluxoPadrao = if (arq.temFluxo) f.fluxoPadrao else atual.fluxoPadrao,
            raiz = juntarRaiz(atual.raiz, f.raiz),
        )
        return Importacao(d.normalizada(), trocaP, trocaG)
    }

    /** O que vem do arquivo prevalece; o que só existe aqui é mantido. */
    private fun juntarRaiz(daqui: String, doArquivo: String): String {
        if (doArquivo.isBlank()) return daqui
        val r = runCatching { org.json.JSONObject(daqui) }.getOrElse { org.json.JSONObject() }
        val n = org.json.JSONObject(doArquivo)
        n.keys().forEach { r.put(it, n.get(it)) }
        return r.toString()
    }
}
