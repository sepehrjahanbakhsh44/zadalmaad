extends Control

const QUESTIONS_PATH := "res://data/questions.json"
const SAVE_PATH := "user://progress.cfg"
const POINTS_PER_CORRECT := 10

var questions: Array = []
var current_stage := 0
var score := 0
var answered := false
var selected_correct := false
var showing_completion := false

var page: VBoxContainer
var title_label: Label
var guide_label: Label
var progress_label: Label
var question_label: Label
var feedback_label: Label
var score_label: Label
var answer_buttons: Array[Button] = []
var continue_button: Button


func _ready() -> void:
	_load_questions()
	_load_progress()
	_build_interface()
	_show_intro()


func _load_questions() -> void:
	if not FileAccess.file_exists(QUESTIONS_PATH):
		push_error("Questions file not found: " + QUESTIONS_PATH)
		return
	var parsed = JSON.parse_string(FileAccess.get_file_as_string(QUESTIONS_PATH))
	if parsed is Array:
		questions = parsed
	else:
		push_error("Questions JSON is invalid.")


func _load_progress() -> void:
	var config := ConfigFile.new()
	if config.load(SAVE_PATH) == OK:
		current_stage = clampi(int(config.get_value("progress", "stage", 0)), 0, questions.size())
		score = maxi(0, int(config.get_value("progress", "score", 0)))


func _save_progress() -> void:
	var config := ConfigFile.new()
	config.set_value("progress", "stage", current_stage)
	config.set_value("progress", "score", score)
	config.save(SAVE_PATH)


func _build_interface() -> void:
	set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	var background := ColorRect.new()
	background.color = Color("#e8f2ff")
	background.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	add_child(background)

	var margin := MarginContainer.new()
	margin.set_anchors_and_offsets_preset(Control.PRESET_FULL_RECT)
	margin.add_theme_constant_override("margin_left", 28)
	margin.add_theme_constant_override("margin_right", 28)
	margin.add_theme_constant_override("margin_top", 42)
	margin.add_theme_constant_override("margin_bottom", 36)
	add_child(margin)

	page = VBoxContainer.new()
	page.add_theme_constant_override("separation", 18)
	margin.add_child(page)

	title_label = _make_label("ماجراجویی دانایی", 34, Color("#173b70"))
	page.add_child(title_label)
	guide_label = _make_label("", 23, Color("#28527a"))
	guide_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	page.add_child(guide_label)
	progress_label = _make_label("", 19, Color("#45627f"))
	page.add_child(progress_label)
	question_label = _make_label("", 28, Color("#173b70"))
	question_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	question_label.custom_minimum_size.y = 170
	page.add_child(question_label)

	for i in range(2):
		var answer := Button.new()
		answer.custom_minimum_size = Vector2(0, 86)
		answer.add_theme_font_size_override("font_size", 24)
		answer.add_theme_color_override("font_color", Color("#173b70"))
		answer.add_theme_stylebox_override("normal", _button_style(Color("#ffffff")))
		answer.add_theme_stylebox_override("hover", _button_style(Color("#d9eaff")))
		answer.add_theme_stylebox_override("pressed", _button_style(Color("#c5defb")))
		answer.pressed.connect(_on_answer_pressed.bind(i))
		page.add_child(answer)
		answer_buttons.append(answer)

	feedback_label = _make_label("", 22, Color("#246044"))
	feedback_label.autowrap_mode = TextServer.AUTOWRAP_WORD_SMART
	page.add_child(feedback_label)
	score_label = _make_label("", 20, Color("#28527a"))
	page.add_child(score_label)

	continue_button = Button.new()
	continue_button.text = "ادامه"
	continue_button.custom_minimum_size = Vector2(0, 82)
	continue_button.add_theme_font_size_override("font_size", 26)
	continue_button.add_theme_color_override("font_color", Color.WHITE)
	continue_button.add_theme_stylebox_override("normal", _button_style(Color("#2878c8")))
	continue_button.add_theme_stylebox_override("hover", _button_style(Color("#1d65ad")))
	continue_button.pressed.connect(_on_continue_pressed)
	page.add_child(continue_button)


