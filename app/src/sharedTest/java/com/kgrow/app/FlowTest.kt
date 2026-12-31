package com.kgrow.app

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kgrow.app.data.*
import com.kgrow.app.rest.RestController
import com.kgrow.app.ui.Routes
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/**
 * O app de verdade, tocado como uma pessoa toca. Roda no PC (Robolectric) e num Android de verdade
 * no GitHub Actions, com o mesmo código.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class FlowTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<Context>()
    private val repo get() = Repository.get(ctx)
    private val onDevice = Build.FINGERPRINT != "robolectric"
    private val rule = createAndroidComposeRule<MainActivity>()

    /** Cada teste começa como app recém-instalado, com a notificação já permitida. */
    private val clean = object : ExternalResource() {
        override fun before() {
            if (Build.VERSION.SDK_INT >= 33 && onDevice) InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(ctx.packageName, Manifest.permission.POST_NOTIFICATIONS)
            RestController.init(ctx)
            repo.updateData { AppData(routines = DailyPlanner.starterRoutines(), folders = listOf("Shape em V")) }
            repo.updateSettings { Settings(vProgramAdded = true, whiteDefault = true) }
        }
    }

    @get:Rule val chain: RuleChain = RuleChain.outerRule(clean).around(rule)

    @After fun stopRest() { rule.runOnUiThread { RestController.skip() } }

    private fun onboarded(change: (Settings) -> Settings = { it }) {
        repo.updateSettings { change(it.copy(onboarded = true, sex = Sex.MALE, birthYear = 2000, heightCm = 178, profileWeightKg = 78.0)) }
        rule.waitForIdle()
    }
    private fun wait(text: String, substring: Boolean = false, ignoreCase: Boolean = false) =
        rule.waitUntilAtLeastOneExists(hasText(text, substring = substring, ignoreCase = ignoreCase), 15_000)
    private fun tap(text: String) { wait(text); rule.onAllNodesWithText(text).onFirst().performClick(); rule.waitForIdle() }
    private fun tapIcon(description: String) {
        rule.waitUntilAtLeastOneExists(hasContentDescription(description), 15_000)
        rule.onAllNodesWithContentDescription(description).onFirst().performClick(); rule.waitForIdle()
    }
    /** O app ignora um segundo "voltar" colado no primeiro, então espera como uma pessoa esperaria. */
    private fun goBack() { android.os.SystemClock.sleep(500); tapIcon("Voltar") }
    private fun field(label: String, value: String) { rule.onNode(hasText(label) and hasSetTextAction()).performScrollTo().performTextInput(value) }

    @Test fun primeiroAcessoAteOTreino() {
        tap("Montar meu plano"); wait("Sobre você")
        rule.onNodeWithText("Continuar").assertIsNotEnabled()
        rule.onNodeWithText("Masculino").performScrollTo().performClick()
        field("Idade", "25"); field("Altura", "90"); field("Peso", "78")
        // Um valor impossível não passa, e o app diz o que corrigir
        wait("Confira a altura", substring = true)
        rule.onNodeWithText("Continuar").assertIsNotEnabled()
        rule.onNode(hasText("Altura") and hasSetTextAction()).performTextReplacement("178")
        tap("Continuar"); wait("Há quanto tempo você treina?")
        tap("Continuar"); wait("Qual é o seu objetivo?")
        tap("Continuar"); wait("Qual o foco do seu shape?")
        tap("Continuar"); wait("Sua rotina de treino")
        tap("Continuar"); wait("O que tem na sua academia?")
        tap("Continuar"); wait("Seu plano está pronto")
        tap("Começar a treinar")
        rule.waitUntil(15_000) { repo.settings.value.onboarded }
        assertEquals(78.0, repo.data.value.body.single().weightKg!!, 0.0)
        assertNotNull(Nutrition.targets(repo.settings.value, repo.data.value.body))
        tap("Começar treino"); wait("Concluir")
        assertNotNull(repo.data.value.active)
    }

    @Test fun treinoDescansoEConclusao() {
        onboarded(); tap("Começar treino"); wait("Concluir")
        rule.waitUntilAtLeastOneExists(hasContentDescription("Concluir série"), 15_000)
        tapIcon("Concluir série")
        rule.waitUntil(15_000) { RestController.state.value != null }
        wait("Pular"); tap("+15"); tap("Pular")
        rule.waitUntil(5_000) { RestController.state.value == null }
        assertTrue(repo.data.value.active!!.exercises.first().sets.first().done)
        tap("Concluir"); wait("Concluir treino?")
        rule.onAllNodesWithText("Concluir").onLast().performClick()
        rule.waitUntil(15_000) { repo.data.value.active == null }
        assertEquals(1, repo.data.value.workouts.size)
        // Abre o resumo do treino, e voltar leva ao início
        wait("Resumo do treino"); tapIcon("Voltar"); wait("Recuperação muscular")
    }

    /** Primeiro treino da pessoa: o peso já vem posto, e a resposta no fim da série muda a próxima na hora. */
    @Test fun marcarOEsforcoAcertaAProximaSerie() {
        onboarded { it.copy(autoStartRest = false) }; tap("Começar treino"); wait("Concluir")
        fun sets() = repo.data.value.active!!.exercises.first().sets
        val work = sets().indexOfFirst { it.type != SetType.WARMUP }
        assertTrue("todas as séries já têm peso", sets().all { it.weight != null })
        val kg = sets()[work].weight!!
        repeat(work + 1) { i ->
            rule.waitUntilAtLeastOneExists(hasContentDescription("Concluir série"), 15_000)
            rule.onAllNodesWithContentDescription("Concluir série").onFirst().performScrollTo().performClick()
            rule.waitUntil(15_000) { sets()[i].done }
        }
        wait("Quantas repetições ainda dava?")
        rule.onNodeWithContentDescription("Sobraram 5 ou mais").performScrollTo().performClick()
        rule.waitUntil(15_000) { sets()[work + 1].weight!! > kg }
        wait("próxima sobe para", substring = true)
        assertEquals("a série feita fica como foi", kg, sets()[work].weight!!, 0.0)
        // Um toque na resposta reabre a pergunta
        rule.onNodeWithText("próxima sobe para", substring = true).performScrollTo().performClick()
        wait("Quantas repetições ainda dava?")
        rule.onNodeWithContentDescription("Até a falha").performScrollTo().performClick()
        rule.waitUntil(15_000) { sets()[work + 1].weight!! <= kg }
    }

    /** Começar e pular o descanso bem rápido fechava o app em alguns celulares. */
    @Test fun descansoLigaEDesligaSemFechar() {
        onboarded()
        repeat(25) { i ->
            rule.runOnUiThread { RestController.start("Supino", 60, "Próxima: Supino") }
            if (i % 3 == 0) Thread.sleep(40)
            rule.runOnUiThread { RestController.skip() }
            if (i % 5 == 0) Thread.sleep(120)
        }
        // No Android de verdade, o descanso também precisa terminar sozinho
        if (onDevice) {
            rule.runOnUiThread { RestController.start("Supino", 2) }
            rule.waitUntil(15_000) { RestController.state.value == null }
        }
        wait("Recuperação muscular")
    }

    /** No Android 16 a contagem aparece como atualização ao vivo; nos anteriores, com o visual próprio do app. */
    @Test fun contagemDoDescansoUsaOVisualCertoDoAndroid() {
        onboarded()
        rule.runOnUiThread { RestController.start("Supino", 60, "Próxima: Supino · série 2 de 4") }
        val n = RestController.serviceNotification()
        if (Build.VERSION.SDK_INT >= 36) {
            @Suppress("DEPRECATION") assertNull("visual próprio impede a atualização ao vivo", n.contentView)
            assertTrue("o pedido de atualização ao vivo", n.extras.getBoolean(androidx.core.app.NotificationCompat.EXTRA_REQUEST_PROMOTED_ONGOING))
            assertTrue("precisa ficar fixa", n.flags and android.app.Notification.FLAG_ONGOING_EVENT != 0)
            // O Android 16 de estreia ainda não entendia o pedido: só a atualização 16.1 mostra ao vivo
            if (Build.VERSION.SDK_INT_FULL >= 3600001) assertTrue("não pode virar atualização ao vivo", n.hasPromotableCharacteristics())
        } else @Suppress("DEPRECATION") assertNotNull(n.contentView)
        assertEquals("Supino · série 2 de 4", n.extras.getCharSequence("android.text").toString())
    }

    /** Escolher um som nos ajustes troca o aviso do fim do descanso. */
    @Test fun escolherSomDoDescanso() {
        onboarded()
        rule.runOnUiThread { rule.activity.setContent { SoundSheetHost() } }
        tap("Ringue")
        assertEquals(RestSound.BOXE, repo.settings.value.restSound)
        tap("Sem som")
        assertEquals(RestSound.NONE, repo.settings.value.restSound)
        // Sem som não há contagem sonora, e a opção fica apagada
        rule.onNodeWithText("Contagem nos 3 segundos finais").assertIsNotEnabled()
    }

    @androidx.compose.runtime.Composable
    private fun SoundSheetHost() {
        val s = repo.settings.collectAsState().value
        com.kgrow.app.ui.theme.KGrowTheme(s) { com.kgrow.app.ui.components.RestSoundContent(s, repo::updateSettings) }
    }

    /** Excluir um treino volta para a lista, sem fechar também a tela de trás. */
    @Test fun excluirTreinoVoltaParaOHistorico() {
        onboarded()
        val w = Workout(name = "Treino antigo", endedAt = System.currentTimeMillis(), exercises = listOf(WorkoutExercise(exerciseId = "squat", sets = listOf(WorkoutSet(weight = 60.0, reps = 8, done = true)))))
        repo.updateData { it.copy(workouts = listOf(w)) }
        tapIcon("Histórico"); wait("Treino antigo")
        rule.onNodeWithText("Treino antigo").performScrollTo().performClick()
        tapIcon("Opções"); tap("Excluir"); wait("Excluir treino?")
        rule.onAllNodesWithText("Excluir").onLast().performClick()
        rule.waitUntil(10_000) { repo.data.value.workouts.isEmpty() }
        wait("Nenhum treino"); wait("Histórico")
    }

    @Test fun abasEAtalhos() {
        onboarded()
        // A biblioteca de exercícios mora dentro dos treinos
        tapIcon("Treinos"); wait("Sua semana com o coach")
        rule.onNodeWithText("Exercícios").performScrollTo().performClick(); wait("Buscar exercício")
        rule.onNode(hasSetTextAction()).performTextInput("supino reto"); wait("Supino reto", substring = true)
        goBack(); wait("Programas prontos")
        tapIcon("Progresso"); wait("Seu progresso aparece aqui")
        tapIcon("Dieta"); wait("Calorias", substring = true); tapIcon("Início")
        wait("Recuperação muscular")
    }

    /** Os blocos do início abrem o detalhe de cada um, e começar pelo treino completo não deixa essa tela para trás. */
    @Test fun inicioAbreOsDetalhes() {
        onboarded()
        wait("exercícios ·", substring = true)
        rule.onNode(hasText("exercícios ·", substring = true)).performClick(); wait("Treino de hoje"); goBack()
        tap("Recuperação muscular"); wait("Seu corpo hoje"); goBack()
        tapIcon("Somar 200 ml de água")
        rule.waitUntil(5_000) { repo.data.value.waterToday().sumOf { it.ml } == 200 }
        tap("Dieta"); wait("Fotografar refeição"); tapIcon("Início")
        wait("exercícios ·", substring = true)
        rule.onNode(hasText("exercícios ·", substring = true)).performClick(); wait("Treino de hoje")
        tap("Começar treino"); wait("Concluir")
        assertNotNull(repo.data.value.active)
        // Minimizar volta ao início, que passa a mostrar o treino em andamento
        rule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        wait("Continuar treino"); wait("Treino em andamento")
        // Reabrir a mesma tela logo em seguida conta como toque duplo
        android.os.SystemClock.sleep(700)
        tap("Continuar treino"); wait("Concluir")
    }

    /** O toque no widget ou na notificação abre a tela pedida, mesmo com outra por cima. */
    @Test fun atalhosDeForaAbremATelaCerta() {
        onboarded()
        fun open(route: String) { rule.runOnUiThread { ViewModelProvider(rule.activity)[AppViewModel::class.java].openRoute.value = route }; rule.waitForIdle() }
        open(Routes.WATER); wait("Outra quantidade")
        open(Routes.HOME); wait("Recuperação muscular")
        open(Routes.NUTRITION); open(Routes.ROUTINES); wait("Shape em V", substring = true)
        tapIcon("Início"); wait("Recuperação muscular")
    }

    /** A rotina aberta para editar mostra o que ela tem, mesmo depois de um rascunho, e guarda a edição ao girar a tela. */
    @Test fun editarRotinaMostraEGuarda() {
        onboarded()
        val r = repo.data.value.routines.first()
        fun open(route: String) { rule.runOnUiThread { ViewModelProvider(rule.activity)[AppViewModel::class.java].openRoute.value = route }; rule.waitForIdle() }
        open(Routes.routine("new")); wait("Nova rotina")
        rule.onNode(hasText("Nome da rotina") and hasSetTextAction()).performTextInput("Rascunho")
        open(Routes.routine(r.id)); wait("Editar rotina"); wait(r.name); wait("EXERCÍCIOS (${r.exercises.size})", ignoreCase = true)
        rule.onNode(hasText(r.name) and hasSetTextAction()).performTextReplacement("Meu treino")
        rule.activityRule.scenario.recreate()
        wait("Meu treino"); tap("Salvar")
        rule.waitUntil(5_000) { repo.data.value.routines.first { it.id == r.id }.name == "Meu treino" }
        assertEquals(r.exercises, repo.data.value.routines.first { it.id == r.id }.exercises)
    }

    /** Dois toques rápidos abrem e fecham uma tela só. */
    @Test fun toqueDuploValeUm() {
        onboarded()
        val settings = rule.onNodeWithContentDescription("Configurações").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        rule.runOnUiThread { settings(); settings() }
        wait("Seu nome")
        val back = rule.onNodeWithContentDescription("Voltar").fetchSemanticsNode().config[SemanticsActions.OnClick].action!!
        rule.runOnUiThread { back(); back() }
        wait("Recuperação muscular")
        rule.waitUntilDoesNotExist(hasText("Seu nome"), 5_000)
    }

    /** Campo de texto dentro de um diálogo, com teclado: renomear, dar nome, anotar. */
    @Test fun digitarNumDialogo() {
        assumeTrue("o Android simulado trava com campo de texto em diálogo", onDevice)
        onboarded(); tapIcon("Configurações"); wait("Seu nome")
        rule.onNodeWithText("Seu nome").performScrollTo().performClick()
        rule.waitUntilAtLeastOneExists(hasSetTextAction(), 10_000)
        rule.onNode(hasSetTextAction()).performTextReplacement("Ana")
        tap("Salvar")
        rule.waitUntil(5_000) { repo.settings.value.userName == "Ana" }
    }

    @Test fun fotoDaRefeicaoTemOndeSerGravada() {
        assumeTrue(onDevice)
        val uri = com.kgrow.app.ui.components.newMealPhoto(ctx)
        ctx.contentResolver.openOutputStream(uri)!!.use { it.write(1) }
        assertEquals(1, ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().size })
    }

    @Test fun treinoSobreviveAFecharATela() {
        onboarded(); tap("Começar treino")
        rule.waitUntilAtLeastOneExists(hasContentDescription("Concluir série"), 15_000)
        val id = repo.data.value.active!!.id
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        assertEquals(id, repo.data.value.active!!.id)
        repo.flushNow()
        // No PC o repositório é o mesmo entre os testes e guarda a pasta do primeiro
        if (onDevice) assertTrue(java.io.File(ctx.filesDir, "kgrow-data.json").readText().contains(id))
    }
}
