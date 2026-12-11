extends Control

const YASIN_ART := preload("res://assets/mohammad_yasin_reference.png")
const SKY := Color("#dff3ff")
const SKY_DEEP := Color("#bfe5f7")
const NAVY := Color("#17365f")
const BLUE := Color("#287fba")
const TEAL := Color("#138a78")
const MINT := Color("#dff8ec")
const GOLD := Color("#f4bd4f")
const CREAM := Color("#fffaf0")
const CORAL := Color("#f28b68")
const PURPLE := Color("#8875c8")
const RECITATION_URL := "https://cdn.islamic.network/quran/audio/128/ar.alafasy/%d.mp3"

var stars: int = 0
var animation_time: float = 0.0
var surah_catalog: Dictionary = {}
var progress := ConfigFile.new()
var current_surah: int = 78
var current_ayah: Dictionary = {}
var target_words: Array[String] = []
var selected_words: Array[String] = []
var word_tiles: Array[Button] = []
var selected_tiles: Array[Button] = []
var feedback_label: Label
var answer_label: Label
var audio_request: HTTPRequest
var audio_player: AudioStreamPlayer
var audio_loading: bool = false
var earned_this_round: bool = false

func _ready() -> void:
    layout_direction = Control.LAYOUT_DIRECTION_RTL
    _load_progress()
    _load_quran_data()
    audio_request = HTTPRequest.new()
    audio_request.timeout = 30.0
    add_child(audio_request)
    audio_request.request_completed.connect(_on_audio_loaded)
    audio_player = AudioStreamPlayer.new()
    add_child(audio_player)
    _build_home()

func _process(delta: float) -> void:
    animation_time += delta
    queue_redraw()

func _draw() -> void:
    var w := maxf(size.x, 1.0)
    var h := maxf(size.y, 1.0)
    draw_rect(Rect2(Vector2.ZERO, size), SKY)
    draw_rect(Rect2(0, 0, w, h * 0.42), SKY_DEEP)
    for i in range(18):
        var x := fposmod(float(i) * 149.0 + animation_time * (7.0 + float(i % 3)), w)
        var y := fposmod(float(i) * 103.0 + sin(animation_time * 0.7 + float(i)) * 20.0, h)
        var alpha := 0.22 + 0.12 * sin(animation_time + float(i))
        draw_circle(Vector2(x, y), 2.0 + float(i % 3), Color(1.0, 0.78, 0.30, alpha))
    for i in range(5):
        var bx := fposmod(float(i) * 211.0 + animation_time * 15.0, w)
        var by := 110.0 + float(i) * 173.0 + sin(animation_time * 1.2 + float(i)) * 16.0
        draw_circle(Vector2(bx - 5.0, by), 5.0, Color("#f3a9c6"))
        draw_circle(Vector2(bx + 5.0, by), 5.0, Color("#b7a8ef"))
        draw_circle(Vector2(bx, by), 2.2, Color("#80644b"))

func _panel_style(fill: Color, border: Color = Color("#ffffff"), radius: int = 24) -> StyleBoxFlat:
    var style := StyleBoxFlat.new()
    style.bg_color = fill
    style.border_color = border
    style.set_border_width_all(2)
    style.set_corner_radius_all(radius)
    style.shadow_color = Color(NAVY, 0.13)
    style.shadow_size = 9
    style.shadow_offset = Vector2(0, 4)
    style.content_margin_left = 14
    style.content_margin_right = 14
    style.content_margin_top = 12
    style.content_margin_bottom = 12
    return style

func _label(value: String, font_size: int, color: Color, centered: bool = true) -> Label:
    var label := Label.new()
    label.text = value
    label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER if centered else HORIZONTAL_ALIGNMENT_RIGHT
    label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
    label.add_theme_font_size_override("font_size", font_size)
    label.add_theme_color_override("font_color", color)
    label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
    label.layout_direction = Control.LAYOUT_DIRECTION_RTL
    return label

