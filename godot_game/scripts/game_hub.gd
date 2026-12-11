extends Control

const YASIN_ART := preload("res://assets/quran_garden_yasin.webp")
const SKY := Color("#e4f5ff")
const NAVY := Color("#173b68")
const TEAL := Color("#168b79")
const GOLD := Color("#e4b65c")
const CREAM := Color("#fffaf0")
const RECITATION_URL := "https://cdn.islamic.network/quran/audio/128/ar.alafasy/%d.mp3"

var stars: int = 0
var animation_time: float = 0.0
var surah_catalog: Dictionary = {}
var progress := ConfigFile.new()
var current_surah: int = 78
var current_ayah: Dictionary = {}
var target_words: Array[String] = []
var selected_words: Array[String] = []
var feedback_label: Label
var active_root: VBoxContainer
var audio_request: HTTPRequest
var audio_player: AudioStreamPlayer
var audio_loading: bool = false

func _ready() -> void:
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
    draw_rect(Rect2(Vector2.ZERO, size), SKY)
    for i in range(11):
        var x := fposmod(float(i) * 137.0 + animation_time * (5.0 + float(i % 4)), maxf(size.x, 1.0))
        var y := fposmod(float(i) * 191.0 + sin(animation_time * 0.55 + float(i)) * 22.0, maxf(size.y, 1.0))
        draw_circle(Vector2(x, y), 3.0 + float(i % 3), Color(1.0, 0.82, 0.42, 0.36))
    for i in range(4):
        var bx := fposmod(float(i) * 211.0 + animation_time * 12.0, maxf(size.x, 1.0))
        var by := 90.0 + float(i) * 137.0 + sin(animation_time + float(i)) * 18.0
        draw_circle(Vector2(bx - 5.0, by), 5.0, Color("#f4a9c8"))
        draw_circle(Vector2(bx + 5.0, by), 5.0, Color("#b9a7f2"))
        draw_circle(Vector2(bx, by), 2.0, Color("#80644b"))
    for i in range(3):
        var fx := 28.0 + float(i) * 52.0
        var fy := size.y - 38.0 - float(i % 2) * 12.0
        for petal in range(5):
            var angle := TAU * float(petal) / 5.0
            draw_circle(Vector2(fx + cos(angle) * 7.0, fy + sin(angle) * 7.0), 4.0, Color("#f4b4cc"))
        draw_circle(Vector2(fx, fy), 3.0, Color("#e7b65c"))

func _panel_style(fill: Color, border: Color = GOLD, radius: int = 26) -> StyleBoxFlat:
    var style := StyleBoxFlat.new()
    style.bg_color = fill
    style.border_color = border
    style.set_border_width_all(3)
    style.set_corner_radius_all(radius)
    style.shadow_color = Color(NAVY, 0.16)
    style.shadow_size = 10
    style.shadow_offset = Vector2(0, 5)
    return style

func _label(value: String, font_size: int, color: Color, centered: bool = true) -> Label:
    var label := Label.new()
    label.text = value
    label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER if centered else HORIZONTAL_ALIGNMENT_RIGHT
    label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
    label.add_theme_font_size_override("font_size", font_size)
    label.add_theme_color_override("font_color", color)
    label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
    return label

func _button(value: String, fill: Color, callback: Callable) -> Button:
    var button := Button.new()
    button.text = value
    button.custom_minimum_size = Vector2(0, 72)
    button.size_flags_horizontal = Control.SIZE_EXPAND_FILL
    button.add_theme_font_size_override("font_size", 22)
    button.add_theme_color_override("font_color", Color.WHITE)
    button.add_theme_color_override("font_hover_color", Color.WHITE)
    var normal := StyleBoxFlat.new()
    normal.bg_color = fill
    normal.set_corner_radius_all(22)
    normal.shadow_color = Color(NAVY, 0.18)
    normal.shadow_size = 8
    normal.shadow_offset = Vector2(0, 4)
    button.add_theme_stylebox_override("normal", normal)
    var hover := normal.duplicate()
    hover.bg_color = fill.lightened(0.10)
    button.add_theme_stylebox_override("hover", hover)
    button.add_theme_stylebox_override("pressed", hover)
    if callback.is_valid():
        button.pressed.connect(callback)
    return button

