extends Control

const YASIN_ART := preload("res://assets/quran_garden_yasin.webp")

var stars: int = 0
var current_screen: String = "hub"
var score_label: Label
var feedback_label: Label

const INK := Color("#173b68")
const TEAL := Color("#168b79")
const GOLD := Color("#e4b65c")
const SKY := Color("#dff3ff")
const CREAM := Color("#fff9e9")

func _ready() -> void:
	_build_hub()

func _style_panel(panel: Panel, fill: Color, border: Color = GOLD, radius: int = 28) -> void:
	var style := StyleBoxFlat.new()
	style.bg_color = fill
	style.border_color = border
	style.set_border_width_all(3)
	style.set_corner_radius_all(radius)
	style.shadow_color = Color(INK, 0.16)
	style.shadow_size = 12
	style.shadow_offset = Vector2(0, 5)
	panel.add_theme_stylebox_override("panel", style)

func _label(text_value: String, size: int, color: Color, centered := true) -> Label:
	var label := Label.new()
	label.text = text_value
	label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER if centered else HORIZONTAL_ALIGNMENT_RIGHT
	label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	label.add_theme_font_size_override("font_size", size)
	label.add_theme_color_override("font_color", color)
	label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	return label

func _button(text_value: String, color: Color, callback: Callable) -> Button:
	var button := Button.new()
	button.text = text_value
	button.custom_minimum_size = Vector2(0, 76)
	button.add_theme_font_size_override("font_size", 25)
	button.add_theme_color_override("font_color", Color.WHITE)
	var normal := StyleBoxFlat.new()
	normal.bg_color = color
	normal.set_corner_radius_all(22)
	normal.shadow_color = Color(INK, 0.18)
	normal.shadow_size = 8
	normal.shadow_offset = Vector2(0, 4)
	button.add_theme_stylebox_override("normal", normal)
	var hover := normal.duplicate()
	hover.bg_color = color.lightened(0.10)
	button.add_theme_stylebox_override("hover", hover)
	if callback.is_valid():
		button.pressed.connect(callback)
	return button

func _build_hub() -> void:
	current_screen = "hub"
	for child in get_children():
		child.queue_free()
	var bg := ColorRect.new()
	bg.color = SKY
	bg.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	add_child(bg)
	var root := VBoxContainer.new()
	root.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	root.add_theme_constant_override("separation", 18)
	root.add_theme_constant_override("margin_left", 28)
	root.add_theme_constant_override("margin_right", 28)
	root.add_theme_constant_override("margin_top", 22)
	root.add_theme_constant_override("margin_bottom", 24)
	add_child(root)
	var heading := _label("✦  باغ قرآنی محمد یاسین  ✦", 31, INK)
	heading.custom_minimum_size.y = 68
	root.add_child(heading)
	var art_panel := Panel.new()
	art_panel.size_flags_vertical = Control.SIZE_EXPAND_FILL
	_style_panel(art_panel, CREAM)
	root.add_child(art_panel)
	var art := TextureRect.new()
	art.texture = YASIN_ART
	art.expand_mode = TextureRect.EXPAND_FIT_WIDTH
	art.stretch_mode = TextureRect.STRETCH_KEEP_ASPECT_CENTERED
	art.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	art.offset_left = 10
	art.offset_top = 10
	art.offset_right = -10
	art.offset_bottom = -10
	art_panel.add_child(art)
	var welcome := _label("به باغ بازی‌های قرآنی خوش آمدی!\nبازی کن، یاد بگیر و ستاره جمع کن", 24, INK)
	welcome.custom_minimum_size.y = 100
	root.add_child(welcome)
	score_label = _label("⭐  ستاره‌های من: %d" % stars, 22, TEAL)
	root.add_child(score_label)
	root.add_child(_button("شروع ماجراجویی  🦋", TEAL, _start_puzzle))
	var note := _label("هر مرحله یک فرصت تازه برای یادگیری است", 17, INK)
	root.add_child(note)

func _start_puzzle() -> void:
	current_screen = "puzzle"
	for child in get_children():
		child.queue_free()
	var bg := ColorRect.new()
	bg.color = SKY
	bg.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	add_child(bg)
	var root := VBoxContainer.new()
	root.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	root.add_theme_constant_override("separation", 24)
	root.add_theme_constant_override("margin_left", 30)
	root.add_theme_constant_override("margin_right", 30)
	root.add_theme_constant_override("margin_top", 42)
	root.add_theme_constant_override("margin_bottom", 34)
	add_child(root)
	root.add_child(_label("🕌  پازل واژه‌های قرآنی", 30, INK))
	var card := Panel.new()
	card.custom_minimum_size.y = 280
	_style_panel(card, CREAM)
	root.add_child(card)
	var verse := _label("بِسْمِ اللَّهِ الرَّحْمَٰنِ الرَّحِيمِ", 32, INK)
	verse.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	card.add_child(verse)
	root.add_child(_label("کلمه‌ها را به ترتیب درست انتخاب کن:", 22, INK))
	var words := ["الرَّحِيمِ", "بِسْمِ", "اللَّهِ", "الرَّحْمَٰنِ"]
	words.shuffle()
	var grid := GridContainer.new()
	grid.columns = 2
	grid.add_theme_constant_override("h_separation", 12)
	grid.add_theme_constant_override("v_separation", 12)
	root.add_child(grid)
	for word in words:
		var tile := _button(word, Color("#428fc5"), Callable())
		tile.custom_minimum_size.y = 92
		tile.pressed.connect(_choose_word.bind(tile, word))
		grid.add_child(tile)
	feedback_label = _label("", 20, TEAL)
	root.add_child(feedback_label)
	root.add_child(_button("بازگشت به باغ  ←", TEAL, _build_hub))

func _choose_word(tile: Button, word: String) -> void:
	tile.disabled = true
	tile.modulate = Color(0.72, 0.88, 0.78)
	stars += 1
	if score_label:
		score_label.text = "⭐  ستاره‌های من: %d" % stars
	if is_instance_valid(feedback_label):
		feedback_label.text = "آفرین! یک ستاره گرفتی ✨"