func _make_label(value: String, size: int, color: Color) -> Label:
	var label := Label.new()
	label.text = value
	label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	label.vertical_alignment = VERTICAL_ALIGNMENT_CENTER
	label.add_theme_font_size_override("font_size", size)
	label.add_theme_color_override("font_color", color)
	label.text_direction = Control.TEXT_DIRECTION_RTL
	return label


func _button_style(color: Color) -> StyleBoxFlat:
	var style := StyleBoxFlat.new()
	style.bg_color = color
	style.corner_radius_top_left = 20
	style.corner_radius_top_right = 20
	style.corner_radius_bottom_left = 20
	style.corner_radius_bottom_right = 20
	style.content_margin_left = 18
	style.content_margin_right = 18
	style.content_margin_top = 12
	style.content_margin_bottom = 12
	return style


func _show_intro() -> void:
	guide_label.text = "سلام قهرمان دانایی! من محمد یاسین هستم.\nبه ۱۰ پرسش شیرین پاسخ بده. هر پاسخ درست ۱۰ امتیاز دارد. نگران اشتباه نباش؛ با هم یاد می‌گیریم!"
	progress_label.text = "آماده‌ای ماجراجویی را شروع کنیم؟"
	question_label.text = "در هر مرحله دو گزینه می‌بینی؛ یکی از آن‌ها پاسخ درست است."
	for button in answer_buttons:
		button.hide()
	feedback_label.text = "پیشرفتت روی همین دستگاه ذخیره می‌شود."
	score_label.text = "امتیاز: %d" % score
	continue_button.show()
	continue_button.text = "شروع بازی"
	answered = true


func _show_question() -> void:
	showing_completion = false
	if current_stage >= questions.size():
		_show_completion()
		return
	answered = false
	guide_label.text = "من محمد یاسین هستم؛ با دقت فکر کن و بهترین گزینه را انتخاب کن!"
	progress_label.text = "مرحلهٔ %d از %d" % [current_stage + 1, questions.size()]
	var item: Dictionary = questions[current_stage]
	question_label.text = str(item.get("question", "پرسش"))
	for i in range(2):
		answer_buttons[i].text = str(item["options"][i])
		answer_buttons[i].disabled = false
		answer_buttons[i].show()
	feedback_label.text = ""
	score_label.text = "امتیاز: %d" % score
	continue_button.hide()


func _on_answer_pressed(index: int) -> void:
	if answered or current_stage >= questions.size():
		return
	answered = true
	var item: Dictionary = questions[current_stage]
	selected_correct = index == int(item["correct"])
	for i in range(2):
		answer_buttons[i].disabled = true
	if selected_correct:
		score += POINTS_PER_CORRECT
		feedback_label.text = "آفرین! پاسخ درست بود. ۱۰ امتیاز گرفتی! 🌟"
		feedback_label.add_theme_color_override("font_color", Color("#187044"))
	else:
		var correct_text := str(item["options"][int(item["correct"])])
		feedback_label.text = "اشکالی ندارد! پاسخ درست «%s» بود. دفعهٔ بعد بهتر می‌شود!" % correct_text
		feedback_label.add_theme_color_override("font_color", Color("#9a5a18"))
	score_label.text = "امتیاز: %d" % score
	current_stage += 1
	_save_progress()
	continue_button.show()
	continue_button.text = "رفتن به مرحلهٔ بعد"


func _on_continue_pressed() -> void:
	if showing_completion:
		current_stage = 0
		score = 0
		showing_completion = false
		_save_progress()
		_show_question()
	elif current_stage == 0 and answered:
		_show_question()
	elif current_stage >= questions.size():
		_show_completion()
	else:
		_show_question()


func _show_completion() -> void:
	showing_completion = true
	guide_label.text = "قهرمان دانایی، تو همهٔ مرحله‌ها را به پایان رساندی!"
	progress_label.text = "پایان ماجراجویی"
	question_label.text = "امتیاز نهایی تو: %d از %d" % [score, questions.size() * POINTS_PER_CORRECT]
	for button in answer_buttons:
		button.hide()
	feedback_label.text = "آفرین به تلاش و یادگیری تو! 🌈"
	score_label.text = ""
	continue_button.text = "شروع دوباره"
	continue_button.show()
	answered = true


func _notification(what: int) -> void:
	if what == NOTIFICATION_WM_CLOSE_REQUEST:
		_save_progress()
		get_tree().quit()
