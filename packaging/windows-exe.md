# بناء ملف تشغيل ويندوز

ملف `UniSmart.exe` يُبنى من نفس الكود عبر ملف JAR واحد مع بيئة تشغيل Java مدمجة،
فلا يحتاج الجهاز المستهدف إلى تثبيت Java.

## الطريقة الأولى: البناء على ويندوز

```powershell
mvn -B -Pfat-jar -DskipTests clean package
jpackage --type app-image --name UniSmart --app-version 1.0.0 `
  --input target --main-jar unismart-win.jar `
  --main-class com.unismart.app.Launcher `
  --dest build --vendor UniSmart `
  --description "UniSmart university management system"
```

الناتج في `build\UniSmart\UniSmart.exe` ومعه مجلد `runtime` الذي يحتوي بيئة التشغيل.

## الطريقة الثانية: البناء على GitHub Actions

انسخ الملف `packaging/windows-exe.workflow.yml` إلى `.github/workflows/windows-exe.yml`
ثم شغّل الـ workflow باسم **Windows exe**. سيُنتج ملف `UniSmart-Windows.zip` ويضيفه
إلى أصول الإصدار عند البناء على وسم يبدأ بـ `v`.

## طريقة التشغيل

1. فك ضغط `UniSmart-Windows.zip`.
2. شغّل `UniSmart.exe` من داخل المجلد.
3. في أول تشغيل يُنشئ البرنامج مجلد `data` وملف `data\unismart.db` تلقائيًا.
