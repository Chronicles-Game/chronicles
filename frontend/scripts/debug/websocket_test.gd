extends Control

const WsClient = preload("res://scripts/network/websocket_client.gd")

var _client := WsClient.new()
var _status: Label
var _response: Label
var _connect_button: Button
var _ping_button: Button
var _disconnect_button: Button

func _ready() -> void:
    var panel := VBoxContainer.new()
    panel.position = Vector2(30, 30)
    add_child(panel)

    var heading := Label.new()
    heading.text = "Chronicles - WebSocket Test"
    heading.add_theme_font_size_override("font_size", 28)
    panel.add_child(heading)

    _status = Label.new()
    _status.text = "Not connected"
    panel.add_child(_status)

    _response = Label.new()
    panel.add_child(_response)

    _connect_button = Button.new()
    _connect_button.text = "Connect WebSocket"
    panel.add_child(_connect_button)

    _ping_button = Button.new()
    _ping_button.text = "Send PING"
    _ping_button.disabled = true
    panel.add_child(_ping_button)

    _disconnect_button = Button.new()
    _disconnect_button.text = "Disconnect"
    _disconnect_button.disabled = true
    panel.add_child(_disconnect_button)

    add_child(_client)

    _client.status_changed.connect(_on_status_changed)
    _client.message_received.connect(_on_message_received)

    _connect_button.pressed.connect(_connect)
    _ping_button.pressed.connect(_send_ping)
    _disconnect_button.pressed.connect(_client.close_connection)

func _connect() -> void:
    _response.text = ""
    _client.open_connection(
        OS.get_environment("CHRONICLES_LOCAL_TOKEN")
    )

func _send_ping() -> void:
    if _client.send_ping() == OK:
        _response.text = "PING sent. Waiting for response..."
    else:
        _response.text = "Send failed"

func _on_status_changed(
    message: String,
    active: bool,
    connected: bool
) -> void:
    _status.text = message
    _status.modulate = Color.LIME_GREEN if connected else Color.WHITE

    _connect_button.disabled = active
    _ping_button.disabled = not connected
    _disconnect_button.disabled = not active

func _on_message_received(data: Dictionary) -> void:
    _response.text = JSON.stringify(data, "  ")