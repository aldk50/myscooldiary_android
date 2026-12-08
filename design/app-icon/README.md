# MyScoolDiary — иконка приложения

Четыре варианта в одной палитре: лайм, тёмно-зелёный и бумага. Исходники —
SVG 108 × 108, из них собираются Android adaptive-слои и PNG-превью.

Открыть обзор: [`preview.html`](preview.html) (или `preview/sheet.png`).
Новые направления: [`preview-new.html`](preview-new.html) (или `preview/sheet-new.png`).

## Статус

Выбран и установлен вариант **01a** (открытый дневник, +8%). Android-ресурсы:

- `app/src/main/res/drawable/ic_launcher_background.xml` — лаймовый градиент;
- `app/src/main/res/drawable/ic_launcher_foreground.xml` — книга, страницы, закладка;
- `app/src/main/res/drawable/ic_launcher_monochrome.xml` — тематический слой Android 13+;
- `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` и `ic_launcher_round.xml`.

## Варианты

| № | Файл | Идея | Когда выбирать |
|---|------|------|----------------|
| 01 | `variants/01-open-diary.svg` | Открытый дневник с лаймовой закладкой | Основной вариант: развивает текущую иконку, лучше всего читается в 48 px |
| 02 | `variants/02-closed-diary.svg` | Закрытый дневник с резинкой и бумажной закладкой | Если нужен более спокойный, «премиальный» тёмный значок |
| 03 | `variants/03-schedule-check.svg` | Календарь с галочкой | Если главный сценарий — расписание и оценки |
| 04 | `variants/04-letter-d.svg` | Монограмма «Д» | Если нужен чисто брендовый знак без предметных деталей |

Рекомендация — **01**: сохраняет преемственность с текущей иконкой, но становится
чище; книга читается даже в 32 px, а закладка добавляет характер.

### Вариант 01 крупнее

После выбора базового направления — три версии открытого дневника с большей
книгой. Сравнение: [`preview-open-diary.html`](preview-open-diary.html)
и `preview/sheet-open-diary.png`.

| № | Файл | Изменение |
|---|------|-----------|
| 01a | `variants/01a-open-diary-large.svg` | +8%, тот же рисунок; самый безопасный шаг — рекомендация |
| 01b | `variants/01b-open-diary-xlarge.svg` | +15%, две линейки; максимальная заметность |
| 01c | `variants/01c-open-diary-clean.svg` | +12%, без линеек; спокойная «иконочная» версия |

### Новые направления (не установлены)

Три альтернативные трактовки дневника в той же палитре. Сравнение:
[`preview-new.html`](preview-new.html) и `preview/sheet-new.png`.
В приложении по-прежнему стоит 01a.

| № | Файл | Идея |
|---|------|------|
| 05 | `variants/05-planner-tabs.svg` | Закрытый планер с корешками-табами и лаймовой резинкой |
| 06 | `variants/06-diary-pencil.svg` | Светлая обложка на тёмном фоне, лаймовый карандаш |
| 07 | `variants/07-diary-page.svg` | Один лист с загнутым углом и закладкой |

### Вторая подборка (не установлены)

Ещё четыре направления, дальше от открытой книги. Сравнение:
[`preview-new2.html`](preview-new2.html) и `preview/sheet-new2.png`.

| № | Файл | Идея |
|---|------|------|
| 08 | `variants/08-open-book-check.svg` | Открытый дневник с бейджем-галочкой «сделано» |
| 09 | `variants/09-backpack.svg` | Лаймовый школьный ранец на тёмном фоне |
| 10 | `variants/10-timetable.svg` | Карточка расписания с закладкой |
| 11 | `variants/11-grade-medal.svg` | Медаль со звездой — про оценки и успехи |

## Структура

```
design/app-icon/
├── variants/                 # исходники, 108 × 108
│   ├── 01-open-diary.svg
│   ├── ...
│   └── adaptive/             # сгенерированные foreground/background (не править вручную)
├── build.mjs                 # адаптивные слои + PNG-превью + contact sheet
├── render.mjs                # только PNG-превью
├── preview.html              # витрина вариантов
├── preview-open-diary.html   # вариант 01: +8%, +15%, clean
├── preview-new.html          # новые направления: 05, 06, 07
├── preview-new2.html         # вторая подборка: 08, 09, 10, 11
├── preview/                  # PNG 512/192/96/48, sheet.png, sheet-open-diary.png, sheet-new.png, sheet-new2.png, adaptive-round.png
└── package.json
```

## Пересобрать

```powershell
cd design/app-icon
npm install        # первый раз
node build.mjs
```

`build.mjs` учитывает safe zone адаптивной иконки: у каждого варианта свой
`SAFE_SCALE`, чтобы содержимое не обрезалось круглой маской.

## Палитра

| Роль | HEX |
|---|---|
| Лайм | `#BFF257` |
| Лайм тёмный | `#9AD61F` |
| Чернила | `#0B2B1D` |
| Чернила светлее | `#145032` |
| Бумага | `#F8FBF3` |
| Бумага тёплая | `#EDF6DA` |

## Android

- `minSdk = 29`, поэтому нужен только adaptive icon (`mipmap-anydpi-v26`);
  legacy PNG-мипмапы не требуются.
- Слои: `variants/adaptive/<name>-foreground.svg` и `-background.svg`.
- Для установки в приложение SVG нужно перевести в `VectorDrawable`:
  `app/src/main/res/drawable/ic_launcher_foreground.xml`, фон — цвет
  `@color/icon_background`, затем подключить в `ic_launcher.xml` и
  `ic_launcher_round.xml`.
- Для Android 13 можно добавить `monochrome`-слой (одноцветный силуэт книги).
- Градиенты в SVG на Android лучше заменить плоскими цветами — надёжнее в
  лончерах и чище на 48 px. Фон можно оставить сплошным `#BFF257`.

## Происхождение

Вся графика нарисована для проекта, сторонние иконки не использовались —
обновлять `ASSETS.md` не нужно.
