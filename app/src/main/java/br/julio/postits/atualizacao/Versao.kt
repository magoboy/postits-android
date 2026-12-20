package br.julio.postits.atualizacao

import org.json.JSONObject

/** O que o versao.json de uma versão publicada diz (quem escreve é o .github/workflows/publicar.yml). */
data class Versao(val codigo: Long, val nome: String, val apk: String, val sha256: String) {
    fun texto(): String =
        JSONObject().put("codigo", codigo).put("nome", nome).put("apk", apk).put("sha256", sha256).toString()

    companion object {
        /** O APK só pode vir das versões publicadas deste repositório. */
        const val ORIGEM = "https://github.com/magoboy/postits-android/releases/download/"
        private val SHA = Regex("^[0-9a-f]{64}$")

        /** null quando falta algo ou quando o endereço não é o do repositório. */
        fun ler(texto: String): Versao? = runCatching {
            val o = JSONObject(texto)
            Versao(o.getLong("codigo"), o.getString("nome"), o.getString("apk"), o.getString("sha256").lowercase())
        }.getOrNull()?.takeIf { it.codigo > 0 && it.apk.startsWith(ORIGEM) && ".." !in it.apk && SHA.matches(it.sha256) }
    }
}
