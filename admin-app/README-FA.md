# اپلیکیشن مدیریت زادالمعاد (بدون Firebase)

شناسه برنامه: `ir.sepehr.zadalmaad.admin`

این اپ مستقل اندروید از Cloudflare Worker برای ارتباط امن با GitHub و OpenAI استفاده می‌کند. هیچ SDK یا حساب Firebase لازم نیست.

## راه‌اندازی

1. ابتدا Worker را طبق فایل `../ANNOUNCEMENTS_SETUP_FA.md` مستقر کنید.
2. اپ را باز کنید و آدرس HTTPS مربوط به Worker را وارد کنید.
3. رمز مدیر `ADMIN_API_TOKEN` را وارد و اتصال را ذخیره کنید.
4. عنوان و متن اعلان را بنویسید؛ در صورت نیاز تصویر JPG، PNG یا WebP انتخاب کنید.
5. «ویرایش با هوش مصنوعی» را بزنید، پیشنهاد را بازبینی و سپس «انتشار اعلان» را انتخاب کنید.
6. اعلان در `announcements.json` شاخه اصلی مخزن ثبت می‌شود و اپ اصلی هنگام بازشدن آن را می‌خواند.

## ساخت APK

با JDK 17 و Android SDK 35:
```bash
gradle --no-daemon assembleDebug
```
یا workflow با نام **Build ZadAlMaad Admin APK** را از بخش Actions اجرا کنید. این ساخت به `google-services.json` یا Secret مربوط به Firebase نیاز ندارد.

## امنیت

کلید GitHub و OpenAI هرگز وارد اپ نمی‌شوند. فقط آدرس Worker و توکن مدیر در حافظه رمزگذاری‌شده خصوصی برنامه ذخیره می‌شوند. از توکن مدیر در دستگاه‌های مشترک استفاده نکنید و آن را افشا نکنید.
