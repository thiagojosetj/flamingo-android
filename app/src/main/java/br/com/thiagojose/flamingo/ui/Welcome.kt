package br.com.thiagojose.flamingo.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import br.com.thiagojose.flamingo.R
import br.com.thiagojose.flamingo.core.Field

@Composable
fun Lagoon(modifier: Modifier) {
    Image(
        painter = painterResource(R.drawable.lagoon),
        contentDescription = null, alignment = Alignment.BottomEnd, modifier = modifier,
    )
}

@Composable
fun sunrise(): Brush = Brush.linearGradient(
    if (isNight) listOf(Color(0xFF452436), Color(0xFF542436), Color(0xFF914659))
    else listOf(Color(0xFFFFE8E7), Color(0xFFFFDBDA), Color(0xFFFFD4BC)),
)

@Composable
internal fun Welcome(onStart: (height: Double?, weigh: Boolean) -> Unit) {
    var height by rememberSaveable { mutableStateOf("") }
    var invalid by rememberSaveable { mutableStateOf(false) }
    fun accept(weigh: Boolean) {
        val value = Field.HEIGHT_CM.parse(height)
        invalid = height.isNotBlank() && value == null
        if (!invalid) onStart(value, weigh)
    }
    Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 520.dp).verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Brand()
            BoxWithConstraints(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(sunrise()),
            ) {
                val largeType = LocalDensity.current.fontScale > 1.2f
                val tight = maxWidth < 340.dp || largeType
                val art = if (tight) maxWidth * 0.54f else minOf(maxWidth * 0.67f, 245.dp)
                Lagoon(Modifier.align(Alignment.BottomEnd).width(art))
                Column(
                    Modifier.align(Alignment.CenterStart).width(maxWidth * 0.61f)
                        .heightIn(min = if (tight) 190.dp else 222.dp)
                        .padding(start = if (tight) 16.dp else 22.dp, top = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                ) {
                    Glyph(R.drawable.ic_sunrise, palette.primary, 30.dp)
                    Text(
                        "Seu diário\nde peso", style = if (tight) fonts.headlineSmall else fonts.headlineMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("Vamos começar?", style = fonts.headlineMedium)
                Caption("Registre seu peso, veja a evolução e acompanhe as medidas do seu Galaxy Watch.")
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DecimalField(
                    height, "Altura (opcional)", "cm", Modifier.testTag("welcome_height"),
                    error = if (invalid) "Use centímetros, de 50 a 300. Por exemplo, 175." else null,
                    placeholder = "175",
                ) { height = it; invalid = false }
                Caption("A altura permite calcular seu IMC. Você pode informá-la depois.")
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Action("Registrar meu peso", Modifier.testTag("welcome_start"), icon = R.drawable.ic_plus) { accept(true) }
                TextButton(onClick = { accept(false) }, modifier = Modifier.testTag("welcome_skip")) {
                    Text("Abrir o diário sem pesar agora")
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Glyph(R.drawable.ic_shield_check, palette.secondary, 18.dp)
                Text("Sem conta. Seus dados ficam no aparelho.", color = palette.onSurfaceVariant, style = fonts.bodySmall)
            }
        }
    }
}
