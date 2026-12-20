package br.julio.postits.drive

import android.accounts.Account
import android.content.Context
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Tasks
import java.util.concurrent.TimeUnit

/**
 * Autorização do Google só para a pasta escondida do app no Drive (drive.appdata).
 * O app não guarda senha nem token: o Google Play Services entrega um token novo a cada pedido.
 */
object ContaGoogle {
    const val ESCOPO = "https://www.googleapis.com/auth/drive.appdata"
    private val escopos = listOf(Scope(ESCOPO))

    fun pedido(conta: String?): AuthorizationRequest = AuthorizationRequest.builder()
        .setRequestedScopes(escopos)
        .apply { if (!conta.isNullOrBlank()) setAccount(Account(conta, "com.google")) }
        .build()

    /** O e-mail da conta escolhida, quando o Google informa. */
    fun contaDe(r: AuthorizationResult): String? =
        runCatching { r.toGoogleSignInAccount()?.let { it.email ?: it.account?.name } }.getOrNull()

    /** Token sem mostrar nada (para o segundo plano). null = é preciso entrar de novo pelo app. */
    fun tokenSilencioso(ctx: Context, conta: String?): String? {
        val r = Tasks.await(Identity.getAuthorizationClient(ctx).authorize(pedido(conta)), 30, TimeUnit.SECONDS)
        return if (r.hasResolution()) null else r.accessToken
    }

    /** Descarta um token que o Drive recusou (401), para o próximo pedido vir com um novo. */
    fun descartar(ctx: Context, token: String) {
        runCatching {
            Tasks.await(Identity.getAuthorizationClient(ctx).clearToken(ClearTokenRequest.builder().setToken(token).build()),
                15, TimeUnit.SECONDS)
        }
    }

    /** Sair: devolve a permissão ao Google (se soubermos a conta). Não mexe nos post-its. */
    fun sair(ctx: Context, conta: String?) {
        if (conta.isNullOrBlank()) return
        runCatching {
            Identity.getAuthorizationClient(ctx).revokeAccess(
                RevokeAccessRequest.builder().setAccount(Account(conta, "com.google")).setScopes(escopos).build(),
            )
        }
    }

    fun mensagem(e: Throwable): String = when ((e as? ApiException)?.statusCode) {
        CommonStatusCodes.DEVELOPER_ERROR ->
            "O Google ainda não reconhece este app. Falta criar o cliente Android no projeto do Google Cloud (pacote e SHA-1)."
        CommonStatusCodes.CANCELED, 12501 -> "Entrada cancelada."
        CommonStatusCodes.NETWORK_ERROR -> "Sem internet. Tente de novo quando estiver conectado."
        CommonStatusCodes.SIGN_IN_REQUIRED -> "Entre com a sua conta do Google."
        CommonStatusCodes.API_NOT_CONNECTED, CommonStatusCodes.SERVICE_DISABLED, CommonStatusCodes.SERVICE_VERSION_UPDATE_REQUIRED ->
            "Este aparelho não tem o Google Play Services (ou precisa atualizá-lo) para entrar com o Google."
        else -> "Não consegui entrar no Google: ${e.message ?: e.javaClass.simpleName}"
    }
}