func _make_root() -> VBoxContainer:
    for child in get_children():
        if child != audio_request and child != audio_player:
            remove_child(child)
            child.queue_free()
    var margin := MarginContainer.new()
    margin.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
    margin.add_theme_constant_override("margin_left", 20)
    margin.add_theme_constant_override("margin_right", 20)
    margin.add_theme_constant_override("margin_top", 18)
    margin.add_theme_constant_override("margin_bottom", 22)
    add_child(margin)
    var scroll := ScrollContainer.new()
    scroll.size_flags_vertical = Control.SIZE_EXPAND_FILL
    scroll.horizontal_scroll_mode = ScrollContainer.SCROLL_MODE_DISABLED
    margin.add_child(scroll)
    var root := VBoxContainer.new()
    root.add_theme_constant_override("separation", 15)
    root.size_flags_horizontal = Control.SIZE_EXPAND_FILL
    scroll.add_child(root)
    active_root = root
    return root

func _add_heading(root: VBoxContainer, title: String) -> void:
    var heading := _label("📖  ✦  " + title + "  ✦  🦋", 27, NAVY)
    heading.custom_minimum_size.y = 62
    root.add_child(heading)
    root.add_child(_label("نور قرآن  🌸  گل‌های بهشتی  ✨  پروانه‌ها", 14, TEAL))

func _add_back(root: VBoxContainer, caption: String, callback: Callable) -> void:
    root.add_child(_button("←  " + caption, Color("#438fc4"), callback))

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
    var ayahs: Array = parsed.get("ayahs", [])
    for item in ayahs:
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
    var root := _make_root()
    _add_heading(root, "باغ قرآنی محمد یاسین")
    var hero := PanelContainer.new()
    hero.size_flags_horizontal = Control.SIZE_EXPAND_FILL
    hero.add_theme_stylebox_override("panel", _panel_style(CREAM))
    root.add_child(hero)
    var content := VBoxContainer.new()
    content.add_theme_constant_override("separation", 9)
    hero.add_child(content)
    var art := TextureRect.new()
    art.texture = YASIN_ART
    art.custom_minimum_size = Vector2(0, 440)
    art.size_flags_horizontal = Control.SIZE_EXPAND_FILL
    art.expand_mode = TextureRect.EXPAND_FIT_WIDTH
    art.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED
    content.add_child(art)
    content.add_child(_label("سلام قهرمان قرآنی! 🌸", 25, NAVY))
    content.add_child(_label("با محمد یاسین آیه‌ها را یاد بگیر و ستاره جمع کن.", 18, TEAL))
    var score := PanelContainer.new()
    score.add_theme_stylebox_override("panel", _panel_style(Color("#f4fff7"), Color("#9ed8b3"), 20))
    score.add_child(_label("⭐  ستاره‌های من: %d" % stars, 21, TEAL))
    root.add_child(score)
    root.add_child(_button("شروع مراحل حفظ جزء ۳۰  🦋", TEAL, _build_chapters))
    root.add_child(_button("راهنمای بازی", Color("#438fc4"), _show_help))
    root.add_child(_label("هر آیه، یک گل تازه در باغ دانایی توست ✨", 16, NAVY))

func _show_help() -> void:
    var root := _make_root()
    _add_heading(root, "چطور بازی کنیم؟")
    var panel := PanelContainer.new()
    panel.add_theme_stylebox_override("panel", _panel_style(CREAM))
    var help := _label("۱. فصل حفظ جزء ۳۰ را انتخاب کن.\n۲. یک سوره و سپس مرحله آیه را باز کن.\n۳. آیه را بخوان و به تلاوت آن گوش بده.\n۴. برای حفظ کردن آیه زمان بگذار.\n۵. واژه‌ها را به ترتیب درست بچین و ستاره بگیر.", 21, NAVY, false)
    help.custom_minimum_size.y = 330
    panel.add_child(help)
    root.add_child(panel)
    _add_back(root, "بازگشت به باغ", _build_home)

