# Nexavory Frontend v1

React + TypeScript + Vite. Dark, responsive English-language interface for the supplied Nexavory Spring Boot backend. This is an educational financial simulation; not a real bank, crypto exchange or payment processor.

## Запуск (Windows / IntelliJ IDEA)

1. Розпакуй архів `nexavory-frontend.zip` в окрему папку. Не замінюй файли Backend.
2. Запусти свій Backend Nexavory на `http://localhost:8080` як раніше. PostgreSQL має працювати. У терміналі Backend мають бути встановлені `DB_PASSWORD`, `JWT_SECRET`, `COINGECKO_API_KEY`, `STRIPE_TEST_KEY` (останні два потрібні для відповідних інтеграцій). Не зберігай секрети у Frontend.
3. Відкрий нову вкладку PowerShell у папці `nexavory-frontend` (там, де package.json).
4. Перевір `node -v` та `npm -v`. Потрібен Node.js 20.19+ або 22.12+ (рекомендовано 22 LTS).
5. Виконай `npm install`, потім `npm run dev`.
6. Відкрий `http://localhost:5173`. Увійди під існуючим тестовим користувачем Backend або зареєструй нового.

Vite proxy перенаправляє `/api` до `http://localhost:8080`. CORS для локального запуску змінювати не потрібно. Якщо Backend на іншому порту, зміни target у vite.config.ts.

## Що є
- Overview: гаманці, ринковий графік, статистика останніх 30 днів, категорії витрат.
- Wallets: створення USD/EUR/UAH гаманців, тестове поповнення, переказ за UUID.
- Market: ціни, 1/7/30-денні графіки, купівля/продаж, історія.
- Portfolio: позиції, вартість, P/L.
- Orders & alerts: створення, список, скасування відкритих ордерів та сповіщень.
- Exchange: курси НБУ, обмін та історія.
- Cards: створення, замороження, ліміти, симуляція оплати, історія.
- QR & Stripe: QR-запит, SVG, копіювання коду, перегляд та оплата за кодом/UUID; створення Stripe test Payment Intent.
- Activity: історія гаманців, торгівлі, карток.
- Notifications: список та позначення прочитаними.
- JWT access/refresh, logout. Токени зберігаються в пам'яті, після повного оновлення сторінки потрібно увійти повторно.

## Межі цієї версії
- Stripe Backend підтримує тільки створення Payment Intent. Frontend не підтверджує оплату і не зараховує Stripe-кошти. Не вводь справжні реквізити карток. QR оплата через вставлення коду/UUID, без камери.
- Дані не підміняються вигаданими балансами. Якщо Backend недоступний, інтерфейс відображає помилку.
- API та поля перевірено за Java-кодом із наданого ZIP; синтаксис TS/TSX перевірено транспілятором. Повний npm build і браузерний end-to-end тест не виконано: середовище не має доступу до npm registry та локального Backend користувача. Після встановлення залежностей виконай `npm run build` для повної перевірки.
- Для публічного деплою потрібні окремі налаштування reverse proxy, HTTPS, безпеки й тестування. Vite dev server не є production server.

## Файли
`src/main.tsx` — сторінки і компоненти; `src/api.ts` — HTTP/JWT; `src/style.css` — дизайн; `vite.config.ts` — локальний proxy. Backend не змінено.
