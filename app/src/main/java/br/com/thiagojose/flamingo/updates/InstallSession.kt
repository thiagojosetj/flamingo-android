package br.com.thiagojose.flamingo.updates

import java.io.Closeable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal suspend fun <S : Closeable> submitOwnSession(
    allowed: () -> Boolean,
    create: () -> Int,
    open: (Int) -> S,
    abandon: (Int) -> Unit,
    write: suspend (S) -> Unit,
    prepared: (Int) -> Unit,
    commit: (S) -> Unit,
): Int {
    suspend fun checkAccess() {
        currentCoroutineContext().ensureActive()
        check(allowed())
        currentCoroutineContext().ensureActive()
    }

    checkAccess()
    val id = create()
    var submitted = false
    var session: S? = null
    try {
        session = open(id)
        write(session)
        checkAccess()
        prepared(id)
        checkAccess()
        commit(session)
        submitted = true
        return id
    } finally {
        // Fechar a conexão local não desfaz o envio. Após commit, o resultado pertence ao receptor.
        session?.let { cleanup { it.close() } }
        if (!submitted) cleanup { abandon(id) }
    }
}

private inline fun cleanup(action: () -> Unit) {
    try {
        action()
    } catch (_: Exception) {
        // A sessão pode ter sido removida pelo Android. Preserve o resultado ou a falha original.
    }
}
