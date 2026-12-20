package br.julio.postits

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Os casos de teste de SINCRONIZACAO.md e as regras de "Quando um item mudou" e "Como juntar". */
class SincroniaTest {

    private fun p(id: String, mod: Long, titulo: String = id, tramite: String = "", cor: String = "#ffe873") =
        JSONObject().put("id", id).put("titulo", titulo).put("tramite", tramite).put("cor", cor)
            .put("grupo", JSONObject.NULL).put("marcadores", JSONArray()).put("mod", mod)

    private fun arquivo(
        vararg postits: JSONObject,
        apagados: Map<String, Long> = emptyMap(),
        ordem: Long = 0,
        grupos: List<JSONObject> = emptyList(),
    ) = JSONObject()
        .put("versao", 1)
        .put("fluxoPadrao", JSONArray(listOf("A", "B")))
        .put("fluxoMod", 1)
        .put("postits", JSONArray(postits.toList()))
        .put("grupos", JSONArray(grupos))
        .put("marcadores", JSONArray())
        .put("apagados", JSONObject(apagados))
        .put("ordemMod", JSONObject().put("postits", ordem).put("grupos", 0).put("marcadores", 0))

    private fun postits(o: JSONObject): List<JSONObject> =
        o.getJSONArray("postits").let { a -> (0 until a.length()).map { a.getJSONObject(it) } }

    private fun ids(o: JSONObject) = postits(o).map { it.getString("id") }
    private fun item(o: JSONObject, id: String) = postits(o).firstOrNull { it.getString("id") == id }

    // ------------------------------------------------------------ casos da especificação

    @Test fun `computador muda o tramite depois de o celular mudar a cor - fica a versao do computador inteira`() {
        val drive = arquivo(p("p1", 200, tramite = "Na PGM"))
        val local = arquivo(p("p1", 100, cor = "#ffb3c7"))
        val r = Sincronia.juntar(local, drive, false).json
        val p1 = item(r, "p1")!!
        assertEquals("Na PGM", p1.getString("tramite"))
        assertEquals("#ffe873", p1.getString("cor"))
        assertEquals(200L, p1.getLong("mod"))
    }

    @Test fun `computador apaga p2 depois de o celular editar - p2 some`() {
        val drive = arquivo(apagados = mapOf("p2" to 300L))
        val local = arquivo(p("p2", 250))
        val r = Sincronia.juntar(local, drive, false).json
        assertEquals(emptyList<String>(), ids(r))
        assertEquals(300L, r.getJSONObject("apagados").getLong("p2"))
    }

    @Test fun `celular edita p2 depois de o computador apagar - p2 volta com a edicao`() {
        val drive = arquivo(apagados = mapOf("p2" to 300L))
        val local = arquivo(p("p2", 400, tramite = "editado no celular"))
        val r = Sincronia.juntar(local, drive, false).json
        assertEquals("editado no celular", item(r, "p2")!!.getString("tramite"))
        assertFalse(r.getJSONObject("apagados").has("p2"))
    }

    @Test fun `computador cria p3 e celular cria p4 - os dois ficam`() {
        val r = Sincronia.juntar(arquivo(p("p4", 10)), arquivo(p("p3", 10)), false).json
        assertEquals(setOf("p3", "p4"), ids(r).toSet())
    }

    @Test fun `celular move p1 para o fim - a ordem do celular vale`() {
        val drive = arquivo(p("p1", 600, tramite = "x"), p("p2", 600, tramite = "y"), p("p3", 1))
        val local = arquivo(p("p2", 1), p("p3", 1), p("p1", 1), ordem = 500)
        val r = Sincronia.juntar(local, drive, false).json
        assertEquals(listOf("p2", "p3", "p1"), ids(r))
        assertEquals("x", item(r, "p1")!!.getString("tramite")) // os textos do computador valem
        assertEquals(500L, r.getJSONObject("ordemMod").getLong("postits"))
    }

    @Test fun `fixado e config sao do aparelho - ficam aqui e nao vao para o Drive`() {
        val local = arquivo(p("p1", 100).put("fixado", JSONObject().put("x", 10)))
            .put("config", JSONObject().put("tema", "escuro"))
        val drive = arquivo(p("p1", 200, tramite = "novo"))
        val r = Sincronia.juntar(local, drive, false).json
        assertEquals(10, item(r, "p1")!!.getJSONObject("fixado").getInt("x"))
        assertEquals("escuro", r.getJSONObject("config").getString("tema"))
        val sobe = Sincronia.paraDrive(r)
        assertFalse(sobe.has("config"))
        assertFalse(item(sobe, "p1")!!.has("fixado"))
    }

    // ------------------------------------------------------------ outras regras