func _button(value: String, fill: Color, callback: Callable, height: int = 62) -> Button:
    var button := Button.new()
    button.text = value
    button.custom_minimum_size = Vector2(0, height)
    button.size_flags_horizontal = Control.SIZE_EXPAND_FILL
    button.add_theme_font_size_override("font_size", 21)
    button.add_theme_color_override("font_color", Color.WHITE)
    button.add_theme_color_override("font_hover_color", Color.WHITE)
    button.add_theme_color_override("font_pressed_color", Color.WHITE)
    button.focus_mode = Control.FOCUS_NONE
    button.layout_direction = Control.LAYOUT_DIRECTION_RTL
    var normal := StyleBoxFlat.new()
    normal.bg_color = fill
    normal.set_corner_radius_all(20)
    normal.shadow_color = Color(NAVY, 0.20)
    normal.shadow_size = 7
    normal.shadow_offset = Vector2(0, 4)
    normal.content_margin_left = 12
    normal.content_margin_right = 12
    var hover := normal.duplicate()
    hover.bg_color = fill.lightened(0.10)
    var pressed := normal.duplicate()
    pressed.bg_color = fill.darkened(0.08)
    button.add_theme_stylebox_override("normal", normal)
    button.add_theme_stylebox_override("hover", hover)
    button.add_theme_stylebox_override("pressed", pressed)
    button.add_theme_stylebox_override("disabled", normal)
    if callback.is_valid():
        button.pressed.connect(callback)
    return button

func _make_root(title: String, back_action: Callable = Callable()) -> VBoxContainer:
    for child in get_children():
        if child != audio_request and child != audio_player:
            remove_child(child)
            child.queue_free()
    var margin := MarginContainer.new()
    margin.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
    margin.add_theme_constant_override("margin_left", 18)
    margin.add_theme_constant_override("margin_right", 18)
    margin.add_theme_constant_override("margin_top", 16)
    margin.add_theme_constant_override("margin_bottom", 18)
    add_child(margin)
    var page := VBoxContainer.new()
    page.add_theme_constant_override("separation", 12)
    page.size_flags_horizontal = Control.SIZE_EXPAND_FILL
    page.size_flags_vertical = Control.SIZE_EXPAND_FILL
    margin.add_child(page)
    var top := HBoxContainer.new()
    top.add_theme_constant_override("separation", 8)
    page.add_child(top)
    var heading := _label(title, 22, NAVY, false)
    heading.size_flags_horizontal = Control.SIZE_EXPAND_FILL
    top.add_child(heading)
    var score_chip := PanelContainer.new()
    score_chip.custom_minimum_size = Vector2(96, 42)
    score_chip.add_theme_stylebox_override("panel", _panel_style(CREAM, GOLD, 18))
    score_chip.add_child(_label("⭐ %d" % stars, 18, NAVY))
    top.add_child(score_chip)
    if back_action.is_valid():
        var back := Button.new()
        back.text = "‹"
        back.custom_minimum_size = Vector2(44, 42)
        back.add_theme_font_size_override("font_size", 30)
        back.add_theme_color_override("font_color", NAVY)
        back.add_theme_stylebox_override("normal", _panel_style(Color("#ffffff"), Color("#d2e7f2"), 16))
        back.pressed.connect(back_action)
        top.add_child(back)
    var separator := ColorRect.new()
    separator.color = Color(1, 1, 1, 0.72)
    separator.custom_minimum_size.y = 2
    page.add_child(separator)
    var scroll := ScrollContainer.new()
    scroll.size_flags_vertical = Control.SIZE_EXPAND_FILL
    scroll.size_flags_horizontal = Control.SIZE_EXPAND_FILL
    scroll.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
    page.add_child(scroll)
    var content := VBoxContainer.new()
    content.add_theme_constant_override("separation", 14)
    content.size_flags_horizontal = Control.SIZE_EXPAND_FILL
    scroll.add_child(content)
    return content

func _card(fill: Color = Color("#ffffff"), border: Color = Color("#ffffff")) -> PanelContainer:
    var panel := PanelContainer.new()
    panel.size_flags_horizontal = Control.SIZE_EXPAND_FILL
    panel.add_theme_stylebox_override("panel", _panel_style(fill, border))
    return panel

func _section_title(root: VBoxContainer, title: String, subtitle: String = "") -> void:
    root.add_child(_label(title, 25, NAVY))
    if not subtitle.is_empty():
        root.add_child(_label(subtitle, 15, TEAL))

func _load_progress() -> void:
    progress.load("user://quran_garden_progress.cfg")
    stars = int(progress.get_value("game", "stars", 0))

