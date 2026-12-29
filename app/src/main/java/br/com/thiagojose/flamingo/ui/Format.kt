package br.com.thiagojose.flamingo.ui

import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.core.number
import br.com.thiagojose.flamingo.data.Origin
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val brazil = Locale.forLanguageTag("pt-BR")
private val fullDay = DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", brazil)
private val shortDay = DateTimeFormatter.ofPattern("d MMM", brazil)
private val completeDay = DateTimeFormatter.ofPattern("dd/MM/yyyy", brazil)
private val localClock = DateTimeFormatter.ofPattern("HH:mm", brazil)

fun LocalDate.longDay(): String = format(fullDay).replaceFirstChar { it.titlecase(brazil) }
fun LocalDate.brief(): String = format(shortDay).trimEnd('.')
fun LocalDate.numeric(): String = format(completeDay)
fun LocalTime.clock(): String = format(localClock)
fun LocalDate.relativeTo(today: LocalDate): String = when (this) {
    today -> "Hoje"
    today.minusDays(1) -> "Ontem"
    else -> if (year == today.year) brief() else numeric()
}

fun Double.simple(): String = number(this, 2).let { if (it.endsWith('0')) it.dropLast(1) else it }

val Field.title: String get() = when (this) {
    Field.HEIGHT_CM -> "Altura"
    Field.WEIGHT_KG -> "Peso"
    Field.FAT_PERCENT -> "Gordura corporal"
    Field.MUSCLE_KG -> "Músculo esquelético"
    Field.WATER_KG -> "Água corporal"
    Field.LEAN_KG -> "Massa magra"
}

val Origin.title: String get() = when (this) {
    Origin.MANUAL -> "Manual"
    Origin.SAMSUNG, Origin.SAMSUNG_AUTO -> "Health Connect"
    Origin.SAMSUNG_DIRECT, Origin.SAMSUNG_DIRECT_AUTO -> "Samsung Health · direto"
    Origin.SAMSUNG_CSV -> "CSV Samsung"
    Origin.BACKUP -> "Cópia do Flamingo"
}
