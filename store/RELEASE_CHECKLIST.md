# Toshkent V — Do'konlarga joylash qo'llanmasi (Store Release Guide)

## 1. Google Play Store (Android — Tayyor!)
Ushbu loyiha bevosita **Google Play** talablari asosida sozlangan:
- Noyob `applicationId`: `com.aistudio.toshkentv.zkrqmp`
- Gorizontal (`sensorLandscape`) ekran — telefon chapga yoki o'ngga burilganda avtomatik aylanadi
- Adaptiv 720p maksimal 3D bufer va kamera orti kesish (frustum culling) — istalgan telefonda silliq ishlaydi
- OpenGL ES 2.0 apparat tezlatish (`hardwareAccelerated="true"`)
- Xavfli/keraksiz ruxsatlar (`READ_MEDIA_IMAGES`, `STORAGE`, va h.k.) umuman yo'q
- Moslashuvchan maxsus ilova ikonkasi (`ic_launcher`) va 30 belgidan qisqa nom (`Toshkent V`)
- Release ProGuard qoidalari `app/proguard-rules.pro` faylida sozlangan

**Joylashtirish bosqichlari:**
1. AI Studio menyusidan **AAB** (Android App Bundle) faylini eksport qiling.
2. Google Play Console'da yangi ilova yarating va `Toshkent V` nomini bering.
3. Maxfiylik siyosati (Privacy Policy — ilova shaxsiy ma'lumot yig'maydi), ekran skrinshotlari va 512×512 ikonkani yuklang.
4. `app-release.aab` faylini Production yoki Internal Testing bo'limiga yuklab, e'lon qiling.

## 2. Apple App Store (iOS)
Android Kotlin/Jetpack Compose kodi to'g'ridan-to'g'ri iPhone'da ishlamaydi. App Store'ga joylash uchun:
- Xuddi shu 3D OpenGL/shader va o'yin mantig'ini **Unity / Godot** yoki **Swift + Metal / SceneKit** (yoki Kotlin Multiplatform) da qayta yig'ish kerak.
- So'ngra macOS + Xcode orqali Apple Developer hisobida **IPA** qilib TestFlight/App Store'ga yuboriladi.

## 3. Steam (Windows / macOS / Linux)
Steam PC do'konidir. Steam'ga joylash uchun:
- Ushbu loyihaning 3D dunyo algoritmi (`TashkentWorldBuilder`), mashina deformatsiyasi (`CarMeshFactory`) va kun-tun siklini **Unity / Godot / Desktop LWJGL (OpenGL)** loyihasiga ko'chirish tavsiya etiladi.
- Steamworks SDK (yutuqlar, klaviatura+sichqoncha/geympad boshqaruvi) qo'shib, `.exe` / Linux build sifatida Steam Partner'ga yuklanadi.