func _save_progress() -> void:
    progress.set_value("game", "stars", stars)
    progress.save("user://quran_garden_progress.cfg")

func _load_quran_data() -> void:
    var file := FileAccess.open("res://quran_offline.json", FileAccess.READ)
    if file == null:
        return
    var parsed: Variant = JSON.parse_string(file.get_as_text())
    file.close()
    if not parsed is Dictionary:
        return
    for item in parsed.get("ayahs", []):
        if not item is Dictionary or int(item.get("juz", 0)) != 30:
            continue
        var meta: Dictionary = item.get("surah", {})
        var number := int(meta.get("number", 0))
        if number < 78 or number > 114:
            continue
        if not surah_catalog.has(number):
            surah_catalog[number] = {"name": str(meta.get("name", "سوره " + str(number))), "ayahs": []}
        surah_catalog[number]["ayahs"].append(item)
    for number in surah_catalog.keys():
        surah_catalog[number]["ayahs"].sort_custom(func(a: Dictionary, b: Dictionary) -> bool:
            return int(a.get("numberInSurah", 0)) < int(b.get("numberInSurah", 0))
        )

func _build_home() -> void:
    var root := _make_root("باغ قرآنی محمد یاسین")
    var hero := _card(CREAM, GOLD)
    root.add_child(hero)
    var stack := VBoxContainer.new()
    stack.add_theme_constant_override("separation", 8)
    hero.add_child(stack)
    var art := TextureRect.new()
    art.texture = YASIN_ART
    art.custom_minimum_size = Vector2(0, 370)
    art.size_flags_horizontal = Control.SIZE_EXPAND_FILL
    art.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
    art.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_COVERED
    stack.add_child(art)
    stack.add_child(_label("سلام قهرمان قرآنی! 🌟", 27, NAVY))
    stack.add_child(_label("با محمد یاسین آیه‌ها را یاد بگیر، مرحله‌ها را کامل کن و ستاره جمع کن.", 17, TEAL))
    var score_card := _card(MINT, Color("#9ad8b8"))
    score_card.add_child(_label("گنجینه ستاره‌های من     ⭐  %d" % stars, 22, TEAL))
    root.add_child(score_card)
    var progress_card := _card(Color("#ffffff"), Color("#d6eaf4"))
    var pbox := VBoxContainer.new()
    pbox.add_child(_label("ماجراجویی جزء ۳۰", 18, NAVY))
    var bar := ProgressBar.new()
    bar.custom_minimum_size.y = 16
    bar.max_value = 37
    bar.value = _completed_surah_count()
    bar.show_percentage = false
    bar.add_theme_stylebox_override("background", _panel_style(Color("#e7eff4"), Color("#e7eff4"), 12))
    bar.add_theme_stylebox_override("fill", _panel_style(TEAL, TEAL, 12))
    pbox.add_child(bar)
    pbox.add_child(_label("%d از ۳۷ سوره آغاز شده" % _completed_surah_count(), 14, TEAL))
    progress_card.add_child(pbox)
    root.add_child(progress_card)
    root.add_child(_button("🚀  شروع ماجراجویی", TEAL, _build_chapters, 72))
    root.add_child(_button("راهنمای بازی", BLUE, _show_help, 54))
    root.add_child(_label("هر آیه، یک ستاره به آسمان دانایی تو اضافه می‌کند ✨", 15, NAVY))

func _completed_surah_count() -> int:
    var count := 0
    for number in range(78, 115):
        if not surah_catalog.has(number):
            continue
        var total: int = surah_catalog[number]["ayahs"].size()
        if total > 0 and int(progress.get_value("progress", str(number), 1)) > total:
            count += 1
    return count

func _show_help() -> void:
    var root := _make_root("راهنمای ماجراجویی", _build_home)
    _section_title(root, "چطور ستاره جمع کنم؟", "پنج قدم ساده تا قهرمان باغ قرآنی شوی")
    var steps := ["۱. فصل حفظ جزء ۳۰ را باز کن.", "۲. سوره و مرحله آیه را انتخاب کن.", "۳. آیه را بخوان و به تلاوت گوش بده.", "۴. واژه‌های آیه را به ترتیب درست بچین.", "۵. پاسخ درست بده و یک ستاره بگیر."]
    for step in steps:
        var card := _card(Color("#ffffff"), Color("#d8eaf4"))
        card.add_child(_label(step, 19, NAVY, false))
        root.add_child(card)
    root.add_child(_button("متوجه شدم؛ بزن بریم!", TEAL, _build_chapters))

