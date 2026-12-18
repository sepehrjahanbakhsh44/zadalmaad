# سامانه اعلان زادالمعاد؛ بدون Firebase و بدون Push

## معماری نسخه فعلی

- فایل عمومی `announcements.json` در GitHub منبع اعلان‌ها است.
- اپ اصلی هنگام بازشدن، فایل را از GitHub دریافت می‌کند و آخرین نسخه موفق را در حافظه خصوصی نگه می‌دارد.
- تصاویر در مسیر `announcement-images/` مخزن نگهداری می‌شوند.
- اپ مدیریت اندروید از Cloudflare Worker استفاده می‌کند.
- Worker درخواست‌های انتشار/حذف را اعتبارسنجی می‌کند، فایل‌ها را در GitHub ثبت می‌کند و برای بازنویسی متن و بررسی تصویر از OpenAI Responses API استفاده می‌کند.
- هیچ Firebase، Firestore، Cloud Storage، FCM یا سرویس پوش در این معماری وجود ندارد.

## ترتیب فعال‌سازی

ابتدا این شاخه را پس از بازبینی روی شاخه `version-0.2.33-game-construction-countdown` ادغام کنید؛ سپس Worker را مستقر کنید. Worker عمداً فایل اعلان‌ها را مستقیماً در همین شاخه نسخه تأییدشده ثبت می‌کند. پیش از ادغام، Worker را برای انتشار واقعی فعال نکنید تا فایل اولیه با اعلان‌های بعدی تداخل پیدا نکند.

## استقرار Worker

1. یک حساب Cloudflare داشته باشید و از بخش Workers & Pages یک API Token با مجوز ویرایش Workers برای همان حساب بسازید؛ ساخت خود Worker هنگام اجرای دستور استقرار انجام می‌شود.
2. برای استقرار بدون Termux، در GitHub → Settings → Secrets and variables → Actions دو Repository Secret با نام‌های `CLOUDFLARE_API_TOKEN` و `CLOUDFLARE_ACCOUNT_ID` بسازید. سپس در Actions، گردش‌کار **Deploy announcements Worker** را دستی اجرا کنید. راه جایگزین برای توسعه‌دهندگان: از پوشه `announcements-worker` دستور `npx wrangler deploy` را اجرا کنید.
3. در Cloudflare Worker → Settings → Variables and Secrets این سه مقدار را به‌صورت Secret ثبت کنید:
   - `GITHUB_TOKEN`: یک Fine-grained Personal Access Token فقط برای همین مخزن، با دسترسی Contents: Read and write. دسترسی Issues، Actions، Administration و سایر مجوزها لازم نیست.
   - `OPENAI_API_KEY`: کلید API مستقل OpenAI؛ اشتراک ChatGPT به‌تنهایی اعتبار API ایجاد نمی‌کند. ویرایش تصویر با GPT Image مصرف جداگانه دارد و ممکن است برای حساب سازمانی به تأیید دسترسی مدل نیاز باشد.
   - `ADMIN_API_TOKEN`: یک رمز تصادفی بلند و منحصربه‌فرد که فقط برای اپ مدیریت استفاده شود.
4. متغیرهای عمومی در `wrangler.toml` مخزن و شاخه GitHub را مشخص می‌کنند. Worker در حالت پیش‌فرض فایل `announcements.json` را در شاخه `version-0.2.33-game-construction-countdown` ثبت می‌کند.
5. پس از استقرار، آدرس Worker را در اپ مدیریت وارد کنید؛ رمز مدیر همان مقدار `ADMIN_API_TOKEN` است.

برای تنظیم Secretها با Wrangler (از ترمینال امن خودتان):
```bash
npx wrangler secret put GITHUB_TOKEN
npx wrangler secret put OPENAI_API_KEY
npx wrangler secret put ADMIN_API_TOKEN
```

## ساختار فایل اعلان

```json
{
  "schemaVersion": 1,
  "updatedAt": "2026-12-18T12:00:00.000Z",
  "announcements": [
    {
      "id": "unique-id",
      "title": "عنوان اعلان",
      "body": "متن اعلان",
      "imageUrl": null,
      "publishedAt": "2026-12-18T12:00:00.000Z",
      "published": true
    }
  ]
}
```

## مسیرهای Worker

- `GET /health`: بررسی زنده‌بودن Worker.
- `GET /announcements`: دریافت فهرست عمومی اعلان‌ها.
- `POST /admin/assist`: پیشنهاد ویرایش متن و تحلیل تصویر با هوش مصنوعی.
- `POST /admin/image-edit`: ویرایش تصویر انتخاب‌شده با مدل GPT Image و بازگرداندن پیش‌نمایش برای تأیید مدیر.
- `POST /admin/publish`: ثبت یا به‌روزرسانی اعلان و تصویر در GitHub.
- `POST /admin/delete`: حذف اعلان از فهرست.

تمام مسیرهای `/admin/*` به هدر `Authorization: Bearer <ADMIN_API_TOKEN>` نیاز دارند.

## امنیت و محدودیت‌ها

- هیچ توکن GitHub یا کلید OpenAI نباید در APK، سورس اندروید یا مخزن قرار گیرد.
- توکن GitHub و OpenAI فقط در Secrets سمت Cloudflare نگهداری می‌شوند.
- توکن مدیر در حافظه رمزگذاری‌شده خصوصی اپ مدیریت ذخیره می‌شود؛ بااین‌حال آن را با دیگران به اشتراک نگذارید.
- تصویر فقط JPG، PNG یا WebP و حداکثر ۴ مگابایت پذیرفته می‌شود.
- متن پیشنهادی هوش مصنوعی باید پیش از انتشار توسط مدیر بازبینی شود؛ هوش مصنوعی منبع معتبر برای استنباط احکام یا نقل‌قول دینی نیست.
- GitHub برای محتوای عمومی است؛ اطلاعات خصوصی یا محرمانه را در اعلان‌ها قرار ندهید.
- اعلان‌ها پوش ارسال نمی‌کنند. کاربران فقط هنگام بازکردن اپ و داشتن اینترنت، نسخه جدید را دریافت می‌کنند. آخرین نسخه دریافت‌شده در حالت آفلاین نمایش داده می‌شود.
- یادآوری‌های محلی تقویم در خود اپ مستقل از این سامانه‌اند و حذف نشده‌اند.

## وضعیت

کد Worker، قرارداد JSON و اتصال کلاینت‌ها در شاخه توسعه قرار گرفته‌اند. ساخت APK اصلی و APK پنل مدیریت در GitHub Actions برای آخرین commit موفق بوده است. درخواست ادغام شماره ۷۳ به شاخه نسخه ۰.۲.۳۳ باز است. برای فعال‌شدن انتشار واقعی، ابتدا درخواست ادغام را بررسی و ادغام کنید، سپس Secretهای GitHub و Cloudflare را تنظیم و Worker را مستقر کنید. تا پیش از استقرار Worker و تنظیم Secretها، انتشار اعلان و قابلیت هوش مصنوعی فعال نیست.
