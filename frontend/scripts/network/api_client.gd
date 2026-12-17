extends Node

signal health_checked(
    success: bool,
    status_code: int,
    data: Dictionary,
    message: String
)

@export var base_url: String = "http://127.0.0.1:8080"

var _http: HTTPRequest
var _busy: bool = false

func _ready() -> void:
    _http = HTTPRequest.new()
    _http.timeout = 5.0
    _http.body_size_limit = 65536
    _http.max_redirects = 0
    add_child(_http)
    _http.request_completed.connect(_on_request_completed)

func check_health() -> void:
    if _busy:
        return

    _busy = true

    var url := base_url.trim_suffix("/") + "/api/v1/health"
    var error := _http.request(url)

    if error != OK:
        _busy = false
        health_checked.emit(false, 0, {}, error_string(error))

func _on_request_completed(
    result: int,
    response_code: int,
    _headers: PackedStringArray,
    body: PackedByteArray
) -> void:
    _busy = false

    if result != HTTPRequest.RESULT_SUCCESS:
        health_checked.emit(
            false, response_code, {},
            "Connection failed"
        )
        return

    if response_code != 200:
        health_checked.emit(
            false, response_code, {},
            "Unexpected HTTP status"
        )
        return

    var parser := JSON.new()

    if parser.parse(body.get_string_from_utf8()) != OK:
        health_checked.emit(false, response_code, {}, "Invalid JSON")
        return

    var parsed: Variant = parser.data

    if not parsed is Dictionary:
        health_checked.emit(false, response_code, {}, "Invalid response")
        return

    var data: Dictionary = parsed

    if data.get("status") != "UP" or data.get("apiVersion") != 1:
        health_checked.emit(false, response_code, data, "Incompatible API")
        return

    health_checked.emit(true, response_code, data, "Connected")