package br.com.thiagojose.flamingo.diary

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import br.com.thiagojose.flamingo.core.Field
import br.com.thiagojose.flamingo.data.DiaryStore
import br.com.thiagojose.flamingo.health.DirectAccess
import br.com.thiagojose.flamingo.health.HealthAvailability
import br.com.thiagojose.flamingo.health.SamsungDirect
import br.com.thiagojose.flamingo.health.SamsungHealth
import br.com.thiagojose.flamingo.health.SamsungRoute
import br.com.thiagojose.flamingo.health.directAccess
import br.com.thiagojose.flamingo.health.readSamsungSource
import br.com.thiagojose.flamingo.health.samsungAdapter
import br.com.thiagojose.flamingo.reminders.Reminder
import br.com.thiagojose.flamingo.reminders.ReminderKind
import br.com.thiagojose.flamingo.reminders.ReminderScheduler
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

internal suspend fun checkHealthAccess(sdk: SamsungDirect?, connect: suspend () -> Access): Access = coroutineScope {
    val direct = async { sdk.directAccess() }
    val healthConnect = try {
        withTimeout(15_000) { connect() }
    } catch (_: TimeoutCancellationException) {
        Access(error = "O Health Connect demorou para responder. Tente novamente.")
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        Access(error = "Não foi possível verificar o Health Connect.")
    }
    healthConnect.copy(direct = direct.await())
}

class DiaryViewModel(app: Application) : AndroidViewModel(app) {
    private val store = DiaryStore(app)
    private val preferences = ProfilePreferences(app)
    private val files = DiaryFiles(app.contentResolver)
    private val scheduler = ReminderScheduler(app)
    private val health = SamsungHealth(app)
    private val samsung = samsungAdapter(app)

    // Uma única fila de IO impede que uma escrita cancelada ultrapasse a limpeza do diário.
    private val io = Dispatchers.IO.limitedParallelism(1)
    private val mutable = MutableStateFlow(DiaryState(profile = preferences.read()))
    private val notices = Channel<String>(Channel.BUFFERED)
    private val current get() = mutable.value
    val state = mutable.asStateFlow()
    val messages = notices.receiveAsFlow()
    val healthPermissions get() = health.permissions
    internal val requestSamsungRead get() = samsung?.request

    private var foreground = false
    private var accessJob: Job? = null
    private var operation: Job? = null
    private var pending: ImportBatch? = null
    private var pendingDocument: (() -> Unit)? = null
    private var openWeight = false
    // The system grants access only to this activity. Never store the URI in saved state or the diary.
    internal var sharedImage: Uri? = null
        private set

    private fun change(block: DiaryState.() -> DiaryState) {
        mutable.value = current.block()
    }

    fun message(text: String) {
        notices.trySend(text)
    }

    fun activate() {
        foreground = true
        refreshDate()
        refreshReminders()
        scheduler.rescheduleAll()
        if (!current.ready) {
            if (!current.busy) run(Task.OPEN) {
                reload()
                checkAccess(automatic = pendingDocument == null)
            }
        } else {
            checkAccess(automatic = true)
        }
    }

    fun deactivate() {
        foreground = false
        accessJob?.cancel()
        if (current.task == Task.READ) operation?.cancel()
    }

    fun refreshDate() {
        val date = LocalDate.now()
        if (current.today != date) {
            change { copy(today = date) }
            if (current.ready) scheduler.setWeightLoggedToday(current.hasWeightToday)
        }
    }

    private suspend fun reload() {
        val rows = withContext(io) { store.entries() }
        change { copy(entries = rows, ready = true, loadFailed = false, today = LocalDate.now()) }
        scheduler.setWeightLoggedToday(current.hasWeightToday)
    }

    private fun run(task: Task, block: suspend () -> Unit) {
        if (current.busy) return
        change { copy(task = task) }
        operation = viewModelScope.launch {
            try {
                block()
            } catch (_: TimeoutCancellationException) {
                failure(task)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SecurityException) {
                failure(task)
            } catch (_: Exception) {
                // Erros de arquivos e provedores podem incluir linhas, caminhos ou identificadores.
                failure(current.task ?: task)
            } finally {
                change { copy(task = null) }
                if (current.ready && current.preview == null) {
                    val document = pendingDocument
                    pendingDocument = null
                    when {
                        document != null -> document()
                        openWeight -> openFromReminder()
                        task == Task.OPEN -> openSharedImage()
                    }
                }
            }
        }
    }

