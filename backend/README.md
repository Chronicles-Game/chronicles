# Chronicles Backend · CHR-02-03

Проект соответствует структуре AR-04. В корне репозитория должна получиться папка `backend` с родительским `pom.xml`. При переносе в существующую ветку сначала сравните одноимённые файлы. Сохраните скрытую папку `.mvn`.

## Запуск в Windows

Установите JDK 21. Откройте PowerShell в папке backend. Первая сборка скачивает Maven 3.9.11 и зависимости из Maven Central.

```powershell
java -version
javac -version
.\mvnw.cmd clean verify
java -jar .\server\target\server-0.1.0-SNAPSHOT.jar
```

После сообщения Started ChroniclesApplication откройте во втором окне PowerShell

```powershell
Invoke-RestMethod http://127.0.0.1:8080/health
```

Ожидаемый ответ — UP (HTTP 200). Корневая страница не предусмотрена. Остановка — Ctrl+C. Если порт занят, добавьте к команде java -jar после имени файла аргумент `--server.port=8081` и измените порт проверки.

## IntelliJ IDEA

Откройте `backend/pom.xml` как проект Maven. Выберите JDK 21 для проекта и запуска Maven, используйте Maven Wrapper. Дождитесь импорта обоих модулей. Запустите метод main класса `dev.chronicles.server.ChroniclesApplication`. Если уже запустили JAR, сначала остановите его.

## Linux и macOS

```sh
chmod +x mvnw
./mvnw clean verify
java -jar server/target/server-0.1.0-SNAPSHOT.jar
```

## Состав и границы

- game-engine — библиотека Java 21 без зависимостей времени выполнения. EngineModule служит маркером модуля. Для будущих модульных тестов подключён JUnit Jupiter. Отдельная сборка в PowerShell — `.\mvnw.cmd -pl game-engine clean verify`.
- server — Spring Boot 4.2.0. Web MVC предоставляет встроенный HTTP-сервер и диагностический маршрут. Spring Boot Maven Plugin упаковывает исполняемый JAR вместе с game-engine. JUnit Jupiter запускает интеграционные тесты сервера.
- ChroniclesApplicationTests проверяет доступность класса ядра и реальный HTTP-ответ на случайном порту. Проверка /health подтверждает работу HTTP-сервера. Она не проверяет внешние сервисы.
- Сервер по умолчанию слушает только 127.0.0.1. Не публикуйте его в сети до настройки защиты. Реализовано диагностическое подключение Godot через REST и защищённый локальный WebSocket. Игровые правила, игровой интерфейс, полноценная авторизация игроков, PostgreSQL, миграции, игровой WebSocket и ИИ пока не реализованы.


## CHR-02-07 — Foundation security and CI

Базовая защита Spring Security подключена только к модулю server.
Ранее существующий GET /health сохранён, GET /api/v1/health соответствует
согласованному JSON-контракту. Локальный диагностический GET
/api/v1/dev/security-check требует временный Bearer-токен из переменной
окружения CHRONICLES_LOCAL_TOKEN. Все прочие маршруты закрыты.
Это только локальная инфраструктура разработки, не система аккаунтов.
Инструкции проверки и настройки GitHub Free: [Security and CI](../docs/security/SECURITY_AND_CI.md).
