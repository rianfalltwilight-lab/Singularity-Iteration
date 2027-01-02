# SPDX-License-Identifier: Apache-2.0
"""Every text of ATLAS: key | 简体中文 | English | 日本語 | Русский. tools/data.py writes the four language files from it and fails when one is missing."""
WORDS = r'''
@item.si_atlas
panel|外板件|Panel part|外板部材|Панельная заготовка
beam|承重件|Beam part|梁部材|Балочная заготовка
concrete|基座件|Foundation part|基礎部材|Фундаментная заготовка
wire|线圈件|Winding part|巻線部材|Обмоточная заготовка
pane|玻璃件|Glass part|ガラス部材|Стеклянная заготовка
@block.si_atlas
hull|外壳模块|Hull module|外殻モジュール|Модуль корпуса
frame|承重模块|Frame module|骨組モジュール|Модуль каркаса
base|基座模块|Foundation module|基礎モジュール|Модуль основания
window|观察窗模块|Window module|窓モジュール|Модуль окна
lamp|照明模块|Lamp module|照明モジュール|Модуль освещения
drive|驱动模块|Drive module|駆動モジュール|Приводной модуль
coil|线圈模块|Winding module|巻線モジュール|Модуль обмотки
radiator|散热模块|Radiator module|放熱モジュール|Модуль радиатора
capture|捕获模块|Capture module|捕集モジュール|Модуль захвата
emitter|发射模块|Emitter module|照射モジュール|Модуль излучателя
mirror|镜面模块|Mirror module|反射鏡モジュール|Зеркальный модуль
mass|配重模块|Mass module|錘モジュール|Модуль противовеса
control|控制模块|Control module|制御モジュール|Модуль управления
power|能量端口|Energy port|電力ポート|Энергопорт
power_battery|能量端口|Energy port|電力ポート|Энергопорт
port|货物端口|Goods port|物資ポート|Грузовой порт
piston|自由活塞发电机|Free-piston generator|フリーピストン発電機|Свободнопоршневой генератор
array_core|驱动阵列核心|Drive array core|駆動アレイの中枢|Ядро приводной батареи
combine_core|联合循环电站核心|Combined cycle core|複合発電所の中枢|Ядро парогазовой станции
garden_core|葵园核心|Sunflower field core|ひまわり園の中枢|Ядро солнечного поля
vulcan_core|伏尔甘地热电站核心|VULCAN geothermal core|ウルカヌス地熱発電所の中枢|Ядро геотермальной станции «Вулкан»
tethys_core|忒堤斯抽水蓄能核心|TETHYS pumped storage core|テテュス揚水発電所の中枢|Ядро ГАЭС «Тефида»
achelous_core|阿刻罗俄斯水坝核心|ACHELOUS dam core|アケロオスダムの中枢|Ядро плотины «Ахелой»
alpheus_core|阿尔甫斯水电站核心|ALPHEUS power house core|アルペイオス水力発電所の中枢|Ядро ГЭС «Алфей»
nereus_core|涅柔斯海上平台核心|NEREUS sea platform core|ネレウス海上基地の中枢|Ядро морской платформы «Нерей»
hermes_core|赫尔墨斯货运站核心|HERMES freight core|ヘルメス貨物駅の中枢|Ядро грузовой станции «Гермес»
pillar_core|擎天柱核心|Gravity tower core|重力塔の中枢|Ядро гравитационной башни
argus_core|阿耳戈斯变电站核心|ARGUS switchyard core|アルゴス変電所の中枢|Ядро подстанции «Аргус»
volta_core|伏打储能阵列核心|VOLTA battery core|ボルタ蓄電所の中枢|Ядро батареи «Вольта»
prometheus_core|普罗米修斯深钻核心|PROMETHEUS drill core|プロメテウス深掘機の中枢|Ядро буровой «Прометей»
hyperion_core|许珀里翁加速器核心|HYPERION accelerator core|ヒュペリオン加速器の中枢|Ядро ускорителя «Гиперион»
daedalus_core|代达罗斯制造中心核心|DAEDALUS factory core|ダイダロス工場の中枢|Ядро фабрики «Дедал»
helios_core|赫利俄斯恒星核心|HELIOS star core|ヘリオス恒星の中枢|Ядро звезды «Гелиос»
@si_atlas
tab|擎天计划|Project ATLAS|アトラス計画|Проект «Атлас»
name.piston|自由活塞发电机|Free-piston generator|フリーピストン発電機|Свободнопоршневой генератор
name.array|驱动阵列|Drive array|駆動アレイ|Приводная батарея
name.combine|联合循环电站|Combined cycle plant|複合発電所|Парогазовая станция
name.garden|葵园|Sunflower field|ひまわり園|Солнечное поле
name.vulcan|伏尔甘地热电站|VULCAN geothermal plant|ウルカヌス地熱発電所|Геотермальная станция «Вулкан»
name.tethys|忒堤斯抽水蓄能电站|TETHYS pumped storage|テテュス揚水発電所|ГАЭС «Тефида»
name.achelous|阿刻罗俄斯水坝|ACHELOUS dam|アケロオスダム|Плотина «Ахелой»
name.alpheus|阿尔甫斯水电站|ALPHEUS power house|アルペイオス水力発電所|ГЭС «Алфей»
name.nereus|涅柔斯海上平台|NEREUS sea platform|ネレウス海上基地|Морская платформа «Нерей»
name.hermes|赫尔墨斯货运站|HERMES freight station|ヘルメス貨物駅|Грузовая станция «Гермес»
name.pillar|擎天柱|Gravity tower|重力塔|Гравитационная башня
name.argus|阿耳戈斯区域变电站|ARGUS switchyard|アルゴス変電所|Подстанция «Аргус»
name.volta|伏打储能阵列|VOLTA battery|ボルタ蓄電所|Батарея «Вольта»
name.prometheus|普罗米修斯深层钻机|PROMETHEUS deep drill|プロメテウス深掘機|Глубинная буровая «Прометей»
name.hyperion|许珀里翁粒子加速器|HYPERION accelerator|ヒュペリオン粒子加速器|Ускоритель «Гиперион»
name.daedalus|代达罗斯制造中心|DAEDALUS factory|ダイダロス工場|Фабрика «Дедал»
name.helios|赫利俄斯人造恒星|HELIOS artificial star|ヘリオス人工恒星|Искусственная звезда «Гелиос»
work.array|一排飞轮。把电变成转动存起来，要用时马上还回来。|A row of flywheels. It stores energy as rotation and gives it back at once.|フライホイールの列。電力を回転として蓄え、すぐに返す。|Ряд маховиков. Запасает энергию вращением и сразу отдаёт её.
work.combine|燃气轮机在前，余热再推动汽轮机。同样的燃料能多发一倍的电。以后可以再加一条燃机线。|A gas turbine first, then a steam turbine on its waste heat. It makes twice the energy from the same fuel.|ガスタービンの排熱で蒸気タービンも回す。同じ燃料で二倍の電力。|Газовая турбина, а на её тепле паровая. Вдвое больше энергии из того же топлива.
work.garden|镜子跟着太阳转，把光送到塔顶。白天存下的热，夜里继续发电。|Mirrors follow the sun and send its light to the tower. Heat from the day makes energy at night.|鏡が太陽を追い、光を塔の頂へ送る。昼の熱で夜も発電する。|Зеркала следят за солнцем и шлют свет на башню. Дневное тепло даёт энергию ночью.
work.vulcan|从很深的热岩里取热发电，不烧燃料，日夜不停。抽得太快岩石会变凉，要等它慢慢热回来。底下岩浆越多越好。|It takes heat from deep rock and burns no fuel. Rock that gives too much cools and needs time. Lava below makes it better.|深い熱い岩から熱を取って発電する。燃料は不要。取りすぎると岩が冷え、回復に時間がかかる。下に溶岩が多いほど良い。|Берёт тепло глубоких пород и не жжёт топлива. Если брать слишком быстро, порода остывает и греется медленно. Чем больше лавы внизу, тем лучше.
work.tethys|把水抽到高处存电，放下来发电。水面多高就存了多少。雨水和山上的溪流会白白送电。|It pumps water up to store energy and lets it down to give energy back. The level shows the charge. Rain and brooks add energy for nothing.|水を汲み上げて蓄電し、落として発電する。水位が蓄電量を示す。雨と沢の水は無料の電力になる。|Качает воду наверх, запасая энергию, и спускает, отдавая её. Уровень воды показывает запас. Дождь и ручьи дают энергию даром.
work.achelous|在高处拦住溪流和雨水，供给低处的水电站。建得越高，同样的水发电越多。周围有更高的山、湖和河，来水更多。自己不发电。|It holds the water of brooks and rain high up, for a power house far below. The higher it stands, the more the same water gives. Hills, lakes and rivers around it bring more. It makes no energy by itself.|高い所で沢と雨の水を溜め、低い所の水力発電所へ送る。高いほど同じ水で多く発電する。周りに山・湖・川があると水が増える。自分では発電しない。|Держит наверху воду ручьёв и дождя для электростанции внизу. Чем выше стоит, тем больше даёт та же вода. Горы, озёра и реки вокруг добавляют воды. Сама энергии не даёт.
work.alpheus|用高处水坝的水发电：功率 = 流量 × 落差。先从水坝打通一条隧洞，要用电，也要时间。用多少电开几台，剩下的水留在坝里。|It makes energy from the water of a dam above it: power is flow times height. First it bores a tunnel to the dam, which takes energy and time. Only as many wheels run as are needed; the rest of the water stays in the dam.|上のダムの水で発電する。出力は流量×落差。まずダムまで隧道を掘る。電力と時間が要る。必要な台数だけ回り、残りの水はダムに残る。|Даёт энергию из воды плотины наверху: мощность равна расходу, умноженному на высоту. Сначала бурит туннель к плотине, на это нужны энергия и время. Работает столько колёс, сколько нужно, остальная вода остаётся наверху.
work.nereus|立在海上，用潮汐和海浪发电，从海水里取锂和重水。涨潮落潮时发电，平潮时停。把核心放在海面上。|It stands at sea. Tides and waves give energy, and the water gives lithium and heavy water. It works with flood and ebb and rests at slack water. Put its core on the surface of the sea.|海に立ち、潮と波で発電し、海水からリチウムと重水を取る。満ち引きで発電し、潮止まりで休む。中枢は海面に置く。|Стоит в море. Приливы и волны дают энергию, а вода даёт литий и тяжёлую воду. Работает в прилив и отлив, отдыхает между ними. Ядро ставят на поверхность моря.
work.hermes|用电磁线圈把货舱射上天，由另一座站接住。写明想要什么，有余货的站会自己送来。|Coils throw a capsule into the sky and another station catches it. Say what you want; stations with goods to spare send it.|コイルで貨物カプセルを空へ打ち上げ、別の駅が受け止める。欲しい物を書けば、余っている駅が送ってくる。|Катушки бросают капсулу в небо, а другая станция ловит её. Укажите, что нужно: станции с излишком пришлют сами.
work.pillar|把很重的配重提上去存电，放下来发电。存多久都不会漏。|It lifts a great mass to store energy and lowers it to give energy back. Nothing leaks.|重い錘を持ち上げて蓄電し、下ろして発電する。漏れはない。|Поднимает огромный груз, запасая энергию, и опускает, отдавая её. Без потерь при хранении.
work.argus|把几张电网接到一起。每条线路单独选电压和方向。电不够时先断次要的线路，保住重要的。|It joins several networks. Each line has its own voltage and way. When energy is short, lines that can wait are cut first.|複数の電力網をつなぐ。線ごとに電圧と向きを選ぶ。不足時は後回しの線から切り、重要な線を守る。|Соединяет несколько сетей. У каждой линии своё напряжение и направление. При нехватке сначала отключаются менее важные.
work.volta|一摞摞极板和电解质，就是最早的那种电池，只是大得多。收发电很快，放着不漏；用得越猛，发热损失越多。|Plates and electrolyte in piles: the oldest battery, only much larger. It is fast and does not leak. The harder it works, the more it loses as heat.|極板と電解質を積んだ最古の電池を巨大にした物。充放電は速く、放置しても減らない。酷使するほど熱で失う。|Стопки пластин и электролита: старейшая батарея, только огромная. Быстрая и без утечек. Чем выше нагрузка, тем больше потерь тепла.
work.prometheus|向很深的地方钻，不挖坏地面。用电把矿石送上来。|It drills very deep and leaves the ground whole. It uses energy and brings up ore.|地表を壊さずに深く掘る。電力を使い、鉱石を上げる。|Бурит очень глубоко, не разрушая поверхность. Тратит энергию, поднимает руду.
work.hyperion|把粒子加速到很高的能量，再打到靶上。靶里的原子核会变成另一种元素。|It speeds up particles and lets them hit a target. The nuclei in the target become another element.|粒子を加速して標的に当てる。標的の原子核は別の元素になる。|Разгоняет частицы и бьёт ими по мишени. Ядра мишени становятся другим элементом.
work.daedalus|告诉它要什么、要多少，它自己拆解配方、调配工位，一路做到成品。|Tell it what you want and how many. It plans every step and makes the finished goods.|欲しい物と数を伝えるだけ。工程を組み、完成品まで作る。|Назовите предмет и количество. Она сама спланирует шаги и сделает готовое.
work.helios|在地面上点燃一颗恒星。点火要存够电，之后发的电远远多过消耗。|It lights a star on the ground. The ignition needs much stored energy; after that the star gives far more.|地上に恒星を灯す。点火には大きな蓄電が要るが、その後ははるかに多く生む。|Зажигает звезду на земле. Для розжига нужен большой запас энергии, зато потом она даёт намного больше.
module.hull|合上建筑的外表面。连成一片就是整面墙板。|Closes a building. Several make one wall.|建物を閉じる。並べると一枚の壁になる。|Закрывает здание. Несколько образуют одну стену.
module.frame|承重。一排是梁，一摞是柱，交叉处是节点。|Carries weight. A row is a beam, a stack is a column.|荷重を支える。並べると梁、積むと柱。|Несёт нагрузку. Ряд становится балкой, стопка колонной.
module.base|脚下的地基。上面是防滑板，侧面是混凝土。|The foundation. Tread plate above, concrete at the sides.|基礎。上は滑り止め板、側面はコンクリート。|Основание. Сверху рифлёный лист, по бокам бетон.
module.window|深色玻璃。几块连起来是一整扇窗。|Dark glass. Several make one pane.|暗いガラス。並べると一枚の窓になる。|Тёмное стекло. Несколько образуют одно окно.
module.lamp|灯。连起来是一条灯带。|A lamp. Several make one strip.|照明。並べると一本の灯になる。|Лампа. Несколько образуют полосу.
module.drive|齿轮和主轴。二乘二或三乘三合成一台，叠起来会展开成转子。|Gears and a shaft. Two by two or three by three make one machine; a stack unfolds into a rotor.|歯車と主軸。2×2 か 3×3 で一台になり、重ねると回転子に展開する。|Шестерни и вал. 2×2 или 3×3 образуют одну машину, стопка раскрывается в ротор.
module.coil|铜绕组。会顺着排列方向走线，到转角自己拐弯。|A copper winding. It follows the row and turns with it.|銅の巻線。並びに沿い、角で曲がる。|Медная обмотка. Идёт вдоль ряда и поворачивает вместе с ним.
module.radiator|散热片，也用来吸热。|Fins that give heat away or take it up.|放熱フィン。吸熱にも使う。|Рёбра, отдающие или принимающие тепло.
module.capture|钨面上镀金，后面是电池，接住照在上面的光。|Gold on tungsten with cells behind. It takes the light that falls on it.|タングステンに金、裏にセル。当たる光を受け取る。|Золото на вольфраме, за ним элементы. Принимает падающий свет.
module.emitter|激光发射口。三乘三合成一个大口径。|The mouth of a laser. Three by three make one large mouth.|レーザーの出口。3×3 で大口径になる。|Выход лазера. 3×3 образуют один большой.
module.mirror|收在箱子里的镜子，开机时展开。|A mirror folded into its box. It opens when the plant runs.|箱に畳まれた鏡。運転時に開く。|Зеркало, сложенное в ящик. Раскрывается при работе.
module.mass|实心的钨。只负责重。|Solid tungsten. It is only heavy.|中まで詰まったタングステン。重さだけが役目。|Сплошной вольфрам. Его дело быть тяжёлым.
module.control|控制台。装在建筑里的任何地方，右键都能打开这座建筑。|A console. Anywhere in a building, use it to open the building.|制御盤。建物のどこにあっても、使うと建物を開く。|Пульт. В любом месте здания открывает это здание.
module.power|接导线，送电或收电。潜行右键切换方向。|Connects to cables. Sneak and use it to change the direction.|ケーブルに繋ぐ。スニーク使用で向きを変える。|Подключается к кабелям. Присядьте и используйте, чтобы сменить направление.
module.port|接管道和容器，货物和流体从这里进出。|Goods and fluids go in and out here.|物資と液体の出入口。|Здесь входят и выходят грузы и жидкости.
module.piston|一格就是一台发电机。放进燃料就发电，六面都能接线。|One block is one generator. Put fuel in; every side gives energy.|一ブロックで一台の発電機。燃料を入れると全面から給電する。|Один блок, один генератор. Положите топливо, энергия идёт со всех сторон.
core.kept|里面还有物资和电|It still holds goods and energy|中に物資と電力が残っている|Внутри ещё есть грузы и энергия
console.alone|这个控制台还不属于任何建筑|This console belongs to no building yet|この制御盤はまだどの建物にも属していない|Этот пульт пока не относится ни к одному зданию
layout.busy|先停机，并等施工结束|Stop the plant first and let the site finish|先に停止し、工事が終わるのを待つ|Сначала остановите установку и дождитесь конца стройки
layout.away|有一部分建筑没有加载，走近一些再试|A part of the building is not loaded. Go nearer.|建物の一部が読み込まれていない。近づいて再試行。|Часть здания не загружена. Подойдите ближе.
power.closed|端口：关闭|Port: closed|ポート：閉|Порт: закрыт
power.in|端口：收电|Port: takes energy|ポート：受電|Порт: приём
power.out|端口：送电|Port: gives energy|ポート：給電|Порт: отдача
power.both|端口：收电和送电|Port: takes and gives|ポート：受電と給電|Порт: приём и отдача
piston.off|已停机 · 存 %s EU · 燃料 %s|Stopped · %s EU stored · fuel %s|停止中 · 蓄電 %s EU · 燃料 %s|Остановлен · запас %s EU · топливо %s
piston.run|运行中 · 存 %s EU · 燃料 %s · %s EU/t|Runs · %s EU stored · fuel %s · %s EU/t|運転中 · 蓄電 %s EU · 燃料 %s · %s EU/t|Работает · запас %s EU · топливо %s · %s EU/t
piston.empty|没有燃料 · 存 %s EU|No fuel · %s EU stored|燃料なし · 蓄電 %s EU|Нет топлива · запас %s EU
piston.full|存满了，等着送电 · 存 %s EU · 燃料 %s|Full, waits for demand · %s EU stored · fuel %s|満充電、需要待ち · 蓄電 %s EU · 燃料 %s|Полон, ждёт спроса · запас %s EU · топливо %s
page.run|概况|Status|概況|Обзор
page.site|施工|Site|施工|Стройка
page.store|仓储|Store|倉庫|Склад
page.make|制造|Make|製造|Заказы
page.want|货运|Freight|貨物|Грузы
page.lines|线路|Lines|線路|Линии
button.start|启动|Start|起動|Пуск
button.stop|停机|Stop|停止|Стоп
button.trip|紧急熄灭|Trip|緊急消火|Аварийно
button.trip.tip|立刻熄灭恒星。下次要重新点火。|Puts the star out at once. It must be lit again.|恒星を直ちに消す。再点火が必要。|Сразу гасит звезду. Потом её нужно разжечь снова.
button.show|投影|Outline|投影|Контур
button.hide|收起|Hide|消す|Скрыть
button.show.tip|在原地显示还缺的方块。白色是空位，红色是放错的或挡路的。|Shows in place what is missing. Pale: a block must come. Red: a wrong one is there.|足りないブロックをその場に表示。白は空き、赤は誤りや障害物。|Показывает на месте, чего не хватает. Белое: пусто. Красное: стоит не то.
button.look|勘察|Survey|測量|Осмотр
button.look.tip|检查整块场地，不改动任何东西|Looks at the whole site and changes nothing|敷地全体を調べる。何も変えない|Осматривает площадку, ничего не меняя
button.build|开工|Build|着工|Строить
button.build.tip|用仓储里的材料和端口送来的电施工|Builds with the goods in the store and the energy from its ports|倉庫の資材とポートの電力で施工する|Строит из материалов склада на энергии портов
button.repair|修复|Repair|修復|Ремонт
button.repair.tip|补上缺失和损坏的方块|Puts back what is missing or broken|欠けた部分や壊れた部分を直す|Восстанавливает недостающее и сломанное
button.pause|暂停|Pause|中断|Пауза
button.go|继续|Go on|再開|Далее
button.earth.on|清土 开|Ground: on|整地 入|Грунт: да
button.earth.off|清土 关|Ground: off|整地 切|Грунт: нет
button.earth.tip|是否允许施工时挖走场地里的天然土石。别人的方块永远不动。|Whether the site may take away natural ground. Blocks of players are never touched.|敷地内の自然の土石を取り除くか。人が置いたブロックには触れない。|Можно ли убирать природный грунт. Блоки игроков не трогаются никогда.
button.remove|拆除|Take down|解体|Разобрать
button.sure|确定？|Sure?|本当に？|Точно?
button.remove.tip|拆掉建筑，材料全部退回仓储|Takes the building down. All goods come back to the store.|建物を解体する。資材はすべて倉庫へ戻る。|Разбирает здание. Все материалы возвращаются на склад.
button.zone.tip|选择要不要建这个分区|Choose whether to build this section|この区画を建てるか選ぶ|Выберите, строить ли эту секцию
button.make|下单|Order|注文|Заказать
button.make.tip|材料够就开始制造|Starts when all goods are there|資材が足りれば製造を始める|Начнёт, если материалов хватает
button.want|想要|Want|要求|Нужно
button.want.tip|这座站里至少要有这么多。别的站会一直补到这个数。|This station shall have so many. The others keep it at that number.|この駅に置いておきたい数。他の駅が補充し続ける。|Сколько должно быть на этой станции. Другие будут пополнять запас.
button.line.gives|送电|Gives|送電|Отдаёт
button.line.takes|收电|Takes|受電|Берёт
button.line.way.tip|切换方向：从这条线路收电，或向它送电。断路器会先断开再换向。|Turns the line round: the yard takes energy from it or gives it. The breaker opens first.|向きを切り替える：この線から受電、または送電。先に遮断器が開く。|Меняет направление: брать с линии или отдавать в неё. Сначала выключатель размыкается.
button.line.volt.tip|这条线路的送电电压。每秒检查一次导线，超过它能承受的就断开。机器能不能承受要你自己确认。|The voltage of this line. Its cable is checked once a second, and the line opens if that is too much for it. Whether your machines bear it, you must know.|この線の送電電圧。導線は毎秒点検し、耐えられなければ切断する。機械が耐えられるかは自分で確認する。|Напряжение линии. Кабель проверяется раз в секунду; если он не выдержит, линия отключится. Выдержат ли машины, проверьте сами.
button.line.rank.0|重要|Vital|重要|Важная
button.line.rank.1|普通|Plain|普通|Обычная
button.line.rank.2|可延后|Can wait|後回し|Подождёт
button.line.rank.tip|电不够时，先断“可延后”，再断“普通”，“重要”的不断。有电了会自动接回。|When energy is short, lines that can wait are cut first, then plain ones. Vital lines stay. All come back by themselves.|不足時は「後回し」から切り、次に「普通」。「重要」は切らない。回復すれば自動で戻る。|При нехватке сначала отключаются «Подождёт», затем «Обычные». «Важные» остаются. Потом всё включится само.
button.line.rank.in|变电站在对方电网里算哪一级用电。“可延后”表示只取对方用剩的电。|How urgent the yard is as a load of that network. Can wait: it takes only what is left over.|相手の電力網での変電所の優先度。「後回し」なら余った分だけ受け取る。|Насколько важна подстанция как потребитель той сети. «Подождёт»: берёт только излишек.
button.line.on|接通|Connect|接続|Вкл.
button.line.off|断开|Cut off|切断|Откл.
button.line.off.tip|把这条线路和变电站断开或接回，其他线路不受影响|Cuts this line off or connects it. The others go on.|この線だけを切断・接続する。他の線には影響しない|Отключает или включает эту линию. Остальные работают.
line.in|收|In|受|Вх
line.out|送|Out|送|Вых
line.at|线路 %s，%s|Line %s. %s|線路 %s、%s|Линия %s. %s
line.now|线路 %s：%s|Line %s: %s|線路 %s：%s|Линия %s: %s
line.state.0|已手动断开|Cut off by hand|手動で切断|Отключена вручную
line.state.1|已接通|Connected|接続中|Включена
line.state.2|等待接通|Waits to connect|接続待ち|Ждёт включения
line.state.3|电不够，暂时断开|Cut for now, energy is short|不足のため一時切断|Временно отключена
line.state.4|导线承受不了这个电压|Too high for its cable|導線が電圧に耐えられない|Велико для кабеля
line.alone|端口还没接导线|No cable at the port|ポートに導線がない|К порту не подведён кабель
line.bears|导线最多承受 %s V|The cable bears %s V|導線の上限 %s V|Кабель держит %s В
line.bears.all|导线能承受任何电压|The cable bears any voltage|導線はどの電圧にも耐える|Кабель держит любое напряжение
line.unmet|这段线路还缺 %s EU/t|This line still lacks %s EU/t|この線は %s EU/t 不足|Линии не хватает %s EU/t
line.hint|每条线路在“线路”页单独设置|Set each line on the page Lines|各線は「線路」で設定する|Линии настраиваются на странице «Линии»
search|搜索|Search|検索|Поиск
phase.unbuilt|还没建好|Not yet whole|未完成|Ещё не построено
phase.array.rest|已收拢|Folded|格納中|Сложен
phase.array.open|正在展开|Unfolds|展開中|Раскрывается
phase.array.lift|充电|Takes energy|充電中|Заряжается
phase.array.fall|放电|Gives energy|放電中|Отдаёт
phase.array.hold|保持转速|Holds its speed|回転を維持|Держит обороты
phase.combine.rest|停机|At rest|停止|Стоит
phase.combine.purge|吹扫|Purges|パージ|Продувка
phase.combine.light|点火|Lights|点火|Розжиг
phase.combine.run|运行|Runs|運転|Работает
phase.combine.cool|冷却停机|Cools down|冷却停止|Остывает
phase.garden.rest|镜场已收拢|Mirrors folded|鏡は格納中|Зеркала сложены
phase.garden.aim|镜子正在对准太阳|Mirrors turn to the sun|鏡を太陽へ向けている|Зеркала наводятся на солнце
phase.garden.track|追日发电|Follows the sun|太陽を追尾|Следит за солнцем
phase.garden.store|用存下的热发电|Runs on stored heat|蓄熱で発電|Работает на запасе тепла
phase.garden.night|夜间待机|Waits for the sun|夜間待機|Ждёт солнца
phase.vulcan.rest|停机|At rest|停止|Стоит
phase.vulcan.warm|暖机升速|Warms up|暖機中|Прогревается
phase.vulcan.run|地热发电|Runs on the heat of the rock|地熱で発電|Работает на тепле недр
phase.vulcan.cool|减速停机|Slows down|減速中|Останавливается
phase.tethys.hold|水位不变|The water stands still|水位は一定|Уровень не меняется
phase.tethys.lift|抽水蓄能|Pumps water up|揚水中|Качает воду вверх
phase.tethys.fall|放水发电|Lets water down|放水して発電|Спускает воду
phase.tethys.rain|天然来水|Water comes in by itself|自然の流入|Вода прибывает сама
phase.achelous.rest|已放空|Empty and closed|空にして格納|Пуста и закрыта
phase.achelous.open|水池开盖|The basin opens|貯水池を開いている|Бассейн открывается
phase.achelous.fill|蓄水|Water comes in|貯水中|Набирает воду
phase.achelous.run|向电站供水|Feeds the power house|発電所へ送水中|Питает электростанцию
phase.achelous.spill|水满，正在溢流|Full; the rest runs over|満水、越流中|Полна, излишек сливается
phase.achelous.fold|放水并合盖|Lets its water out|放水して格納中|Сливает воду и закрывается
phase.alpheus.rest|停机|At rest|停止|Стоит
phase.alpheus.wait|等待水坝|Waits for a dam|ダムを待機|Ждёт плотину
phase.alpheus.bore|正在打隧洞|Bores its tunnel|隧道を掘削中|Бурит туннель
phase.alpheus.run|水力发电|Runs on the water|水力で発電|Работает на воде
phase.alpheus.dry|水不够|Too little water|水不足|Воды не хватает
phase.alpheus.idle|待命，水留在坝里|Ready; the water stays up|待機、水はダムに温存|Готова, вода остаётся наверху
phase.alpheus.fold|关阀停机|Closes its valves|弁を閉じて停止中|Закрывает клапаны
phase.nereus.rest|已收拢|Folded|格納中|Сложена
phase.nereus.wait|下面不是水|No water below|下に水がない|Внизу нет воды
phase.nereus.flood|涨潮发电|Runs on the flood|上げ潮で発電|Работает на приливе
phase.nereus.ebb|落潮发电|Runs on the ebb|下げ潮で発電|Работает на отливе
phase.nereus.slack|平潮，水轮停着|Slack water|潮止まり|Стоячая вода
phase.nereus.fold|收回水轮和吸附架|Folds its wheels and racks|水車と吸着架を格納中|Убирает колёса и кассеты
phase.hermes.rest|停机|At rest|停止|Стоит
phase.hermes.idle|等待货物|Waits for goods|貨物待ち|Ждёт груза
phase.hermes.load|货舱进塔|The capsule rolls in|カプセルを塔へ|Капсула въезжает
phase.hermes.charge|线圈充电|The coils charge|コイルを充電|Катушки заряжаются
phase.hermes.launch|发射|Launch|発射|Запуск
phase.hermes.reload|换上备用舱|The next capsule comes up|次のカプセルを準備|Подаётся новая капсула
phase.hermes.clear|腾出位置|Makes room|場所を空ける|Освобождает место
phase.hermes.catch|接住货舱|Catches a capsule|カプセルを受け止める|Ловит капсулу
phase.hermes.dock|货舱入库|The capsule rolls home|カプセルを入庫|Капсула въезжает в зал
phase.hermes.unload|取消发射|Called off|発射中止|Запуск отменён
phase.pillar.hold|配重锁定|Mass locked|錘を固定|Груз зафиксирован
phase.pillar.lift|提升配重|Lifts the mass|錘を上げている|Поднимает груз
phase.pillar.fall|配重下降发电|Lowers the mass|錘を下ろして発電|Опускает груз
phase.argus.rest|全部断开|All lines open|全線切断|Все линии отключены
phase.argus.open|变压器开罩|The hoods go up|覆いを上げている|Кожухи поднимаются
phase.argus.fold|断开并合罩|Opens its lines|切断して格納中|Отключает линии
phase.argus.switch|断路臂动作中|Breakers move|遮断器が作動中|Ход выключателей
phase.argus.run|输电中|Energy flows|送電中|Передаёт энергию
phase.argus.idle|已接通，没有电流|Connected, no flow|接続済み、電流なし|Включена, тока нет
phase.argus.shed|电不够，已断次要线路|Short: some lines cut|不足：後回しの線を切断|Нехватка: часть отключена
phase.volta.rest|已收拢|Folded|格納中|Сложена
phase.volta.open|电堆升起|The piles go up|電堆を展開中|Стопки поднимаются
phase.volta.fold|电堆收回|The piles go down|電堆を格納中|Стопки опускаются
phase.volta.lift|充电|Takes energy|充電中|Заряжается
phase.volta.fall|放电|Gives energy|放電中|Отдаёт
phase.volta.hold|待命|Ready|待機|Готова
phase.volta.full|已充满|Full|満充電|Полная
phase.volta.empty|已放空|Empty|空|Пустая
phase.prometheus.rest|停机|At rest|停止|Стоит
phase.prometheus.drill|钻进|Drills|掘削|Бурит
phase.prometheus.raise|提起钻头|Raises the head|ヘッドを上げる|Поднимает головку
phase.prometheus.join|接钻杆|Joins a rod|ロッドを継ぐ|Наращивает штангу
phase.prometheus.set|重新压紧|Sets down again|再び下ろす|Опускает снова
phase.daedalus.rest|等待订单|Waits for an order|注文待ち|Ждёт заказа
phase.daedalus.run|正在制造|Makes goods|製造中|Изготавливает
phase.helios.rest|未启动|At rest|停止|Стоит
phase.helios.check|自检|Checks itself|自己診断|Самопроверка
phase.helios.charge|为点火充电|Charges for the ignition|点火用に充電|Заряд для розжига
phase.helios.close|约束臂展开|The arms close in|拘束腕が閉じる|Захваты сходятся
phase.helios.lock|锁定磁场|Locks the field|磁場を固定|Фиксирует поле
phase.helios.seed|注入燃料气团|Lets the gas in|燃料ガスを注入|Впускает газ
phase.helios.squeeze|压缩|Squeezes|圧縮|Сжимает
phase.helios.ignite|点火|Ignites|点火|Зажигает
phase.helios.rise|恒星成长|The star grows|恒星が成長|Звезда растёт
phase.helios.run|稳定燃烧|Burns steadily|安定燃焼|Горит ровно
phase.helios.cool|正在降温|Cools down|冷却中|Остывает
phase.helios.open|约束臂收回|The arms draw back|拘束腕が戻る|Захваты отходят
phase.helios.dump|紧急泄能|Dumps its heat|緊急放熱|Аварийный сброс
holdup.fuel|缺燃料|No fuel|燃料不足|Нет топлива
holdup.fuel.hint|从货物端口送入燃料|Send fuel in through a goods port|物資ポートから燃料を入れる|Подайте топливо через грузовой порт
holdup.power|电不够|Not enough energy|電力不足|Не хватает энергии
holdup.power.hint|把更多的电接到能量端口|Connect more energy to an energy port|電力ポートへもっと給電する|Подведите больше энергии к энергопорту
holdup.water|冷却水不够|Not enough water|冷却水不足|Не хватает воды
holdup.water.hint|从货物端口送入水|Send water in through a goods port|物資ポートから水を入れる|Подайте воду через грузовой порт
holdup.target|没有可用的靶材|No target|標的がない|Нет мишени
holdup.target.hint|把靶材送进货物端口，例如铅锭|Send a target in through a goods port, for example lead ingots|物資ポートから標的を入れる（例：鉛インゴット）|Подайте мишень через грузовой порт, например свинцовые слитки
holdup.rock|岩石变凉了|The rock has cooled|岩が冷えた|Порода остыла
holdup.rock.hint|少用一些电，让岩石慢慢热回来|Use less energy for a while; the rock warms up again|使用を減らすと岩は再び温まる|Берите меньше энергии, и порода снова нагреется
holdup.river|上面没有水坝|No dam above|上にダムがない|Наверху нет плотины
holdup.river.hint|在 384 格内更高的地方建一座水坝，要同一个主人|Build a dam of your own on higher ground within 384 blocks|384 ブロック以内の高い所に自分のダムを建てる|Постройте свою плотину выше, не дальше 384 блоков
holdup.dry|坝里的水不够|The dam has too little water|ダムの水が足りない|В плотине мало воды
holdup.dry.hint|少用一些电，或等水坝蓄水；下雨时来水更多|Use less energy or wait for the dam to fill; rain helps|使用を減らすか、貯水を待つ。雨で水が増える|Берите меньше энергии или подождите, пока плотина наполнится; дождь помогает
holdup.sea|这里的水太少|Too little water here|ここは水が少ない|Здесь мало воды
holdup.sea.hint|把平台建在开阔的海面上|Build the platform on open sea|開けた海に建てる|Стройте платформу в открытом море
holdup.ground|地下没有热量|No heat below|地下に熱がない|Внизу нет тепла
holdup.ground.hint|换一个底下有岩浆的地方|Build where there is lava below|下に溶岩のある場所に建てる|Стройте там, где внизу есть лава
holdup.sky|塔顶上方被挡住了|The sky over the tower is blocked|塔の上空が塞がっている|Небо над башней закрыто
holdup.sky.hint|拆掉塔口正上方的方块|Take away the blocks right above the tower|塔の真上のブロックを取り除く|Уберите блоки прямо над башней
holdup.volt|有线路电压太高|A line is set too high|電圧が高すぎる線がある|Напряжение линии велико
holdup.volt.hint|在“线路”页调低电压，或换更粗的导线|Lower its voltage on the page Lines, or use a stronger cable|「線路」で電圧を下げるか、太い導線に替える|Снизьте напряжение на странице «Линии» или возьмите кабель мощнее
holdup.short|进来的电不够分|Too little comes in|供給が足りない|Энергии не хватает
holdup.short.hint|接更多电源，或把次要线路设为“可延后”|Connect more sources, or let some lines wait|電源を増やすか、一部の線を「後回し」にする|Добавьте источники или пометьте линии «Подождёт»
phase.hyperion.rest|停机|At rest|停止|Стоит
phase.hyperion.cool|磁体降温|Magnets cool down|磁石を冷却|Магниты охлаждаются
phase.hyperion.fill|注入粒子|Lets particles in|粒子を入射|Впуск частиц
phase.hyperion.ramp|加速|Speeds up|加速|Разгон
phase.hyperion.hit|打靶|Hits the target|標的に照射|Удар по мишени
phase.hyperion.slow|磁场下降|Field goes down|磁場を下げる|Поле спадает
button.any|自动选择|Automatic|自動|Авто
button.any.tip|仓储里有什么靶材就打什么。它自己做出来的东西不会再拿去打。|It uses any target in the store. It does not use what it has made itself.|倉庫にある標的を使う。自分で作った物は使わない。|Берёт любую мишень со склада. Своё не трогает.
beam.target|靶材|Target|標的|Мишень
beam.cost|束流能量 %s EU，得到 %s 个|Beam energy %s EU, gives %s|ビーム %s EU で %s 個|Энергия пучка %s EU, даёт %s
beam.none|仓储里没有靶材。放入左边任意一种材料即可。|There is no target in the store. Put in any of the materials on the left.|倉庫に標的がない。左側の素材を入れる。|На складе нет мишени. Положите любой материал слева.
beam.lacks|选中的产物缺靶材。|The target for the chosen product is missing.|選んだ製品の標的がない。|Нет мишени для выбранного продукта.
beam.by_itself|正在做：%s（自动）|Makes: %s (automatic)|製造中：%s（自動）|Делает: %s (авто)
beam.asked|正在做：%s（指定）|Makes: %s (chosen)|製造中：%s（指定）|Делает: %s (выбрано)
holdup.full|仓储满了|The store is full|倉庫が満杯|Склад полон
holdup.full.hint|从货物端口运走产物|Take goods out through a goods port|物資ポートから搬出する|Вывезите грузы через грузовой порт
stored|已存|Stored|蓄電|Запас
flow.made|发电|Makes|発電|Выработка
flow.used|自用|Uses|自家用|Расход
flow.out|送出|Gives|給電|Отдача
flow.in|收入|Takes|受電|Приём
tank.empty|燃料罐|Fuel tank|燃料タンク|Топливный бак
voltage|端口电压|Port voltage|ポート電圧|Напряжение порта
next.paused|施工已暂停，按“继续”接着做。|The site is paused. Press "Go on".|施工は中断中。「再開」を押す。|Стройка на паузе. Нажмите «Далее».
next.room|仓储满了，先取走一些。|The store is full. Take something out.|倉庫が満杯。少し取り出す。|Склад полон. Заберите что-нибудь.
next.full|退回的材料放不下了，先从仓储取走一些。|There is no room for the goods that come back. Take some out.|戻る資材が入らない。倉庫から少し取り出す。|Возвращать материалы некуда. Заберите часть со склада.
next.goods|还缺 %s %s 个，放进仓储就会继续。|Put %2$s more %1$s into the store.|%s があと %s 個足りない。倉庫に入れる。|Не хватает: %s, %s шт. Положите на склад.
next.power|施工缺电。把能量端口贴着核心放，再接上导线。|The site has no energy. Put an energy port against the core and connect a cable.|施工の電力がない。電力ポートを中枢に接して置き、ケーブルを繋ぐ。|Стройке не хватает энергии. Поставьте энергопорт вплотную к ядру и подключите кабель.
next.build|材料齐了，可以开工。|All goods are there. You can build.|資材が揃った。着工できる。|Всё готово. Можно строить.
next.now.clear|正在清理场地。|The site is cleared.|整地中。|Площадка расчищается.
next.now.build|正在施工。|Building.|施工中。|Идёт стройка.
next.now.remove|正在拆除，材料退回仓储。|The building is taken down. Goods go back to the store.|解体中。資材は倉庫へ戻る。|Идёт разборка. Материалы возвращаются на склад.
next.survey|正在勘察场地。|The site is surveyed.|測量中。|Площадка осматривается.
next.runs|运行中。|It runs.|運転中。|Работает.
next.start|建好了，到“概况”页启动。|It is whole. Start it on the status page.|完成。「概況」で起動する。|Готово. Запустите на странице «Обзор».
next.sea|这里的水太少。把核心放到开阔的海面上。|There is too little water here. Put the core on open sea.|ここは水が少ない。開けた海面に中枢を置く。|Здесь мало воды. Поставьте ядро в открытом море.
next.repair|有方块缺失或放错，按“修复”补上。|Something is missing or wrong. Press "Repair".|欠けや誤りがある。「修復」を押す。|Чего-то не хватает. Нажмите «Ремонт».
next.look|先按“勘察”看看场地合不合适，再打开“投影”看位置。|Press "Survey" first. "Outline" shows where it will stand.|まず「測量」。「投影」で位置が見える。|Сначала «Осмотр». «Контур» покажет место.
next.foreign|有 %s 个别的方块挡在场地里，请先移走。|%s other blocks are in the way. Move them first.|他のブロックが %s 個ある。先にどかす。|Мешают чужие блоки: %s. Сначала уберите их.
next.denied|有 %s 个位置不允许你施工，可能属于别人的领地。|You may not build in %s places. They may be claimed.|施工が許されない場所が %s か所。他人の領地かもしれない。|В %s местах строить нельзя. Возможно, это чужая территория.
next.away|场地有一部分没有加载，走近一些再勘察。|A part of the site is not loaded. Go nearer and survey again.|敷地の一部が読み込まれていない。近づいて再測量。|Часть площадки не загружена. Подойдите и осмотрите снова.
next.earth|场地里有 %s 个天然土石。打开“清土”就能自动挖走。|%s blocks of ground are in the way. Switch "Ground" on to clear them.|自然の土石が %s 個ある。「整地」を入れると取り除く。|Мешает грунт: %s. Включите «Грунт», чтобы убрать.
next.at.foreign|%s 被别的方块挡住了，其余部分继续施工。|Another block is in the way at %s. The rest goes on.|%s に他のブロックがある。他の部分は続ける。|На %s мешает чужой блок. Остальное строится.
next.at.denied|%s 不允许施工，其余部分继续。|Building is not allowed at %s. The rest goes on.|%s は施工不可。他の部分は続ける。|На %s строить нельзя. Остальное строится.
next.at.away|%s 附近没有加载，走近后继续。|The part at %s is not loaded. Go nearer.|%s 付近が読み込まれていない。近づくと続く。|Участок %s не загружен. Подойдите ближе.
next.at.earth|%s 有天然土石，打开“清土”后重新开工。|There is ground at %s. Switch "Ground" on and build again.|%s に自然の土石がある。「整地」を入れて再着工。|На %s грунт. Включите «Грунт» и начните снова.
layout.only|标准布局|Standard|標準|Стандарт
layout.array.2|2 台|2 wheels|2 基|2 маховика
layout.array.4|4 台|4 wheels|4 基|4 маховика
layout.array.8|8 台|8 wheels|8 基|8 маховиков
layout.combine.1|一条线|One line|1 系統|Одна линия
layout.combine.2|两条线|Two lines|2 系統|Две линии
layout.garden.120|120 镜|120 mirrors|鏡 120|120 зеркал
layout.garden.270|270 镜|270 mirrors|鏡 270|270 зеркал
layout.garden.480|480 镜|480 mirrors|鏡 480|480 зеркал
layout.pillar.56|56 格高|56 high|高さ 56|Высота 56
layout.pillar.104|104 格高|104 high|高さ 104|Высота 104
layout.argus.4|4 条线路|4 lines|4 線|4 линии
layout.argus.8|8 条线路|8 lines|8 線|8 линий
layout.argus.12|12 条线路|12 lines|12 線|12 линий
layout.volta.8|8 座电堆|8 piles|電堆 8|8 стопок
layout.volta.16|16 座电堆|16 piles|電堆 16|16 стопок
layout.volta.32|32 座电堆|32 piles|電堆 32|32 стопки
layout.alpheus.2|2 台水轮|2 wheels|水車 2|2 колеса
layout.alpheus.4|4 台水轮|4 wheels|水車 4|4 колеса
layout.alpheus.6|6 台水轮|6 wheels|水車 6|6 колёс
layout.nereus.2|2 台水轮|2 wheels|水車 2|2 колеса
layout.nereus.4|4 台水轮|4 wheels|水車 4|4 колеса
layout.nereus.6|6 台水轮|6 wheels|水車 6|6 колёс
zone.core|主体|Main part|本体|Основная часть
zone.arms|约束臂|Arms|拘束腕|Захваты
zone.hall|汽轮机房 %s|Hall %s|タービン棟 %s|Машзал %s
zone.field|镜场|Mirror field|鏡の園|Поле зеркал
zone.row|电堆第 %s 排|Piles, row %s|電堆 第 %s 列|Ряд %s
zone.pair|水轮组 %s|Wheel pair %s|水車の組 %s|Пара колёс %s
zone.span|海上分段 %s|Section %s|海上区画 %s|Секция %s
outline|还缺 %s，放错 %s|%s missing, %s wrong|不足 %s、誤り %s|Нет: %s, не то: %s
bill|仓储 %s / 需要 %s|In store %s / needed %s|倉庫 %s / 必要 %s|На складе %s / нужно %s
bill.title|施工用料|Goods for the site|施工資材|Материалы
store.empty|仓储是空的。按住 Shift 点背包里的物品就能放进来，也可以用货物端口。|The store is empty. Shift-click goods in your inventory, or use a goods port.|倉庫は空。持ち物を Shift クリックで入れる。物資ポートも使える。|Склад пуст. Shift-клик по предметам в инвентаре или грузовой порт.
make.choose|选一件成品，填数量。会先算清要多少材料和电。|Choose what to make and how many. The cost is shown first.|作る物と数を選ぶ。先に必要量を計算する。|Выберите предмет и количество. Сначала будет показана цена.
make.large|太复杂，请分几次下单|Too large. Order less.|複雑すぎる。分けて注文する|Слишком много. Закажите меньше
make.begun|已开始制造|Begun|製造を開始した|Начато
make.ready|材料齐全|All goods are there|資材は揃っている|Всё есть
make.missing|还缺这些|Still missing|不足している物|Не хватает
make.cost|%s EU · %s 道工序|%s EU · %s steps|%s EU · %s 工程|%s EU · шагов: %s
make.none|没有订单|No orders|注文なし|Заказов нет
want.none|还没写想要什么。这座站会把多余的货送给别的站。|Nothing is wanted here. This station sends what it has to spare.|要求はまだない。余った物は他の駅へ送る。|Здесь ничего не нужно. Станция отправляет свои излишки.
want.choose|点一种货物，填数量，再按“想要”。|Choose an item, type a number and press "Want".|品物を選び、数を入れて「要求」を押す。|Выберите предмет, введите число и нажмите «Нужно».
want.alone|附近没有你的第二座货运站。再建一座并启动它。|No second station of yours is loaded. Build one more and start it.|読み込まれた駅が他にない。もう一つ建てて起動する。|Второй вашей станции нет поблизости. Постройте и запустите ещё одну.
want.net|%s 座站|Stations: %s|駅 %s|Станций: %s
want.air|空中：%s 舱|In the air: %s|飛行中：%s|В полёте: %s
want.sends|准备发出|Ready to send|発送準備|К отправке
want.here|这里有 %s|Here: %s|ここに %s|Здесь: %s
want.there|别处多 %s|Elsewhere: %s|他に余り %s|У других: %s
want.spare|别的站多出 %s 个|%s to spare elsewhere|他の駅の余り %s|Излишек у других: %s
rock.heat|岩石余热|Rock heat|岩の熱|Тепло пород
rock.ground|岩石余热和这里的地温。地温越高，发的电越多。|Heat left in the rock, and how hot the ground is here. Hotter ground gives more energy.|岩に残る熱と、この場所の地温。地温が高いほど発電量が多い。|Тепло породы и то, насколько горячи здесь недра. Чем горячее, тем больше энергии.
water.brook|雨水和溪流|Rain and brooks|雨と沢|Дождь и ручьи
water.pond|水量|Water|水量|Вода
water.stream|来水|Comes in|流入|Приток
water.drain|供给电站|To the wheels|発電所へ|К колёсам
water.spill|溢流|Runs over|越流|Слив
water.tunnel|隧洞|Tunnel|隧道|Туннель
water.of|%s / %s 格|%s / %s blocks|%s / %s ブロック|%s / %s бл.
water.blocks|%s 格|%s blocks|%s ブロック|%s бл.
water.height|落差|Height|落差|Высота
water.used|用水|Water used|使用水量|Расход воды
water.above|坝里有 %s %% 的水，来水 %s m³/s|The dam is %s %% full; %s m³/s come in|ダムの水 %s %%、流入 %s m³/s|Плотина полна на %s %%, приток %s м³/с
water.law|发电 = 用水 × 落差 × 20。电站建在地下，落差更大。|Energy is water times height times 20. A power house deep below ground has more height.|発電量＝水量×落差×20。地下に建てれば落差は大きくなる。|Энергия равна воде, умноженной на высоту и на 20. Под землёй высота больше.
water.sea|周围的海水|Sea around it|周りの海水|Море вокруг
water.tide|潮流|Tide|潮流|Течение
water.flood|涨潮 %s %%|flood %s %%|上げ潮 %s %%|прилив %s %%
water.ebb|落潮 %s %%|ebb %s %%|下げ潮 %s %%|отлив %s %%
water.slack|平潮 %s %%|slack %s %%|潮止まり %s %%|затишье %s %%
water.no_tide|这里没有|none here|なし|здесь нет
water.heavy|重水|Heavy water|重水|Тяжёлая вода
water.moon|每天两次涨潮、两次落潮，满月和新月最强。水轮两个方向都能转。|Two floods and two ebbs a day, strongest at full and new moon. The wheels turn both ways.|一日に満ち引き二回ずつ。満月と新月に最も強い。水車は両方向に回る。|Два прилива и два отлива в сутки, сильнее всего в полнолуние и новолуние. Колёса вращаются в обе стороны.
water.goods|锂进仓储，重水进罐。两样都从货物端口运走。|Lithium goes into the store and heavy water into the tank. Both leave through a goods port.|リチウムは倉庫へ、重水はタンクへ。どちらも物資ポートから出る。|Литий идёт на склад, тяжёлая вода в бак. И то и другое выходит через грузовой порт.
sight.phase|阶段|Phase|段階|Этап
sight.open|展开|Unfolded|展開|Раскрытие
sight.moves|机械正在移动|Machinery moves|機械が動いている|Механизм движется
sight.site|施工|Site|施工|Стройка
sight.goods|缺少材料：%s|Goods are missing: %s|資材不足：%s|Не хватает: %s
sight.power|施工缺电|The site has no energy|施工の電力不足|Стройке не хватает энергии
sight.full|仓储满了|The store is full|倉庫が満杯|Склад полон
sight.away|这里没有加载|Not loaded here|読み込まれていない|Не загружено
sight.foreign|被别的方块挡住|Another block is in the way|他のブロックが障害|Мешает чужой блок
sight.denied|不允许施工|Building is not allowed here|施工不可|Строить нельзя
sight.earth|有天然土石|Natural ground is in the way|自然の土石がある|Мешает грунт
sight.started|已启动|Started|起動した|Запущено
sight.stopped|正在停机|Stops|停止中|Останавливается
'''
