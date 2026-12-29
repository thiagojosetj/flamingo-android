package br.com.thiagojose.flamingo.health

import android.content.Context

internal const val HAS_SAMSUNG_SDK = false

/** O APK público só usa Health Connect e os arquivos escolhidos pelo usuário. */
internal fun samsungAdapter(@Suppress("UNUSED_PARAMETER") context: Context): SamsungDirect? = null