func _build_chapters() -> void:
    var root := _make_root()
    _add_heading(root, "فصل‌های بازی")
    var active := PanelContainer.new()
    active.add_theme_stylebox_override("panel", _panel_style(CREAM))
    var active_box := VBoxContainer.new()
    active_box.add_theme_constant_override("separation", 8)
    active.add_child(active_box)
    active_box.add_child(_label("🌷  فصل اول", 24, TEAL))
    active_box.add_child(_label("حفظ جزء ۳۰ قرآن کریم", 23, NAVY))
    active_box.add_child(_label("۳۷ سوره، از سوره نبأ تا ناس", 17, TEAL))
    root.add_child(active)
    root.add_child(_button("ورود به فصل اول  ✨", TEAL, _build_surahs))
    var locked := PanelContainer.new()
    locked.add_theme_stylebox_override("panel", _panel_style(Color("#edf1f5"), Color("#c7d3df"), 20))
    locked.add_child(_label("🔒  فصل‌های بعدی در نسخه‌های آینده فعال می‌شوند.", 18, Color("#718096")))
    root.add_child(locked)
    _add_back(root, "بازگشت به باغ", _build_home)

func _build_surahs() -> void:
    var root := _make_root()
    _add_heading(root, "سوره‌های جزء ۳۰")
    root.add_child(_label("یک سوره را انتخاب کن تا مرحله‌های آیه‌هایش باز شوند.", 17, TEAL))
    if surah_catalog.is_empty():
        root.add_child(_label("داده‌های قرآن هنوز بارگذاری نشده‌اند. لطفاً برنامه را دوباره اجرا کن.", 18, NAVY))
    else:
        for number in range(78, 115):
            if not surah_catalog.has(number):
                continue
            var data: Dictionary = surah_catalog[number]
            var ayahs: Array = data["ayahs"]
            var next_ayah := int(progress.get_value("progress", str(number), 1))
            var completed := next_ayah > ayahs.size()
            var subtitle := "تکمیل شده 🌟" if completed else "مرحله بعد: آیه %d از %d" % [next_ayah, ayahs.size()]
            var card := PanelContainer.new()
            card.add_theme_stylebox_override("panel", _panel_style(Color("#fffdf7") if completed else Color("#f1faff"), Color("#a7d8c8") if completed else GOLD, 18))
            var row := HBoxContainer.new()
            row.add_theme_constant_override("separation", 12)
            card.add_child(row)
            var title_box := VBoxContainer.new()
            title_box.size_flags_horizontal = Control.SIZE_EXPAND_FILL
            title_box.add_child(_label(str(data["name"]), 22, NAVY, false))
            title_box.add_child(_label(subtitle, 15, TEAL, false))
            row.add_child(title_box)
            var choose := _button("ورود  ›", TEAL, _open_surah.bind(number))
            choose.custom_minimum_size.x = 110
            row.add_child(choose)
            root.add_child(card)
    _add_back(root, "بازگشت به فصل‌ها", _build_chapters)

func _open_surah(number: int) -> void:
    current_surah = number
    _build_ayah_stages()

func _build_ayah_stages() -> void:
    var root := _make_root()
    var data: Dictionary = surah_catalog.get(current_surah, {})
    var ayahs: Array = data.get("ayahs", [])
    _add_heading(root, "مراحل سوره " + str(data.get("name", "")))
    var next_ayah := int(progress.get_value("progress", str(current_surah), 1))
    root.add_child(_label("آیه‌ها به ترتیب باز می‌شوند؛ آیه بعدی پس از تکمیل مرحله قبلی فعال خواهد شد.", 16, TEAL))
    for index in range(ayahs.size()):
        var ayah_no := index + 1
        var locked := ayah_no > next_ayah
        var completed := ayah_no < next_ayah
        var label_text := "آیه %d  ·  %s" % [ayah_no, "تکمیل شد ⭐" if completed else ("قفل است 🔒" if locked else "آماده بازی ✨")]
        var button := _button(label_text, Color("#9aa8b8") if locked else (TEAL if not completed else Color("#428fc4")), _open_ayah.bind(ayah_no))
        button.disabled = locked
        root.add_child(button)
    _add_back(root, "بازگشت به سوره‌ها", _build_surahs)

