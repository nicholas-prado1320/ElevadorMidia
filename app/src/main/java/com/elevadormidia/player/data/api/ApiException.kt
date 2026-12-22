package com.elevadormidia.player.data.api

import java.io.IOException

/** Erro respondido pelo servidor. [message] já vem em português, pronta para mostrar. */
class ApiException(val code: String, message: String) : IOException(message) {

    /** Insistir com o mesmo usuário e senha só levaria ao bloqueio por excesso de tentativas. */
    val isLoginRefused: Boolean
        get() = code in setOf("INVALID_CREDENTIALS", "NOT_A_DEVICE_USER", "TOO_MANY_ATTEMPTS")

    val isDeviceNotLinked: Boolean
        get() = code == "DEVICE_NOT_LINKED"
}
