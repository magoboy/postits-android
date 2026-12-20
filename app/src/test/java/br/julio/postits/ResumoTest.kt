package br.julio.postits

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ResumoTest {
    private val hoje = LocalDate.parse("2026-12-17")
    private val fluxo = listOf("PGM", "Ajustes", "Fim")
    private fun p(id: String, etapa: Int, data: String, marcadores: List<String> = emptyList(), grupo: String? = null) =
        Postit(id = id, numero = "$id/2026", etapas = fluxo, etapaAtual = etapa, data = data, marcadores = marcadores, grupo = grupo)

    private val dados = Dados(
        postits = listOf(
            p("a", 0, "2026-12-03"),                                  // 14 dias, parado
            p("b", 1, "2026-12-08", listOf("m-urgente")),             // 9 dias, parado e urgente
            p("c", 1, "2026-12-15", grupo = "g1"),                    // 2 dias
            p("d", 2, "2026-11-01"),                                  // concluído: não conta como parado
            Postit(id = "e", numero = "e", etapas = listOf("Outra"), etapaAtual = -1, data = "2026-12-17"),
        ),
        grupos = listOf(Grupo(id = "g1")),
        fluxoPadrao = fluxo,
    )

    @Test fun `abertos, parados, urgentes e destaque`() {
        val v = Resumo.calcular(dados, null, hoje)
        assertEquals(listOf("a", "b", "c", "e"), v.abertos.map { it.id })
        assertEquals(1, v.concluidos)
        assertEquals(listOf("a", "b"), v.parados.map { it.id })
        assertEquals(listOf("b"), v.urgentes.map { it.id })
        assertEquals(listOf("a", "b", "c", "e"), v.maisParados.map { it.id })
        assertEquals("b", v.destaque?.id) // urgente vem antes do mais parado
        assertFalse(v.parado(dados.postits[3]))
        assertEquals(46, v.dias(dados.postits[3]))
    }

    @Test fun `esteira - uma coluna por etapa do fluxo e Outras para o resto`() {
        val v = Resumo.calcular(dados, null, hoje)
        assertEquals(listOf("PGM", "Ajustes", "Fim", "Outras"), v.colunas.map { it.nome })
        assertEquals(listOf(1, 2, 1, 1), v.colunas.map { it.postits.size })
        assertTrue(v.colunas[2].fim)
    }

    @Test fun `pasta - so os post-its dela`() {
        val v = Resumo.calcular(dados, "g1", hoje)
        assertEquals(listOf("c"), v.todos.map { it.id })
        assertEquals(null, Resumo.calcular(dados.copy(postits = emptyList()), null, hoje).destaque)
    }

    @Test fun `textos curtos`() {
        assertEquals("12.345/26", Resumo.numeroCurto("12.345/2026"))
        assertEquals("ABC-1", Resumo.numeroCurto("ABC-1"))
        assertEquals("hoje", Resumo.diasTexto(0))
        assertEquals("3.210", Resumo.numeroSemAno("3.210/2026"))
        assertEquals("Ofício da Thay", Resumo.numeroSemAno("Ofício da Thay"))
        assertEquals("9 d", Resumo.diasTexto(9))
        assertEquals("há 1 dia na etapa", Resumo.diasTexto(1, longo = true))
        assertEquals("parado há 9 dias", Resumo.diasTexto(9, longo = true))
    }
}
