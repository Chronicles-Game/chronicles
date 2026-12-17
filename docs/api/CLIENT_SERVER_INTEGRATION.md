# Chronicles — Client-Server Integration

Task: CHR-02-08
Version: 1.0
Verification date: 2026-12-18

## Implemented

- Godot 4.8 project with GDScript.
- Asynchronous REST client using HTTPRequest.
- Diagnostic WebSocket client using WebSocketPeer.
- REST connection test scene.
- WebSocket connection test scene.
- Protected local WebSocket diagnostic endpoint.
- Connection timeout and manual reconnection.
- JSON response parsing.
- Automated backend integration tests.

## Endpoints

| Endpoint | Purpose |
|---|---|
| GET /api/v1/health | Backend health check |
| /api/v1/dev/ws | Authorized local WebSocket diagnostics |
| /api/v1/ws | Reserved gameplay endpoint; remains protected and unimplemented |

## Verification

- REST connection: PASS.
- JSON response validation: PASS.
- REST server shutdown and manual reconnection: PASS.
- Authorized WebSocket connection: PASS.
- WebSocket rejection without a valid token: PASS.
- DEV_CONNECTED and DEV_PONG exchange: PASS.
- WebSocket disconnection and manual reconnection: PASS.
- Maven clean verify: PASS.
- Automated backend tests: 5 passed, 0 failures, 0 errors.

Verified environment: Windows, Java 21, Spring Boot 4.2.0,
Godot 4.8 Compatibility renderer.

## Running the diagnostics

Build the backend from the backend directory:

    .\mvnw.cmd clean verify

Start the backend:

    java -jar .\server\target\server-0.1.0-SNAPSHOT.jar

Open frontend/project.godot in Godot.

REST test scene:

    res://scenes/debug/connection_test.tscn

WebSocket test scene:

    res://scenes/debug/websocket_test.tscn

For WebSocket diagnostics, generate a temporary random
64-character hexadecimal token and provide it through
CHRONICLES_LOCAL_TOKEN to both backend and Godot processes.

Both processes must inherit the same token.
Never commit credentials to Git.

The backend remains bound to 127.0.0.1.

## Limitations

This is foundation-level transport integration, not the
gameplay WebSocket protocol.

Player authentication, campaign subscriptions, multiplayer,
remote HTTPS/WSS deployment and automatic reconnection
are not implemented by this task.

The diagnostic UI is not part of the final game interface.
No gameplay rules or Game Engine behavior were changed.