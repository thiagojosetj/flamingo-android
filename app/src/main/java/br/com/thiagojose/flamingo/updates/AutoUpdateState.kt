package br.com.thiagojose.flamingo.updates

internal data class AutoUpdateState(
    val supported: Boolean = false,
    val enabled: Boolean = false,
    val authorized: Boolean = false,
    val status: AutoStatus = AutoStatus.IDLE,
    val version: String? = null,
)

internal enum class AutoStatus { IDLE, CHECKING, CURRENT, INSTALLING, NEEDS_CONFIRMATION, FAILED, INSTALL_FAILED }
