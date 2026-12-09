<div align="center">

<img src="public/banner-web.jpg" alt="POMP NET MOHAMMAD Banner" width="100%" style="border-radius: 16px;" />

<br />

<img src="public/logo-web.jpg" alt="POMP NET MOHAMMAD Logo" width="110" style="border-radius: 24px;" />

# POMP NET MOHAMMAD

**کلاینت حرفه‌ای اندروید مبتنی بر هسته واقعی Xray-core و تانل بومی TUN با رابط کاربری Jetpack Compose و پنل توزیع وب**

[![Build & Release APK](https://github.com/uxurx7rh7e7xr73uue73e8/-Pomp-Net-vpn-V2rayng-/actions/workflows/build-apk.yml/badge.svg)](https://github.com/uxurx7rh7e7xr73uue73e8/-Pomp-Net-vpn-V2rayng-/actions/workflows/build-apk.yml)
[![Latest Release](https://img.shields.io/github/v/release/uxurx7rh7e7xr73uue73e8/-Pomp-Net-vpn-V2rayng-?label=Download%20APK&color=7B2CFF&style=for-the-badge)](https://github.com/uxurx7rh7e7xr73uue73e8/-Pomp-Net-vpn-V2rayng-/releases/latest)
[![Android MinSDK](https://img.shields.io/badge/Android-7.0%2B%20(API%2024--36)-3DDC84?style=for-the-badge&logo=android&logoColor=white)](app/build.gradle.kts)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](gradle/libs.versions.toml)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)](app/src/main/java/com/example/ui)
[![Xray-core](https://img.shields.io/badge/Xray--core-v26.11.9-7B2CFF?style=for-the-badge)](app/build.gradle.kts)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg?style=for-the-badge)](LICENSE)

[🌐 سایت رسمی دانلود از GitHub Pages](https://uxurx7rh7e7xr73uue73e8.github.io/-Pomp-Net-vpn-V2rayng-/) • [📥 دانلود مستقیم APK همه‌کاره](https://github.com/uxurx7rh7e7xr73uue73e8/-Pomp-Net-vpn-V2rayng-/releases/latest/download/Mohammad-V2RayNG-All-Android.apk) • [📦 تمام فایل‌های Release](https://github.com/uxurx7rh7e7xr73uue73e8/-Pomp-Net-vpn-V2rayng-/releases/latest)

</div>

---

## معرفی پروژه (Overview)

**POMP NET MOHAMMAD** (`com.pompnet.mrv2rayng`) یک کلاینت کامل و مهندسی‌شده V2Ray / Xray برای اندروید است که با **Kotlin** و **Jetpack Compose** پیاده‌سازی شده و از هسته واقعی **`AndroidLibXrayLite` (`libgojni.so`)** به همراه **`libhev-socks5-tunnel.so`** برای تانل کردن واقعی ترافیک دستگاه استفاده می‌کند.

این مخزن شامل **دو بخش یکپارچه** است:
1. **اپلیکیشن اندروید (`app/`)**: هسته Xray-core، تست پینگ واقعی (Real Delay)، تلمتری لحظه‌ای ۱ تا ۳۰ ثانیه‌ای، مدیریت اشتراک، وارپ کلودفلر، قفل امنیتی و ۱۱۸ تم گرافیکی.
2. **سرور توزیع وب (`serve.js` + `public/`)**: صفحه دانلود رسمی RTL با تشخیص خودکار معماری گوشی، محاسبه و نمایش هش `SHA-256` فایل‌های APK/ZIP، و پشتیبانی از میرورهای دانلود مستقیم.

---

## قابلیت‌های کلیدی (Key Features)

| بخش | امکانات واقعی پیاده‌سازی‌شده |
| :--- | :--- |
| **هسته شبکه و تانل** | اجرای بومی `libv2ray.aar` (`v26.11.9`) + `libhev-socks5-tunnel.so` برای معماری‌های `arm64-v8a`، `armeabi-v7a`، `x86_64` و `x86` |
| **پروتکل‌ها و ابزارها** | پشتیبانی از **VLESS** (XTLS-Vision / Reality)، **VMess**، **Trojan**، **Shadowsocks**، **WireGuard**، **Cloudflare WARP / Warp-in-Warp** و Fragment |
| **تست پینگ واقعی (Real Delay)** | اندازه‌گیری واقعی تأخیر HTTP از مسیر هسته Xray با پشتیبانی از **DoH + TCP DNS** (`1.1.1.1` / `8.8.8.8`) و حفظ تنظیمات Fragment حتی در شرایط محدودیت UDP-53 |
| **تلمتری زنده و کیفیت اتصال** | پایش پیوسته ۱ تا ۳۰ ثانیه، محاسبه **Min / Max / Avg** و **Jitter (RFC 3550)** به همراه نمودار زنده سرعت آپلود و دانلود |
| **مرتب‌سازی و اشتراک** | به‌روزرسانی خودکار اشتراک‌ها، مرتب‌سازی هوشمند ۳۰ دقیقه‌ای ICMP/TCP، اسکنر و سازنده QR کد (`CameraX` + `ZXing`) |
| **رابط کاربری و تم‌ها** | **۱۱۸ تم اختصاصی Material 3** (نئون، OLED تیره، روشن و پاستلی)، فونت فارسی `Vazirmatn` و پشتیبانی کامل از RTL / LTR |
| **امنیت و حریم خصوصی** | قفل برنامه با پین‌کد رمزنگاری‌شده (`SHA-256` + `SecureRandom` Salt) و بیومتریک سیستم‌عامل + مخفی‌سازی آدرس سرورها |
| **دستیار هوشمند (`PompNetAiService`)** | عیب‌یابی پروتکل‌ها و کانفیگ‌ها با پاک‌سازی خودکار `UUID`، پسورد و آی‌پی پیش از ارسال، همراه با دانش آفلاین کامل |

---

## ساختار مخزن (Repository Structure)

```text
.
├── .github/
│   ├── ISSUE_TEMPLATE/         # قالب‌های ثبت باگ و پیشنهاد قابلیت
│   ├── workflows/build-apk.yml # CI/CD: تست، ساخت، Split-ABI و انتشار خودکار Release
│   └── pull_request_template.md
├── app/
│   ├── build.gradle.kts        # تنظیمات بیلد + دانلود خودکار libv2ray.aar (preBuild)
│   └── src/
│       ├── main/
│       │   ├── java/com/example/
│       │   │   ├── ai/         # PompNetAiService (دستیار هوشمند با پاک‌سازی حریم خصوصی)
│       │   │   ├── core/       # تولید کانفیگ Xray، پارسر، امنیت، لاگ، مرتب‌سازی و WARP
│       │   │   ├── data/       # Room DB، مدل‌ها و Repositoryها
│       │   │   ├── qr/         # اسکن و تولید QR با CameraX و ZXing
│       │   │   ├── ui/         # صفحات Jetpack Compose، ۱۱۸ تم، نمودارها و i18n
│       │   │   └── vpn/        # سرویس‌های VPN، تست پینگ واقعی و تست کیفیت اتصال
│       │   ├── java/com/v2ray/ang/service/ # پل بومی TProxy / TUN
│       │   ├── jniLibs/        # باینری‌های بومی libhev-socks5-tunnel.so
│       │   └── res/            # منابع، فونت Vazirmatn، آیکون تطبیقی و رشته‌ها
│       └── test/               # تست‌های واحد و Robolectric
├── gradle/                     # Version Catalog (libs.versions.toml) و Wrapper
├── public/                     # فرانت‌اند صفحه دانلود رسمی و دارایی‌های گرافیکی وب
├── serve.js                    # سرور توزیع Node.js با API بررسی سلامت و هش SHA-256
├── package.json
├── .env.example                # الگوی متغیرهای محیطی (بدون کلید واقعی)
├── CONTRIBUTING.md
├── SECURITY.md
└── LICENSE                     # GNU General Public License v3.0
```

---

## راهنمای ساخت و اجرا (Build & Run)

### پیش‌نیازها
- **JDK 17 / 21** (محیط CI از Temurin JDK 21 استفاده می‌کند)
- **Android SDK** (`compileSdk 36`, `minSdk 24`)
- **Gradle 9.3+** (یا استفاده از ابزار `gradle` سیستم)
- **Node.js 18+** (فقط برای اجرای سرور توزیع وب `serve.js`)

### ۱. دریافت سورس و ساخت اپلیکیشن اندروید
هسته `libv2ray.aar` در اولین بیلد به‌صورت خودکار توسط تسک `ensureLibV2rayAar` در `app/build.gradle.kts` دریافت می‌شود:

```bash
git clone https://github.com/uxurx7rh7e7xr73uue73e8/-Pomp-Net-vpn-V2rayng-.git
cd -Pomp-Net-vpn-V2rayng-

# اجرای تست‌های اصلی پروژه
./gradlew :app:testDebugUnitTest --tests "com.example.ProductionFixesAndFeaturesTest" --no-daemon

# ساخت فایل APK کامل (Universal)
./gradlew :app:assembleDebug --no-daemon
```

> فایل خروجی در مسیر `app/build/outputs/apk/debug/app-debug.apk` ساخته می‌شود.

### ۲. تنظیم متغیرهای محیطی (اختیاری)
در صورت نیاز به فعال‌سازی حالت آنلاین دستیار هوش مصنوعی:
1. فایل `.env.example` را به `.env` کپی کنید.
2. مقدار `GEMINI_API_KEY` را داخل `.env` (یا در بخش **Secrets** محیط اجرا) وارد کنید.
3. فایل `.env` در `.gitignore` مسدود شده است و هرگز وارد مخزن گیت نمی‌شود.

### ۳. اجرای سرور توزیع وب
```bash
node serve.js
```
سپس صفحه دانلود در آدرس `http://localhost:3000` در دسترس خواهد بود.

---

## انتشار خودکار APK در GitHub Actions

با هر Push به شاخه `main` یا `master` (یا اجرای دستی از تب **Actions**)، ورک‌فلو [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml) مراحل زیر را خودکار انجام می‌دهد:

1. اجرای تست‌های `ProductionFixesAndFeaturesTest`
2. دانلود نسخه رسمی `libv2ray.aar` (`2dust/AndroidLibXrayLite`)
3. ساخت و امضای خودکار ۴ نسخه APK (`All-Android`، `Universal`، `arm64-v8a`، `armeabi-v7a`) و `SHA256SUMS.txt`
4. انتشار خودکار در **GitHub Releases** و استقرار سایت دانلود روی **GitHub Pages**:
   `https://uxurx7rh7e7xr73uue73e8.github.io/-Pomp-Net-vpn-V2rayng-/`

---

## مجوز و ارتباط با ما (License & Credits)

- منتشرشده تحت مجوز [**GNU General Public License v3.0 (GPL-3.0)**](LICENSE).
- طراحی و مهندسی توسط **آقا محمد (`@NovaTunneli`)** و **تیم پمپ‌نت**.
- کانال‌های رسمی: [`@pompnet`](https://t.me/pompnet) • [`@pompnett`](https://t.me/pompnett) • [`@NovaTunneli`](https://t.me/NovaTunneli)
