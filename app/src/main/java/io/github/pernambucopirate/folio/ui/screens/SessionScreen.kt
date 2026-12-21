@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui.screens

import io.github.pernambucopirate.folio.i18n.tr

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.pernambucopirate.folio.data.*
import io.github.pernambucopirate.folio.focus.FocusSystem
import io.github.pernambucopirate.folio.ui.AppViewModel
import io.github.pernambucopirate.folio.ui.Nav
import io.github.pernambucopirate.folio.ui.components.*
import kotlin.math.ceil

private val durationOptions = listOf(15, 25, 30, 45, 60, 90)

@Composable
fun SessionScreen(vm: AppViewModel, data: LibraryData, nav: Nav, bookId: String) {
    val book = data.book(bookId)
    if (book == null) {
        Box(Modifier.fillMaxSize())
        return
    }
    val context = LocalContext.current
    val active = data.activeSession
    val now = rememberNow(500L)
    val cs = MaterialTheme.colorScheme

    var finishDialog by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var emergencyDialog by remember { mutableStateOf(false) }
    var setupDialog by remember { mutableStateOf(false) }
    var customDuration by remember { mutableStateOf(false) }
    var mode by rememberSaveable { mutableStateOf(data.settings.focusMode) }
    var minutes by rememberSaveable { mutableIntStateOf(data.settings.focusMinutes) }
    var a11yOn by remember { mutableStateOf(FocusSystem.isAccessibilityEnabled(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { a11yOn = FocusSystem.isAccessibilityEnabled(context) }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun start() {
        if (mode == FocusMode.HEAVY && !a11yOn) {
            setupDialog = true
            return
        }
        if (mode != FocusMode.NONE && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        vm.startFocus(bookId, mode, minutes)
        if (mode == FocusMode.HEAVY && data.settings.pinScreen) (context as? Activity)?.let { FocusSystem.startPinning(it) }
    }

    // Quando o bloqueio termina (tempo acabou ou emergência), solta a tela fixada.
    val blocking = Focus.isBlocking(active, now)
    LaunchedEffect(blocking) { if (!blocking) FocusSystem.stopPinning(context) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("Sessão de leitura")) },
                navigationIcon = { IconButton(onClick = { nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Voltar")) } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BookCover(book, Modifier.width(64.dp), corner = 6.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(book.title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                    Text(
                        "${book.pageText} · ${book.percentText}",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    PillProgress(book.progress, Modifier.fillMaxWidth(), height = 5.dp)
                }
            }
            Spacer(Modifier.height(20.dp))

            when {
                active != null && active.bookId != bookId -> {
                    val other = data.book(active.bookId)
                    Card(colors = CardDefaults.cardColors(containerColor = cs.tertiaryContainer)) {
                        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(tr("Já existe uma sessão em andamento"), style = MaterialTheme.typography.titleMedium)
                            Text(
                                "\"${other?.title ?: tr("Outro livro")}\" · ${active.focus.label}",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = { nav.session(active.bookId) }) { Text(tr("Ir para a sessão")) }
                            if (!Focus.isBlocking(active, now)) {
                                TextButton(onClick = { vm.cancelTimer() }) { Text(tr("Descartar aquela sessão")) }
                            }
                        }
                    }
                }

                active == null -> {
                    Text(tr("Como você quer ler?"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    ModeOption(
                        Icons.Filled.Timer, FocusMode.NONE.label,
                        tr("Mede o tempo sem restrições. Pause quando quiser."),
                        selected = mode == FocusMode.NONE,
                    ) { mode = FocusMode.NONE }
                    ModeOption(
                        Icons.Filled.CenterFocusStrong, FocusMode.LIGHT.label,
                        tr("Contagem regressiva. Se sair do app, o tempo pausa e chegam lembretes para voltar."),
                        selected = mode == FocusMode.LIGHT,
                    ) { mode = FocusMode.LIGHT }
                    ModeOption(
                        Icons.Filled.Lock, FocusMode.HEAVY.label,
                        tr("Bloqueia os outros apps até o tempo acabar. Só telefone, teclado e seus apps liberados funcionam. XP em dobro."),
                        selected = mode == FocusMode.HEAVY,
                        badge = if (!a11yOn) tr("Requer configuração") else null,
                    ) { mode = FocusMode.HEAVY }

                    if (mode != FocusMode.NONE) {
                        Spacer(Modifier.height(16.dp))
                        Text(tr("Duração"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            durationOptions.forEach { m ->
                                FilterChip(selected = minutes == m, onClick = { minutes = m }, label = { Text(tr("{0} min", m)) })
                            }
                            FilterChip(
                                selected = minutes !in durationOptions,
                                onClick = { customDuration = true },
                                label = { Text(if (minutes in durationOptions) tr("Outro…") else tr("{0} min", minutes)) },
                            )
                        }
                        if (mode == FocusMode.HEAVY) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                tr("Saída de emergência: {0}. Ligações de emergência sempre funcionam.", data.settings.emergencyExit.label),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = { start() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                    ) {
                        Icon(Icons.Filled.PlayArrow, null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (mode == FocusMode.NONE) tr("Iniciar cronômetro") else tr("Começar {0} min de foco", minutes),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        tr("O tempo continua contando mesmo se o app fechar. Apagar a tela para ler um livro físico não conta como saída."),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                active.focus == FocusMode.NONE || active.broken -> {
                    // Cronômetro livre (ou foco interrompido pela emergência)
                    if (active.broken) {
                        AssistChip(onClick = {}, label = { Text(tr("Foco interrompido — cronômetro livre")) }, leadingIcon = { Icon(Icons.Filled.LockOpen, null) })
                        Spacer(Modifier.height(8.dp))
                    }
                    TimerFace(active.elapsedMs(now), running = !active.paused, progress = ((active.elapsedMs(now) / 1000) % 60 + 1) / 60f)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (active.paused) tr("Pausado") else tr("Lendo… começou na página {0}", active.startPage),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(24.dp))
                    PauseFinishRow(active.paused, onToggle = { if (active.paused) vm.resumeTimer() else vm.pauseTimer() }, onFinish = { finishDialog = true })
                    TextButton(onClick = { confirmDiscard = true }) { Text(tr("Descartar sessão"), color = cs.error) }
                }

                else -> {
                    val timeUp = Focus.timeUp(active, now)
                    val elapsed = active.elapsedMs(now)
                    AssistChip(
                        onClick = {},
                        label = { Text(active.focus.label + if (active.focus == FocusMode.HEAVY && !timeUp) tr(" · apps bloqueados") else "") },
                        leadingIcon = { Icon(if (active.focus == FocusMode.HEAVY) Icons.Filled.Lock else Icons.Filled.CenterFocusStrong, null) },
                    )
                    Spacer(Modifier.height(8.dp))
                    if (!timeUp) {
                        TimerFace(
                            ms = Focus.remainingMs(active, now),
                            running = !active.paused,
                            progress = (elapsed.toFloat() / active.targetMs).coerceIn(0f, 1f),
                            caption = tr("restantes"),
                        )
                    } else {
                        TimerFace(
                            ms = elapsed - active.targetMs,
                            running = true,
                            progress = 1f,
                            caption = tr("de tempo extra 🎉"),
                            prefix = "+",
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    val status = when {
                        timeUp -> tr("Meta de foco cumprida! Continue lendo se quiser — o tempo extra também conta.")
                        active.focus == FocusMode.LIGHT && active.paused -> tr("Pausado")
                        active.focus == FocusMode.LIGHT ->
                            tr("Saídas do app: {0}", active.distractions) + if (active.awayNow(now) >= 60_000L) tr(" · fora por {0}", Fmt.minutes((active.awayNow(now) / 60_000L).toInt())) else ""
                        else -> tr("Apps bloqueados nesta sessão: {0}", remember(now / 2000L) { vm.blockedCount(active.startedAt) })
                    }
                    Text(status, style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(24.dp))

                    when {
                        timeUp -> Button(
                            onClick = { finishDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                        ) {
                            Icon(Icons.Filled.Check, null)
                            Spacer(Modifier.width(8.dp))
                            Text(tr("Registrar página"), style = MaterialTheme.typography.titleMedium)
                        }
                        active.focus == FocusMode.LIGHT -> {
                            PauseFinishRow(
                                active.paused,
                                onToggle = { if (active.paused) vm.resumeTimer() else vm.pauseTimer() },
                                onFinish = { finishDialog = true },
                                finishLabel = tr("Encerrar"),
                            )
                            TextButton(onClick = { confirmDiscard = true }) { Text(tr("Descartar sessão"), color = cs.error) }
                        }
                        else -> {
                            if (data.settings.emergencyExit != EmergencyExit.NONE) {
                                OutlinedButton(onClick = { emergencyDialog = true }) {
                                    Icon(Icons.Filled.Warning, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(tr("Saída de emergência"))
                                }
                            } else {
                                Text(
                                    tr("Saída de emergência desativada. O celular é liberado quando o tempo acabar."),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
            if (active == null || active.bookId == bookId) {
                Spacer(Modifier.height(24.dp))
                SoundPicker(
                    sound = data.settings.ambientSound,
                    volume = data.settings.ambientVolume,
                    onSound = { vm.setAmbient(it) },
                    onVolume = { vm.setAmbientVolume(it) },
                )
            }
        }
    }

    if (finishDialog && active != null && active.bookId == bookId) {
        val minutesSpent = ceil(active.elapsedMs(System.currentTimeMillis()) / 60_000.0).toInt().coerceAtLeast(1)
        ProgressDialog(
            book = book,
            title = tr("Em que página você parou?"),
            confirmLabel = tr("Salvar sessão"),
            elapsedMinutes = minutesSpent,
            onDismiss = { finishDialog = false },
            onSave = { input ->
                vm.finishTimer(input)
                nav.back()
            },
        )
    }
    if (confirmDiscard) {
        ConfirmDialog(
            title = tr("Descartar sessão?"),
            message = tr("O tempo desta sessão não será registrado."),
            confirmLabel = tr("Descartar"),
            destructive = true,
            onDismiss = { confirmDiscard = false },
            onConfirm = { vm.cancelTimer() },
        )
    }
    if (emergencyDialog) {
        EmergencyDialog(
            type = data.settings.emergencyExit,
            onDismiss = { emergencyDialog = false },
            onConfirm = { vm.emergencyExit() },
        )
    }
    if (setupDialog) {
        FocusSetupDialog(
            accessibilityOn = a11yOn,
            onDismiss = { setupDialog = false },
        )
    }
    if (customDuration) {
        NumberDialog(
            title = tr("Duração do foco"),
            initial = minutes,
            range = 5..180,
            step = 5,
            describe = { Fmt.minutes(it) },
            onDismiss = { customDuration = false },
            onConfirm = { minutes = it },
        )
    }
}

@Composable
private fun SoundPicker(sound: AmbientSound, volume: Float, onSound: (AmbientSound) -> Unit, onVolume: (Float) -> Unit) {
    var v by remember(volume) { mutableFloatStateOf(volume) }
    Column(Modifier.fillMaxWidth()) {
        Text(tr("Som ambiente"), style = MaterialTheme.typography.titleMedium)
        Text(
            tr("Gerado pelo próprio app e toca mesmo com a tela apagada."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AmbientSound.entries.forEach { s ->
                FilterChip(
                    selected = sound == s,
                    onClick = { onSound(s) },
                    label = { Text(s.label) },
                    leadingIcon = {
                        Icon(
                            when (s) {
                                AmbientSound.NONE -> Icons.AutoMirrored.Filled.VolumeOff
                                AmbientSound.RAIN -> Icons.Filled.Grain
                                AmbientSound.FIRE -> Icons.Filled.Whatshot
                                AmbientSound.BROWN, AmbientSound.PINK -> Icons.Filled.GraphicEq
                            },
                            null,
                            Modifier.size(18.dp),
                        )
                    },
                )
            }
        }
        if (sound != AmbientSound.NONE) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.VolumeDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Slider(
                    value = v,
                    onValueChange = { v = it },
                    onValueChangeFinished = { onVolume(v) },
                    modifier = Modifier.weight(1f),
                )
                Icon(Icons.AutoMirrored.Filled.VolumeUp, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                tr("O som começa junto com a sessão e para quando ela termina ou é pausada."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ModeOption(
    icon: ImageVector,
    title: String,
    description: String,
    selected: Boolean,
    badge: String? = null,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) cs.primaryContainer else cs.surfaceContainerLow,
        border = if (selected) BorderStroke(2.dp, cs.primary) else null,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(if (selected) cs.primary else cs.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = if (selected) cs.onPrimary else cs.onSurfaceVariant)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    if (badge != null) {
                        Spacer(Modifier.width(8.dp))
                        Surface(shape = CircleShape, color = cs.secondaryContainer) {
                            Text(badge, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                        }
                    }
                }
                Text(description, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
            RadioButton(selected = selected, onClick = onClick)
        }
    }
}

@Composable
private fun PauseFinishRow(paused: Boolean, onToggle: () -> Unit, onFinish: () -> Unit, finishLabel: String = tr("Concluir")) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
        FilledTonalButton(
            onClick = onToggle,
            modifier = Modifier
                .weight(1f)
                .height(56.dp),
        ) {
            Icon(if (paused) Icons.Filled.PlayArrow else Icons.Filled.Pause, null)
            Spacer(Modifier.width(6.dp))
            Text(if (paused) tr("Continuar") else tr("Pausar"))
        }
        Button(
            onClick = onFinish,
            modifier = Modifier
                .weight(1f)
                .height(56.dp),
        ) {
            Icon(Icons.Filled.Stop, null)
            Spacer(Modifier.width(6.dp))
            Text(finishLabel)
        }
    }
}

@Composable
private fun TimerFace(
    ms: Long,
    running: Boolean,
    progress: Float,
    caption: String = tr("tempo de leitura"),
    prefix: String = "",
    color: Color = MaterialTheme.colorScheme.primary,
) {
    val pulse = rememberInfiniteTransition(label = "pulse")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = if (running) 1.03f else 1f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "scale",
    )
    ProgressRing(
        progress = progress,
        modifier = Modifier
            .size(240.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale },
        stroke = 12.dp,
        color = color,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(prefix + Fmt.stopwatch(ms), style = MaterialTheme.typography.displayMedium)
            Text(caption, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EmergencyDialog(type: EmergencyExit, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    var text by remember { mutableStateOf("") }
    val openedAt = remember { System.currentTimeMillis() }
    val now = rememberNow(250L)
    val waitLeft = ((60_000L - (now - openedAt)) / 1000L).coerceAtLeast(0L)
    val canConfirm = when (type) {
        EmergencyExit.PHRASE -> Focus.phraseMatches(text)
        EmergencyExit.WAIT -> waitLeft == 0L
        EmergencyExit.NONE -> false
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Warning, null) },
        title = { Text(tr("Sair do foco antes do tempo?")) },
        text = {
            Column {
                Text(tr("O celular será liberado e a sessão vira um cronômetro livre (sem as recompensas de foco)."))
                Spacer(Modifier.height(12.dp))
                when (type) {
                    EmergencyExit.PHRASE -> {
                        Text(tr("Para confirmar, digite:"), style = MaterialTheme.typography.labelLarge)
                        Text("\"${Focus.EMERGENCY_PHRASE}\"", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    EmergencyExit.WAIT -> Text(
                        if (waitLeft > 0) tr("Respire fundo. Você poderá sair em {0} s… ou voltar a ler. 🙂", waitLeft) else tr("Pronto, você já pode sair."),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    EmergencyExit.NONE -> {}
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }, enabled = canConfirm) {
                Text(tr("Sair do foco"), color = if (canConfirm) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        dismissButton = { Button(onClick = onDismiss) { Text(tr("Continuar lendo")) } },
    )
}

/** Passo a passo para ligar o bloqueio pesado. */
@Composable
fun FocusSetupDialog(accessibilityOn: Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var batteryOk by remember { mutableStateOf(FocusSystem.isIgnoringBattery(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { batteryOk = FocusSystem.isIgnoringBattery(context) }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Lock, null) },
        title = { Text(tr("Ativar o foco pesado")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SetupStep(
                    1, tr("Ative \"Folio — Modo foco pesado\" em Acessibilidade › Apps instalados. Sempre que instalar uma versão nova do APK, confira se continua ativado."),
                    done = accessibilityOn, action = tr("Abrir acessibilidade"),
                ) { FocusSystem.openAccessibilitySettings(context) }
                SetupStep(
                    2, tr("Se a opção estiver cinza (\"configuração restrita\"): abra as informações do app, toque em ⋮ e em \"Permitir configurações restritas\". Depois repita o passo 1."),
                    done = accessibilityOn, action = tr("Informações do app"),
                ) { FocusSystem.openAppDetails(context) }
                SetupStep(
                    3, tr("Deixe a bateria do Folio \"Sem restrições\" para o Android não encerrar a sessão no meio."),
                    done = batteryOk, action = tr("Liberar bateria"),
                ) { FocusSystem.requestIgnoreBattery(context) }
                Spacer(Modifier.height(8.dp))
                Text(
                    tr("Privacidade: o serviço só vê qual app está aberto durante o foco pesado. Nada da tela é lido ou guardado."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(if (accessibilityOn) tr("Pronto") else tr("Fechar")) } },
    )
}

@Composable
private fun SetupStep(n: Int, text: String, done: Boolean, action: String, onAction: () -> Unit) {
    Row(Modifier.padding(vertical = 8.dp)) {
        Box(
            Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (done) Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
            else Text("$n", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.bodyMedium)
            if (!done) {
                TextButton(onClick = onAction, contentPadding = PaddingValues(0.dp)) { Text(action) }
            }
        }
    }
}
