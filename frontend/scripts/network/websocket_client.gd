extends Node

signal status_changed(message: String, active: bool, connected: bool)
signal message_received(data: Dictionary)

@export_range(1, 65535) var port: int = 8080

var _peer: WebSocketPeer
var _was_open: bool = false
var _deadline: int = 0

func open_connection(token: String) -> void:
    if _peer != null:
        return

    if token.length() != 64:
        status_changed.emit("Missing developer token", false, false)
        return

    _peer = WebSocketPeer.new()
    _was_open = false

    _peer.handshake_headers = PackedStringArray([
        "Authorization: Bearer " + token
    ])

    var url := "ws://127.0.0.1:%d/api/v1/dev/ws" % port
    var error := _peer.connect_to_url(url)

    if error != OK:
        _peer = null
        status_changed.emit("Connection failed", false, false)
        return

    _deadline = Time.get_ticks_msec() + 5000
    status_changed.emit("Connecting...", true, false)

func _process(_delta: float) -> void:
    if _peer == null:
        return

    _peer.poll()

    match _peer.get_ready_state():
        WebSocketPeer.STATE_CONNECTING:
            if Time.get_ticks_msec() >= _deadline:
                _peer.close(-1)
                _peer = null
                status_changed.emit("Connection timeout", false, false)

        WebSocketPeer.STATE_OPEN:
            if not _was_open:
                _was_open = true
                status_changed.emit("Connected", true, true)

            while _peer.get_available_packet_count() > 0:
                var packet := _peer.get_packet()

                if not _peer.was_string_packet():
                    continue

                var data: Variant = JSON.parse_string(
                    packet.get_string_from_utf8()
                )

                if data is Dictionary:
                    message_received.emit(data)

        WebSocketPeer.STATE_CLOSING:
            if Time.get_ticks_msec() >= _deadline:
                _peer.close(-1)
                _peer = null
                status_changed.emit("Disconnected", false, false)

        WebSocketPeer.STATE_CLOSED:
            _peer = null
            var message := "Disconnected" if _was_open else "Connection failed"
            status_changed.emit(message, false, false)

func send_ping() -> Error:
    if _peer == null:
        return ERR_UNCONFIGURED

    if _peer.get_ready_state() != WebSocketPeer.STATE_OPEN:
        return ERR_UNAVAILABLE

    return _peer.send_text("PING")

func close_connection() -> void:
    if _peer != null:
        _peer.close()
        _deadline = Time.get_ticks_msec() + 5000
        status_changed.emit("Disconnecting...", true, false)

func _exit_tree() -> void:
    if _peer != null:
        _peer.close(-1)