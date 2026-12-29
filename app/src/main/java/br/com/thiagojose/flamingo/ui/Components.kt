package br.com.thiagojose.flamingo.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.thiagojose.flamingo.R

@Composable
fun Glyph(
    @DrawableRes icon: Int,
    tint: Color = palette.onSurface,
    size: Dp = 22.dp,
    description: String? = null,
) {
    Icon(painterResource(icon), description, Modifier.size(size), tint = tint)
}

@Composable
fun Badge(icon: Int, color: Color = palette.primary, size: Dp = 42.dp) {
    Box(
        Modifier.size(size).background(color.copy(alpha = if (isNight) 0.15f else 0.09f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Glyph(icon, color, size * 0.51f)
    }
}

@Composable
fun Brand() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.flamingo), null, Modifier.size(36.dp))
        Spacer(Modifier.width(5.dp))
        Text(
            "Flamingo", fontSize = 23.sp, fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-1.1).sp, style = fonts.headlineSmall,
        )
    }
}

@Composable
fun Page(gap: Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(gap),
            content = content,
        )
    }
}

@Composable
fun PageTitle(title: String, description: String? = null, onBack: (() -> Unit)? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        if (onBack != null) {
            IconButton(onClick = onBack, modifier = Modifier.background(palette.surface, CircleShape)) {
                Glyph(R.drawable.ic_arrow_left, description = "Voltar")
            }
        }
        Text(title, style = fonts.headlineLarge, modifier = Modifier.semantics { heading() })
        if (description != null) Caption(description)
    }
}

@Composable
fun Section(title: String, onOpen: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().then(
            if (onOpen == null) Modifier else Modifier.clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button, onClickLabel = "Abrir $title", onClick = onOpen)
                .heightIn(min = 48.dp),
        ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f).semantics { heading() }, style = fonts.titleLarge)
        if (onOpen != null) Glyph(R.drawable.ic_chevron_right, palette.primary, 20.dp)
    }
}

@Composable
fun Caption(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, color = palette.onSurfaceVariant, style = fonts.bodyMedium)
}

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    padding: Dp = 18.dp,
    gap: Dp = 12.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Surface(
        modifier = modifier.fillMaxWidth().then(
            if (onClick == null) Modifier else Modifier.clip(shape).clickable(role = Role.Button, onClick = onClick),
        ),
        shape = shape, color = palette.surface,
        border = BorderStroke(1.dp, palette.outlineVariant.copy(alpha = 0.72f)),
    ) {
        Column(Modifier.padding(padding), verticalArrangement = Arrangement.spacedBy(gap), content = content)
    }
}

@Composable
fun Action(
    label: String,
    modifier: Modifier = Modifier,
    icon: Int? = null,
    secondary: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier.fillMaxWidth().heightIn(min = 54.dp),
        colors = if (secondary) ButtonDefaults.buttonColors(
            containerColor = palette.primaryContainer, contentColor = palette.onPrimaryContainer,
        ) else ButtonDefaults.buttonColors(),
    ) {
        if (icon != null) {
            Glyph(icon, if (secondary) palette.onPrimaryContainer else palette.onPrimary, 20.dp)
            Spacer(Modifier.width(9.dp))
        }
        Text(label, style = fonts.labelLarge)
    }
}

@Composable
fun Item(
    icon: Int,
    title: String,
    subtitle: String? = null,
    tint: Color = palette.primary,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 68.dp).padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Badge(icon, tint)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = fonts.titleMedium)
            if (subtitle != null) Text(subtitle, style = fonts.bodySmall, color = palette.onSurfaceVariant)
        }
        Glyph(R.drawable.ic_chevron_right, palette.onSurfaceVariant, 18.dp)
    }
}

@Composable
fun Rule(indent: Dp = 0.dp) {
    HorizontalDivider(Modifier.padding(start = indent), color = palette.outlineVariant.copy(alpha = 0.8f))
}

@Composable
fun DecimalField(
    text: String,
    label: String,
    suffix: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    placeholder: String? = null,
    onDone: (() -> Unit)? = null,
    enabled: Boolean = true,
    onValueChange: (String) -> Unit,
) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = text,
        enabled = enabled,
        onValueChange = { if (it.length <= 18) onValueChange(it) },
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        suffix = { Text(suffix, style = fonts.titleSmall) },
        placeholder = if (placeholder == null) null else { { Text(placeholder) } },
        textStyle = fonts.titleLarge,
        singleLine = true,
        isError = error != null,
        supportingText = if (error == null) null else { { Text(error) } },
        shape = RoundedCornerShape(16.dp),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus(); onDone?.invoke() }),
    )
}
