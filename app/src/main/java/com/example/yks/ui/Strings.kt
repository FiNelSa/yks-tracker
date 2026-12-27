package com.example.yks.ui
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.Composable
import java.util.Locale

enum class Lang(val code: String, val label: String) {
    EN("en", "English"), TR("tr", "Türkçe");
    /** Needed when changing case: Turkish i becomes İ, not I. */
    val locale: Locale = Locale.forLanguageTag(code)
}
val LocalLang = compositionLocalOf { Lang.EN }

/** Wrap any English UI text in tr("..."); in Turkish mode it is looked up below, and unknown text is shown as-is. */
@Composable
fun tr(s: String): String = if (LocalLang.current == Lang.TR) TR_DICT[s] ?: s else s

/** Two decimals the way the app language writes them: 30,25 in Turkish, 30.25 in English. */
fun num(value: Double, lang: Lang): String = String.format(lang.locale, "%.2f", value)
@Composable fun num(value: Double): String = num(value, LocalLang.current)

internal val TR_PAIRS = listOf(
    "Net Calculator" to "Net Hesaplama",
    "questions" to "soru",
    "Estimated SAY score" to "Tahmini Sayısal puanı",
    "Clear" to "Temizle",
    "Estimated rank" to "Tahmini başarı sırası",
    "Diploma grade (50–100, optional)" to "Diploma notu (50–100, isteğe bağlı)",
    "Rough estimate from 2026 data. Real score and rank change every year." to "2026 verisine dayalı kaba tahmin. Gerçek puan ve sıralama her yıl değişir.",
    "Menu" to "Menü", "Stats" to "İstatistikler", "Add Exam" to "Sınav Ekle", "Topics" to "Konular", "Settings" to "Ayarlar",
    "Logged questions" to "Kayıtlı sorular", "Delete this exam?" to "Bu sınav silinsin mi?", "Delete" to "Sil", "Cancel" to "İptal",
    "and its logged questions will be removed. This can't be undone." to "ve kayıtlı soruları silinecek. Bu işlem geri alınamaz.",
    "skipped" to "atlandı",
    "Language" to "Dil", "Topic set" to "Konu seti", "Maarif topics" to "Maarif konuları", "Old YKS topics" to "Eski YKS konuları",
    "Old YKS = the topic lists before Maarif" to "Eski YKS = Maarif öncesi konu listeleri",
    "Appearance" to "Görünüm", "Custom colour" to "Özel renk", "Dark mode" to "Karanlık mod", "Add exam input" to "Sınav girişi yöntemi",
    "Updates" to "Güncellemeler", "Check for updates" to "Güncellemeleri kontrol et", "Checking..." to "Kontrol ediliyor...",
    "You're up to date." to "Uygulama güncel.", "Update available" to "Güncelleme mevcut", "Download update" to "Güncellemeyi indir",
    "Couldn't check for updates. Check your connection and try again." to "Güncellemeler kontrol edilemedi. Bağlantını kontrol edip tekrar dene.",
    "Swipe" to "Kaydır", "Buttons" to "Butonlar", "Optic form" to "Optik form",
    "No exams yet. Open Add Exam and go through your first mock." to "Henüz sınav yok. Sınav Ekle'yi açıp ilk denemeni gir.",
    "Latest net" to "Son net", "Latest" to "Son", "Last 8 weeks" to "Son 8 hafta", "Best" to "En iyi", "Average" to "Ortalama", "exams" to "sınav",
    "Where you lose the most net" to "En çok net kaybettiğin yerler",
    "A wrong costs 1.25, a blank costs 1.0" to "Bir yanlış 1,25, bir boş 1,0 net götürür",
    "Exams" to "Sınavlar", "w" to "y", "b" to "b", "Net" to "Net", "correct" to "doğru", "wrong" to "yanlış", "blank" to "boş",
    "Delete this exam" to "Bu sınavı sil", "Section" to "Ders", "C" to "D", "W" to "Y", "B" to "B",
    "AYT Sayısal (draft topic list)" to "AYT Sayısal (taslak konu listesi)", "covered" to "işlendi", "No topics listed yet" to "Henüz konu eklenmedi",
    "To review" to "Tekrar", "Skipped" to "Atlanan", "Learned" to "Öğrenilen", "All" to "Tümü",
    "Nothing to review." to "Tekrar edilecek soru yok.", "No skipped questions." to "Atlanan soru yok.",
    "Questions you mark as learned appear here." to "Öğrendiğini işaretlediğin sorular burada görünür.",
    "Mark as learned" to "Öğrenildi olarak işaretle", "Review again" to "Tekrar çalış", "Add to review" to "Tekrara ekle", "Q" to "S",
    "Step 1" to "Adım 1", "Step 2" to "Adım 2", "to review" to "incelenecek",
    "↑ correct   → wrong   ← blank" to "↑ doğru   → yanlış   ← boş", "Tap the result" to "Sonucu seç",
    "Correct" to "Doğru", "Wrong" to "Yanlış", "Blank" to "Boş", "Undo last" to "Sonuncuyu geri al",
    "→ log   ← skip for later" to "→ kaydet   ← sonraya", "Log it now or skip for later" to "Şimdi kaydet ya da sonraya bırak",
    "Log" to "Kaydet", "Skip" to "Atla", "Exam name" to "Sınav adı", "e.g. TYT mock 3" to "örn. TYT deneme 3", "Save exam" to "Sınavı kaydet",
    "Turkish" to "Türkçe", "Social" to "Sosyal", "Math" to "Matematik", "Science" to "Fen",
    "Rest blank" to "Kalanlar boş", "Rest correct" to "Kalanlar doğru", "Rest wrong" to "Kalanlar yanlış",
    "Edit answers" to "Cevapları düzenle", "Edit name and date" to "Adı ve tarihi düzenle", "Date" to "Tarih",
    "answered" to "cevaplandı", "swipe sideways to change lesson" to "ders değiştirmek için yana kaydır",
    "Continue to review" to "İncelemeye geç", "unanswered" to "cevapsız",
    "Clock" to "Saat", "Calendar" to "Takvim", "24-hour clock" to "24 saat biçimi", "Studying" to "Çalışıyor", "hours" to "saat",
    "Today" to "Bugün", "Start studying" to "Çalışmaya başla", "Stop" to "Durdur", "Study time" to "Çalışma süresi",
    "No exams on this day" to "Bu gün sınav yok", "h" to "sa", "min" to "dk",
    "Pause" to "Duraklat", "Resume" to "Devam et", "Paused" to "Duraklatıldı", "Hold to stop" to "Durdurmak için basılı tut",
    "To-do" to "Yapılacaklar", "Notes" to "Notlar", "Add note" to "Not ekle", "No notes yet" to "Henüz not yok",
    "Tap + to write a note" to "Not yazmak için + simgesine dokun", "New note" to "Yeni not", "Edit note" to "Notu düzenle",
    "Title" to "Başlık", "Note" to "Not", "Save note" to "Notu kaydet", "Untitled note" to "Başlıksız not",
    "What are you studying?" to "Ne çalışacaksın?", "Choose a lesson" to "Ders seç", "Exam" to "Deneme sınavı", "Paragraph" to "Paragraf",
    "Other" to "Diğer", "Back" to "Geri", "By lesson" to "Derslere göre", "Which exam?" to "Hangi sınav?",
    "Delete note" to "Notu sil", "Delete note?" to "Not silinsin mi?", "This note will be deleted permanently." to "Bu not kalıcı olarak silinecek.",
    "Questions" to "Sorular", "Solved questions" to "Çözülen sorular", "No questions solved on this day" to "Bu gün çözülen soru yok",
    "Questions solved" to "Çözülen soru", "Save" to "Kaydet",
    "Tap a lesson to log solved questions" to "Çözülen soruları girmek için bir derse dokun",
    "Add photo" to "Fotoğraf ekle", "Replace photo" to "Fotoğrafı değiştir", "Remove photo" to "Fotoğrafı kaldır",
    "Take photo" to "Fotoğraf çek", "Choose from gallery" to "Galeriden seç", "Skip for now" to "Şimdilik atla",
    "Preparing photo…" to "Fotoğraf hazırlanıyor…",
    "Couldn't load that photo. Try another." to "Fotoğraf yüklenemedi. Başka bir fotoğraf dene.",
    "Question photo" to "Soru fotoğrafı", "Close" to "Kapat", "Remove from logged" to "Kayıtlılardan çıkar",
    "Knowledge gap" to "Bilgi eksiği", "Careless error" to "Dikkat hatası",
    "Time pressure" to "Süre yetersizliği", "Misread question" to "Soruyu yanlış okuma",
    "Which topic?" to "Hangi konu?", "more" to "konu daha",
    "Tag mistake" to "Hatayı etiketle", "Reason" to "Neden", "Topic" to "Konu",
    "Mistake breakdown" to "Hata dağılımı", "Weakest topics" to "En zayıf konular",
    "YKS countdown" to "YKS geri sayım", "days left" to "gün kaldı",
    "Streak" to "Seri", "days" to "gün",
    "Today's study" to "Bugünkü çalışma", "Today's questions" to "Bugünkü soru",
    "Goals & countdown" to "Hedefler ve geri sayım",
    "Daily question goal" to "Günlük soru hedefi", "Daily study goal" to "Günlük çalışma hedefi",
    "YKS date" to "YKS tarihi",
    "Backup & restore" to "Yedekleme ve geri yükleme",
    "Export backup" to "Dışa aktar", "Import backup" to "İçe aktar",
    "Backup saved." to "Yedek kaydedildi.", "Backup restored." to "Yedek geri yüklendi.",
    "Replace all data?" to "Tüm veriler değiştirilsin mi?", "Backup from" to "Yedek tarihi:",
    "Everything in the app now will be replaced. This can't be undone." to "Uygulamadaki her şey bu yedekle değiştirilecek. Bu işlem geri alınamaz.",
    "Replace" to "Değiştir", "Switch" to "Değiştir",
    "Switch exam type?" to "Sınav türü değiştirilsin mi?",
    "The answers you entered for this exam will be erased." to "Bu sınav için girdiğin cevaplar silinecek.",
    "Couldn't save backup." to "Yedek kaydedilemedi.", "Couldn't read backup file." to "Yedek dosyası okunamadı.",
    "Downloading update..." to "Güncelleme indiriliyor...",
    "Install downloaded update" to "İndirilen güncellemeyi yükle",
    "Update failed" to "Güncelleme başarısız",
    "Colors & Liquid Glass" to "Renkler ve Liquid Glass",
    "Liquid Glass" to "Liquid Glass", "Live preview" to "Canlı önizleme",
    "Accent" to "Vurgu", "Presets" to "Hazır temalar",
    "Accent color" to "Vurgu rengi", "Ambient glow color" to "Arka plan ışıltısı",
    "Background tint" to "Arka plan tonu", "Glass opacity" to "Cam yoğunluğu",
    "Transparent" to "Şeffaf", "Regular" to "Normal", "Frosted" to "Buzlu",
    "Reset colors" to "Renkleri sıfırla", "General" to "Genel",
    "Ocean" to "Okyanus", "Indigo" to "Çivit", "Iris" to "İris",
    "Rose" to "Gül", "Coral" to "Mercan", "Mint" to "Nane",
    "Teal" to "Turkuaz", "Slate" to "Kaya"
)
private val TR_DICT = TR_PAIRS.toMap()
