extends Control

const YASIN_ART := preload("res://assets/quran_garden_yasin.webp")
const SKY := Color("#e4f5ff")
const NAVY := Color("#173b68")
const TEAL := Color("#168b79")
const GOLD := Color("#e4b65c")
const CREAM := Color("#fffaf0")
const TARGET_WORDS := ["بِسْمِ", "اللَّهِ", "الرَّحْمَٰنِ", "الرَّحِيمِ"]

var stars: int = 0
var selected_count: int = 0
var feedback_label: Label
var animation_time: float = 0.0

func _ready() -> void:
    _build_home()

func _process(delta: float) -> void:
    animation_time += delta
    queue_redraw()

func _draw() -> void:
    draw_rect(Rect2(Vector2.ZERO, size), SKY)
    for i in range(7):
        var x := fposmod(float(i) * 137.0 + animation_time * (7.0 + float(i)), maxf(size.x, 1.0))
        var y := fposmod(float(i) * 191.0 + sin(animation_time * 0.55 + float(i)) * 22.0, maxf(size.y, 1.0))
        draw_circle(Vector2(x, y), 3.0 + float(i % 3), Color(1.0, 0.82, 0.42, 0.34))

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
    button.add_theme_font_size_override("font_size", 23)
    button.add_theme_color_override("font_color", Color.WHITE)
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
    if callback.is_valid():
        button.pressed.connect(callback)
    return button

func _make_root() -> VBoxContainer:
    for child in get_children():
        remove_child(child)
        child.queue_free()
    var margin := MarginContainer.new()
    margin.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
    margin.add_theme_constant_override("margin_left", 22)
    margin.add_theme_constant_override("margin_right", 22)
    margin.add_theme_constant_override("margin_top", 18)
    margin.add_theme_constant_override("margin_bottom", 22)
    add_child(margin)
    var scroll := ScrollContainer.new()
    scroll.size_flags_vertical = Control.SIZE_EXPAND_FILL
    margin.add_child(scroll)
    var root := VBoxContainer.new()
    root.add_theme_constant_override("separation", 16)
    root.size_flags_horizontal = Control.SIZE_EXPAND_FILL
    scroll.add_child(root)
    return root

func _build_home() -> void:
    var root := _make_root()
    var heading := _label("✦  باغ قرآنی محمد یاسین  ✦", 29, NAVY)
    heading.custom_minimum_size.y = 60
    root.add_child(heading)

    var hero := PanelContainer.new()
    hero.size_flags_horizontal = Control.SIZE_EXPAND_FILL
    hero.add_theme_stylebox_override("panel", _panel_style(CREAM))
    root.add_child(hero)
    var hero_content := VBoxContainer.new()
    hero_content.add_theme_constant_override("separation", 10)
    hero.add_child(hero_content)
    var art := TextureRect.new()
    art.texture = YASIN_ART
    art.custom_minimum_size = Vector2(0, 570)
    art.size_flags_horizontal = Control.SIZE_EXPAND_FILL
    art.expand_mode = TextureRect.EXPAND_FIT_WIDTH
    art.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED
    hero_content.add_child(art)
    hero_content.add_child(_label("به باغ بازی‌های قرآنی خوش آمدی!", 24, NAVY))
    hero_content.add_child(_label("بازی کن، یاد بگیر و ستاره جمع کن", 19, TEAL))

    var dedication := _label("با محمد یاسین همراه شو؛ در باغی پر از نور، گل و ماجراجویی‌های قرآنی.", 18, NAVY)
    dedication.custom_minimum_size.y = 72
    root.add_child(dedication)

    var score := PanelContainer.new()
    score.add_theme_stylebox_override("panel", _panel_style(Color("#f4fff7"), Color("#9ed8b3"), 20))
    score.add_child(_label("⭐  ستاره‌های من: %d" % stars, 21, TEAL))
    root.add_child(score)

    root.add_child(_button("شروع ماجراجویی  🦋", TEAL, _start_puzzle))
    root.add_child(_button("چطور بازی کنیم؟", Color("#428fc5"), _show_help))
    root.add_child(_label("هر پاسخ درست، یک قدم به سوی یادگیری بیشتر است ✨", 16, NAVY))

func _show_help() -> void:
    var root := _make_root()
    root.add_child(_label("راهنمای باغ قرآنی", 29, NAVY))
    var panel := PanelContainer.new()
    panel.add_theme_stylebox_override("panel", _panel_style(CREAM))
    var help := _label("۱. آیه را با دقت بخوان.\n۲. واژه‌ها را به ترتیب درست انتخاب کن.\n۳. با کامل کردن آیه، ستاره بگیر.\n۴. هر وقت خواستی به باغ برگرد.", 22, NAVY, false)
    help.custom_minimum_size.y = 250
    panel.add_child(help)
    root.add_child(panel)
    root.add_child(_button("بازگشت به باغ  ←", TEAL, _build_home))

func _start_puzzle() -> void:
    selected_count = 0
    var root := _make_root()
    root.add_child(_label("🕌  پازل واژه‌های قرآنی", 28, NAVY))
    var verse_card := PanelContainer.new()
    verse_card.add_theme_stylebox_override("panel", _panel_style(CREAM))
    var verse := _label("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", 29, NAVY)
    verse.custom_minimum_size.y = 150
    verse_card.add_child(verse)
    root.add_child(verse_card)
    root.add_child(_label("واژه‌ها را به ترتیب درست انتخاب کن:", 20, NAVY))

    var words: Array = TARGET_WORDS.duplicate()
    words.shuffle()
    var grid := GridContainer.new()
    grid.columns = 2
    grid.add_theme_constant_override("h_separation", 12)
    grid.add_theme_constant_override("v_separation", 12)
    root.add_child(grid)
    for word in words:
        var tile := _button(str(word), Color("#438fc4"), Callable())
        tile.custom_minimum_size.y = 92
        tile.pressed.connect(_choose_word.bind(tile, str(word)))
        grid.add_child(tile)

    feedback_label = _label("آماده‌ای؟ با دقت انتخاب کن!", 19, TEAL)
    feedback_label.custom_minimum_size.y = 60
    root.add_child(feedback_label)
    root.add_child(_button("بازگشت به باغ  ←", TEAL, _build_home))

func _choose_word(tile: Button, word: String) -> void:
    var expected := str(TARGET_WORDS[selected_count])
    if word != expected:
        feedback_label.text = "نزدیک بود! دوباره تلاش کن 🌸"
        return
    tile.disabled = true
    tile.modulate = Color("#a9e6bc")
    selected_count += 1
    if selected_count == TARGET_WORDS.size():
        stars += 10
        feedback_label.text = "آفرین! آیه را کامل کردی؛ ۱۰ ستاره گرفتی! ⭐"
    else:
        feedback_label.text = "آفرین! حالا واژه بعدی را پیدا کن ✨"