func _open_ayah(ayah_no: int) -> void:
    var ayahs: Array = surah_catalog.get(current_surah, {}).get("ayahs", [])
    if ayah_no < 1 or ayah_no > ayahs.size():
        return
    current_ayah = ayahs[ayah_no - 1]
    _build_verse()

func _build_verse() -> void:
    var root := _make_root()
    var ayah_no := int(current_ayah.get("numberInSurah", 1))
    _add_heading(root, "مرحله آیه %d" % ayah_no)
    var card := PanelContainer.new()
    card.add_theme_stylebox_override("panel", _panel_style(CREAM))
    var verse := _label(str(current_ayah.get("text", "")), 30, NAVY)
    verse.custom_minimum_size.y = 220
    verse.add_theme_color_override("font_color", NAVY)
    card.add_child(verse)
    root.add_child(card)
    root.add_child(_label("با آرامش آیه را بخوان و برای حفظ کردنش وقت بگذار.", 18, TEAL))
    feedback_label = _label("برای شنیدن تلاوت، دکمه زیر را بزن.", 16, NAVY)
    feedback_label.custom_minimum_size.y = 55
    root.add_child(feedback_label)
    root.add_child(_button("▶  پخش تلاوت آیه", Color("#438fc4"), _play_ayah_audio))
    root.add_child(_button("حفظ کردم؛ شروع پازل واژه‌ها 🧩", TEAL, _start_puzzle))
    _add_back(root, "بازگشت به فهرست آیه‌ها", _build_ayah_stages)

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
    var root := _make_root()
    var ayah_no := int(current_ayah.get("numberInSurah", 1))
    _add_heading(root, "پازل آیه %d" % ayah_no)
    var verse_card := PanelContainer.new()
    verse_card.add_theme_stylebox_override("panel", _panel_style(CREAM))
    verse_card.add_child(_label(verse_text, 25, NAVY))
    root.add_child(verse_card)
    root.add_child(_label("واژه‌ها را به ترتیب درست انتخاب کن:", 19, TEAL))
    var words: Array[String] = target_words.duplicate()
    words.shuffle()
    var grid := GridContainer.new()
    grid.columns = 2
    grid.add_theme_constant_override("h_separation", 10)
    grid.add_theme_constant_override("v_separation", 10)
    root.add_child(grid)
    for word in words:
        var tile := _button(word, Color("#438fc4"), Callable())
        tile.custom_minimum_size.y = 82
        tile.pressed.connect(_choose_word.bind(word, tile))
        grid.add_child(tile)
    feedback_label = _label("آماده‌ای؟ با دقت انتخاب کن! 🌸", 18, TEAL)
    feedback_label.custom_minimum_size.y = 62
    root.add_child(feedback_label)
    root.add_child(_button("بازگشت به آیه", Color("#438fc4"), _build_verse))

func _choose_word(word: String, tile: Button) -> void:
    var expected := target_words[selected_words.size()]
    if word != expected:
        feedback_label.text = "نزدیک بود! دوباره تلاش کن 🌷"
        return
    selected_words.append(word)
    tile.disabled = true
    tile.modulate = Color("#a9e6bc")
    if selected_words.size() == target_words.size():
        var next_ayah := int(current_ayah.get("numberInSurah", 1)) + 1
        var old_progress := int(progress.get_value("progress", str(current_surah), 1))
        if next_ayah > old_progress:
            progress.set_value("progress", str(current_surah), next_ayah)
            stars += 1
            _save_progress()
        feedback_label.text = "آفرین! آیه را کامل کردی و یک ستاره گرفتی ⭐"
        var continue_button := _button("ادامه مرحله‌ها  ✨", TEAL, _build_ayah_stages)
        active_root.add_child(continue_button)
    else:
        feedback_label.text = "آفرین! حالا واژه بعدی را پیدا کن ✨"
