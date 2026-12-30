package com.kgrow.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kgrow.app.data.ThemeMode
import com.kgrow.app.rest.RestController
import com.kgrow.app.ui.KGrowApp
import com.kgrow.app.ui.Routes
import com.kgrow.app.water.WaterReminder
import android.content.Intent
import com.kgrow.app.ui.theme.KGrowTheme

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleOpen(intent)
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val data by vm.data.collectAsStateWithLifecycle()
            val light = settings.themeMode == ThemeMode.LIGHT
            LaunchedEffect(light) {
                enableEdgeToEdge(
                    statusBarStyle = if (light) SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    else SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                    navigationBarStyle = if (light) SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    else SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                )
                if (Build.VERSION.SDK_INT >= 29) {
                    // Sem a película escura do sistema: a barra de navegação fica totalmente transparente
                    window.isNavigationBarContrastEnforced = false
                    window.isStatusBarContrastEnforced = false
                }
            }
            val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
            val wantsNotification = settings.restNotification && data.active != null
            LaunchedEffect(wantsNotification) {
                if (wantsNotification && Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            val keepOn = settings.keepScreenOn && data.active != null
            LaunchedEffect(keepOn) {
                if (keepOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            KGrowTheme(settings) {
                KGrowApp(vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleOpen(intent)
    }

    private fun handleOpen(intent: Intent?) {
        val target = intent?.getStringExtra(WaterReminder.EXTRA_OPEN) ?: return
        vm.openRoute.value = when (target) {
            WaterReminder.OPEN_WATER -> Routes.WATER
            "workout" -> if (vm.data.value.active != null) Routes.WORKOUT else Routes.ROUTINES
            // Botão do widget: começa o treino do dia na hora, ou volta ao que está em andamento
            "start" -> {
                if (vm.data.value.active == null) com.kgrow.app.widget.todayPlan(vm.data.value, vm.settings.value)?.let(vm::startPlan)
                if (vm.data.value.active != null) Routes.WORKOUT else Routes.ROUTINES
            }
            "nutrition" -> Routes.NUTRITION
            "progress" -> Routes.PROGRESS
            "routines" -> Routes.ROUTINES
            "home" -> Routes.HOME
            "hypertrophy" -> Routes.HYPERTROPHY
            else -> null
        }
        intent.removeExtra(WaterReminder.EXTRA_OPEN)
    }

    override fun onStart() {
        super.onStart()
        RestController.inForeground = true
    }

    override fun onStop() {
        super.onStop()
        RestController.inForeground = false
        vm.flush()
        // Só troca o ícone ao sair do app: alguns launchers fecham a tarefa quando o atalho muda.
        if (!isChangingConfigurations) AppIcon.apply(this, vm.settings.value)
    }
}