    private fun failure(task: Task) {
        if (task == Task.OPEN) {
            pendingDocument = null
            forgetImage()
            change { copy(loadFailed = true) }
            return
        }
        val text = when (task) {
            Task.FILE -> "Arquivo incompatível ou inacessível. Confira o tipo de CSV e as datas."
            Task.EXPORT -> "Não foi possível salvar o arquivo. Confira o destino e o espaço disponível."
            Task.READ -> "Não foi possível consultar as medidas. Confira as permissões e tente novamente."
            Task.APPLY -> "A importação falhou. Confira os dados e tente novamente."
            Task.SAVE -> "Confira a data e os valores da medição e tente salvar novamente."
            Task.DELETE, Task.ERASE -> "Não foi possível apagar os dados. Tente novamente."
            Task.OPEN -> return
        }
        if (task == Task.READ) {
            change {
                copy(access = Access(access.status, error = text, direct = samsung?.let { DirectAccess.UNAVAILABLE }))
            }
            if (foreground) checkAccess()
        }
        message(text)
    }

    private fun updateProfile(profile: Profile) {
        preferences.write(profile)
        change { copy(profile = profile) }
    }

    fun start(height: Double?) {
        updateProfile(current.profile.copy(started = true, heightCm = height))
        openSharedImage()
    }

    fun saveProfile(height: Double?, target: Double?) {
        updateProfile(current.profile.copy(heightCm = height, targetKg = target))
        message("Perfil atualizado.")
    }

    fun appearance(mode: Appearance) = updateProfile(current.profile.copy(appearance = mode))

    internal fun receiveImage(uri: Uri) {
        if (pendingDocument != null || sharedImage != null || openWeight || current.captureAction() == CaptureAction.REJECT) {
            message("Termine a operação aberta e compartilhe a captura novamente.")
            return
        }
        sharedImage = uri
        openSharedImage()
    }

    private fun openSharedImage() {
        if (sharedImage != null && current.captureAction() == CaptureAction.OPEN) edit(LocalDate.now())
    }

    internal fun forgetImage() {
        sharedImage = null
    }

    fun openFromReminder() {
        openWeight = true
        if (current.ready && !current.busy && current.preview == null) {
            openWeight = false
            if (!current.profile.started) start(null)
            if (current.editor == null) edit(LocalDate.now())
        }
    }

    fun edit(date: LocalDate) {
        if (current.busy) {
            message("Aguarde a operação em andamento.")
            return
        }
        val row = current.entries.firstOrNull { it.measurement.date == date }
        change { copy(editor = MeasurementDraft(date, row?.measurement)) }
    }

    fun enter(field: Field, input: String) {
        if (current.busy) return
        change { copy(editor = editor?.edit(field, input)) }
    }

    fun closeEditor() {
        if (!current.busy) {
            forgetImage()
            change { copy(editor = null) }
        }
    }

    fun save() {
        val result = current.editor?.validate() ?: return
        if (!result.valid) return
        run(Task.SAVE) {
            withContext(io) { store.saveManual(result.measurement, result.editedFields) }
            reload()
            change { copy(editor = null) }
            message("Medição salva.")
        }
    }

    fun delete(date: LocalDate) = run(Task.DELETE) {
        withContext(io) { store.delete(date) }
        reload()
        change { copy(editor = null) }
        message("Medição excluída deste aparelho.")
    }

    fun eraseAll() = run(Task.ERASE) {
        accessJob?.cancel()
        openWeight = false
        forgetImage()
        pending = null
        pendingDocument = null
        updateProfile(current.profile.copy(automaticRead = false))
        // Conclua as três etapas mesmo se a Activity for encerrada depois de limpar o banco.
        withContext(NonCancellable) {
            withContext(io) { store.clear() }
            preferences.clear()
            scheduler.clear()
        }
        mutable.value = DiaryState(ready = true, task = Task.ERASE)
        refreshReminders()
        if (foreground) checkAccess()
        message("Diário e preferências apagados deste aparelho.")
    }

    fun refreshReminders() {
        val reminders = scheduler.reminders()
        val enabled = scheduler.notificationsEnabled()
        val blocked = if (enabled) {
            ReminderKind.entries.filterNot(scheduler::canNotify).toSet()
        } else emptySet()
        change { copy(reminders = reminders, canNotify = enabled, blockedChannels = blocked) }
    }

    fun reminder(value: Reminder) {
        scheduler.save(value)
        refreshReminders()
    }

    fun testReminder() {
        message(if (scheduler.sendTest()) "Lembrete de teste enviado." else "Confira as permissões de notificação.")
        refreshReminders()
    }