func _build_chapters() -> void:
    var root := _make_root("نقشه ماجراجویی", _build_home)
    _section_title(root, "فصل اول: قهرمانان جزء ۳۰", "۳۷ سوره کوتاه؛ هر سوره یک مقصد تازه")
    var chapter := _card(CREAM, GOLD)
    var box := VBoxContainer.new()
    box.add_child(_label("🌈  باغ سوره‌ها", 28, NAVY))
    box.add_child(_label("از سوره نبأ تا سوره ناس", 18, TEAL))
    box.add_child(_label("با کامل کردن هر مرحله، یک ستاره به گنجینه‌ات اضافه می‌شود.", 16, NAVY))
    chapter.add_child(box)
    root.add_child(chapter)
    root.add_child(_button("ورود به مسیر سوره‌ها  ➜", TEAL, _build_surahs, 70))
    var locked := _card(Color("#edf2f6"), Color("#cbd7e0"))
    locked.add_child(_label("🔒  فصل‌های بعدی در ماجراجویی‌های آینده باز می‌شوند.", 16, Color("#718096")))
    root.add_child(locked)

func _build_surahs() -> void:
    var root := _make_root("مسیر سوره‌ها", _build_chapters)
    _section_title(root, "کدام سوره را انتخاب می‌کنی؟", "سوره‌های جزء ۳۰ از نبأ تا ناس")
    if surah_catalog.is_empty():
        root.add_child(_label("داده‌های قرآن بارگذاری نشده‌اند. اتصال اینترنت را بررسی و برنامه را دوباره باز کن.", 18, NAVY))
        return
    var grid := GridContainer.new()
    grid.columns = 2
    grid.add_theme_constant_override("h_separation", 10)
    grid.add_theme_constant_override("v_separation", 10)
    root.add_child(grid)
    for number in range(78, 115):
        if not surah_catalog.has(number):
            continue
        var data: Dictionary = surah_catalog[number]
        var ayahs: Array = data["ayahs"]
        var next_ayah := int(progress.get_value("progress", str(number), 1))
        var completed := next_ayah > ayahs.size()
        var card := _card(Color("#f1fff8") if completed else Color("#ffffff"), Color("#a8dfc4") if completed else Color("#d3e8f3"))
        var box := VBoxContainer.new()
        box.add_theme_constant_override("separation", 6)
        box.add_child(_label("🌟" if completed else "📖", 27, GOLD))
        box.add_child(_label(str(data["name"]), 19, NAVY))
        box.add_child(_label("%d آیه" % ayahs.size(), 13, TEAL))
        var status := "کامل شد!" if completed else ("آیه %d از %d" % [next_ayah, ayahs.size()])
        box.add_child(_label(status, 13, TEAL))
        var open := _button("بازی کن", TEAL if not completed else BLUE, _open_surah.bind(number), 44)
        box.add_child(open)
        card.add_child(box)
        grid.add_child(card)
    root.add_child(_label("⭐ ستاره‌هایت با تکمیل مرحله‌ها ذخیره می‌شوند.", 15, NAVY))

func _open_surah(number: int) -> void:
    current_surah = number
    _build_ayah_stages()

func _build_ayah_stages() -> void:
    var data: Dictionary = surah_catalog.get(current_surah, {})
    var ayahs: Array = data.get("ayahs", [])
    var root := _make_root("مراحل " + str(data.get("name", "سوره")), _build_surahs)
    _section_title(root, "مسیر آیه‌ها", "مرحله‌ها را به ترتیب کامل کن تا مسیر بعدی باز شود.")
    var next_ayah := int(progress.get_value("progress", str(current_surah), 1))
    var grid := GridContainer.new()
    grid.columns = 3
    grid.add_theme_constant_override("h_separation", 9)
    grid.add_theme_constant_override("v_separation", 9)
    root.add_child(grid)
    for index in range(ayahs.size()):
        var ayah_no := index + 1
        var locked := ayah_no > next_ayah
        var completed := ayah_no < next_ayah
        var tile := _button(("⭐ " if completed else ("🔒 " if locked else "✨ ")) + str(ayah_no), Color("#aebbc7") if locked else (BLUE if completed else TEAL), _open_ayah.bind(ayah_no), 58)
        tile.disabled = locked
        grid.add_child(tile)
    root.add_child(_label("مرحله روشن را انتخاب کن؛ مرحله‌های بعدی پس از موفقیت باز می‌شوند.", 15, NAVY))

