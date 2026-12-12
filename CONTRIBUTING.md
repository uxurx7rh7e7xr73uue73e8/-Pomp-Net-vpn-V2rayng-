# مشارکت در توسعه (Contributing)

از همراهی شما برای ارتقای **MoeinVenom & Pompnet** سپاسگزاریم.

## قوانین کلیدی مشارکت

1. **بدون فایل باینری یا اطلاعات محرمانه:** هرگز فایل‌های `.apk`، `.zip`، `.aar`، `.env`، `.keystore` یا کلیدهای API را وارد کامیت نکنید.
2. **حفظ استاندارد کدنویسی:**
   - کدهای اندروید باید با **Kotlin** و **Jetpack Compose (Material 3)** نوشته شوند.
   - فایل‌های تست باید در `app/src/test/` اضافه یا به‌روزرسانی شوند.
   - متن‌های رابط کاربری دوزبانه (فارسی RTL و انگلیسی LTR) پشتیبانی شوند.
3. **بررسی پیش از ارسال Pull Request:**
   ```bash
   gradle :app:testDebugUnitTest --no-daemon
   gradle :app:assembleDebug --no-daemon
   node -c serve.js
   ```
4. **روند ارسال:**
   - مخزن را Fork کنید و یک شاخه جدید بسازید (`git checkout -b feat/your-feature`).
   - پیام کامیت خوانا و استاندارد بنویسید.
   - Pull Request خود را با تکمیل چک‌لیست قالب PR ثبت کنید.
