# AW1K Panel (Android) — proje notları

Arcadyan AW1000 modem için Kotlin/Jetpack Compose uygulaması. Sahibi: Şaban Vurgun (Türkçe konuşur).
Repo: sabanvurgun03-ui/aw1kpanel — her push'ta GitHub Actions sürüm (tag = sürüm) yayınlar.

## Çalışma kuralları
- Cevaplar kısa; yapılanlar 2-3 satır. Dosya yolunu tam yaz.
- Sürümü kendin artır (`app/build.gradle.kts` + `ui/AboutTab.kt` + `RELEASE-NOTES-X.md`).
- Teslimde yalnızca değişiklik SONRASI zip (`/tmp/claude-0/out/AW1KPanel.zip`, .git hariç) gönder.
- Her şey responsive olsun. Tahmin etme, araştır ve kaynak göster; karar veremezsen sor.
- Her değişiklikten sonra kullanıcının bilgisayarındaki `C:\Users\Şaban\Desktop\AW1K-PANEL-YAPILANLAR.md` belgesini de güncelle (sürüm, zaman çizelgesi, sorun/çözüm, doğrulama, git kaydı). Buluttaki kopya `/mnt/user-data/outputs/` içinde; bilgisayar bağlı değilse dosyayı gönder ve bağlanınca yaz. Depoya ekleme.
- İş bitince `/compact` hatırlat.

## Derleme
`ANDROID_HOME=/home/claude/android-sdk /opt/gradle/bin/gradle assembleDebug --max-workers=1 -q`
Commit/zip öncesi `app/build`, `build`, `.gradle` sil.

## Tasarım notları (0.65+)
- Ortak katman `ui/Design.kt`: `Button`/`FilledTonalButton`/`Switch` material3'ün yerine geçer, sayfalarda material3'ten import etme. Renkler `Theme.kt` (`ActionColor`, `HeaderBrush` = öne çıkan kart zemini, üstüne beyaz değil `onSurface` yazı).
- Gezinme `MainScreen.kt`: `TABS` (alt çubuk), `MORE_GROUPS` ("Daha fazla", sayfa 14), `trail` (geri yolu).
- Simgeler çizgi vektör (`res/drawable/ic_*`); arayüzde emoji kullanma. Yazı tipi lisansları `licenses/`.
- Görsel denetim: projenin geçici kopyasında Robolectric + Roborazzi ile `MainScreen` sahte `UiState` ile çizdirilir (depoya eklenmez).