func _open_ayah(ayah_no: int) -> void:
    var ayahs: Array = surah_catalog.get(current_surah, {}).get("ayahs", [])
    if ayah_no < 1 or ayah_no > ayahs.size():
        return
    current_ayah = ayahs[ayah_no - 1]
    earned_this_round = false
    _build_verse()

func _build_verse() -> void:
    var ayah_no := int(current_ayah.get("numberInSurah", 1))
    var root := _make_root("مرحله آیه %d" % ayah_no, _build_ayah_stages)
    _section_title(root, "آیه را با دقت بخوان", "اول گوش بده، بعد با واژه‌ها بازی کن.")
    var verse_card := _card(CREAM, GOLD)
    var verse := _label(str(current_ayah.get("text", "")), 30, NAVY)
    verse.custom_minimum_size.y = 210
    verse_card.add_child(verse)
    root.add_child(verse_card)
    var meaning := _card(Color("#ffffff"), Color("#d8eaf4"))
    meaning.add_child(_label("🌿  آرام بخوان و واژه‌های آیه را به خاطر بسپار.", 17, TEAL))
    root.add_child(meaning)
    feedback_label = _label("برای شنیدن تلاوت، دکمه آبی را لمس کن.", 15, NAVY)
    root.add_child(feedback_label)
    root.add_child(_button("▶  پخش تلاوت آیه", BLUE, _play_ayah_audio, 60))
    root.add_child(_button("حفظ کردم؛ شروع پازل واژه‌ها  🧩", TEAL, _start_puzzle, 68))

func _play_ayah_audio() -> void:
    var global_number := int(current_ayah.get("number", 0))
    if global_number <= 0:
        return
    if audio_loading:
        audio_request.cancel_request()
        audio_loading = false
    audio_player.stop()
    if is_instance_valid(feedback_label):
        feedback_label.text = "در حال دریافت تلاوت آیه…"
    var error := audio_request.request(RECITATION_URL % global_number)
    if error == OK:
        audio_loading = true
    elif is_instance_valid(feedback_label):
        feedback_label.text = "فعلاً پخش صوت ممکن نیست. اتصال اینترنت را بررسی کن."

func _on_audio_loaded(result: int, response_code: int, _headers: PackedStringArray, body: PackedByteArray) -> void:
    audio_loading = false
    if result != HTTPRequest.RESULT_SUCCESS or response_code != 200 or body.is_empty():
        if is_instance_valid(feedback_label):
            feedback_label.text = "دریافت صوت انجام نشد؛ اتصال اینترنت را بررسی کن."
        return
    var stream := AudioStreamMP3.new()
    stream.data = body
    audio_player.stream = stream
    audio_player.play()
    if is_instance_valid(feedback_label):
        feedback_label.text = "در حال پخش تلاوت آیه با صدای قاری قرآن."

func _start_puzzle() -> void:
    target_words.clear()
    selected_words.clear()
    var verse_text := str(current_ayah.get("text", "")).strip_edges()
    for word in verse_text.split(" ", false):
        if not word.is_empty():
            target_words.append(word)
    if target_words.is_empty():
        return
    _build_puzzle()

