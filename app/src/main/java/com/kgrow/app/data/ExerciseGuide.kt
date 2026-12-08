package com.kgrow.app.data

data class Guide(val steps: List<String>, val tips: List<String> = emptyList(), val mistakes: List<String> = emptyList())

internal fun gd(vararg steps: String, tips: List<String> = emptyList(), mistakes: List<String> = emptyList()) =
    Guide(steps.toList(), tips, mistakes)

/** Passo a passo de execucao dos exercicios da biblioteca. */
object ExerciseGuide {

    private fun g(vararg steps: String, tips: List<String> = emptyList()) = Guide(steps.toList(), tips)

    private val guides: Map<String, Guide> = mapOf(
        // Peito
        "bench_press" to g(
            "Deite no banco com os olhos alinhados à barra e os pés firmes no chão.",
            "Segure a barra um pouco mais aberto que a largura dos ombros e junte as escápulas.",
            "Tire a barra do suporte e desça controlando até encostar na parte de baixo do peito.",
            "Empurre a barra de volta para cima, estendendo os braços sem travar os cotovelos.",
            tips = listOf("Mantenha os cotovelos a cerca de 45° do tronco.", "Não tire o quadril do banco."),
        ),
        "bench_press_db" to g(
            "Sente no banco com os halteres apoiados nas coxas e deite levando-os para a linha do peito.",
            "Com as palmas para a frente, deixe os halteres ao lado do peito.",
            "Empurre para cima até os braços ficarem quase estendidos, aproximando os halteres.",
            "Desça devagar até sentir o alongamento no peito.",
            tips = listOf("Escápulas juntas e peito aberto o tempo todo."),
        ),
        "incline_bench" to g(
            "Ajuste o banco entre 30° e 45° e deite com os pés firmes.",
            "Segure a barra um pouco mais aberto que os ombros.",
            "Desça a barra até a parte de cima do peito, perto da clavícula.",
            "Empurre para cima em linha reta.",
            tips = listOf("Inclinação muito alta transfere o trabalho para os ombros."),
        ),
        "incline_bench_db" to g(
            "Ajuste o banco entre 30° e 45° e posicione os halteres na altura do peito.",
            "Empurre os halteres para cima, aproximando-os no topo.",
            "Desça controlando até os cotovelos ficarem um pouco abaixo do banco.",
            tips = listOf("Mantenha os punhos alinhados aos cotovelos."),
        ),
        "decline_bench" to g(
            "Prenda as pernas no apoio do banco declinado e deite.",
            "Segure a barra na largura dos ombros ou pouco mais aberto.",
            "Desça a barra até a parte de baixo do peito.",
            "Empurre de volta até estender os braços.",
            tips = listOf("Use alguém para ajudar a tirar e devolver a barra."),
        ),
        "chest_press_machine" to g(
            "Ajuste o banco para as manoplas ficarem na altura do meio do peito.",
            "Apoie bem as costas e segure as manoplas.",
            "Empurre para a frente até quase estender os braços.",
            "Volte devagar até sentir o peito alongar.",
        ),
        "smith_incline" to g(
            "Posicione o banco inclinado sob a barra do Smith, alinhada com a parte de cima do peito.",
            "Destrave a barra girando os punhos.",
            "Desça até perto do peito e empurre de volta.",
            "Ao terminar, gire a barra para travar nos ganchos.",
        ),
        "chest_fly_db" to g(
            "Deite no banco reto com os halteres acima do peito, palmas uma de frente para a outra.",
            "Com os cotovelos levemente flexionados, abra os braços em arco.",
            "Desça até sentir o peito alongar, sem passar muito da linha do banco.",
            "Volte no mesmo arco, como se fosse abraçar uma árvore.",
            tips = listOf("O cotovelo fica fixo: o movimento é só no ombro."),
        ),
        "pec_deck" to g(
            "Ajuste o banco para os braços ficarem na altura do peito.",
            "Apoie as costas e segure as manoplas ou apoie os antebraços nas almofadas.",
            "Feche os braços à frente do peito, contraindo no final.",
            "Volte devagar até sentir o alongamento.",
        ),
        "cable_crossover" to g(
            "Ajuste as polias no alto e segure uma em cada mão.",
            "Dê um passo à frente, incline levemente o tronco e mantenha os cotovelos semiflexionados.",
            "Traga as mãos para baixo e para a frente até se encontrarem na frente do quadril.",
            "Volte controlando até os braços abrirem.",
        ),
        "push_up" to g(
            "Apoie as mãos no chão um pouco mais abertas que os ombros.",
            "Estenda as pernas e mantenha o corpo reto da cabeça aos pés.",
            "Desça até o peito quase tocar o chão.",
            "Empurre o chão para voltar.",
            tips = listOf("Não deixe o quadril cair.", "Para facilitar, apoie os joelhos."),
        ),
        "dips_chest" to g(
            "Segure as barras paralelas e suba com os braços estendidos.",
            "Incline o tronco para a frente e afaste um pouco os cotovelos.",
            "Desça até sentir o peito alongar.",
            "Empurre de volta até estender os braços.",
        ),
        // Costas
        "deadlift" to g(
            "Fique com os pés na largura do quadril e a barra sobre o meio dos pés.",
            "Flexione quadril e joelhos e segure a barra por fora das pernas.",
            "Coluna neutra, peito aberto: empurre o chão com as pernas e estenda o quadril.",
            "Termine em pé com o quadril estendido e desça a barra pelo mesmo caminho.",
            tips = listOf("A barra deve ficar colada nas pernas.", "Nunca arredonde a lombar."),
        ),
        "pull_up" to g(
            "Segure a barra com as palmas para a frente, um pouco mais aberto que os ombros.",
            "Pendure com os braços estendidos e o abdômen firme.",
            "Puxe até o queixo passar da barra, levando os cotovelos para baixo.",
            "Desça controlando até estender os braços.",
            tips = listOf("Evite balançar o corpo.", "Use elástico ou máquina para ajudar, se preciso."),
        ),
        "chin_up" to g(
            "Segure a barra com as palmas viradas para você, na largura dos ombros.",
            "Puxe até o queixo passar da barra.",
            "Desça devagar até estender os braços.",
        ),
        "lat_pulldown" to g(
            "Sente e prenda as coxas sob o apoio.",
            "Segure a barra aberta, palmas para a frente.",
            "Incline levemente o tronco para trás e puxe a barra até a parte de cima do peito.",
            "Volte devagar até estender os braços.",
            tips = listOf("Puxe com os cotovelos, não com as mãos.", "Não leve a barra atrás da nuca."),
        ),
        "lat_pulldown_close" to g(
            "Encaixe o triângulo na polia alta e sente com as coxas presas.",
            "Puxe o triângulo até a parte de cima do peito, cotovelos junto ao corpo.",
            "Volte controlando até estender os braços.",
        ),
        "barbell_row" to g(
            "Segure a barra na largura dos ombros e incline o tronco para a frente, joelhos levemente flexionados.",
            "Coluna neutra, deixe a barra pendurada com os braços estendidos.",
            "Puxe a barra até a barriga, juntando as escápulas.",
            "Desça controlando.",
            tips = listOf("O tronco não deve subir a cada repetição."),
        ),
        "db_row" to g(
            "Apoie um joelho e a mão do mesmo lado no banco.",
            "Com a outra mão, segure o halter com o braço estendido.",
            "Puxe o halter até o quadril, levando o cotovelo para trás.",
            "Desça devagar até estender o braço.",
        ),
        "seated_row" to g(
            "Sente com os pés apoiados e os joelhos levemente flexionados.",
            "Segure o puxador com os braços estendidos e o tronco ereto.",
            "Puxe até a barriga, juntando as escápulas.",
            "Volte devagar sem curvar as costas.",
        ),
        "tbar_row" to g(
            "Posicione-se sobre a barra com o tronco inclinado e o peito aberto.",
            "Segure as pegadas com os braços estendidos.",
            "Puxe até a barra chegar perto do peito.",
            "Desça controlando.",
        ),
        "machine_row" to g(
            "Ajuste o banco para as pegadas ficarem na altura do peito e apoie o peito na almofada.",
            "Puxe as pegadas para trás juntando as escápulas.",
            "Volte devagar até estender os braços.",
        ),
        "pullover_cable" to g(
            "De pé, de frente para a polia alta, segure a barra ou corda com os braços estendidos.",
            "Incline levemente o tronco para a frente.",
            "Leve a barra para baixo em arco até as coxas, sem dobrar os cotovelos.",
            "Volte devagar até a altura da cabeça.",
        ),
        "back_extension" to g(
            "Ajuste o apoio na altura do quadril e prenda os pés.",
            "Cruze os braços no peito e desça o tronco com a coluna reta.",
            "Suba até o corpo ficar alinhado, sem passar disso.",
        ),
        // Ombros
        "ohp" to g(
            "Em pé, segure a barra na altura dos ombros, mãos um pouco mais abertas que eles.",
            "Contraia abdômen e glúteos.",
            "Empurre a barra para cima até estender os braços, passando a cabeça por baixo dela.",
            "Desça controlando até os ombros.",
            tips = listOf("Não arqueie a lombar para empurrar."),
        ),
        "ohp_db" to g(
            "Sente no banco com encosto e leve os halteres à altura dos ombros.",
            "Empurre para cima até quase estender os braços.",
            "Desça devagar até a altura das orelhas.",
        ),
        "shoulder_press_machine" to g(
            "Ajuste o banco para as pegadas ficarem na altura dos ombros.",
            "Empurre para cima até quase estender os braços.",
            "Desça controlando.",
        ),
        "arnold_press" to g(
            "Sente com os halteres na frente dos ombros, palmas viradas para você.",
            "Ao empurrar para cima, gire os punhos até as palmas ficarem para a frente.",
            "Desça fazendo o caminho inverso.",
        ),
        "lateral_raise" to g(
            "Em pé, segure os halteres ao lado do corpo.",
            "Com os cotovelos levemente flexionados, eleve os braços para os lados.",
            "Pare na altura dos ombros.",
            "Desça devagar.",
            tips = listOf("Use carga leve e evite balançar o tronco.", "Pense em levar os cotovelos, não as mãos."),
        ),
        "lateral_raise_cable" to g(
            "Fique de lado para a polia baixa e segure o cabo com a mão mais distante.",
            "Eleve o braço para o lado até a altura do ombro.",
            "Desça controlando.",
        ),
        "front_raise" to g(
            "Em pé, segure os halteres na frente das coxas.",
            "Eleve um ou os dois braços à frente até a altura dos ombros.",
            "Desça devagar.",
        ),
        "rear_delt_fly" to g(
            "Incline o tronco para a frente, quase paralelo ao chão, com os halteres pendurados.",
            "Com os cotovelos levemente flexionados, abra os braços para os lados.",
            "Junte as escápulas no topo e desça devagar.",
        ),
        "reverse_pec_deck" to g(
            "Sente de frente para o encosto do voador.",
            "Segure as pegadas com os braços estendidos à frente.",
            "Abra os braços para trás até a linha do corpo.",
            "Volte controlando.",
        ),
        "face_pull" to g(
            "Prenda a corda na polia na altura do rosto.",
            "Segure com as palmas para baixo e dê um passo para trás.",
            "Puxe a corda em direção ao rosto, abrindo as mãos e levando os cotovelos para fora e para cima.",
            "Volte devagar.",
        ),
        "upright_row" to g(
            "Em pé, segure a barra na frente das coxas com as mãos na largura dos ombros.",
            "Puxe a barra para cima perto do corpo, levando os cotovelos para o alto.",
            "Pare na altura do peito e desça devagar.",
            tips = listOf("Se sentir dor no ombro, abra mais a pegada ou troque o exercício."),
        ),
        "shrug" to g(
            "Em pé, segure os halteres ao lado do corpo.",
            "Eleve os ombros em direção às orelhas.",
            "Segure um instante no topo e desça devagar.",
            tips = listOf("Não gire os ombros: o movimento é só para cima e para baixo."),
        ),
        "shrug_bb" to g(
            "Segure a barra na frente das coxas, mãos na largura dos ombros.",
            "Eleve os ombros em direção às orelhas.",
            "Desça devagar.",
        ),
        // Biceps
        "barbell_curl" to g(
            "Em pé, segure a barra com as palmas para a frente, na largura dos ombros.",
            "Com os cotovelos junto ao corpo, flexione os braços levando a barra até os ombros.",
            "Desça devagar até estender os braços.",
            tips = listOf("Não balance o tronco para subir a barra."),
        ),
        "ez_curl" to g(
            "Segure a barra W nas partes inclinadas, palmas para cima.",
            "Flexione os cotovelos levando a barra até o peito.",
            "Desça controlando.",
        ),
        "db_curl" to g(
            "Em pé, segure os halteres ao lado do corpo, palmas para dentro.",
            "Suba um braço de cada vez, girando a palma para cima durante o movimento.",
            "Desça devagar e repita com o outro braço.",
        ),
        "hammer_curl" to g(
            "Segure os halteres com as palmas viradas para o corpo.",
            "Flexione os cotovelos mantendo a pegada neutra.",
            "Desça devagar.",
        ),
        "preacher_curl" to g(
            "Sente no banco Scott com a parte de trás dos braços apoiada.",
            "Segure a barra com as palmas para cima.",
            "Flexione até a barra chegar perto dos ombros.",
            "Desça devagar, sem estender totalmente de forma brusca.",
        ),
        "incline_curl" to g(
            "Deite em um banco inclinado a cerca de 45° com os braços pendurados.",
            "Flexione os cotovelos levando os halteres até os ombros.",
            "Desça devagar até alongar o bíceps.",
        ),
        "cable_curl" to g(
            "De frente para a polia baixa, segure a barra com as palmas para cima.",
            "Flexione os cotovelos mantendo-os ao lado do corpo.",
            "Desça controlando.",
        ),
        "concentration_curl" to g(
            "Sente e apoie a parte de trás do braço na parte interna da coxa.",
            "Flexione o cotovelo levando o halter até o ombro.",
            "Desça devagar.",
        ),
        // Triceps
        "triceps_pushdown" to g(
            "De frente para a polia alta, segure a barra com as palmas para baixo.",
            "Cotovelos colados ao corpo.",
            "Empurre a barra para baixo até estender os braços.",
            "Volte até a altura do peito sem mexer os cotovelos.",
        ),
        "triceps_rope" to g(
            "Prenda a corda na polia alta e segure com as palmas uma de frente para a outra.",
            "Com os cotovelos junto ao corpo, empurre a corda para baixo.",
            "No final, afaste as mãos para os lados.",
            "Volte controlando.",
        ),
        "skull_crusher" to g(
            "Deite no banco com a barra W acima do peito, braços estendidos.",
            "Flexione apenas os cotovelos, levando a barra em direção à testa.",
            "Estenda os braços de volta.",
            tips = listOf("Mantenha os cotovelos apontando para o teto."),
        ),
        "overhead_ext" to g(
            "Sente e segure um halter com as duas mãos acima da cabeça.",
            "Desça o halter atrás da cabeça flexionando os cotovelos.",
            "Estenda os braços de volta.",
            tips = listOf("Cotovelos apontando para a frente, perto da cabeça."),
        ),
        "overhead_ext_cable" to g(
            "De costas para a polia, segure a corda atrás da cabeça.",
            "Incline levemente o tronco à frente.",
            "Estenda os braços à frente e acima da cabeça.",
            "Volte devagar.",
        ),
        "close_grip_bench" to g(
            "Deite no banco e segure a barra com as mãos na largura dos ombros.",
            "Desça a barra até a parte de baixo do peito com os cotovelos junto ao corpo.",
            "Empurre de volta até estender os braços.",
        ),
        "dips_triceps" to g(
            "Apoie as mãos na borda de um banco atrás de você e estenda as pernas.",
            "Desça o corpo flexionando os cotovelos até cerca de 90°.",
            "Empurre de volta para cima.",
            tips = listOf("Mantenha as costas perto do banco."),
        ),
        "kickback" to g(
            "Incline o tronco à frente apoiando uma mão e um joelho no banco.",
            "Com o braço colado ao corpo e o cotovelo a 90°, segure o halter.",
            "Estenda o cotovelo levando o halter para trás.",
            "Volte devagar.",
        ),
        // Antebraco
        "wrist_curl" to g(
            "Sente e apoie os antebraços nas coxas, mãos para fora dos joelhos, palmas para cima.",
            "Deixe a barra descer até a ponta dos dedos.",
            "Flexione os punhos subindo a barra.",
        ),
        "reverse_curl" to g(
            "Segure a barra com as palmas para baixo.",
            "Flexione os cotovelos levando a barra até os ombros.",
            "Desça devagar.",
        ),
        "farmer_walk" to g(
            "Pegue um halter pesado em cada mão.",
            "Fique ereto com os ombros para trás.",
            "Caminhe com passos curtos e firmes pelo tempo ou distância definidos.",
        ),
        // Pernas
        "squat" to g(
            "Apoie a barra no trapézio e afaste os pés na largura dos ombros.",
            "Contraia o abdômen e desça levando o quadril para trás e para baixo.",
            "Desça até as coxas ficarem pelo menos paralelas ao chão.",
            "Suba empurrando o chão com os pés inteiros.",
            tips = listOf("Joelhos acompanham a ponta dos pés.", "Calcanhares sempre no chão."),
        ),
        "front_squat" to g(
            "Apoie a barra na frente dos ombros, cotovelos altos.",
            "Desça mantendo o tronco o mais ereto possível.",
            "Suba empurrando o chão.",
        ),
        "smith_squat" to g(
            "Posicione a barra do Smith no trapézio, pés um pouco à frente do corpo.",
            "Destrave e desça até as coxas ficarem paralelas ao chão.",
            "Suba e trave a barra ao final.",
        ),
        "hack_squat" to g(
            "Apoie as costas e os ombros na máquina, pés na largura dos ombros.",
            "Destrave e desça flexionando os joelhos.",
            "Suba empurrando a plataforma.",
        ),
        "leg_press" to g(
            "Sente com as costas apoiadas e os pés na plataforma na largura dos ombros.",
            "Destrave e desça a plataforma flexionando os joelhos.",
            "Empurre de volta sem travar os joelhos no final.",
            tips = listOf("Não deixe o quadril sair do encosto na descida."),
        ),
        "leg_extension" to g(
            "Sente com as costas apoiadas e o rolo sobre a parte de baixo das canelas.",
            "Estenda os joelhos até as pernas ficarem retas.",
            "Desça devagar.",
        ),
        "bulgarian_split" to g(
            "De costas para um banco, apoie o peito de um pé sobre ele.",
            "Com halteres nas mãos, desça flexionando o joelho da frente.",
            "Suba empurrando com a perna da frente.",
            "Complete as repetições e troque a perna.",
        ),
        "lunge" to g(
            "Em pé, com halteres nas mãos, dê um passo largo à frente.",
            "Desça até os dois joelhos ficarem perto de 90°.",
            "Empurre com a perna da frente para voltar.",
            "Alterne as pernas.",
        ),
        "goblet_squat" to g(
            "Segure um halter ou kettlebell na frente do peito.",
            "Desça o quadril entre os joelhos com o tronco ereto.",
            "Suba empurrando o chão.",
        ),
        "rdl" to g(
            "Em pé, segure a barra na frente das coxas.",
            "Com os joelhos levemente flexionados, leve o quadril para trás descendo a barra rente às pernas.",
            "Desça até sentir o posterior da coxa alongar.",
            "Volte estendendo o quadril.",
            tips = listOf("Coluna neutra do começo ao fim."),
        ),
        "rdl_db" to g(
            "Segure os halteres na frente das coxas.",
            "Leve o quadril para trás e desça os halteres perto das pernas.",
            "Suba estendendo o quadril.",
        ),
        "leg_curl_lying" to g(
            "Deite de bruços na máquina com o rolo logo acima dos calcanhares.",
            "Flexione os joelhos levando o rolo em direção aos glúteos.",
            "Desça devagar.",
        ),
        "leg_curl_seated" to g(
            "Sente com o rolo atrás dos calcanhares e trave a almofada sobre as coxas.",
            "Flexione os joelhos levando o rolo para baixo e para trás.",
            "Volte devagar.",
        ),
        "good_morning" to g(
            "Apoie a barra no trapézio, pés na largura do quadril.",
            "Com os joelhos levemente flexionados, incline o tronco à frente levando o quadril para trás.",
            "Volte à posição em pé.",
            tips = listOf("Use carga leve e mantenha a coluna neutra."),
        ),
        "hip_thrust" to g(
            "Apoie a parte de cima das costas em um banco e a barra sobre o quadril.",
            "Pés no chão na largura do quadril.",
            "Empurre o quadril para cima até o corpo ficar alinhado dos ombros aos joelhos.",
            "Contraia os glúteos no topo e desça devagar.",
        ),
        "glute_kickback" to g(
            "Prenda a tornozeleira na polia baixa.",
            "Apoie as mãos na máquina e leve a perna para trás e para cima.",
            "Contraia o glúteo no topo e volte devagar.",
        ),
        "abductor" to g(
            "Sente na máquina com as almofadas do lado de fora dos joelhos.",
            "Abra as pernas o máximo possível.",
            "Volte devagar.",
        ),
        "adductor" to g(
            "Sente na máquina com as almofadas do lado de dentro dos joelhos.",
            "Feche as pernas.",
            "Volte devagar.",
        ),
        "calf_standing" to g(
            "Apoie a ponta dos pés na plataforma e os ombros sob as almofadas.",
            "Deixe os calcanhares descerem para alongar.",
            "Suba na ponta dos pés o máximo possível.",
            "Segure um instante e desça devagar.",
        ),
        "calf_seated" to g(
            "Sente com a ponta dos pés na plataforma e a almofada sobre os joelhos.",
            "Desça os calcanhares e suba na ponta dos pés.",
        ),
        "calf_leg_press" to g(
            "No leg press, apoie só a ponta dos pés na parte de baixo da plataforma.",
            "Com as pernas estendidas, empurre com a ponta dos pés.",
            "Volte devagar, alongando a panturrilha.",
        ),
        // Abdomen
        "crunch" to g(
            "Deite de costas com os joelhos flexionados e os pés no chão.",
            "Mãos atrás da cabeça ou cruzadas no peito.",
            "Tire os ombros do chão contraindo o abdômen.",
            "Desça devagar.",
            tips = listOf("Não puxe o pescoço com as mãos."),
        ),
        "cable_crunch" to g(
            "Ajoelhe de frente para a polia alta segurando a corda ao lado da cabeça.",
            "Flexione o tronco levando os cotovelos em direção às coxas.",
            "Volte devagar.",
        ),
        "hanging_leg_raise" to g(
            "Pendure na barra com os braços estendidos.",
            "Eleve as pernas até a altura do quadril ou mais, sem balançar.",
            "Desça devagar.",
        ),
        "plank" to g(
            "Apoie os antebraços e as pontas dos pés no chão.",
            "Mantenha o corpo reto da cabeça aos calcanhares.",
            "Contraia abdômen e glúteos e segure pelo tempo definido.",
            tips = listOf("Não deixe o quadril subir nem cair."),
        ),
        "side_plank" to g(
            "Deite de lado e apoie o antebraço no chão, abaixo do ombro.",
            "Eleve o quadril até o corpo ficar reto.",
            "Segure pelo tempo definido e troque de lado.",
        ),
        "russian_twist" to g(
            "Sente com os joelhos flexionados e incline o tronco para trás.",
            "Tire os pés do chão, se conseguir.",
            "Gire o tronco de um lado para o outro levando as mãos ao lado do quadril.",
        ),
        "stomach_vacuum" to g(
            "Em pé, com as mãos no quadril, solte todo o ar dos pulmões.",
            "Puxe o umbigo para dentro e para cima, como se quisesse encostá-lo na coluna.",
            "Segure a contração respirando de forma curta pelo tempo definido.",
            "Solte devagar e descanse antes da próxima série.",
            tips = listOf("Faça de estômago vazio, de preferência pela manhã.", "Trabalha o transverso do abdômen, que ajuda a deixar a cintura mais firme."),
        ),
        "ab_wheel" to g(
            "Ajoelhe e segure a roda com os braços estendidos à frente.",
            "Role para a frente estendendo o corpo, sem deixar a lombar cair.",
            "Volte contraindo o abdômen.",
        ),
        // Corpo todo / cardio
        "clean" to g(
            "Comece como no levantamento terra, com a barra sobre o meio dos pés.",
            "Puxe a barra do chão de forma explosiva estendendo quadril e joelhos.",
            "Encolha os ombros e puxe o corpo para baixo da barra.",
            "Receba a barra na frente dos ombros com os cotovelos altos.",
        ),
        "kb_swing" to g(
            "Pés um pouco mais abertos que os ombros, kettlebell no chão à frente.",
            "Leve o kettlebell para trás entre as pernas flexionando o quadril.",
            "Estenda o quadril de forma explosiva, levando o kettlebell até a altura do peito.",
            "Deixe descer e repita.",
            tips = listOf("A força vem do quadril, não dos braços."),
        ),
        "burpee" to g(
            "Em pé, agache e apoie as mãos no chão.",
            "Jogue os pés para trás ficando em posição de prancha.",
            "Faça uma flexão (opcional) e traga os pés de volta para perto das mãos.",
            "Salte para cima estendendo os braços.",
        ),
        "treadmill" to g(
            "Suba na esteira parada e segure as laterais ao ligar.",
            "Comece caminhando e aumente a velocidade aos poucos.",
            "Mantenha a postura ereta e solte as mãos quando estiver estável.",
        ),
        "bike" to g(
            "Ajuste o banco para o joelho ficar levemente flexionado com o pedal embaixo.",
            "Pedale mantendo o tronco estável.",
            "Ajuste a carga para manter o ritmo desejado.",
        ),
        "elliptical" to g(
            "Suba no elíptico e segure as alças.",
            "Movimente pernas e braços de forma coordenada.",
            "Ajuste a resistência conforme o objetivo.",
        ),
        "rowing_machine" to g(
            "Prenda os pés e segure a pegada com os braços estendidos.",
            "Empurre com as pernas, depois incline o tronco levemente para trás e puxe a pegada até a barriga.",
            "Volte na ordem inversa: braços, tronco e pernas.",
        ),
        "stairs" to g(
            "Suba na máquina e segure levemente as laterais.",
            "Suba os degraus com o pé inteiro em cada passo.",
            "Mantenha o tronco ereto, sem apoiar o peso nos braços.",
        ),
        "jump_rope" to g(
            "Segure as pontas da corda com os cotovelos perto do corpo.",
            "Gire a corda com os punhos.",
            "Salte baixo, na ponta dos pés, a cada volta.",
        ),
    )

    private val all: Map<String, Guide> by lazy {
        guides.mapValues { (id, g) -> g.copy(mistakes = baseMistakes[id].orEmpty()) } +
            upperGuides + armGuides + lowerGuides + coreGuides
    }

    fun get(id: String): Guide? = all[id]

    private val withoutImages = setOf("burpee", "stomach_vacuum", "kb_halo", "jumping_jacks", "air_bike")
    private val withImages: Set<String> by lazy { all.keys - withoutImages }

    fun hasImages(id: String): Boolean = id in withImages

    fun imagePath(id: String, frame: Int): String = "exercises/${id}_$frame.webp"
}
