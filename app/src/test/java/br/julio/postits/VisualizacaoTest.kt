package br.julio.postits

import java.time.LocalDate
import org.json.JSONObject
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test

class VisualizacaoTest {
    private val hoje = LocalDate.of(2026, 1, 2)

    @Test fun tempoRespeitaViradaDeAnoEmpatesEDatasFuturas() {
        val notas = listOf(0L, 30L, -1L, 15L, 30L, 1L).mapIndexed { i, dias ->
            Postit(id = "$i", data = hoje.minusDays(dias).toString())
        }
        assertEquals(listOf("1", "4", "3", "5", "0", "2"), porTempo(notas, hoje).map { it.id })
        assertEquals(listOf("Hoje", "30 dias", "Data futura", "15 dias", "30 dias", "Ontem"),
            notas.map { tempo(it.dias(hoje)) })
        assertEquals("0", notas.first().id)
    }

    @Test fun agrupaPorNomeMesmoComFluxosDiferentesESemEtapaMarcada() {
        val a = Postit(etapas = listOf("PGM"), etapaAtual = 0)
        val b = Postit(etapas = listOf("Início", " pgm "), etapaAtual = 1)
        val c = Postit(etapas = listOf("Fim"), etapaAtual = -1)
        val d = Postit(etapaAtual = 3)
        val grupos = porEtapa(listOf(c, a, b, d))
        assertEquals(listOf("PGM", "Sem etapa"), grupos.keys.toList())
        assertEquals(listOf(a, b), grupos["PGM"])
        assertEquals(listOf(c, d), grupos["Sem etapa"])
    }

    @Test fun preservaCamposDoComputadorAposVisualizar() {
        val entrada = """{"versao":1,"config":{"autostart":true},"fluxoPadrao":["PGM","Fim"],
            "grupos":[{"id":"g1","nome":"Contratos","cor":"#5aa9e6","recolhido":true}],
            "marcadores":[{"id":"m-urgente","nome":"Urgente","cor":"#e03131"}],
            "postits":[{"id":"a","titulo":"12/2026","subtitulo":"Teste","data":"2026-01-01",
            "cor":"#ffe873","etapas":[{"id":"x1","nome":"PGM"},{"id":"x2","nome":"Fim"}],
            "atual":"x1","tramite":"Em análise","grupo":"g1","marcadores":["m-urgente"],
            "fixado":{"x":123,"y":42}}]}"""
        val arq = FormatoJson.ler("\uFEFF" + entrada)
        porEtapa(arq.postits, arq.dados.fluxoPadrao)
        porTempo(arq.postits, hoje)
        val saida = FormatoJson.escrever(arq.dados)
        fun campos(v: Any): Any = when (v) {
            is JSONObject -> v.keys().asSequence().associateWith { campos(v.get(it)) }
            is JSONArray -> (0 until v.length()).map { campos(v.get(it)) }
            else -> v
        }
        assertEquals(campos(JSONObject(entrada)), campos(JSONObject(saida)))
    }
}
