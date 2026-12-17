extends Control

const ApiClient = preload("res://scripts/network/api_client.gd")

var _api := ApiClient.new()
var _status: Label
var _response: Label
var _button: Button

func _ready() -> void:
    var panel := VBoxContainer.new()
    add_child(panel)
    panel.position = Vector2(30, 30)

    var heading := Label.new()
    heading.text = "Chronicles - Connection Test"
    heading.add_theme_font_size_override("font_size", 28)
    panel.add_child(heading)

    _status = Label.new()
    panel.add_child(_status)

    _response = Label.new()
    panel.add_child(_response)

    _button = Button.new()
    _button.text = "Check connection"
    panel.add_child(_button)

    add_child(_api)
    _api.health_checked.connect(_on_health_checked)
    _button.pressed.connect(_check_connection)

    _check_connection()

func _check_connection() -> void:
    _button.disabled = true
    _status.text = "Connecting..."
    _response.text = ""
    _api.check_health()

func _on_health_checked(
    success: bool,
    status_code: int,
    data: Dictionary,
    message: String
) -> void:
    _button.disabled = false
    _status.text = message

    if success:
        _status.modulate = Color.LIME_GREEN
    else:
        _status.modulate = Color.TOMATO

    _response.text = "HTTP: %s\n%s" % [
        str(status_code) if status_code != 0 else "No response",
        JSON.stringify(data, "  ")
    ]