    @Test fun `empate de mod - os dois lados escolhem a mesma versao`() {
        val a = arquivo(p("p1", 100, tramite = "aaa"))
        val b = arquivo(p("p1", 100, tramite = "bbb"))
        val ab = Sincronia.juntar(a, b, false).json
        val ba = Sincronia.juntar(b, a, false).json
        assertEquals("bbb", item(ab, "p1")!!.getString("tramite"))
        assertEquals("bbb", item(ba, "p1")!!.getString("tramite"))
    }

    @Test fun `os dois lados chegam ao mesmo arquivo`() {
        val comp = arquivo(p("p1", 200, tramite = "c"), p("p3", 50), apagados = mapOf("p9" to 70L), ordem = 10)
        val cel = arquivo(p("p4", 60), p("p1", 100), p("p9", 20), ordem = 30)
        val noCel = Sincronia.paraDrive(Sincronia.juntar(cel, comp, false).json)
        val noComp = Sincronia.paraDrive(Sincronia.juntar(comp, cel, false).json)
        assertEquals(Canonico.texto(noCel), Canonico.texto(noComp))
        assertEquals(listOf("p4", "p1", "p3"), ids(noCel))
    }

    @Test fun `primeira ligacao - post-it com o mesmo numero adota o id do Drive`() {
        val drive = arquivo(p("p1", 100, titulo = "12.345/2026"))
        val local = arquivo(p("local-uuid", 50, titulo = " 12.345/2026 ", tramite = "aqui"), p("p5", 50, titulo = "9/2026"))
        val r = Sincronia.juntar(local, drive, primeiraVez = true)
        assertEquals(listOf("p1", "p5"), ids(r.json).sorted())
        assertEquals(mapOf("local-uuid" to "p1"), r.trocas)
        // depois da primeira vez, números iguais com ids diferentes são post-its diferentes
        assertEquals(3, ids(Sincronia.juntar(local, drive, primeiraVez = false).json).size)
    }

    @Test fun `pasta apagada noutro aparelho - o post-it fica sem pasta e o mod nao muda`() {
        val g = JSONObject().put("id", "g1").put("nome", "Contratos").put("cor", "#5aa9e6").put("recolhido", false).put("mod", 10)
        val local = arquivo(p("p1", 100).put("grupo", "g1").put("marcadores", JSONArray(listOf("m-sumiu"))), grupos = listOf(g))
        val drive = arquivo(p("p1", 100).put("grupo", "g1").put("marcadores", JSONArray(listOf("m-sumiu"))), apagados = mapOf("g1" to 20L))
        val p1 = item(Sincronia.juntar(local, drive, false).json, "p1")!!
        assertTrue(p1.isNull("grupo"))
        assertEquals(0, p1.getJSONArray("marcadores").length())
        assertEquals(100L, p1.getLong("mod"))
    }

    @Test fun `fluxo padrao - vale o de maior fluxoMod`() {
        val local = arquivo().put("fluxoPadrao", JSONArray(listOf("X"))).put("fluxoMod", 50)
        val drive = arquivo().put("fluxoPadrao", JSONArray(listOf("Y"))).put("fluxoMod", 40)
        val r = Sincronia.juntar(local, drive, false).json
        assertEquals("X", r.getJSONArray("fluxoPadrao").getString(0))
        assertEquals(50L, r.getLong("fluxoMod"))
    }

    @Test fun `a juncao gravada e lida de novo nao muda - a proxima sincronizacao nao regrava o Drive`() {
        val d = Dados(
            postits = listOf(
                Postit(id = "p1", numero = "1/2026", etapas = listOf("PGM", "Fim"), etapaAtual = 0, grupo = "g1",
                    marcadores = listOf("m-urgente"), mod = 10),
                Postit(id = "p2", numero = "2/2026", mod = 10),
            ),
            grupos = listOf(Grupo(id = "g1", nome = "A", mod = 10)),
            marcadores = Marcadores.PADRAO.map { it.copy(mod = 10) },
            fluxoMod = 10,
            ordemMod = mapOf("postits" to 5L),
        )
        val local = JSONObject(FormatoJson.escrever(d))
        val drive = Sincronia.paraDrive(JSONObject(FormatoJson.escrever(d.copy(
            postits = listOf(d.postits[1].copy(tramite = "do computador", mod = 20), Postit(id = "p7", numero = "7/2026", mod = 15)),
            apagados = mapOf("p1" to 15L),
        ))))
        val junto = Sincronia.juntar(local, drive, false).json
        assertEquals(listOf("p2", "p7"), ids(junto))
        val relido = JSONObject(FormatoJson.escrever(FormatoJson.ler(junto.toString()).dados))
        assertEquals(Canonico.texto(Sincronia.paraDrive(junto)), Canonico.texto(Sincronia.paraDrive(relido)))
        // e juntar de novo com o próprio resultado não muda nada
        assertEquals(Canonico.texto(junto), Canonico.texto(Sincronia.juntar(relido, Sincronia.paraDrive(junto), false).json))
    }