    fun checkAccess(automatic: Boolean = false) {
        accessJob?.cancel()
        accessJob = viewModelScope.launch {
            val access = withContext(Dispatchers.IO) {
                checkHealthAccess(samsung) {
                    val status = health.availability()
                    val fields = if (status == HealthAvailability.AVAILABLE) {
                        health.allowedFields(health.grantedPermissions())
                    } else emptySet()
                    Access(status, fields)
                }
            }
            change { copy(access = access) }
            if (automatic && current.profile.automaticRead && access.connected &&
                current.preview == null && current.editor == null && sharedImage == null && foreground
            ) readSamsung(automatic = true)
        }
    }

    fun automaticRead(enabled: Boolean) {
        if (enabled && !current.access.connected) return
        updateProfile(current.profile.copy(automaticRead = enabled))
        if (enabled) readSamsung(automatic = true)
    }

    fun readSamsung(automatic: Boolean = false) {
        if (!foreground) return
        run(Task.READ) {
            val result = withTimeout(30_000) {
                withContext(io) { readSamsungSource(samsung, health::read) }
            }
            if (!foreground) return@run
            val readings = result.records
            val origin = result.route.importOrigin(automatic)
            change { copy(access = access.afterRead(result)) }
            if (automatic) {
                if (!current.profile.automaticRead || current.editor != null) return@run
                // Ao sair do app, cancele apenas consultas ao provedor. Se a gravação começou,
                // deixe o SQLite concluir e atualize o estado e a dispensa da pesagem do dia.
                change { copy(task = Task.APPLY) }
                val report = withContext(io) { store.importRecords(readings, origin) }
                if (report.inserted + report.updated > 0) reload()
                if (report.rejected > 0) message("Algumas medidas da Samsung eram incompatíveis com o diário.")
            } else {
                stage(ImportBatch(readings, origin), result.route)
            }
            updateProfile(current.profile.copy(lastReadMillis = System.currentTimeMillis()))
            change { copy(access = access.copy(error = null), lastReadVia = result.route) }
        }
    }

    // O Android pode recriar o processo durante o seletor e entregar a resposta antes de onResume.
    // Mantenha o pedido apenas em memória até o banco estar aberto e a fila de IO estar livre.
    private fun document(task: Task, block: suspend () -> Unit) {
        // A file chosen through a pending system picker takes precedence over a queued share.
        if (current.editor == null) forgetImage()
        when {
            current.task == Task.ERASE || current.preview != null || pendingDocument != null -> failure(task)
            !current.ready || current.busy -> pendingDocument = { run(task, block) }
            else -> run(task, block)
        }
    }

    fun loadFile(uri: Uri, kind: FileKind) = document(Task.FILE) {
        stage(withContext(io) { files.load(uri, kind) })
    }

    fun export(uri: Uri) = document(Task.EXPORT) {
        val records = current.entries.map { it.measurement }
        withContext(io) { files.export(uri, records) }
        message("Cópia CSV salva no destino escolhido.")
    }

    private suspend fun stage(batch: ImportBatch, route: SamsungRoute? = null) {
        if (batch.records.isEmpty()) {
            message(
                when (route) {
                    SamsungRoute.DIRECT -> "O Samsung Health não retornou medições válidas nos últimos 30 dias."
                    SamsungRoute.HEALTH_CONNECT -> "Sem dados nos últimos 30 dias. Confira o envio ao Health Connect."
                    null -> "Nenhuma medição válida no arquivo."
                },
            )
            return
        }
        val report = withContext(io) { store.preview(batch.records, batch.origin) }
        pending = batch
        val preview = ImportPreview(
            batch.origin, report, batch.records.minOf { it.date }, batch.records.maxOf { it.date },
            batch.skipped, batch.duplicates, batch.invalidFields, route,
        )
        change { copy(preview = preview) }
    }

    fun dismissPreview() {
        if (current.busy) return
        pending = null
        change { copy(preview = null) }
        if (openWeight) openFromReminder()
    }

    fun confirmImport() {
        val batch = pending ?: return
        run(Task.APPLY) {
            val report = withContext(io) { store.importRecords(batch.records, batch.origin) }
            pending = null
            change { copy(preview = null) }
            reload()
            val count = report.inserted + report.updated
            message(if (count == 1) "1 registro importado." else "$count registros importados.")
        }
    }

    override fun onCleared() {
        io.asExecutor().execute(store::close)
        notices.close()
    }
}
