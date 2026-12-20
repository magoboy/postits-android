package br.julio.postits

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class AcoesTest {
    private val g1 = Grupo("g1", "Contratos", "#5aa9e6")
    private val g2 = Grupo("g2", "Atas", "#f4845f")
    private fun p(id: String, grupo: String? = null, vararg m: String) =
        Postit(id = id, numero = "$id/2026", grupo = grupo, marcadores = m.toList(),
            etapas = listOf("A", "B", "C"), etapaAtual = 0, data = "2026-01-01")
    private val base = Dados(
        postits = listOf(p("a", "g1"), p("b"), p("c", "g1", "m-urgente"), p("d", "g2")),
        grupos = listOf(g1, g2),
    )

    @Test fun moverTrocaComOVizinhoDaMesmaPasta() {
        // "a" desce: pula o "b" (sem pasta) e troca com o "c" (mesma pasta)
        assertEquals(listOf("c", "b", "a", "d"), Acoes.mover(base, "a", 1).postits.map { it.id })
        // ninguém da mesma pasta acima: nada muda
        assertSame(base, Acoes.mover(base, "a", -1))
        assertSame(base, Acoes.mover(base, "d", 1))
    }

    @Test fun marcarEtapaMudaADataEIgnoraAMesmaEtapa() {
        val d = Acoes.marcarEtapa(base, "b", 2, "2026-02-03")
        val b = d.postits.first { it.id == "b" }
        assertEquals(2, b.etapaAtual)
        assertEquals("2026-02-03", b.data)
        assertSame(base, Acoes.marcarEtapa(base, "b", 0, "2026-02-03"))
        assertSame(base, Acoes.marcarEtapa(base, "b", 9, "2026-02-03"))
    }

    @Test fun apagarPastaMantemOsPostits() {
        val d = Acoes.apagarGrupo(base, "g1")
        assertEquals(listOf("g2"), d.grupos.map { it.id })
        assertEquals(4, d.postits.size)
        assertTrue(d.postits.none { it.grupo == "g1" })
    }

    @Test fun criarPastaComPostitEMoverPastas() {
        val g = Grupo("g3", "Nova")
        val d = Acoes.criarGrupo(base, g, "b")
        assertEquals("g3", d.postits.first { it.id == "b" }.grupo)
        assertEquals(listOf("g2", "g1", "g3"), Acoes.moverGrupo(d, "g1", 1).grupos.map { it.id })
        assertTrue(Acoes.recolher(d, "g3", true).grupo("g3")!!.recolhido)
    }

    @Test fun apagarMarcadorTiraDeTodosOsPostits() {
        val d = Acoes.salvarMarcadores(base, base.marcadores.filterNot { it.id == "m-urgente" })
        assertTrue(d.postits.all { it.marcadores.isEmpty() })
        val e = Acoes.alternarMarcador(base, "b", "m-prazo")
        assertEquals(listOf("m-prazo"), e.postits.first { it.id == "b" }.marcadores)
        assertEquals(emptyList<String>(), Acoes.alternarMarcador(e, "b", "m-prazo").postits.first { it.id == "b" }.marcadores)
    }

    @Test fun postitNovoUsaOFluxoPadrao() {
        val d = Acoes.salvarFluxo(base, listOf(" Protocolo ", "", "Fim"))
        assertEquals(listOf("Protocolo", "Fim"), d.fluxoPadrao)
        assertSame(d, Acoes.salvarFluxo(d, listOf("  ")))
        val n = Acoes.novoPostit(d, Postit(numero = "1"), etapa = 1)
        assertEquals(listOf("Protocolo", "Fim"), n.etapas)
        assertEquals(1, n.etapaAtual)
    }

    @Test fun lerArquivoSemPastasNemMarcadoresUsaOsPadroes() {
        val arq = FormatoJson.ler("""{"versao":1,"postits":[{"id":"x","titulo":"1","grupo":"sumiu","marcadores":["m-urgente","m-urgente","nao"]}]}""")
        assertFalse(arq.temGrupos); assertFalse(arq.temMarcadores); assertFalse(arq.temFluxo)
        assertEquals(Marcadores.PADRAO, arq.dados.marcadores)
        val x = arq.postits.single()
        assertNull(x.grupo)                       // pasta que não existe → sem grupo
        assertEquals(listOf("m-urgente"), x.marcadores) // sem repetir, só os que existem
    }

    @Test fun escreverNoFormatoDoComputador() {
        val o = JSONObject(FormatoJson.escrever(base))
        // (a ordem das chaves só vale no Android; o org.json dos testes não guarda ordem)
        assertEquals(setOf("versao", "fluxoPadrao", "config", "grupos", "marcadores", "postits"), o.keys().asSequence().toSet())
        val c = o.getJSONArray("postits").getJSONObject(2)
        assertEquals("g1", c.getString("grupo"))
        assertEquals("m-urgente", c.getJSONArray("marcadores").getString(0))
        assertTrue(o.getJSONArray("postits").getJSONObject(1).isNull("grupo"))
        assertTrue(c.has("fixado"))
    }

    @Test fun mesclarCasaPastasPeloNomeEMantemAsDaqui() {
        val doComputador = Dados(
            postits = listOf(p("z", "gc").copy(numero = "b/2026")), // mesmo número do "b"
            grupos = listOf(Grupo("gc", "contratos", "#6cc08b"), Grupo("gn", "Nova", "#8d99ae")),
            marcadores = Marcadores.PADRAO,
        )
        val r = Acoes.importar(base, FormatoJson.Arquivo(doComputador), substituir = false)
        val d = r.dados
        assertEquals(listOf("gc", "g2", "gn"), d.grupos.map { it.id })       // "Contratos" ≈ "contratos"
        assertEquals(mapOf("g1" to "gc"), r.trocaGrupos)
        assertEquals(mapOf("b" to "z"), r.trocaPostits)
        assertEquals("gc", d.postits.first { it.id == "a" }.grupo)           // os daqui seguem a pasta
        assertEquals("gc", d.postits.first { it.id == "z" }.grupo)
        assertEquals(4, d.postits.size)
    }

    @Test fun substituirSemMarcadoresNoArquivoMantemOsDaqui() {
        val meus = base.copy(marcadores = listOf(Marcador("m1", "Meu", "#123456")))
        val arq = FormatoJson.ler("""{"postits":[{"id":"x","titulo":"1"}]}""")
        val d = Acoes.importar(meus, arq, substituir = true).dados
        assertEquals(listOf("x"), d.postits.map { it.id })
        assertEquals(listOf("m1"), d.marcadores.map { it.id })
        assertTrue(d.grupos.isEmpty())
        assertEquals(meus.fluxoPadrao, d.fluxoPadrao)
    }
}
