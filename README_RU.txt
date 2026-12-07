NIGHT SHIFT — HorrorGame 2.0 (Android / Termux / GitHub Actions)

ЧТО ЕСТЬ В ЭТОЙ ВЕРСИИ
- Стартовое меню с 3D-персонажем, собранным из низкополигональных частей.
- Кнопки «Играть» и «Играть онлайн».
- Одиночный режим открывает текущую тестовую сцену коридора.
- Firebase Realtime Database + Firebase Anonymous Auth: создание комнаты, вход по 6-значному коду, список подключённых игроков в лобби.
- GitHub Actions собирает app-debug.apk как артефакт HorrorGame-apk.

ВАЖНО
Это ранняя версия. Онлайн сейчас реализует комнаты и присутствие игроков в лобби; синхронизация передвижения, монстра и общего игрового мира ещё не реализована. 3D-персонаж меню — процедурная low-poly модель из геометрических частей, а не импортированная детализированная модель. Текущая сцена игры также остаётся прототипом.

НАСТРОЙКА FIREBASE
1. Открой https://console.firebase.google.com/ и создай проект.
2. Добавь Android-приложение с package name: com.muxretro.horrorgame
3. Скачай google-services.json. Файл уже добавлен в app/google-services.json для проекта hhhh-10c42. Если будешь пересоздавать Firebase-приложение, замени этот файл новым.
4. В Firebase Authentication включи Anonymous sign-in.
5. Создай Realtime Database.
6. Для теста можно включить правила ниже. Это временные правила для разработки: они разрешают чтение и запись любому вошедшему пользователю. Не используй их для публичного релиза; перед публикацией нужно ограничить права владельца комнаты и участников:

{
  "rules": {
    "rooms": {
      "$room": {
        ".read": "auth != null",
        ".write": "auth != null"
      }
    }
  }
}

Не публикуй google-services.json отдельно и не используй открытые правила для публичного релиза. В этом прототипе проверка прав хоста и лимита игроков минимальная.

СБОРКА
- Конфигурация Firebase уже находится в app/google-services.json. После распаковки отправь весь проект в GitHub; workflow соберёт APK с Firebase.
- Без этого файла приложение всё равно собирается, но онлайн покажет подсказку настройки Firebase.
- Отправь проект в GitHub; workflow соберёт APK.

В Termux для скачивания последнего артефакта:
RUN=$(gh run list --repo MuX-retro/HorrorGame --workflow android.yml --limit 1 --json databaseId --jq '.[0].databaseId')
rm -rf ~/out && mkdir -p ~/out
gh run download "$RUN" --repo MuX-retro/HorrorGame -n HorrorGame-apk -D ~/out
cp ~/out/*.apk ~/storage/downloads/HorrorGame.apk
