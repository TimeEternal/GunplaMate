package com.gunpla.mate

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import okio.Path.Companion.toOkioPath
import com.gunpla.mate.services.network.VedaApiService
import com.gunpla.mate.services.storage.BuildProgressStore
import com.gunpla.mate.theme.GunplaMateTheme
import com.gunpla.mate.ui.screens.BuildWorkbenchScreen
import com.gunpla.mate.ui.screens.HomeScreen
import com.gunpla.mate.ui.screens.KitDetailScreen
import java.io.File

private const val IMAGE_MEMORY_CACHE_FRACTION = 0.20
private const val IMAGE_MEMORY_CACHE_MIN_BYTES = 16L * 1024L * 1024L
private const val IMAGE_MEMORY_CACHE_MAX_BYTES = 128L * 1024L * 1024L
private const val IMAGE_DISK_CACHE_BYTES = 128L * 1024L * 1024L

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        BuildProgressStore.instance.init(applicationContext)
        VedaApiService.instance.configureDiskCache(applicationContext.cacheDir)

        SingletonImageLoader.setSafe { context ->
            val maxHeapBytes = Runtime.getRuntime().maxMemory()
            val memoryBudgetBytes = (maxHeapBytes * IMAGE_MEMORY_CACHE_FRACTION)
                .toLong()
                .coerceIn(IMAGE_MEMORY_CACHE_MIN_BYTES, IMAGE_MEMORY_CACHE_MAX_BYTES)

            ImageLoader.Builder(context)
                .memoryCache {
                    MemoryCache.Builder()
                        .maxSizeBytes(memoryBudgetBytes)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(File(context.cacheDir, "gunpla_image_cache").toOkioPath())
                        .maxSizeBytes(IMAGE_DISK_CACHE_BYTES)
                        .build()
                }
                .components {
                    add(OkHttpNetworkFetcherFactory(callFactory = { VedaApiService.instance.okHttpClient }))
                }
                .build()
        }

        setContent {
            val snapshot by BuildProgressStore.instance.state.collectAsState()
            GunplaMateTheme(isDark = snapshot.settings.isDarkMode) {
                val navController = rememberNavController()

                NavHost(navController = navController, startDestination = "home") {
                    composable("home") {
                        HomeScreen(
                            snapshot = snapshot,
                            onToggleTheme = {
                                BuildProgressStore.instance.updateSettings { it.copy(isDarkMode = !it.isDarkMode) }
                            },
                            onOpenDetail = { kitId, name, line, coverUrl ->
                                val route = "detail/${enc(kitId)}?name=${enc(name)}&line=${enc(line)}&cover=${enc(coverUrl)}"
                                navController.navigate(route)
                            },
                            onResumeBuild = { rec ->
                                val route = "workbench/${enc(rec.kitId)}?name=${enc(rec.kitName)}&line=${enc(rec.lineShortName)}&cover=${enc(rec.coverUrl)}&section=&mode="
                                navController.navigate(route)
                            }
                        )
                    }

                    composable(
                        route = "detail/{kitId}?name={name}&line={line}&cover={cover}",
                        arguments = listOf(
                            navArgument("kitId") { type = NavType.StringType },
                            navArgument("name") { type = NavType.StringType; defaultValue = "" },
                            navArgument("line") { type = NavType.StringType; defaultValue = "" },
                            navArgument("cover") { type = NavType.StringType; defaultValue = "" }
                        )
                    ) { backStack ->
                        val args = backStack.arguments
                        KitDetailScreen(
                            kitId = dec(args?.getString("kitId")),
                            initialName = dec(args?.getString("name")),
                            initialLine = dec(args?.getString("line")),
                            initialCoverUrl = dec(args?.getString("cover")),
                            snapshot = snapshot,
                            onBack = { navController.popBackStack() },
                            onOpenWorkbench = { kitId, name, line, cover, sectionId, mode ->
                                val route = "workbench/${enc(kitId)}?name=${enc(name)}&line=${enc(line)}&cover=${enc(cover)}&section=${enc(sectionId)}&mode=${enc(mode)}"
                                navController.navigate(route)
                            }
                        )
                    }

                    composable(
                        route = "workbench/{kitId}?name={name}&line={line}&cover={cover}&section={section}&mode={mode}",
                        arguments = listOf(
                            navArgument("kitId") { type = NavType.StringType },
                            navArgument("name") { type = NavType.StringType; defaultValue = "" },
                            navArgument("line") { type = NavType.StringType; defaultValue = "" },
                            navArgument("cover") { type = NavType.StringType; defaultValue = "" },
                            navArgument("section") { type = NavType.StringType; defaultValue = "" },
                            navArgument("mode") { type = NavType.StringType; defaultValue = "" }
                        )
                    ) { backStack ->
                        val args = backStack.arguments
                        BuildWorkbenchScreen(
                            kitId = dec(args?.getString("kitId")),
                            kitName = dec(args?.getString("name")),
                            lineShortName = dec(args?.getString("line")),
                            coverUrl = dec(args?.getString("cover")),
                            initialSectionId = dec(args?.getString("section")),
                            initialMode = dec(args?.getString("mode")),
                            snapshot = snapshot,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }

    private fun enc(value: String): String = Uri.encode(value)
    private fun dec(value: String?): String = value?.let { Uri.decode(it) }.orEmpty()
}
