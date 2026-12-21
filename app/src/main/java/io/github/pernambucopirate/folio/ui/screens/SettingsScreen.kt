@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui.screens

import io.github.pernambucopirate.folio.i18n.tr

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.ExperimentalMaterial3Api
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.pernambucopirate.folio.focus.FocusSystem
import io.github.pernambucopirate.folio.focus.SystemModes as FocusSystemModes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.github.pernambucopirate.folio.data.*
import io.github.pernambucopirate.folio.ui.AppViewModel
import io.github.pernambucopirate.folio.ui.Nav
import io.github.pernambucopirate.folio.ui.components.ConfirmDialog
import io.github.pernambucopirate.folio.ui.components.KoSyncDialog
import io.github.pernambucopirate.folio.ui.components.NextcloudDialog
import io.github.pernambucopirate.folio.ui.components.SftpDialog
import io.github.pernambucopirate.folio.ui.components.NumberDialog
import io.github.pernambucopirate.folio.ui.components.TextInputDialog
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: AppViewModel, data: LibraryData, nav: Nav) {
    val s = data.settings
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    fun toast(msg: String) { scope.launch { snackbar.showSnackbar(msg) } }

    var editName by remember { mutableStateOf(false) }
    var editDaily by remember { mutableStateOf(false) }
    var editYearly by remember { mutableStateOf(false) }
    var editTime by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<android.net.Uri?>(null) }
    var focusSetup by remember { mutableStateOf(false) }
    var dndOk by remember { mutableStateOf(FocusSystemModes.canToggleDnd(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { dndOk = FocusSystemModes.canToggleDnd(context) }
    var kosyncDialog by remember { mutableStateOf(false) }
    var kosyncHelp by remember { mutableStateOf(false) }
    var sftpDialog by remember { mutableStateOf(false) }
    var ncDialog by remember { mutableStateOf(false) }
    var ncRestoreList by remember { mutableStateOf(false) }
    var ncToRestore by remember { mutableStateOf<String?>(null) }
    val listImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importBookList(uri) { toast(it) }
    }
    var a11yOn by remember { mutableStateOf(FocusSystem.isAccessibilityEnabled(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { a11yOn = FocusSystem.isAccessibilityEnabled(context) }

    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.updateSettings { it.copy(reminderEnabled = granted) }
        if (!granted) toast(tr("Permita as notificações para receber o lembrete."))
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.exportBackup(uri) { toast(it) }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) pendingImport = uri
    }

    fun setReminder(enabled: Boolean) {
        if (enabled && Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            vm.updateSettings { it.copy(reminderEnabled = enabled) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tr("Ajustes")) },
                navigationIcon = { IconButton(onClick = { nav.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, tr("Voltar")) } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            Section(tr("Perfil"))
            SettingRow(Icons.Filled.Person, tr("Seu nome"), s.userName.ifBlank { tr("Toque para definir") }) { editName = true }

            Section(tr("Metas"))
            SettingRow(Icons.Filled.TrackChanges, tr("Meta diária"), tr("{0} por dia", Fmt.pages(s.dailyPageGoal))) { editDaily = true }
            SettingRow(Icons.Filled.Flag, tr("Desafio anual"), tr("{0} em {1}", Fmt.books(s.yearlyBookGoal), LocalDate.now().year)) { editYearly = true }

            Section(tr("Lembrete"))
            SettingRow(
                Icons.Filled.Notifications,
                tr("Lembrete diário"),
                tr("Avisa se você ainda não bateu a meta do dia"),
                trailing = { Switch(checked = s.reminderEnabled, onCheckedChange = { setReminder(it) }) },
            ) { setReminder(!s.reminderEnabled) }
            SettingRow(
                Icons.Filled.Schedule,
                tr("Horário"),
                String.format(java.util.Locale.US, "%02d:%02d", s.reminderHour, s.reminderMinute),
                enabled = s.reminderEnabled,
            ) { editTime = true }
            SettingRow(Icons.Filled.NotificationsActive, tr("Testar notificação"), tr("Mostra o lembrete agora"), enabled = s.reminderEnabled) {
                vm.testReminder()
            }

            Section(tr("Modo foco"))
            SettingRow(
                Icons.Filled.Lock,
                tr("Bloqueio do foco pesado"),
                if (a11yOn) tr("Ativo — pronto para usar") else tr("Desativado — toque para configurar"),
            ) { focusSetup = true }
            SettingRow(
                Icons.Filled.Apps,
                tr("Apps liberados"),
                if (s.allowedApps.isEmpty()) tr("Só telefone e teclado") else tr("{0} app(s) além de telefone e teclado", s.allowedApps.size),
            ) { nav.allowedApps() }
            Text(
                tr("Saída de emergência do foco pesado"),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            )
            Row(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EmergencyExit.entries.forEach { e ->
                    FilterChip(
                        selected = s.emergencyExit == e,
                        onClick = { vm.updateSettings { it.copy(emergencyExit = e) } },
                        label = { Text(e.label) },
                    )
                }
            }
            if (s.emergencyExit == EmergencyExit.NONE) {
                Text(
                    tr("Sem saída: o celular só é liberado quando o tempo acabar (ligações de emergência continuam funcionando)."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            SettingRow(
                Icons.Filled.BatterySaver,
                tr("Economia de bateria no foco pesado"),
                if (FocusSystemModes.canToggleSaver(context)) tr("Liga ao começar e desliga ao terminar")
                else tr("Falta liberar pelo PC: adb shell pm grant {0} android.permission.WRITE_SECURE_SETTINGS", context.packageName),
                trailing = { Switch(checked = s.focusBatterySaver, onCheckedChange = { v -> vm.updateSettings { it.copy(focusBatterySaver = v) } }) },
            ) { vm.updateSettings { it.copy(focusBatterySaver = !s.focusBatterySaver) } }
            SettingRow(
                Icons.Filled.DoNotDisturbOn,
                tr("Não perturbe no cronômetro livre e no foco leve"),
                if (dndOk) tr("Silencia notificações durante a sessão e restaura no fim")
                else tr("Toque para permitir o acesso ao Não perturbe"),
                trailing = { Switch(checked = s.focusDnd, onCheckedChange = { v -> vm.updateSettings { it.copy(focusDnd = v) } }) },
            ) { if (!dndOk) FocusSystemModes.openDndAccess(context) else vm.updateSettings { it.copy(focusDnd = !s.focusDnd) } }
            SettingRow(
                Icons.Filled.ScreenLockPortrait,
                tr("Fixar a tela também"),
                tr("Usa a fixação de apps do Android no foco pesado (ative \"Fixar app\" nas configurações de segurança)"),
                trailing = { Switch(checked = s.pinScreen, onCheckedChange = { v -> vm.updateSettings { it.copy(pinScreen = v) } }) },
            ) { vm.updateSettings { it.copy(pinScreen = !s.pinScreen) } }

            Section(tr("Idioma"))
            LanguageRow()

            Section(tr("Aparência"))
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(ThemeMode.SYSTEM to tr("Sistema"), ThemeMode.LIGHT to tr("Claro"), ThemeMode.DARK to tr("Escuro")).forEach { (mode, label) ->
                    FilterChip(
                        selected = s.themeMode == mode,
                        onClick = { vm.updateSettings { it.copy(themeMode = mode) } },
                        label = { Text(label) },
                        leadingIcon = {
                            Icon(
                                when (mode) {
                                    ThemeMode.SYSTEM -> Icons.Filled.Smartphone
                                    ThemeMode.LIGHT -> Icons.Filled.WbSunny
                                    ThemeMode.DARK -> Icons.Filled.NightsStay
                                },
                                null,
                                Modifier.size(18.dp),
                            )
                        },
                    )
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                SettingRow(
                    Icons.Filled.Palette,
                    tr("Cores do papel de parede"),
                    tr("Usa as cores do Material You do seu celular"),
                    trailing = { Switch(checked = s.dynamicColor, onCheckedChange = { v -> vm.updateSettings { it.copy(dynamicColor = v) } }) },
                ) { vm.updateSettings { it.copy(dynamicColor = !s.dynamicColor) } }
            }
            SettingRow(
                Icons.Filled.Brightness2,
                tr("Preto profundo (AMOLED)"),
                if (s.themeMode == ThemeMode.LIGHT) tr("Vale quando o tema está escuro (Escuro ou Sistema)") else tr("Fundo preto puro no tema escuro — economiza bateria em telas OLED"),
                trailing = { Switch(checked = s.pureBlack, onCheckedChange = { v -> vm.updateSettings { it.copy(pureBlack = v) } }) },
            ) { vm.updateSettings { it.copy(pureBlack = !s.pureBlack) } }

            Section(tr("KOReader (Kindle)"))
            val connected = s.kosyncUser.isNotBlank() && s.kosyncKey.isNotBlank()
            SettingRow(
                Icons.Filled.Sync,
                tr("Conta do KOReader Sync"),
                if (connected) tr("Conectado como {0}", s.kosyncUser) else tr("Toque para entrar e trazer a % lida no Kindle"),
            ) { kosyncDialog = true }
            if (connected) {
                SettingRow(
                    Icons.Filled.Refresh,
                    if (vm.kosyncBusy) tr("Sincronizando…") else tr("Sincronizar agora"),
                    if (s.kosyncLastAt > 0) tr("Última vez: {0}", Fmt.date(s.kosyncLastAt)) else tr("Ainda não sincronizado"),
                    enabled = !vm.kosyncBusy,
                ) { vm.syncKoreader { toast(it) } }
                SettingRow(
                    Icons.Filled.Autorenew,
                    tr("Sincronizar ao abrir o app"),
                    tr("Busca o progresso no máximo a cada 10 minutos"),
                    trailing = { Switch(checked = s.kosyncAuto, onCheckedChange = { v -> vm.updateSettings { it.copy(kosyncAuto = v) } }) },
                ) { vm.updateSettings { it.copy(kosyncAuto = !s.kosyncAuto) } }
                SettingRow(Icons.Filled.LinkOff, tr("Desconectar"), tr("Os livros continuam ligados aos arquivos")) { vm.kosyncDisconnect() }
            }
            SettingRow(Icons.AutoMirrored.Filled.HelpOutline, tr("Como configurar no Kindle"), tr("Passo a passo do KOReader")) { kosyncHelp = true }

            val sftpOn = s.sftpHost.isNotBlank()
            SettingRow(
                Icons.Filled.Wifi,
                tr("Kindle via SFTP (Wi-Fi)"),
                if (sftpOn) "${s.sftpUser}@${s.sftpHost}:${s.sftpPort}" else tr("Lê o progresso direto do Kindle pelo servidor SSH do KOReader"),
            ) { sftpDialog = true }
            if (sftpOn) {
                SettingRow(
                    Icons.Filled.Refresh,
                    if (vm.sftpBusy) tr("Lendo o Kindle…") else tr("Sincronizar pelo SFTP agora"),
                    if (s.sftpLastAt > 0) tr("Última vez: {0}", Fmt.date(s.sftpLastAt)) else tr("Ainda não sincronizado"),
                    enabled = !vm.sftpBusy,
                ) { vm.syncKindleSftp { toast(it) } }
                SettingRow(
                    Icons.Filled.Autorenew,
                    tr("Ler o Kindle ao abrir o app"),
                    tr("Se o Kindle estiver na rede, a cada 10 minutos no máximo"),
                    trailing = { Switch(checked = s.sftpAuto, onCheckedChange = { v -> vm.updateSettings { it.copy(sftpAuto = v) } }) },
                ) { vm.updateSettings { it.copy(sftpAuto = !s.sftpAuto) } }
                SettingRow(
                    Icons.Filled.LibraryAdd,
                    tr("Adicionar livros novos do Kindle"),
                    tr("Livros em leitura no Kindle que não estão na estante entram como e-book"),
                    trailing = { Switch(checked = s.sftpImportNew, onCheckedChange = { v -> vm.updateSettings { it.copy(sftpImportNew = v) } }) },
                ) { vm.updateSettings { it.copy(sftpImportNew = !s.sftpImportNew) } }
                SettingRow(Icons.Filled.LinkOff, tr("Esquecer o Kindle"), tr("Apaga o IP e a senha salvos")) { vm.sftpForget() }
            }

            Section(tr("Nextcloud"))
            val ncOn = s.ncUser.isNotBlank() && s.ncPassword.isNotBlank()
            SettingRow(
                Icons.Filled.Cloud,
                tr("Conta do Nextcloud"),
                if (ncOn) tr("{0} · pasta \"{1}\"", s.ncUser, s.ncFolder) else tr("Toque para conectar e guardar backups na sua nuvem"),
            ) { ncDialog = true }
            if (ncOn) {
                SettingRow(
                    Icons.Filled.CloudUpload,
                    if (vm.ncBusy) tr("Enviando…") else tr("Fazer backup agora"),
                    if (s.ncLastBackupAt > 0) tr("Último backup: {0}", Fmt.date(s.ncLastBackupAt)) else tr("Nenhum backup ainda"),
                    enabled = !vm.ncBusy,
                ) { vm.ncBackupNow { toast(it) } }
                SettingRow(
                    Icons.Filled.Autorenew,
                    tr("Backup automático diário"),
                    tr("Ao abrir o app, se o último tiver mais de 24 h · guarda os {0} mais recentes", s.ncKeep),
                    trailing = { Switch(checked = s.ncAuto, onCheckedChange = { v -> vm.updateSettings { it.copy(ncAuto = v) } }) },
                ) { vm.updateSettings { it.copy(ncAuto = !s.ncAuto) } }
                SettingRow(Icons.Filled.CloudDownload, tr("Restaurar do Nextcloud"), tr("Escolha um backup para voltar")) {
                    ncRestoreList = true
                    vm.ncLoadBackups { toast(it) }
                }
                SettingRow(Icons.Filled.LinkOff, tr("Desconectar"), tr("Os backups continuam no servidor")) { vm.ncDisconnect() }
            }

            Section(tr("Seus dados"))
            SettingRow(
                Icons.Filled.LibraryAdd,
                tr("Importar do Goodreads ou StoryGraph"),
                tr("Use o arquivo .csv exportado pelo site (livros repetidos são ignorados)"),
            ) { listImport.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/vnd.ms-excel", "application/octet-stream")) }
            SettingRow(Icons.Filled.FileUpload, tr("Exportar backup"), tr("Salva estante, histórico e conquistas em um arquivo .json")) {
                exportLauncher.launch("folio-backup-${LocalDate.now()}.json")
            }
            SettingRow(Icons.Filled.FileDownload, tr("Importar backup"), tr("Restaura um arquivo exportado (substitui os dados atuais)")) {
                importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
            }
            Text(
                tr("Tudo fica salvo só neste aparelho (e no backup automático do Android, se estiver ativado). ") +
                    tr("Capas escolhidas da galeria não vão no arquivo de backup."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )

            Section(tr("Sobre"))
            AboutSection(data)

            Section(tr("Doação"))
            DonationCard()
        }
    }

    if (editName) {
        TextInputDialog(tr("Seu nome"), s.userName, tr("Como quer ser chamado?"), onDismiss = { editName = false }, onConfirm = { v ->
            vm.updateSettings { it.copy(userName = v) }
        })
    }
    if (editDaily) {
        NumberDialog(
            title = tr("Meta diária de páginas"),
            initial = s.dailyPageGoal,
            range = 5..300,
            step = 5,
            describe = { tr("{0} páginas/dia", it) },
            onDismiss = { editDaily = false },
            onConfirm = { v -> vm.updateSettings { it.copy(dailyPageGoal = v) } },
        )
    }
    if (editYearly) {
        NumberDialog(
            title = tr("Livros por ano"),
            initial = s.yearlyBookGoal,
            range = 1..200,
            step = 1,
            describe = { Fmt.books(it) },
            onDismiss = { editYearly = false },
            onConfirm = { v -> vm.updateSettings { it.copy(yearlyBookGoal = v) } },
        )
    }
    if (editTime) {
        val state = rememberTimePickerState(initialHour = s.reminderHour, initialMinute = s.reminderMinute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { editTime = false },
            title = { Text(tr("Horário do lembrete")) },
            text = { TimePicker(state = state) },
            confirmButton = {
                Button(onClick = {
                    vm.updateSettings { it.copy(reminderHour = state.hour, reminderMinute = state.minute) }
                    editTime = false
                }) { Text(tr("Salvar")) }
            },
            dismissButton = { TextButton(onClick = { editTime = false }) { Text(tr("Cancelar")) } },
        )
    }
    if (focusSetup) FocusSetupDialog(accessibilityOn = a11yOn, onDismiss = { focusSetup = false })
    if (kosyncDialog) {
        KoSyncDialog(
            settings = s,
            busy = vm.kosyncBusy,
            onDismiss = { kosyncDialog = false },
            onConnect = { server, user, password, create ->
                vm.kosyncConnect(server, user, password, create) { ok, msg ->
                    toast(msg)
                    if (ok) {
                        kosyncDialog = false
                        vm.syncKoreader { toast(it) }
                    }
                }
            },
        )
    }
    if (ncDialog) {
        NextcloudDialog(
            settings = s,
            busy = vm.ncBusy,
            onDismiss = { ncDialog = false },
            onSave = { url, user, password, folder ->
                vm.ncConnect(url, user, password, folder) { ok, msg ->
                    toast(msg)
                    if (ok) {
                        ncDialog = false
                        vm.ncBackupNow { toast(it) }
                    }
                }
            },
        )
    }
    if (ncRestoreList) {
        val list = vm.ncBackups
        AlertDialog(
            onDismissRequest = { ncRestoreList = false },
            icon = { Icon(Icons.Filled.CloudDownload, null) },
            title = { Text(tr("Restaurar backup")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    when {
                        list == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
                        list.isEmpty() -> Text(tr("Nenhum backup encontrado na pasta \"{0}\".", s.ncFolder))
                        else -> list.forEach { b ->
                            ListItem(
                                headlineContent = { Text(b.name.removePrefix("folio-").removePrefix(LEGACY_PREFIX).removeSuffix(".zip").replace('_', ' ')) },
                                supportingContent = { Text(tr("{0} KB", b.size / 1024)) },
                                leadingContent = { Icon(Icons.Filled.Restore, null) },
                                modifier = Modifier.clickable { ncToRestore = b.name },
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { ncRestoreList = false }) { Text(tr("Fechar")) } },
        )
    }
    ncToRestore?.let { name ->
        ConfirmDialog(
            title = tr("Restaurar este backup?"),
            message = tr("Estante, histórico, trechos e conquistas atuais serão substituídos pelos do backup. A conexão com o Nextcloud é mantida."),
            confirmLabel = tr("Restaurar"),
            destructive = true,
            onDismiss = { ncToRestore = null },
            onConfirm = {
                ncRestoreList = false
                vm.ncRestore(name) { toast(it) }
            },
        )
    }
    if (sftpDialog) {
        SftpDialog(
            settings = s,
            busy = vm.sftpBusy,
            onDismiss = { sftpDialog = false },
            onSave = { host, port, user, password, path ->
                vm.sftpTestAndSave(host, port, user, password, path) { ok, msg ->
                    toast(msg)
                    if (ok) {
                        sftpDialog = false
                        vm.syncKindleSftp { toast(it) }
                    }
                }
            },
        )
    }
    if (kosyncHelp) {
        AlertDialog(
            onDismissRequest = { kosyncHelp = false },
            icon = { Icon(Icons.Filled.Sync, null) },
            title = { Text(tr("KOReader → Folio")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(tr("1. No Kindle, abra um livro no KOReader e vá no menu de ferramentas › Sincronização de progresso (Progress sync)."))
                    Spacer(Modifier.height(8.dp))
                    Text(tr("2. Entre ou crie uma conta (o servidor padrão é sync.koreader.rocks). Use a mesma conta aqui no Folio."))
                    Spacer(Modifier.height(8.dp))
                    Text(tr("3. Em \"Método de correspondência de documentos\" (Document matching method), escolha \"Nome do arquivo\" (Filename)."))
                    Spacer(Modifier.height(8.dp))
                    Text(tr("4. Ative a sincronização automática do KOReader (ou use \"Enviar progresso agora\")."))
                    Spacer(Modifier.height(8.dp))
                    Text(tr("5. No Folio, edite o livro e preencha \"Arquivo no KOReader\" com o nome exato do arquivo (ex.: Duna.epub)."))
                    Spacer(Modifier.height(12.dp))
                    Text(
                        tr("A porcentagem vem do Kindle e o Folio calcula a página aproximada. O progresso só avança — nunca volta."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = { TextButton(onClick = { kosyncHelp = false }) { Text(tr("Entendi")) } },
        )
    }
    pendingImport?.let { uri ->
        ConfirmDialog(
            title = tr("Restaurar backup?"),
            message = tr("Os dados atuais (estante, histórico e conquistas) serão substituídos pelos do arquivo."),
            confirmLabel = tr("Restaurar"),
            destructive = true,
            onDismiss = { pendingImport = null },
            onConfirm = { vm.importBackup(uri) { toast(it) } },
        )
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp),
    )
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(icon, null, tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) },
        trailingContent = trailing,
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
        modifier = Modifier
            .clickable(enabled = enabled, onClick = onClick),
    )
}
