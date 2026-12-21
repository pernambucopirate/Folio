@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package io.github.pernambucopirate.folio.ui

import io.github.pernambucopirate.folio.i18n.tr

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import io.github.pernambucopirate.folio.ui.components.CelebrationHost
import io.github.pernambucopirate.folio.ui.screens.AchievementsScreen
import io.github.pernambucopirate.folio.ui.screens.AllowedAppsScreen
import io.github.pernambucopirate.folio.ui.screens.QuotesScreen
import io.github.pernambucopirate.folio.ui.screens.WrappedScreen
import io.github.pernambucopirate.folio.ui.screens.BookDetailScreen
import io.github.pernambucopirate.folio.ui.screens.EditBookScreen
import io.github.pernambucopirate.folio.ui.screens.HomeScreen
import io.github.pernambucopirate.folio.ui.screens.LibraryScreen
import io.github.pernambucopirate.folio.ui.screens.SearchScreen
import io.github.pernambucopirate.folio.ui.screens.SessionScreen
import io.github.pernambucopirate.folio.ui.screens.SettingsScreen
import io.github.pernambucopirate.folio.ui.screens.StatsScreen
import io.github.pernambucopirate.folio.ui.screens.GenresScreen
import io.github.pernambucopirate.folio.ui.theme.FolioTheme

private data class TopDest(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)

private val topDestinations = listOf(
    TopDest("home", tr("Início"), Icons.Outlined.Home, Icons.Filled.Home),
    TopDest("library", tr("Estante"), Icons.Outlined.CollectionsBookmark, Icons.Filled.CollectionsBookmark),
    TopDest("stats", tr("Estatísticas"), Icons.Outlined.Insights, Icons.Filled.Insights),
    TopDest("achievements", tr("Conquistas"), Icons.Outlined.EmojiEvents, Icons.Filled.EmojiEvents),
)

/** Ações de navegação compartilhadas pelas telas. */
class Nav(private val nav: NavHostController) {
    fun back() { nav.popBackStack() }
    fun book(id: String) = nav.navigate("book/$id") { launchSingleTop = true }
    fun addBook() = nav.navigate("search") { launchSingleTop = true }
    fun newBookForm() = nav.navigate("edit") { launchSingleTop = true }
    fun editBook(id: String) = nav.navigate("edit?bookId=$id") { launchSingleTop = true }
    fun session(id: String) = nav.navigate("session/$id") { launchSingleTop = true }
    fun settings() = nav.navigate("settings") { launchSingleTop = true }
    fun allowedApps() = nav.navigate("allowed_apps") { launchSingleTop = true }
    fun quotes() = nav.navigate("quotes") { launchSingleTop = true }
    fun genres() = nav.navigate("genres") { launchSingleTop = true }
    fun wrapped(year: Int) = nav.navigate("wrapped/$year") { launchSingleTop = true }
    fun tab(route: String) = nav.navigate(route) {
        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    /** Depois de cadastrar: abre o livro e tira busca/formulário da pilha. */
    fun bookAfterCreate(id: String) = nav.navigate("book/$id") {
        popUpTo("search") { inclusive = true }
        launchSingleTop = true
    }
}

@Composable
fun FolioRoot(vm: AppViewModel) {
    val data by vm.data.collectAsStateWithLifecycle()
    val celebrations by vm.celebrations.collectAsStateWithLifecycle()

    FolioTheme(themeMode = data.settings.themeMode, dynamicColor = data.settings.dynamicColor, pureBlack = data.settings.pureBlack) {
        val navController = rememberNavController()
        val nav = remember(navController) { Nav(navController) }
        val entry by navController.currentBackStackEntryAsState()
        val route = entry?.destination?.route
        val showBar = topDestinations.any { it.route == route }

        // Telas largas (tablets, dobráveis abertos, celular deitado): trilho lateral e conteúdo centralizado.
        val wide = LocalConfiguration.current.screenWidthDp >= 600

        val host: @Composable (Modifier) -> Unit = { m ->
            NavHost(navController = navController, startDestination = "home", modifier = m) {
                    composable("home") { HomeScreen(vm, data, nav) }
                    composable("library") { LibraryScreen(vm, data, nav) }
                    composable("stats") { StatsScreen(vm, data, nav) }
                    composable("achievements") { AchievementsScreen(data) }
                    composable("settings") { SettingsScreen(vm, data, nav) }
                    composable("search") { SearchScreen(vm, nav) }
                    composable("allowed_apps") { AllowedAppsScreen(vm, data, nav) }
                    composable("quotes") { QuotesScreen(vm, data, nav) }
                    composable("genres") { GenresScreen(vm, data, nav) }
                    composable("wrapped/{year}", arguments = listOf(navArgument("year") { type = NavType.IntType })) { e ->
                        WrappedScreen(data, nav, e.arguments?.getInt("year") ?: java.time.LocalDate.now().year)
                    }
                    composable(
                        "edit?bookId={bookId}",
                        arguments = listOf(navArgument("bookId") { type = NavType.StringType; nullable = true; defaultValue = null }),
                    ) { e ->
                        EditBookScreen(vm, data, nav, e.arguments?.getString("bookId"))
                    }
                    composable("book/{bookId}", arguments = listOf(navArgument("bookId") { type = NavType.StringType })) { e ->
                        BookDetailScreen(vm, data, nav, e.arguments?.getString("bookId").orEmpty())
                    }
                    composable("session/{bookId}", arguments = listOf(navArgument("bookId") { type = NavType.StringType })) { e ->
                        SessionScreen(vm, data, nav, e.arguments?.getString("bookId").orEmpty())
                    }
            }
        }

        Box(Modifier.fillMaxSize()) {
            Scaffold(
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (!wide) AnimatedVisibility(
                        visible = showBar,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                    ) {
                        NavigationBar {
                            topDestinations.forEach { d ->
                                val selected = route == d.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { if (!selected) nav.tab(d.route) },
                                    icon = { Icon(if (selected) d.selectedIcon else d.icon, contentDescription = d.label) },
                                    label = { Text(d.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                )
                            }
                        }
                    }
                },
            ) { padding ->
                if (wide) {
                    Row(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                        if (showBar) {
                            NavigationRail(Modifier.fillMaxHeight()) {
                                Spacer(Modifier.weight(1f))
                                topDestinations.forEach { d ->
                                    val selected = route == d.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { if (!selected) nav.tab(d.route) },
                                        icon = { Icon(if (selected) d.selectedIcon else d.icon, contentDescription = d.label) },
                                        label = { Text(d.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                            }
                        }
                        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                            host(Modifier.widthIn(max = 840.dp).fillMaxSize())
                        }
                    }
                } else {
                    host(Modifier.padding(padding).consumeWindowInsets(padding))
                }
            }

            CelebrationHost(
                celebrations = celebrations,
                data = data,
                onRate = { id, r -> vm.setRating(id, r) },
                onDismiss = { vm.consume(it) },
            )
        }
    }
}
