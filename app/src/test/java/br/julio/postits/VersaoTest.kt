package br.julio.postits

import br.julio.postits.atualizacao.Versao
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VersaoTest {
    private val sha = "a1".repeat(32)
    private val apk = Versao.ORIGEM + "v1.4.7/Postits.apk"

    private fun json(codigo: Any = 1007, apk: String = this.apk, sha: String = this.sha) =
        """{"codigo":$codigo,"nome":"1.4.7","apk":"$apk","sha256":"$sha"}"""

    @Test fun leOQueFoiPublicadoEVoltaIgual() {
        val v = Versao.ler(json())!!
        assertEquals(Versao(1007, "1.4.7", apk, sha), v)
        assertEquals(v, Versao.ler(v.texto()))
    }

    @Test fun recusaApkDeOutroEndereco() {
        assertNull(Versao.ler(json(apk = "https://exemplo.com/Postits.apk")))
        assertNull(Versao.ler(json(apk = "http://github.com/magoboy/postits-android/releases/download/v1/Postits.apk")))
        assertNull(Versao.ler(json(apk = Versao.ORIGEM + "../../../../outro/repo/releases/download/v1/x.apk")))
    }

    @Test fun recusaArquivoIncompleto() {
        assertNull(Versao.ler("<html>"))
        assertNull(Versao.ler("{}"))
        assertNull(Versao.ler(json(sha = "abc")))
        assertNull(Versao.ler(json(codigo = 0)))
    }
}
