package br.julio.postits.drive

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * As chamadas REST do Drive v3 que a sincronização usa, todas na pasta escondida do app
 * (appDataFolder). Bloqueiam: chame fora da thread principal.
 */
class Drive(private val token: String) {
    class Arquivo(val id: String, val versao: Long)

    /** Resposta HTTP de erro; 401 = o token venceu. */
    class ErroHttp(val codigo: Int, corpo: String) : IOException("Drive respondeu $codigo: ${corpo.take(300)}")

    fun procurar(): List<Arquivo> {
        val q = URLEncoder.encode("name='$NOME'", "UTF-8")
        val campos = URLEncoder.encode("files(id,version)", "UTF-8")
        val r = JSONObject(pedir("GET", "$API/files?spaces=appDataFolder&q=$q&fields=$campos"))
        val a = r.optJSONArray("files") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map(::arquivo)
    }

    fun baixar(id: String): String = pedir("GET", "$API/files/${id}?alt=media")

    fun criar(conteudo: String): Arquivo {
        val fronteira = "postits" + System.nanoTime()
        val meta = JSONObject().put("name", NOME).put("parents", org.json.JSONArray().put("appDataFolder"))
        val corpo = buildString {
            append("--").append(fronteira).append("\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n").append(meta.toString()).append("\r\n")
            append("--").append(fronteira).append("\r\n")
            append("Content-Type: application/json; charset=UTF-8\r\n\r\n").append(conteudo).append("\r\n")
            append("--").append(fronteira).append("--\r\n")
        }
        return arquivo(JSONObject(pedir("POST", "$UPLOAD/files?uploadType=multipart&fields=id,version",
            corpo, "multipart/related; boundary=$fronteira")))
    }

    /** PATCH pelo cabeçalho de troca de método: o HttpURLConnection não sabe fazer PATCH. */
    fun regravar(id: String, conteudo: String): Arquivo =
        arquivo(JSONObject(pedir("PATCH", "$UPLOAD/files/${id}?uploadType=media&fields=id,version",
            conteudo, "application/json; charset=UTF-8")))

    fun apagar(id: String) { pedir("DELETE", "$API/files/${id}") }

    private fun arquivo(o: JSONObject) = Arquivo(o.getString("id"), o.optString("version").toLongOrNull() ?: 0)

    private fun pedir(metodo: String, url: String, corpo: String? = null, tipo: String? = null): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 20_000
            c.readTimeout = 30_000
            if (metodo == "PATCH") {
                c.requestMethod = "POST"
                c.setRequestProperty("X-HTTP-Method-Override", "PATCH")
            } else c.requestMethod = metodo
            c.setRequestProperty("Authorization", "Bearer $token")
            if (corpo != null) {
                val bytes = corpo.toByteArray(Charsets.UTF_8)
                c.doOutput = true
                c.setRequestProperty("Content-Type", tipo ?: "application/json; charset=UTF-8")
                c.setFixedLengthStreamingMode(bytes.size)
                c.outputStream.use { it.write(bytes) }
            }
            val codigo = c.responseCode
            val fluxo = if (codigo in 200..299) c.inputStream else c.errorStream
            val texto = fluxo?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
            if (codigo !in 200..299) throw ErroHttp(codigo, texto)
            return texto
        } finally {
            c.disconnect()
        }
    }

    companion object {
        const val NOME = "postits-sync.json"
        private const val API = "https://www.googleapis.com/drive/v3"
        private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3"
    }
}