func _build_puzzle() -> void:
    var ayah_no := int(current_ayah.get("numberInSurah", 1))
    var root := _make_root("پازل آیه %d" % ayah_no, _build_verse)
    _section_title(root, "واژه‌ها را کنار هم بچین", "کلمه‌ها را به ترتیب آیه انتخاب کن.")
    var answer_card := _card(CREAM, GOLD)
    answer_label = _label(_answer_text(), 25, NAVY)
    answer_label.custom_minimum_size.y = 100
    answer_card.add_child(answer_label)
    root.add_child(answer_card)
    root.add_child(_label("بانک واژه‌ها", 18, TEAL))
    var shuffled: Array[String] = target_words.duplicate()
    shuffled.shuffle()
    var grid := GridContainer.new()
    grid.columns = 2
    grid.add_theme_constant_override("h_separation", 10)
    grid.add_theme_constant_override("v_separation", 10)
    root.add_child(grid)
    word_tiles.clear()
    selected_tiles.clear()
    for word in shuffled:
        var tile := _button(word, BLUE, Callable(), 60)
        tile.add_theme_font_size_override("font_size", 19)
        tile.pressed.connect(_choose_word.bind(word, tile))
        word_tiles.append(tile)
        grid.add_child(tile)
    feedback_label = _label("با آرامش انتخاب کن؛ اگر اشتباه شد می‌توانی برگردانی.", 15, NAVY)
    root.add_child(feedback_label)
    var actions := HBoxContainer.new()
    actions.add_theme_constant_override("separation", 8)
    actions.add_child(_button("↶ بازگردانی", PURPLE, _undo_word, 54))
    actions.add_child(_button("بررسی پاسخ ✓", TEAL, _check_answer, 54))
    root.add_child(actions)

func _answer_text() -> String:
    if selected_words.is_empty():
        return "کلمه‌های انتخاب‌شده اینجا نمایش داده می‌شوند"
    return "   ".join(PackedStringArray(selected_words))

func _choose_word(word: String, tile: Button) -> void:
    if selected_words.size() >= target_words.size() or tile.disabled:
        return
    selected_words.append(word)
    selected_tiles.append(tile)
    tile.disabled = true
    tile.modulate = Color("#b9e9d0")
    if is_instance_valid(answer_label):
        answer_label.text = _answer_text()
    if is_instance_valid(feedback_label):
        feedback_label.text = "خوبه! %d از %d واژه را چیدی." % [selected_words.size(), target_words.size()]

func _undo_word() -> void:
    if selected_words.is_empty():
        return
    selected_words.pop_back()
    if not selected_tiles.is_empty():
        var tile: Button = selected_tiles.pop_back()
        tile.disabled = false
        tile.modulate = Color.WHITE
    if is_instance_valid(answer_label):
        answer_label.text = _answer_text()
    if is_instance_valid(feedback_label):
        feedback_label.text = "آخرین واژه برگشت؛ دوباره امتحان کن."

func _check_answer() -> void:
    if selected_words.size() != target_words.size():
        feedback_label.text = "هنوز همه واژه‌ها را انتخاب نکرده‌ای."
        return
    if selected_words == target_words:
        _complete_ayah()
    else:
        feedback_label.text = "ترتیب واژه‌ها درست نیست؛ بازگردانی کن و دوباره تلاش کن. 🌱"
        for tile in word_tiles:
            tile.disabled = false
            tile.modulate = Color.WHITE
        selected_words.clear()
        selected_tiles.clear()
        answer_label.text = _answer_text()

func _complete_ayah() -> void:
    if not earned_this_round:
        var ayah_no := int(current_ayah.get("numberInSurah", 1))
        var old_progress := int(progress.get_value("progress", str(current_surah), 1))
        if ayah_no >= old_progress:
            progress.set_value("progress", str(current_surah), ayah_no + 1)
            stars += 1
            _save_progress()
        earned_this_round = true
    _build_reward()

func _build_reward() -> void:
    var root := _make_root("آفرین قهرمان!", _build_ayah_stages)
    var reward := _card(CREAM, GOLD)
    var box := VBoxContainer.new()
    box.add_theme_constant_override("separation", 10)
    var art := TextureRect.new()
    art.texture = YASIN_ART
    art.custom_minimum_size = Vector2(0, 310)
    art.expand_mode = TextureRect.EXPAND_IGNORE_SIZE
    art.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_COVERED
    box.add_child(art)
    box.add_child(_label("🌟  یک ستاره طلایی گرفتی!  🌟", 27, NAVY))
    box.add_child(_label("آیه را درست و کامل چیدی.", 18, TEAL))
    box.add_child(_label("گنجینه ستاره‌ها: %d" % stars, 21, GOLD))
    reward.add_child(box)
    root.add_child(reward)
    root.add_child(_button("ادامه مسیر سوره‌ها  ➜", TEAL, _build_ayah_stages, 68))
    root.add_child(_button("بازگشت به باغ قرآنی", BLUE, _build_home, 56))
