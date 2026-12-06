<div align="center">
  <img src="./logo.svg" width="112" height="112" alt="Monolith Browser Logo" />
  <h1>Monolith Browser</h1>
  <p>Isolated Antidetect &amp; Privacy Browser for Android</p>
  <p><a href="https://github.com/wrongway605/monolith-browser/releases/latest/download/app-debug.apk">Download APK (V1)</a> &bull; <a href="https://github.com/wrongway605/monolith-browser/releases">Releases</a></p>
</div>

---

## Overview

**Monolith Browser** is an isolated antidetect and privacy browser for Android focused on strict session separation, fingerprint protection, and per-profile network routing.

> Built with the assistance of AI and compiled via GitHub Actions.

### Security & Privacy Features
- **Isolated Profile Vault:** Separate browser profiles with independent cookies, WebStorage, form data, and cache snapshotting so sessions never leak across profiles.
- **Quick Burner Sessions:** Ephemeral randomized profiles that automatically wipe all cookies, storage, and cache on exit or manual burn.
- **Per-Profile Proxy Routing:** Built-in SOCKS5 and HTTP proxy support with optional username/password authentication routed independently per profile.
- **Coherent Mobile Hardware Presets:** Realistic Android device profiles (*Pixel 9 Pro*, *Galaxy S24 Ultra*, *OnePlus 12*, *Nothing Phone 2a*) aligning `User-Agent`, `Sec-CH-UA` Client Hints, `navigator.userAgentData`, screen resolution, pixel ratio, CPU cores, memory, and WebGL vendor/renderer strings.
- **Anti-Linking Fingerprint Spoofing:** Document-start JavaScript injection with deterministic per-profile noise for Canvas, AudioContext, and ClientRects, plus timezone/locale/geolocation spoofing, static Battery API values, neutralized motion/orientation sensors, and strict WebRTC blocking across all security levels.
- **Three-Tier Security Shield:** Instant switching between **Standard**, **Safer** (blocks third-party cookies, blocks media capture, strips `utm_*`, `fbclid`, `yclid`, `gclid` tracking parameters), and **Paranoid** (disables JavaScript, enforces HTTPS-only, blocks remote fonts and mixed content, wipes session on exit).
- **Network Tracker Blocker & Screen Lock:** Built-in ad/tracker domain filtering and `FLAG_SECURE` toggle to block screenshots and hide previews in the Recent Apps switcher.

---

## Обзор (RU)

**Monolith Browser** — изолированный антидетект- и приватный браузер для Android, ориентированный на жёсткое разделение сессий, защиту цифрового отпечатка и независимую маршрутизацию трафика.

> Проект создан с помощью ИИ и собирается через GitHub Actions.

### Функции безопасности и приватности
- **Изолированное хранилище профилей:** независимые профили с раздельными куками, WebStorage, данными форм и кэшем — данные между сессиями не пересекаются.
- **Быстрые Burner-сессии:** одноразовые профили со случайными параметрами устройства и региона, которые полностью очищают куки, кэш и хранилище при выходе или нажатии кнопки сброса.
- **Прокси на уровне профиля:** поддержка SOCKS5 и HTTP прокси с авторизацией (логин/пароль) для каждого профиля отдельно.
- **Согласованные мобильные пресеты:** реалистичные профили смартфонов (*Pixel 9 Pro*, *Galaxy S24 Ultra*, *OnePlus 12*, *Nothing Phone 2a*), где `User-Agent`, заголовки `Sec-CH-UA` Client Hints, `navigator.userAgentData`, разрешение экрана, плотность пикселей, ядра CPU, память и параметры WebGL полностью соответствуют друг другу.
- **Защита от связывания профилей (Anti-Linking):** инъекция JS до загрузки скриптов страницы с детерминированным шумом (на основе сида профиля) для Canvas, AudioContext и ClientRects, подмена часового пояса, локали и геолокации, статичные значения Battery API, блокировка датчиков движения/ориентации и полное отключение WebRTC на всех уровнях защиты.
- **Трёхуровневый щит безопасности:** быстрое переключение между режимами **Standard**, **Safer** (блокировка сторонних кук, запрет доступа к камере/микрофону, очистка URL от `utm_*`, `fbclid`, `yclid`, `gclid`) и **Paranoid** (полное отключение JavaScript, принудительный HTTPS, блокировка сторонних шрифтов и смешанного контента, автоочистка при выходе).
- **Блокировщик трекеров и защита экрана:** встроенная фильтрация рекламных и аналитических доменов, а также переключатель `FLAG_SECURE` для запрета скриншотов и скрытия окна в меню недавних приложений.

---

## Installation

1. Open [Releases](https://github.com/wrongway605/monolith-browser/releases) and download `app-debug.apk` from the latest release.
2. Enable installation from unknown sources on your Android device (Android 8.0+ / API 26+) and install the APK.

---

## Disclaimer

Provided for privacy research, compatibility testing, and personal data isolation. Use responsibly and in accordance with applicable laws and platform terms.
