package br.com.thiagojose.flamingo.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.com.thiagojose.flamingo.R
import br.com.thiagojose.flamingo.diary.DiaryState
import br.com.thiagojose.flamingo.diary.DiaryViewModel
import br.com.thiagojose.flamingo.updates.UpdateViewModel
import br.com.thiagojose.flamingo.updates.openDownload
import br.com.thiagojose.flamingo.updates.openObtainium
import kotlinx.coroutines.flow.collectLatest

internal enum class Route {
    HOME, HISTORY, BODY, SETTINGS, HEALTH, REMINDERS, DATA, ABOUT, UPDATES;

    val root: Boolean get() = this == HOME || this == HISTORY || this == BODY || this == SETTINGS
}

@Composable
internal fun FlamingoApp(model: DiaryViewModel, state: DiaryState) {
    val actions = platformActions(model)
    val context = LocalContext.current
    val updateModel = viewModel<UpdateViewModel>()
    val checks = updateModel.checks
    val updates by checks.state.collectAsStateWithLifecycle()
    val auto = updateModel.auto
    val autoState by auto.state.collectAsStateWithLifecycle()
    // Keep edits safe even if the screen goes off or a picker covers this window.
    if (state.editor != null || state.preview != null || state.busy) {
        DisposableEffect(auto) {
            auto.hold()
            onDispose { auto.release() }
        }
    }
    if (state.ready && state.profile.started) {
        LifecycleResumeEffect(updateModel) {
            updateModel.resume()
            onPauseOrDispose { updateModel.pause() }
        }
    }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(model) {
        model.messages.collectLatest { text ->
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text)
        }
    }
    key(state.profile.started) {
        var route by rememberSaveable { mutableStateOf(Route.HOME) }
        var previous by rememberSaveable { mutableStateOf(Route.HOME) }
        var profile by rememberSaveable { mutableStateOf(false) }
        var bmi by rememberSaveable { mutableStateOf(false) }
        val screens = rememberSaveableStateHolder()
        fun open(page: Route) {
            if (!page.root && route.root) previous = route
            route = page
        }
        fun back() { route = if (route.root) Route.HOME else previous }
        val main = state.ready && state.profile.started
        val nav = main && route.root && state.editor == null
        BackHandler(main && route != Route.HOME && state.editor == null) { back() }
        Scaffold(
            modifier = Modifier.semantics { testTagsAsResourceId = true },
            containerColor = palette.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (nav) Tabs(route, ::open) { model.edit(state.today) }
            },
            snackbarHost = { SnackbarHost(snackbar) },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                when {
                    state.loadFailed -> Page {
                        PageTitle("Não foi possível abrir o diário")
                        Caption("Confira se há espaço disponível no celular. Seus dados não foram apagados.")
                        Action("Tentar de novo") { model.activate() }
                    }
                    !state.ready -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    !state.profile.started -> Welcome { height, weigh ->
                        model.start(height)
                        if (weigh) model.edit(state.today)
                    }
                    state.editor != null -> Editor(state, model, state.editor, startWithReader = route == Route.HEALTH)
                    else -> screens.SaveableStateProvider(route.name) {
                        when (route) {
                            Route.HOME -> Home(
                                state, { model.edit(state.today) }, ::open, { profile = true }, { bmi = true },
                                updateVersion = updates.available?.version,
                            )
                            Route.HISTORY -> History(state, model::edit)
                            Route.BODY -> Body(state, model::edit) { open(Route.HEALTH) }
                            Route.SETTINGS -> Settings(state, model, ::open, updates) { profile = true }
                            Route.HEALTH -> HealthScreen(
                                state, model::message, { model.readSamsung() }, model::automaticRead,
                                { model.checkAccess() }, actions, { model.edit(state.today) }, ::back,
                            )
                            Route.REMINDERS -> ReminderScreen(state, model::reminder, actions, ::back)
                            Route.DATA -> DataScreen(state, model, actions, updateModel::clear, ::back)
                            Route.ABOUT -> About(::back)
                            Route.UPDATES -> UpdatesScreen(
                                updates, checks::check, checks::automatic, context::openDownload,
                                context::openObtainium, ::back,
                                autoUpdate = autoState,
                                onAutoUpdate = auto::enable,
                                onAuthorizeInstall = {
                                    if (!auto.openPermission(context)) {
                                        model.message("Não foi possível abrir a permissão. Use a atualização manual.")
                                    }
                                },
                            )
                        }
                    }
                }
                if (state.busy && state.ready) LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
            }
        }
        if (profile) ProfileDialog(state.profile, model::saveProfile) { profile = false }
        if (bmi) BmiDialog(state, { bmi = false }) { bmi = false; profile = true }
        state.preview?.let { preview ->
            PreviewDialog(preview, state.busy, model::confirmImport, model::dismissPreview)
        }
    }
}

@Composable
private fun Tabs(route: Route, open: (Route) -> Unit, record: () -> Unit) {
    Surface(color = palette.surface, shadowElevation = 6.dp) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().selectableGroup()
                .heightIn(min = 78.dp).padding(horizontal = 5.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            Tab("Hoje", R.drawable.ic_house, Route.HOME, route, open)
            Tab("Evolução", R.drawable.ic_chart_spline, Route.HISTORY, route, open)
            FilledIconButton(
                onClick = record, modifier = Modifier.padding(horizontal = 6.dp).size(54.dp).testTag("nav_record"),
                shape = CircleShape,
            ) {
                Glyph(R.drawable.ic_plus, palette.onPrimary, 27.dp, "Registrar peso")
            }
            Tab("Corpo", R.drawable.ic_person_standing, Route.BODY, route, open)
            Tab("Ajustes", R.drawable.ic_settings_2, Route.SETTINGS, route, open)
        }
    }
}

@Composable
private fun RowScope.Tab(label: String, icon: Int, destination: Route, route: Route, open: (Route) -> Unit) {
    val active = destination == route
    val largeText = LocalDensity.current.fontScale > 1.35f
    val showLabel = !largeText || active
    val ink = if (active) palette.primary else palette.onSurfaceVariant
    Column(
        Modifier.weight(if (largeText && active) 2.2f else 1f).clip(RoundedCornerShape(18.dp))
            .selectable(selected = active, role = Role.Tab, onClick = { open(destination) })
            .testTag("nav_${destination.name}").heightIn(min = 48.dp).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
    ) {
        Box(
            Modifier.background(if (active) palette.primaryContainer else Color.Transparent, CircleShape)
                .padding(vertical = 4.dp, horizontal = 13.dp),
        ) { Glyph(icon, ink, if (largeText) 25.dp else 22.dp, if (showLabel) null else label) }
        if (showLabel) Text(label, color = ink, style = fonts.labelSmall, textAlign = TextAlign.Center)
    }
}
