# Araba Kiralama Otomasyonu

Java Swing ile yazılmış, beyaz-mavi temalı araç kiralama programı.

## Özellikler
- Araç ve müşteri ekleme, silme
- Plaka, telefon, ad ve ehliyet numarası doğrulaması
- Kiralama ve teslim alma, gecikme ücreti hesabı
- Aynı aracın iki kişiye kiralanmasını engelleme
- Kiralama geçmişi
- Araç durumu: km, bakım, muayene, sigorta, lastik ve boya/değişen şeması

## Çalıştırma
Java 17 veya üzeri gerekir.

```bash
javac -encoding UTF-8 ArabaKiralama.java
java ArabaKiralama
```

Giriş bilgileri: `admin` / `1234`

## Görev Dağılımı

| Ekip Üyesi | Sorumlu Olduğu Bölüm |
|---|---|
| Emirhan Akalın | Temel yapı, veri modelleri, dosyaya kayıt, giriş ekranı |
| Yavuz Yiğit Hamamcı | Arayüz tasarımı, araç ve müşteri sayfaları, doğrulama |
| Oğulcan Aydın | Kiralama, teslim alma, kiralama geçmişi |
| Yusuf Emir Çimen | Araç durumu sayfası ve araç şeması |

## Not
Geliştirme sırasında yapay zekâ desteğinden yararlanılmıştır.