    // ------------------------------------------------------------ marcar mudanças

    private val base = Dados(
        postits = listOf(
            Postit(id = "p1", numero = "1/2026", mod = 10),
            Postit(id = "p2", numero = "2/2026", mod = 10),
            Postit(id = "p3", numero = "3/2026", mod = 10),
        ),
        grupos = listOf(Grupo(id = "g1", nome = "A", mod = 10)),
        marcadores = Marcadores.PADRAO.map { it.copy(mod = 10) },
        fluxoMod = 10,
    )

    @Test fun `marcar - so o item mudado ganha mod novo`() {
        val depois = base.copy(postits = base.postits.map { if (it.id == "p2") it.copy(tramite = "novo") else it })
        val r = Sincronia.marcar(base, depois, 1000)
        assertEquals(listOf(10L, 1000L, 10L), r.postits.map { it.mod })
        assertEquals(10L, r.fluxoMod)
        assertEquals(null, r.ordemMod["postits"])
    }

    @Test fun `marcar - apagar vai para apagados e criar nao muda a ordem`() {
        val depois = base.copy(
            postits = base.postits.filter { it.id != "p1" } + Postit(id = "p9", numero = "9"),
            grupos = emptyList(),
        )
        val r = Sincronia.marcar(base, depois, 1000)
        assertEquals(mapOf("p1" to 1000L, "g1" to 1000L), r.apagados)
        assertEquals(1000L, r.postits.first { it.id == "p9" }.mod)
        assertEquals(null, r.ordemMod["postits"])
    }

    @Test fun `marcar - mover muda ordemMod e nao muda mod`() {
        val depois = base.copy(postits = base.postits.reversed())
        val r = Sincronia.marcar(base, depois, 1000)
        assertEquals(1000L, r.ordemMod["postits"])
        assertTrue(r.postits.all { it.mod == 10L })
    }

    @Test fun `marcar - fixado nao conta como mudanca e fluxo muda fluxoMod`() {
        val depois = base.copy(
            postits = base.postits.map { if (it.id == "p1") it.copy(extras = """{"fixado":{"x":3}}""") else it },
            fluxoPadrao = listOf("Outro"),
        )
        val r = Sincronia.marcar(base, depois, 1000)
        assertEquals(10L, r.postits.first { it.id == "p1" }.mod)
        assertEquals(1000L, r.fluxoMod)
    }

    @Test fun `marcar - apagados com mais de 90 dias saem`() {
        val agora = 200 * Sincronia.DIA
        val antes = base.copy(apagados = mapOf("pVelho" to 1L, "pNovo" to agora - Sincronia.DIA))
        val r = Sincronia.marcar(antes, antes, agora)
        assertEquals(setOf("pNovo"), r.apagados.keys)
    }

    @Test fun `preencherMod - so o que nao tem mod recebe a data do arquivo`() {
        val d = base.copy(postits = base.postits + Postit(id = "p0"), fluxoMod = 0)
        val r = Sincronia.preencherMod(d, 777)
        assertEquals(777L, r.postits.first { it.id == "p0" }.mod)
        assertEquals(10L, r.postits.first { it.id == "p1" }.mod)
        assertEquals(777L, r.fluxoMod)
    }

    // ------------------------------------------------------------ formato e texto canônico

    @Test fun `o arquivo local guarda e devolve mod, fluxoMod, apagados e ordemMod`() {
        val d = base.copy(apagados = mapOf("p8" to 55L), ordemMod = mapOf("postits" to 66L))
        val lido = FormatoJson.ler(FormatoJson.escrever(d)).dados
        assertEquals(d.postits.map { it.mod }, lido.postits.map { it.mod })
        assertEquals(10L, lido.grupos.single().mod)
        assertEquals(d.marcadores.map { it.mod }, lido.marcadores.map { it.mod })
        assertEquals(10L, lido.fluxoMod)
        assertEquals(mapOf("p8" to 55L), lido.apagados)
        assertEquals(66L, lido.ordemMod["postits"])
        assertEquals("", lido.postits.first().extras.replace("""{"fixado":null}""", ""))
    }

    @Test fun `texto canonico - chaves em ordem e escapes do JSON stringify`() {
        val o = JSONObject().put("b", 1).put("a", "x\"\n/é\u0001").put("c", JSONArray(listOf(true, JSONObject.NULL)))
        assertEquals("{\"a\":\"x\\\"\\n/é\\u0001\",\"b\":1,\"c\":[true,null]}", Canonico.texto(o))
        assertNotEquals(Sincronia.assinatura(p("p1", 1)), Sincronia.assinatura(p("p1", 1, tramite = "x")))
        assertEquals(Sincronia.assinatura(p("p1", 1)), Sincronia.assinatura(p("p1", 2).put("fixado", 5)))
    }
}