## Yapılanlar (yeniden eskiye)
- 0.81: Veri sayfasına "Son 1 yıl" kutusu (`ui/UsageTab.kt` `YearTile`): bugün dahil son 12 ay, indirme/yükleme, günlük ortalama; kayıt bir yıldan yeniyse başlangıç tarihi yazar. Modem tarafı değişmedi (`aw1k-usage` 400 gün tutar). Bulutta çizdirildi; telefonda doğrulanmadı.
- 0.80: SMS listesindeki sayı toplam mesaj değil okunmamış gelen (onaylı): `SmsThread.unread`, okunanlar `SettingsStore.smsRead(host)` (`SmsThreads.messageKey`, servisin `smsSeen` kaydından ayrı). Sohbet ekrandayken `vm.markSmsRead`; ilk okumada SIM'dekiler okunmuş sayılır. Bildirimden yanıt okundu yapmaz. Sahte modemle denendi; telefonda doğrulanmadı.
- 0.79: SMS sohbetinde gönderilen balonun altında "Gönderildi" (onaylı tasarım): yalnız `SentSms.confirmed` (şebeke kabulü, +CMGS; teslim değil). 0.78 ve öncesinin kayıtlarında yazmaz, çünkü 0.75 gitmeyeni de kaydediyordu. Bulutta çizdirildi; telefonda doğrulanmadı.
- 0.78: SMS sohbet başlığında üç nokta yerine Engelle ve Sil düğmeleri (`SmsThreadScreen.kt` `HeadButton`, onaylı tasarım); 360dp'den dar ekranda avatar gizlenir. Bulutta çizdirildi; telefonda doğrulanmadı.
- 0.77: KediRay güncellemesinde yanlış hata: uhttpd bir ubus isteğini en çok `script_timeout` (varsayılan 60 sn) bekletir, sonra -32003 "ubus request timed out" döner; komut arkada sürer (rpcd'nin kendi sınırı dolarsa komut öldürülür, kod 7). `startUpdate` bu durumlarda null döner, `watchKediUpdate(before, late)` yeni günlük çıkana kadar en çok ~90 sn bekler; önceki sürüm ve günlük (`updateBefore`) saklanır ki eski "DONE 0" başarı sanılmasın. "Zaten güncel" yanıtı hata değil. Sahte modemle 8 durum denendi; telefonda doğrulanmadı.
- 0.76: SMS gönderme `qmodem.send_sms` yerine `aw1k.sms_send` (KediRay 1.33.1+, `aw1k-smssend`). 0.75'te "gönderildi" görünüp gitmiyordu (kullanıcı, 2026-12-30): QModem `rpcd/qmodem` girdiyi iki kez okuduğu için numara ve metin boş gidiyor, yine de status 1 dönebiliyor. `qmodem.send_sms`'e geri dönme. Eski KediRay'de uygulama "1.33.1'e güncelle" der. Sahte modemle denendi; telefonda doğrulanmadı.
- 0.75: SMS sohbet görünümü (onaylı tasarım): `data/SmsThreads.kt` (gruplama, `SentSmsStore`: gönderilenler telefonda, modem saklamaz; `SmsParts`: parçalar `reference/part/total` ile birleşir), `ui/SmsThreadScreen.kt`, `UiState.smsThread`. Bildirim gönderen başına tek (`MessagingStyle`, `smsId(sender)`); bildirilenler `SettingsStore.smsSeen(host)` ile izlenir (eski `smsLastTs` yalnız geçişte), eksik parça en çok 3 dk beklenir. SMS `timestamp` = yerel saat UTC gibi (`sms-tool_q` `timegm`): göstermek için `SmsTime`, `systemDefault` ile çevirme. `SMS_HEADER_ITEMS` kalktı. Modemde `sms_tool_q -d /dev/ttyUSB3 send 905…` ile SMS gitti (kullanıcı doğruladı, 2026-12-30); uygulamadan gönderme ve sohbet telefonda doğrulanmadı.
- 0.74: Bildirimden SMS yanıtı (`VpnWatchService` `replyAction`/`reply`, RemoteInput + `FLAG_MUTABLE`, yalnız gönderen numaraysa; mesaj başka modeme geldiyse göndermez). Gönderme düzeltildi (`data/SmsText.kt`): QModem'in `sms_tool_q` kodlayıcısı derlenip denendi, `+` ve `0` ile başlayan numarayı bozuyor, Türkçe harfi `?` yapıyor, 160 karakteri aşınca kodlayamıyor → numara `90…`, metin sade harf, sınır 160. `send_sms` hatada da ubus kodu 0 döner, sonuç `result.status` ("0" = gitmedi) okunur. Sahte modem sunucusuyla denendi; gerçek modemden SMS gönderme hiç doğrulanmadı.
- 0.73: SMS bildirimine dokununca o mesaj açılır: `MainActivity.smsIntent` (saat+gönderen, istek kodu mesaja özel) → `vm.openSms` → `UiState.smsOpen` → SMS sayfası mesaja kayar ve renkli gösterir. SmsTab'da mesajlardan önceki kart sayısı değişirse `SMS_HEADER_ITEMS` güncellenmeli. Robolectric ile denendi; telefonda doğrulanmadı.
- 0.72: Band kilidi ana anahtarı kaldırıldı (herkese açık depoda düz yazıydı; kullanıcı isteği). Koda gömülü anahtar/şifre ekleme. Unutulursa "Şifremi unuttum" (`bandpw_write`, SSH ile okunur).
- 0.71: Cihaz payı kartı 0.69'daki halkaya döndü (`ui/DeviceDonut.kt`; `DeviceShare.kt` kalktı), yalnız renk ve yazılar değişti. Kullanıcı 0.70'teki çubuk+liste ile üç seçeneği (büyük halka+kutular, sıralama çubukları, küçük halka+liste) beğenmedi: renkler, kalabalık, çok yer; bu kartı yeniden tasarlama.
- 0.70: Veri sayfası (`ui/UsageTab.kt`): `DayChart` bir gün ikincinin 2,5 katını aşarsa o çubuğu kesik çizer (`chartTop`); seçili gün varsayılan bugün. Cihaz payı kartında ayrılan cihazlar `DeviceShares.left` ← `kediray stats` `others.list` (KediRay 1.22.3), aynı MAC'in eski IP'si cihaza eklenir. Onaylı tasarım; telefonda doğrulanmadı.
- 0.69: Sunucu düzenleyici (`ui/ProfileEditor.kt`): alanlar/koşullar LuCI `status.js` FIELDS ile aynı, orada değişirse burada da güncelle; seçim değişince gizlenen alan boş kaydedilir. Ortak parçalar `Design.kt`: `EditorFrame` (tam ekran düzenleyici, Wi-Fi ayarları da kullanır), `KMenu`/`KMenuItem` (üç nokta), `Choices`. Modemde doğrulanmadı.
- 0.68: Wi-Fi ayarlarında anahtarın adı yine "İstemci yalıtımı" (kullanıcı isteği), altında kısa açıklama.
- 0.67: Wi-Fi ayarları tam ekran (`ui/WifiEditor.kt`): seçenekler `PanelRepository.wifiOptions` ile (ubus `iwinfo freqlist/txpowerlist`, `luci-rpc getWirelessDevices` → `iwinfo.htmodes`; `device` = radyo adı), boş liste gelirse yazı kutusu. Boş verici gücü/ülke `uci delete` ile silinir. Bulutta çizdirildi; modemde doğrulanmadı.
- 0.66: Ana sayfadaki sinyal halkası yerine çentikli kadran (`ui/HomeCards.kt` `SignalDial`, `signalLevel`): renk ve durum yazısı yüzdeye göre (80/60/40/20 eşikleri), yazı boyutu dp'ye bağlı (büyük yazı ayarında taşmaz). Yüzde hesabı değişmedi. Telefonda doğrulanmadı.
- 0.65: Yeni görünüm (onaylı tasarım): alt gezinme çubuğu, Daha fazla sayfası, tüm sayfalarda ortak stil. Bulutta koyu/açık/turuncu tema, 320dp + 1.3 yazı ölçeği ve tablette çizdirilip bakıldı; telefonda doğrulanmadı.
- 0.64: Hız testi geçmişinde satıra dokununca detay penceresi; satırlarda "Mbps" birimi.
- 0.63: GitHub güncellemesinde SocketTimeout hatası: `UbusClient.call(longWait=true)` + `fileExecLong` (`kediray update install`, 180 sn).
- 0.62: Hız testinde Durdur düğmesi (`stopSpeedTest`, rpcd `speedtest_stop`, KediRay 1.20.3).
- 0.61: Ağ sayfasına Hız testi kısayol kartı.
- 0.60: Hız testi sayfası (`ui/SpeedTab.kt`, `data/SpeedTest.kt`): modemden ölçer (rpcd `speedtest_start/status`, KediRay 1.20.2), geçmiş telefonda (`SpeedStore`).
- 0.59: VPN sekmesinde Başlat/Durdur düğmeleri sunucuların üstüne; işlem sürerken düğmede dönen gösterge (`kediBusy`).
- 0.58: VPN kartındaki çift hız kutuları kaldırıldı; RAM/Depolama/Geçici bellek kutularında % doluluk; süreler "g sa dk sn" (dar yerde 2 birim); Veri sekmesi 12 ay, 3 aydan sonrası açılır liste.
- 0.5x: Ağ sayfasında "Yeniden bağlanıyor…/Modem yeniden başlatılıyor…" ilerleme yazısı; güncelleme kontrolü GitHub 403'ünde API'siz yedek yol.
- Ayrıntı: `RELEASE-NOTES-*.md`.
