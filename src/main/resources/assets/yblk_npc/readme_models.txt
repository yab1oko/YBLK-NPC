YBLK NPC 1.0 — IMPORTED MODELS / ИМПОРТИРОВАННЫЕ МОДЕЛИ

ENGLISH
Create one folder per model: config/yblk_npc/models/my_model/
Folder names: lowercase a-z, 0-9, underscore and hyphen (maximum 64 characters).
Supported files: Bedrock/GeckoLib *.geo.json, optional *.animation.json, PNG textures;
or a cube-based Blockbench *.bbmodel with embedded PNG textures and animations.
Polygon meshes, Java source entity models and arbitrary Java code are not imported.
Java block/item JSON is optional in the specification and is not an entity model format here.

Blockbench: use a Bedrock Entity or GeckoLib cube model, keep the bone hierarchy,
save the .bbmodel with textures embedded, or export geometry, animations and PNG.
Multiple embedded textures are packed into a PNG atlas automatically.
The built-in player handles bone/cube pivots, rotations, box/per-face UVs, numeric
position/rotation/scale keyframes, linear/Catmull-Rom interpolation, and common
Molang math (sin/cos/abs/min/max/clamp/lerp, animation time and movement speed).
GeckoLib uses its own parser/player when installed. Custom mod Molang variables,
scripts, animation controllers and code-based special abilities are not imported as code.

To take assets from a mod JAR, open it as a ZIP and copy the matching files from
assets/<mod>/geo/, assets/<mod>/animations/, assets/<mod>/textures/ into the folder.
The source mod is not required. You are responsible for complying with the license
of third-party assets and for having permission to use or distribute those assets.

Optional model.json example (all dimensions in blocks; timings in game ticks):
{
  "name": "My model",
  "geometry": "my_model.geo.json",
  "textures": ["my_model.png"],
  "scale": 1,
  "hitbox": [0.6, 1.8],
  "eye_height": 1.62,
  "movement_speed": 0.25,
  "attack_reach": 2,
  "attack_cooldown": 20,
  "flying": false,
  "swimming": true,
  "animations": {"idle": "animation.model.idle", "attack": "animation.model.attack"}
}

Choose Imported in the NPC Appearance tab, select the model and press Reload models.
Animation mapping lists every source animation; Auto-fill chooses common names.
Use the rotatable preview to inspect each state. -1 hit tick uses an explicit
hit/damage/impact/strike timeline marker, else half the animation. One second = 20 ticks.
Auto preserves responsive source idle controllers and maps movement/attacks;
manual overrides and Mapped use the selected file animations. Original restores
source mob controllers and is available only for installed source entities.
Physical defaults are editable. A source mod's private AI cannot expose universal
attack range/cooldown; vanilla defaults are used when no public attribute exists.

Multiplayer: put model folders on the server. The server sends its catalog on login.
With models.shareModels=true it sends missing packages to clients on request;
models.maxModelKb limits total package bytes (default 2048 KiB, maximum 3072 KiB).
Client copies are separate from local files in models/.server/<checksum>/<model>/.
No executable code or files outside the model package are transferred.
With sharing disabled, install the same package on every client manually.
Invalid files appear in the editor and log; missing models use the normal NPC fallback.

РУССКИЙ
Создайте папку для каждой модели: config/yblk_npc/models/my_model/
Имена папок: строчные a-z, цифры, подчёркивание и дефис, не длиннее 64 символов.
Поддерживаются *.geo.json Bedrock/GeckoLib, необязательные *.animation.json и PNG;
либо *.bbmodel Blockbench с кубами, встроенными PNG-текстурами и анимациями.
Полигональные меши, Java-классы моделей и произвольный Java-код не импортируются.
Простой Java block/item JSON в ТЗ необязателен и здесь не является форматом существа.

В Blockbench используйте модель Bedrock Entity или GeckoLib с кубами и костями.
Сохраните .bbmodel со встроенными текстурами либо экспортируйте геометрию,
анимации и PNG. Несколько встроенных текстур автоматически собираются в атлас.
Встроенный проигрыватель понимает кости, кубы, точки вращения, UV каждой грани,
ключи позиции/поворота/масштаба, linear/catmullrom и основные формулы Molang.
С GeckoLib используются её собственные загрузчик и проигрыватель. Переменные,
скрипты и особые способности, реализованные Java-кодом исходного мода, не копируются.

JAR можно открыть как ZIP и взять соответствующие файлы из assets/<mod>/geo/,
assets/<mod>/animations/ и assets/<mod>/textures/. Положите их в папку модели.
Исходный мод не нужен. За соблюдение лицензии чужих ресурсов, право использования
и право передачи этих ресурсов другим игрокам отвечает пользователь.

Необязательный model.json задаёт имя, текстуры, масштаб, хитбокс, высоту глаз,
скорость, дальность/задержку атаки и сопоставление анимаций. Пример приведён выше.
В редакторе NPC откройте «Внешность», выберите «Импорт», модель и нажмите
«Перезагрузить модели». В настройках анимаций доступны все имена из исходного файла,
автоподбор, ручное сопоставление и вращаемое превью состояний.
Тик удара -1 использует явную метку hit/damage/impact/strike или середину анимации.
Секунда — 20 игровых тиков. Размеры и параметры движения/боя можно менять.
«Авто» сохраняет работающий исходный idle и сопоставляет движение/бой; ручной
выбор и режим «По состояниям NPC» используют выбранные анимации из файла.
«Исходные контроллеры» возвращает контроллеры установленного исходного моба.

На сервере модели лежат в той же папке. Каталог передаётся при входе игрока.
models.shareModels=true разрешает передавать недостающие файлы клиентам;
models.maxModelKb ограничивает размер пакета модели (2048 КиБ по умолчанию,
не больше 3072 КиБ). Копии сервера хранятся отдельно в .server/<checksum>/<model>/.
При отключённой передаче установите одинаковые модели клиентам вручную.
Ошибки показываются в редакторе и логе; отсутствующая модель заменяется обычным NPC.
