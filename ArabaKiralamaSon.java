// Kütüphaneler: Swing ve AWT arayüz için, io ve nio dosyaya kayıt için, time tarih için, regex doğrulama için
import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Programın ana sınıfı, bütün kodlar bunun içinde
public class ArabaKiralama {

    // ---------- TEMA ----------
    // Beyaz-mavi temada kullanılan renkler ve yazı tipleri
    static final Color MAVI = new Color(37, 99, 235);
    static final Color KOYU_MAVI = new Color(23, 37, 84);
    static final Color ACIK_MAVI = new Color(227, 242, 253);
    static final Color ZEMIN = new Color(244, 247, 252);
    static final Color GRI = new Color(100, 116, 139);
    static final Color CIZGI = new Color(226, 232, 240);
    static final Color BEYAZ = Color.WHITE;
    static final Font YAZI = new Font("SansSerif", Font.PLAIN, 14);
    static final Font KALIN = new Font("SansSerif", Font.BOLD, 14);
    static final Font BASLIK = new Font("SansSerif", Font.BOLD, 22);

    // ---------- MODELLER ----------
    // Araç bilgilerini tutar. Serializable sayesinde dosyaya kaydedilebilir
    static class Arac implements Serializable {
        private static final long serialVersionUID = 1L;
        String plaka, marka, model;
        double gunlukUcret;
        boolean kirada;
        // Araç durumu bilgileri (eski kayıtlarda boş gelebilir)
        int km;
        LocalDate bakim, muayene, sigorta, lastikDegisim;
        String lastik, boyali, degisen, tramer, notlar;
        HashMap<String, Integer> parcalar;   // parça adı -> 1: boyalı, 2: değişen, 3: lokal boyalı
        // Kurucu metot: yeni araç oluşturulurken temel bilgiler verilir
        Arac(String plaka, String marka, String model, double ucret) {
            this.plaka = plaka; this.marka = marka; this.model = model; this.gunlukUcret = ucret;
        }
        // Açılır listede aracın nasıl görüneceği
        public String toString() { return plaka + " - " + marka + " " + model; }
    }

    // Müşteri bilgilerini tutar
    static class Musteri implements Serializable {
        private static final long serialVersionUID = 1L;
        String adSoyad, telefon, ehliyetNo;
        Musteri(String ad, String tel, String ehliyet) { adSoyad = ad; telefon = tel; ehliyetNo = ehliyet; }
        public String toString() { return adSoyad + " (" + ehliyetNo + ")"; }
    }

    // Bir kiralama kaydı: hangi araç, hangi müşteri, ne zaman, kaç gün, ne kadar
    static class Kiralama implements Serializable {
        private static final long serialVersionUID = 1L;
        Arac arac; Musteri musteri;
        LocalDate alis, teslim;   // teslim == null ise araç hâlâ kirada
        int gun; double gunlukUcret, tutar;
        // Alış tarihi bugün olur, tutar = gün x günlük ücret
        Kiralama(Arac a, Musteri m, int gun) {
            arac = a; musteri = m; this.gun = gun; alis = LocalDate.now();
            gunlukUcret = a.gunlukUcret; tutar = gun * gunlukUcret;
        }
    }

    // ---------- VERİ ----------
    // Bütün listeler tek nesnede toplanır, dosyaya bu nesne yazılır
    static class Veri implements Serializable {
        private static final long serialVersionUID = 1L;
        List<Arac> araclar = new ArrayList<>();
        List<Musteri> musteriler = new ArrayList<>();
        List<Kiralama> kiralamalar = new ArrayList<>();
    }

    // Kayıt dosyası ve bellekteki veriler
    static final File DOSYA = new File("kiralama.dat");
    static Veri veri;

    // Program açılınca kayıtları okur. Dosya yoksa üç örnek araçla başlar
    static void yukle() {
        if (DOSYA.exists()) {
            try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(DOSYA))) {
                veri = (Veri) in.readObject();
                ornekBilgiler();
                // "Kirada" bilgisi açık kiralama kayıtlarına göre düzeltilir
                for (Arac a : veri.araclar) a.kirada = kiradaMi(a);
                return;
            } catch (Exception e) {
                JOptionPane.showMessageDialog(null, "kiralama.dat okunamadı: " + e.getMessage());
                System.exit(1);   // bozuk dosyanın üzerine yazmamak için
            }
        }
        veri = new Veri();
        veri.araclar.add(new Arac("34 ABC 123", "Fiat", "Egea", 1500));
        veri.araclar.add(new Arac("06 XYZ 456", "Renault", "Clio", 1600));
        veri.araclar.add(new Arac("35 KLM 789", "Toyota", "Corolla", 2200));
        ornekBilgiler();
    }

    // Üç örnek aracın bilgileri (uydurma). Sadece hiç bilgi girilmemiş araçlar doldurulur.
    // Örnek araçlara km, bakım, sigorta gibi bilgiler ekler
    static void ornekBilgiler() {
        ornek("34 ABC 123", 45000, "2026-12-12", "2027-08-10", "2027-04-22", "Kışlık", "2026-11-15",
                "12.500 TL", "Ön cam çizik");
        ornek("06 XYZ 456", 72500, "2027-03-15", "2026-12-01", "2026-12-18", "Dört Mevsim", "2026-04-10",
                "2 kayıt, 28.000 TL", "Stepne eksik");
        ornek("35 KLM 789", 18300, "2027-06-20", "2028-05-05", "2027-09-30", "Yazlık", "2026-05-02",
                "Yok", "Temiz");
    }

    // Tek bir örnek aracı doldurur, bilgi girilmiş araca dokunmaz
    static void ornek(String plaka, int km, String bakim, String muayene, String sigorta,
                      String lastik, String lastikDegisim, String tramer, String notlar) {
        for (Arac a : veri.araclar) {
            if (!a.plaka.equals(plaka) || a.km != 0 || a.bakim != null || a.muayene != null
                    || a.sigorta != null || a.tramer != null) continue;
            a.km = km; a.lastik = lastik; a.tramer = tramer; a.notlar = notlar;
            a.bakim = LocalDate.parse(bakim);
            a.muayene = LocalDate.parse(muayene);
            a.sigorta = LocalDate.parse(sigorta);
            a.lastikDegisim = LocalDate.parse(lastikDegisim);
        }
    }

    // Önce geçici dosyaya yazılır; yazma yarıda kalırsa eski kayıtlar (geçmiş) bozulmaz
    // Verileri dosyaya yazar
    static void kaydet() {
        // "tmp" uzantılı geçici dosya
        File gecici = new File(DOSYA.getPath() + ".tmp");
        try {
            try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(gecici))) {
                out.writeObject(veri);
            }
            // Yazma başarılıysa geçici dosya asıl dosyanın yerine geçer
            Files.move(gecici.toPath(), DOSYA.toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(null, "Kayıt hatası: " + e.getMessage());
        }
    }

    // ---------- DOĞRULAMA VE KURALLAR ----------
    // Boşlukları siler, büyük harfe çevirir: "34 abc 123" ile "34ABC123" aynı sayılır
    // Karşılaştırma için metni tek biçime getirir
    static String sade(String m) {
        return m.replaceAll("\\s+", "").toUpperCase(Locale.ROOT).replace('İ', 'I');
    }

    // Geçerliyse "34 ABC 123" biçiminde döner, değilse null
    // Plaka kontrolü: il kodu (01-81), 1-3 harf, 2-5 rakam
    static String plakaDuzelt(String giris) {
        Matcher m = Pattern.compile("(0[1-9]|[1-7][0-9]|8[01])([A-Z]{1,3})([0-9]{2,5})").matcher(sade(giris));
        return m.matches() ? m.group(1) + " " + m.group(2) + " " + m.group(3) : null;
    }

    // Cep telefonu: 05XX XXX XX XX (+90 ile de yazılabilir). Geçersizse null
    // Telefon kontrolü ve biçimlendirme
    static String telefonDuzelt(String giris) {
        // Boşluk, parantez ve tireler temizlenir
        String t = giris.replaceAll("[\\s()-]", "");
        if (!t.matches("(\\+90|90|0)?5[0-9]{9}")) return null;
        // Son 10 hane alınıp başına 0 eklenir
        t = "0" + t.substring(t.length() - 10);
        return t.substring(0, 4) + " " + t.substring(4, 7) + " " + t.substring(7, 9) + " " + t.substring(9);
    }

    // Teslim edilmemiş bir kaydı olan araç kiradadır
    // Çakışan kiralamayı önlemek için aracın açık kaydı var mı diye bakar
    static boolean kiradaMi(Arac a) {
        for (Kiralama k : veri.kiralamalar)
            if (k.teslim == null && sade(k.arac.plaka).equals(sade(a.plaka))) return true;
        return false;
    }

    // ---------- ARAYÜZ YARDIMCILARI ----------
    // Köşeleri yuvarlatılmış panel
    // Köşeleri yuvarlak beyaz panel
    static class Kart extends JPanel {
        Kart(LayoutManager l) {
            super(l); setOpaque(false); setBackground(BEYAZ);
            setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        }
        // Panelin arka planını kendimiz çiziyoruz
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(getBackground());
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 18, 18);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // Yuvarlak, üzerine gelince koyulaşan buton
    // Projedeki mavi, yuvarlak köşeli buton
    static class Buton extends JButton {
        Buton(String yazi) {
            super(yazi);
            setForeground(BEYAZ); setBackground(MAVI); setFont(KALIN);
            setContentAreaFilled(false); setBorderPainted(false); setFocusPainted(false);
            setRolloverEnabled(true);
            setBorder(BorderFactory.createEmptyBorder(10, 20, 10, 20));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }
        // Fare üzerine gelince buton koyulaşır
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(getModel().isRollover() ? getBackground().darker() : getBackground());
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // Buton oluşturup tıklanınca çalışacak işi bağlar
    static JButton buton(String yazi, Runnable is) {
        JButton b = new Buton(yazi);
        b.addActionListener(e -> is.run());
        return b;
    }

    // Giriş kutularına ortak görünüm verir
    static <T extends JComponent> T alan(T c) {
        c.setFont(YAZI);
        c.setBackground(BEYAZ);
        c.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(CIZGI), BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        c.setPreferredSize(new Dimension(120, 36));
        return c;
    }

    // Kalın, lacivert başlık yazısı
    static JLabel etiket(String yazi) {
        JLabel l = new JLabel(yazi);
        l.setFont(KALIN); l.setForeground(KOYU_MAVI);
        return l;
    }

    // Tablo verisini tutar, hücreler elle değiştirilemez
    static DefaultTableModel model(String... kolonlar) {
        return new DefaultTableModel(kolonlar, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
    }

    // Ortak tablo görünümü
    static JTable tablo(DefaultTableModel m) {
        JTable t = new JTable(m);
        t.setFont(YAZI); t.setRowHeight(38);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.setShowVerticalLines(false);
        t.setGridColor(CIZGI);
        t.setFillsViewportHeight(true);
        // Hücre çizimi: duruma göre yazı rengi değişir (kirada, müsait, gecikmiş)
        t.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            public Component getTableCellRendererComponent(JTable tb, Object v, boolean secili,
                                                           boolean odak, int r, int c) {
                super.getTableCellRendererComponent(tb, v, secili, false, r, c);
                setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
                setBackground(secili ? ACIK_MAVI : BEYAZ);
                String y = String.valueOf(v);
                setForeground(y.equals("Kirada") ? new Color(217, 119, 6) : y.equals("Müsait") ? new Color(22, 163, 74)
                        : y.equals("Gecikmiş") ? new Color(220, 38, 38) : KOYU_MAVI);
                return this;
            }
        });
        // Tablo başlık satırının görünümü
        DefaultTableCellRenderer baslik = new DefaultTableCellRenderer();
        baslik.setBackground(BEYAZ); baslik.setForeground(GRI);
        baslik.setFont(KALIN);
        t.getTableHeader().setDefaultRenderer((tb, v, s, f, r, c) -> {
            baslik.getTableCellRendererComponent(tb, v, false, false, r, c);
            baslik.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 0, 2, 0, CIZGI),
                    BorderFactory.createEmptyBorder(0, 12, 0, 12)));
            return baslik;
        });
        t.getTableHeader().setPreferredSize(new Dimension(0, 38));
        return t;
    }

    // Sayfa düzeni: üstte form, ortada tablo, altta butonlar
    static JPanel sayfa(JComponent ust, JTable t, JButton... altButonlar) {
        JPanel p = new JPanel(new BorderLayout(0, 14));
        p.setOpaque(false);
        p.add(ust, BorderLayout.NORTH);
        Kart orta = new Kart(new BorderLayout(0, 10));
        JScrollPane s = new JScrollPane(t);
        s.setBorder(BorderFactory.createEmptyBorder());
        s.getViewport().setBackground(BEYAZ);
        orta.add(s, BorderLayout.CENTER);
        JPanel alt = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        alt.setOpaque(false);
        for (JButton b : altButonlar) alt.add(b);
        orta.add(alt, BorderLayout.SOUTH);
        p.add(orta, BorderLayout.CENTER);
        return p;
    }

    // Etiket ve giriş kutularını yan yana dizer
    static JPanel form(JButton b, Object... ciftler) {
        JPanel p = new Kart(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(3, 6, 3, 6);
        g.fill = GridBagConstraints.HORIZONTAL;
        g.weightx = 1;
        // Liste "etiket, kutu, etiket, kutu" şeklinde ikişer ikişer okunur
        for (int i = 0; i < ciftler.length; i += 2) {
            g.gridx = i / 2;
            g.gridy = 0; p.add(etiket((String) ciftler[i]), g);
            alan((JComponent) ciftler[i + 1]);
            g.gridy = 1; p.add((Component) ciftler[i + 1], g);
        }
        g.gridx = ciftler.length / 2; g.gridy = 1; g.weightx = 0;
        p.add(b, g);
        return p;
    }

    // Uyarı penceresi açar
    static void uyar(String mesaj) {
        JOptionPane.showMessageDialog(pencere, mesaj, "Uyarı", JOptionPane.WARNING_MESSAGE);
    }

    // ---------- ANA EKRAN ----------
    // Ana pencere, tablolar ve açılır listeler
    static JFrame pencere;
    static DefaultTableModel aracModel = model("Plaka", "Marka", "Model", "Günlük (TL)", "Durum");
    static DefaultTableModel musteriModel = model("Ad Soyad", "Telefon", "Ehliyet No");
    static DefaultTableModel kiraModel = model("Araç", "Müşteri", "Alış", "Beklenen Teslim", "Gün", "Tutar (TL)", "Durum");
    static DefaultTableModel gecmisModel = model("Araç", "Müşteri", "Ehliyet No", "Alış", "Teslim", "Gün", "Tutar (TL)");
    // Kiralama tablosundaki satırların karşılığı (sadece devam edenler)
    // Devam eden kiralamalar, tablodaki satır sırasıyla aynı
    static List<Kiralama> aktifler = new ArrayList<>();
    static JComboBox<Arac> aracSec = new JComboBox<>();
    static JComboBox<Musteri> musteriSec = new JComboBox<>();

    // Üstteki özet kartlarındaki sayılar
    static JLabel toplamSayi = new JLabel(), musaitSayi = new JLabel(),
            kiradaSayi = new JLabel(), ciroSayi = new JLabel();

    // Tek bir özet kartı oluşturur
    static JPanel ozetKarti(String baslik, JLabel deger) {
        Kart k = new Kart(new GridLayout(2, 1, 0, 4));
        JLabel b = new JLabel(baslik);
        b.setFont(YAZI); b.setForeground(GRI);
        deger.setFont(BASLIK); deger.setForeground(MAVI);
        k.add(b); k.add(deger);
        return k;
    }

    // ---------- ARAÇ DURUMU ----------
    // Araç şemasındaki parça renkleri
    static final Color TURUNCU = new Color(249, 115, 22);
    static final Color BOYA_MAVI = new Color(59, 130, 246);
    static final Color KIRMIZI = new Color(239, 68, 68);
    static final Color ORIJINAL = Color.WHITE;
    // Sıra kayıt numarasına göre: 0 orijinal, 1 boyalı, 2 değişen, 3 lokal boyalı
    static final String[] PARCA_AD = {"Orijinal", "Boyalı", "Değişen", "Lokal Boyalı"};
    static final Color[] PARCA_RENK = {ORIJINAL, BOYA_MAVI, KIRMIZI, TURUNCU};
    // Tıklama sırası: orijinal -> lokal boyalı -> boyalı -> değişen -> orijinal
    static final int[] SONRAKI = {3, 2, 0, 1};
    // Araç Durumu sayfasını yenileyen işlem, sayfa kurulunca atanır
    static Runnable durumYenile = () -> { };

    // Boş değer yerine "-" gösterir
    static String yaz(Object o) {
        return o == null || o.toString().isEmpty() ? "-" : o.toString();
    }

    // Tarihi gün.ay.yıl biçiminde yazar
    static String trTarih(LocalDate t) {
        return t == null ? "-" : t.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"));
    }

    // Tarih geçmişse veya 15 gün ve daha az kaldıysa uyarı üretir
    static String tarihUyarisi(String ad, LocalDate t) {
        if (t == null) return "";
        long kalan = ChronoUnit.DAYS.between(LocalDate.now(), t);
        if (kalan < 0) return ad + " GEÇTİ  ";
        return kalan <= 15 ? ad + " " + kalan + " gün  " : "";
    }

    // Bir aracın bütün uyarılarını birleştirir
    static String uyarilar(Arac a) {
        String u = tarihUyarisi("Bakım", a.bakim) + tarihUyarisi("Muayene", a.muayene)
                + tarihUyarisi("Sigorta", a.sigorta);
        return u.isEmpty() ? "-" : u.trim();
    }

    // Yazılan metni tarihe çevirir, 31.02 gibi olmayan tarihleri kabul etmez
    static LocalDate tarihOku(JTextField f) {
        String m = f.getText().trim();
        if (m.isEmpty()) return null;
        return LocalDate.parse(m, java.time.format.DateTimeFormatter.ofPattern("d.M.uuuu")
                .withResolverStyle(java.time.format.ResolverStyle.STRICT));
    }

    // İçinde mevcut değer yazılı giriş kutusu oluşturur
    static JTextField kutu(Object o) {
        if (o instanceof LocalDate t) o = t.format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy"));
        return alan(new JTextField(o == null ? "" : o.toString(), 22));
    }

    // Araç bilgilerini düzenleme penceresi
    static void durumDuzenle(Arac a) {
        JTextField km = kutu(a.km), bakim = kutu(a.bakim), muayene = kutu(a.muayene),
                sigorta = kutu(a.sigorta), lastikTarih = kutu(a.lastikDegisim), tramer = kutu(a.tramer), notlar = kutu(a.notlar);
        JComboBox<String> lastik = new JComboBox<>(new String[]{"", "Yazlık", "Kışlık", "Dört Mevsim"});
        lastik.setSelectedItem(a.lastik == null ? "" : a.lastik);

        JPanel p = new JPanel(new GridLayout(0, 2, 8, 6));
        // Penceredeki alanlar sırayla eklenir
        Object[] satirlar = {"Kilometre", km, "Bakım Günü (GG.AA.YYYY)", bakim,
                "Muayene Bitiş", muayene, "Sigorta Bitiş", sigorta,
                "Lastik Türü", lastik, "Lastik Değişim Tarihi", lastikTarih,
                "Tramer / Hasar Kaydı", tramer, "Notlar", notlar};
        for (int i = 0; i < satirlar.length; i += 2) {
            p.add(etiket((String) satirlar[i]));
            p.add((Component) satirlar[i + 1]);
        }
        // Hatalı girişte pencere, yazılanlar silinmeden tekrar açılır
        // Tamam'a basıldıkça kontrol edilir, hata varsa pencere tekrar açılır
        while (JOptionPane.showConfirmDialog(pencere, p, a.toString(), JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                int yeniKm = Integer.parseInt(km.getText().trim());
                if (yeniKm < 0) { uyar("Kilometre negatif olamaz."); continue; }
                LocalDate b = tarihOku(bakim), m = tarihOku(muayene), sg = tarihOku(sigorta),
                        l = tarihOku(lastikTarih);
                // Hepsi doğruysa araca yazılıp kaydedilir
                a.km = yeniKm; a.bakim = b; a.muayene = m; a.sigorta = sg; a.lastikDegisim = l;
                a.lastik = (String) lastik.getSelectedItem();
                a.tramer = tramer.getText().trim(); a.notlar = notlar.getText().trim();
                kaydet(); yenile();
                return;
            } catch (NumberFormatException e) {
                uyar("Kilometre sayı olmalı.");
            } catch (java.time.format.DateTimeParseException e) {
                uyar("Tarih GG.AA.YYYY şeklinde olmalı, örnek: 15.01.2027");
            }
        }
    }

    // Üstten araç şeması. Parçaya tıkladıkça durum değişir (bkz. SONRAKI)
    // Aracın üstten görünüşünü çizen panel
    static class AracSemasi extends JPanel {
        Arac arac;
        final LinkedHashMap<String, Shape> parcalar = new LinkedHashMap<>();
        private java.awt.geom.AffineTransform donusum = new java.awt.geom.AffineTransform();

        // Parçaların konumları ve fare tıklaması burada tanımlanır
        AracSemasi(Runnable degisti) {
            setOpaque(false);
            ekle("Ön Tampon", 70, 8, 160, 34, 30);
            ekle("Kaput", 97, 50, 106, 104, 22);
            ekle("Tavan", 97, 214, 106, 112, 16);
            ekle("Bagaj", 97, 386, 106, 84, 18);
            ekle("Arka Tampon", 70, 478, 160, 34, 30);
            // Sağ ve sol parçalar döngüyle eklenir
            String[] yan = {"Ön Çamurluk", "Ön Kapı", "Arka Kapı", "Arka Çamurluk"};
            int[][] y = {{54, 108}, {166, 98}, {268, 98}, {370, 98}};
            for (int i = 0; i < yan.length; i++) {
                ekle("Sol " + yan[i], 38, y[i][0], 52, y[i][1], 18);
                ekle("Sağ " + yan[i], 210, y[i][0], 52, y[i][1], 18);
            }
            setToolTipText("");
            // Parçaya tıklanınca durumu sıradakine geçer ve kaydedilir
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mousePressed(java.awt.event.MouseEvent e) {
                    String ad = bul(e.getPoint());
                    if (ad == null || arac == null) return;
                    if (arac.parcalar == null) arac.parcalar = new HashMap<>();
                    int yeni = SONRAKI[arac.parcalar.getOrDefault(ad, 0)];
                    if (yeni == 0) arac.parcalar.remove(ad);
                    else arac.parcalar.put(ad, yeni);
                    kaydet();
                    degisti.run();
                }
            });
        }

        // Şemaya yuvarlak köşeli bir parça ekler
        private void ekle(String ad, int x, int y, int w, int h, int yuvarlak) {
            parcalar.put(ad, new java.awt.geom.RoundRectangle2D.Double(x, y, w, h, yuvarlak, yuvarlak));
        }

        // Tıklanan noktanın hangi parçaya denk geldiğini bulur
        private String bul(Point nokta) {
            try {
                java.awt.geom.Point2D p = donusum.inverseTransform(nokta, null);
                for (var e : parcalar.entrySet())
                    if (e.getValue().contains(p)) return e.getKey();
            } catch (java.awt.geom.NoninvertibleTransformException e) {
                return null;
            }
            return null;
        }

        // Parçanın durumunu verir, kayıt yoksa 0 yani orijinal
        int durum(String ad) {
            return arac == null || arac.parcalar == null ? 0 : arac.parcalar.getOrDefault(ad, 0);
        }

        // Fare parçanın üzerindeyken adını ve durumunu gösterir
        @Override public String getToolTipText(java.awt.event.MouseEvent e) {
            String ad = bul(e.getPoint());
            setCursor(Cursor.getPredefinedCursor(ad == null ? Cursor.DEFAULT_CURSOR : Cursor.HAND_CURSOR));
            return ad == null ? null : ad + ": " + PARCA_AD[durum(ad)];
        }

        // Şemanın çizimi
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            // Pencere boyutuna göre şema büyür veya küçülür
            double olcek = Math.min(getWidth() / 300.0, getHeight() / 520.0);
            g2.translate((getWidth() - 300 * olcek) / 2, (getHeight() - 520 * olcek) / 2);
            g2.scale(olcek, olcek);
            java.awt.geom.AffineTransform t = new java.awt.geom.AffineTransform();
            t.translate((getWidth() - 300 * olcek) / 2, (getHeight() - 520 * olcek) / 2);
            t.scale(olcek, olcek);
            donusum = t;

            // Önce tekerlekler
            g2.setColor(new Color(51, 65, 85));              // tekerlekler
            for (int x : new int[]{16, 262})
                for (int y : new int[]{82, 388}) g2.fillRoundRect(x, y, 22, 62, 12, 12);

            // Sonra ön ve arka cam
            g2.setColor(new Color(148, 163, 184));           // camlar
            g2.fillPolygon(new int[]{97, 203, 193, 107}, new int[]{160, 160, 208, 208}, 4);
            g2.fillPolygon(new int[]{107, 193, 203, 97}, new int[]{332, 332, 380, 380}, 4);

            g2.setStroke(new BasicStroke(1.6f));
            // Her parça durumunun rengiyle boyanır
            parcalar.forEach((ad, sekil) -> {
                int d = durum(ad);
                g2.setColor(PARCA_RENK[d]);
                g2.fill(sekil);
                g2.setColor(new Color(100, 116, 139));
                g2.draw(sekil);
            });
            // ÖN ve ARKA yazıları
            g2.setFont(KALIN);
            g2.setColor(durum("Ön Tampon") != 0 ? BEYAZ : KOYU_MAVI);
            g2.drawString("ÖN", 140, 30);
            g2.setColor(durum("Arka Tampon") != 0 ? BEYAZ : KOYU_MAVI);
            g2.drawString("ARKA", 130, 500);
            g2.dispose();
        }
    }

    // Renk açıklaması: küçük renkli kare ve yazı
    static JLabel nokta(String yazi, Color renk) {
        JLabel l = new JLabel(yazi);
        l.setFont(YAZI); l.setForeground(KOYU_MAVI);
        l.setIcon(new Icon() {
            public int getIconWidth() { return 14; }
            public int getIconHeight() { return 14; }
            public void paintIcon(Component c, Graphics g, int x, int y) {
                g.setColor(renk); g.fillRect(x, y, 14, 14);
                g.setColor(GRI); g.drawRect(x, y, 13, 13);
            }
        });
        return l;
    }

    // Sağ panelde bir bilgi satırı (ad solda, değer sağda)
    static JPanel bilgiSatiri(String ad, String deger, Color renk) {
        JPanel p = new JPanel(new BorderLayout(8, 0));
        p.setOpaque(false);
        p.setAlignmentX(0f);
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, CIZGI),
                BorderFactory.createEmptyBorder(8, 0, 8, 0)));
        JLabel a = new JLabel(ad), d = new JLabel(deger, SwingConstants.RIGHT);
        a.setFont(YAZI); a.setForeground(GRI);
        d.setFont(KALIN); d.setForeground(renk);
        d.setToolTipText(deger);
        a.setPreferredSize(new Dimension(80, 20));
        p.add(a, BorderLayout.WEST);
        p.add(d, BorderLayout.CENTER);
        return p;
    }

    // Geçmiş tarih kırmızı, yaklaşan turuncu, diğerleri yeşil
    static Color tarihRengi(LocalDate t) {
        if (t == null) return KOYU_MAVI;
        long kalan = ChronoUnit.DAYS.between(LocalDate.now(), t);
        return kalan < 0 ? KIRMIZI : kalan <= 15 ? new Color(217, 119, 6) : new Color(22, 163, 74);
    }

    // Araç Durumu sayfası: solda liste, ortada şema, sağda bilgiler
    static JPanel durumSayfasi() {
        DefaultListModel<Arac> aracListesi = new DefaultListModel<>();
        JList<Arac> liste = new JList<>(aracListesi);
        liste.setFixedCellHeight(52);
        liste.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        // Listede plaka kalın, altında marka ve model
        liste.setCellRenderer((l, a, i, secili, odak) -> {
            JLabel e = new JLabel("<html><b>" + html(a.plaka) + "</b><br>" + html(a.marka + " " + a.model));
            e.setOpaque(true);
            e.setFont(YAZI);
            e.setBackground(secili ? ACIK_MAVI : BEYAZ);
            e.setForeground(KOYU_MAVI);
            e.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
            return e;
        });

        JPanel bilgiler = new JPanel();
        bilgiler.setOpaque(false);
        bilgiler.setLayout(new BoxLayout(bilgiler, BoxLayout.Y_AXIS));
        AracSemasi[] sema = new AracSemasi[1];

        // Seçili aracın şemasını ve bilgilerini ekrana basar
        Runnable goster = () -> {
            Arac a = liste.getSelectedValue();
            sema[0].arac = a;
            sema[0].repaint();
            bilgiler.removeAll();
            if (a != null) {
                List<String> lokal = new ArrayList<>(), boyali = new ArrayList<>(), degisen = new ArrayList<>();
                // Parçalar durumlarına göre ayrı listelere toplanır
                for (String ad : sema[0].parcalar.keySet()) {
                    if (sema[0].durum(ad) == 1) boyali.add(ad);
                    if (sema[0].durum(ad) == 2) degisen.add(ad);
                    if (sema[0].durum(ad) == 3) lokal.add(ad);
                }
                bilgiler.add(bilgiSatiri("Kilometre", String.valueOf(a.km), KOYU_MAVI));
                bilgiler.add(bilgiSatiri("Bakım", trTarih(a.bakim), tarihRengi(a.bakim)));
                bilgiler.add(bilgiSatiri("Muayene", trTarih(a.muayene), tarihRengi(a.muayene)));
                bilgiler.add(bilgiSatiri("Sigorta", trTarih(a.sigorta), tarihRengi(a.sigorta)));
                bilgiler.add(bilgiSatiri("Lastik", yaz(a.lastik), KOYU_MAVI));
                bilgiler.add(bilgiSatiri("Lastik değ.", trTarih(a.lastikDegisim), KOYU_MAVI));
                bilgiler.add(bilgiSatiri("Tramer", yaz(a.tramer), KOYU_MAVI));
                bilgiler.add(bilgiSatiri("Notlar", yaz(a.notlar), KOYU_MAVI));
                bilgiler.add(parcaMetni("Lokal Boyalı", lokal, new Color(194, 65, 12)));
                bilgiler.add(parcaMetni("Boyalı", boyali, new Color(29, 78, 216)));
                bilgiler.add(parcaMetni("Değişen", degisen, KIRMIZI));
            }
            bilgiler.revalidate();
            bilgiler.repaint();
        };
        sema[0] = new AracSemasi(goster);
        liste.addListSelectionListener(e -> goster.run());

        // Liste yeniden doldurulur, seçili sıra korunur
        durumYenile = () -> {
            int i = Math.max(0, liste.getSelectedIndex());
            aracListesi.clear();
            veri.araclar.forEach(aracListesi::addElement);
            if (!aracListesi.isEmpty()) liste.setSelectedIndex(Math.min(i, aracListesi.size() - 1));
            goster.run();
        };

        // Sol bölüm: araç listesi
        Kart sol = new Kart(new BorderLayout(0, 8));
        sol.setPreferredSize(new Dimension(190, 0));
        sol.add(etiket("Araçlar"), BorderLayout.NORTH);
        JScrollPane kaydir = new JScrollPane(liste);
        kaydir.setBorder(BorderFactory.createEmptyBorder());
        sol.add(kaydir, BorderLayout.CENTER);

        // Orta bölüm: renk açıklamaları ve şema
        Kart orta = new Kart(new BorderLayout(0, 8));
        JPanel renkler = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        renkler.setOpaque(false);
        for (int d : new int[]{0, 3, 1, 2}) renkler.add(nokta(PARCA_AD[d], PARCA_RENK[d]));
        JLabel ipucu = new JLabel("Durumunu değiştirmek için parçaya tıkla", SwingConstants.CENTER);
        ipucu.setFont(YAZI); ipucu.setForeground(GRI);
        orta.add(renkler, BorderLayout.NORTH);
        orta.add(sema[0], BorderLayout.CENTER);
        orta.add(ipucu, BorderLayout.SOUTH);

        // Sağ bölüm: bilgiler ve düzenle butonu
        Kart sag = new Kart(new BorderLayout(0, 8));
        sag.setPreferredSize(new Dimension(300, 0));
        sag.add(etiket("Araç Bilgileri"), BorderLayout.NORTH);
        JPanel tut = new JPanel(new BorderLayout());
        tut.setOpaque(false);
        tut.add(bilgiler, BorderLayout.NORTH);
        JScrollPane s = new JScrollPane(tut);
        s.setBorder(BorderFactory.createEmptyBorder());
        s.setOpaque(false); s.getViewport().setOpaque(false);
        s.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sag.add(s, BorderLayout.CENTER);
        sag.add(buton("Bilgileri Düzenle", () -> {
            if (liste.getSelectedValue() == null) { uyar("Önce bir araç seç."); return; }
            durumDuzenle(liste.getSelectedValue());
        }), BorderLayout.SOUTH);

        JPanel p = new JPanel(new BorderLayout(14, 0));
        p.setOpaque(false);
        p.add(sol, BorderLayout.WEST);
        p.add(orta, BorderLayout.CENTER);
        p.add(sag, BorderLayout.EAST);
        return p;
    }

    // Yazıdaki özel karakterlerin görünümü bozmasını önler
    static String html(String m) {
        return m.replace("&", "&amp;").replace("<", "&lt;");
    }

    // Boyalı veya değişen parçaların listesini yazar
    static JLabel parcaMetni(String baslik, List<String> parcalar, Color renk) {
        JLabel l = new JLabel("<html><body style='width:180px'><b>" + baslik + " (" + parcalar.size()
                + ")</b><br>" + (parcalar.isEmpty() ? "-" : String.join(", ", parcalar)) + "</body></html>");
        l.setFont(YAZI); l.setForeground(renk);
        l.setAlignmentX(0f);
        l.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));
        return l;
    }

    // Her işlemden sonra ekrandaki sayıları ve tabloları günceller
    static void yenile() {
        durumYenile.run();
        long kirada = veri.araclar.stream().filter(a -> a.kirada).count();
        toplamSayi.setText(String.valueOf(veri.araclar.size()));
        musaitSayi.setText(String.valueOf(veri.araclar.size() - kirada));
        kiradaSayi.setText(String.valueOf(kirada));
        ciroSayi.setText(String.format("%.0f TL", veri.kiralamalar.stream().mapToDouble(k -> k.tutar).sum()));
        // Araç tablosu, açılır listeye sadece müsait araçlar eklenir
        aracModel.setRowCount(0);
        aracSec.removeAllItems();
        for (Arac a : veri.araclar) {
            aracModel.addRow(new Object[]{a.plaka, a.marka, a.model,
                    String.format("%.2f", a.gunlukUcret), a.kirada ? "Kirada" : "Müsait"});
            if (!a.kirada) aracSec.addItem(a);
        }
        // Müşteri tablosu
        musteriModel.setRowCount(0);
        musteriSec.removeAllItems();
        for (Musteri m : veri.musteriler) {
            musteriModel.addRow(new Object[]{m.adSoyad, m.telefon, m.ehliyetNo});
            musteriSec.addItem(m);
        }
        // Teslim tarihi boş olanlar devam eden listesine, dolu olanlar geçmişe gider
        kiraModel.setRowCount(0);
        gecmisModel.setRowCount(0);
        aktifler.clear();
        for (Kiralama k : veri.kiralamalar) {
            if (k.teslim == null) {
                aktifler.add(k);
                LocalDate beklenen = k.alis.plusDays(k.gun);
                kiraModel.addRow(new Object[]{k.arac, k.musteri.adSoyad, trTarih(k.alis), trTarih(beklenen), k.gun,
                        String.format("%.2f", k.tutar), LocalDate.now().isAfter(beklenen) ? "Gecikmiş" : "Kirada"});
            } else {
                // En son teslim alınan en üstte
                gecmisModel.insertRow(0, new Object[]{k.arac, k.musteri.adSoyad, k.musteri.ehliyetNo,
                        trTarih(k.alis), trTarih(k.teslim), k.gun, String.format("%.2f", k.tutar)});
            }
        }
    }

    // Araçlar sayfası: ekleme ve silme
    static JPanel aracSayfasi() {
        JTextField plaka = new JTextField(), marka = new JTextField(),
                mdl = new JTextField(), ucret = new JTextField();
        JTable t = tablo(aracModel);
        // Önce boş alan, plaka, tekrar ve ücret kontrolü yapılır
        JButton ekle = buton("Araç Ekle", () -> {
            if (plaka.getText().isBlank() || marka.getText().isBlank() || mdl.getText().isBlank()
                    || ucret.getText().isBlank()) {
                uyar("Tüm alanları doldur."); return;
            }
            String p = plakaDuzelt(plaka.getText());
            if (p == null) { uyar("Plaka geçersiz. Örnek: 34 ABC 123"); return; }
            for (Arac a : veri.araclar)
                if (sade(a.plaka).equals(sade(p))) { uyar("Bu plaka zaten kayıtlı."); return; }
            double u;
            try { u = Double.parseDouble(ucret.getText().trim().replace(',', '.')); }
            catch (NumberFormatException e) { uyar("Ücret sayı olmalı."); return; }
            if (!(u > 0) || Double.isInfinite(u)) { uyar("Ücret 0'dan büyük olmalı."); return; }
            veri.araclar.add(new Arac(p, marka.getText().trim(), mdl.getText().trim(), u));
            kaydet(); yenile();
            for (JTextField f : new JTextField[]{plaka, marka, mdl, ucret}) f.setText("");
        });
        // Kiradaki araç silinemez, silmeden önce onay istenir
        JButton sil = buton("Seçili Aracı Sil", () -> {
            int i = t.getSelectedRow();
            if (i < 0) { uyar("Önce bir araç seç."); return; }
            Arac a = veri.araclar.get(i);
            if (kiradaMi(a)) { uyar("Kiradaki araç silinemez."); return; }
            if (JOptionPane.showConfirmDialog(pencere, a + " silinsin mi?", "Onay",
                    JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            veri.araclar.remove(i);
            kaydet(); yenile();
        });
        return sayfa(form(ekle, "Plaka", plaka, "Marka", marka, "Model", mdl, "Günlük Ücret", ucret), t, sil);
    }

    // Müşteriler sayfası
    static JPanel musteriSayfasi() {
        JTextField ad = new JTextField(), tel = new JTextField(), ehliyet = new JTextField();
        JTable t = tablo(musteriModel);
        // Ad, telefon ve ehliyet numarası kontrol edilir
        JButton ekle = buton("Müşteri Ekle", () -> {
            if (ad.getText().isBlank() || tel.getText().isBlank() || ehliyet.getText().isBlank()) {
                uyar("Tüm alanları doldur."); return;
            }
            String isim = ad.getText().trim().replaceAll("\\s+", " ");
            if (!isim.matches("\\p{L}+([ .'-]+\\p{L}+)+")) {
                uyar("Ad ve soyadı harflerle yaz. Örnek: Ayşe Yılmaz"); return;
            }
            String telefon = telefonDuzelt(tel.getText());
            if (telefon == null) { uyar("Telefon geçersiz. Örnek: 0532 123 45 67"); return; }
            String no = sade(ehliyet.getText());
            if (!no.matches("[A-Z0-9]{5,16}")) { uyar("Ehliyet numarası 5-16 harf veya rakam olmalı."); return; }
            for (Musteri m : veri.musteriler)
                if (sade(m.ehliyetNo).equals(no)) { uyar("Bu ehliyet numarası zaten kayıtlı."); return; }
            veri.musteriler.add(new Musteri(isim, telefon, no));
            kaydet(); yenile();
            for (JTextField f : new JTextField[]{ad, tel, ehliyet}) f.setText("");
        });
        // Üzerinde araç olan müşteri silinemez
        JButton sil = buton("Seçili Müşteriyi Sil", () -> {
            int i = t.getSelectedRow();
            if (i < 0) { uyar("Önce bir müşteri seç."); return; }
            Musteri m = veri.musteriler.get(i);
            for (Kiralama k : veri.kiralamalar)
                if (k.teslim == null && k.musteri.ehliyetNo.equals(m.ehliyetNo)) {
                    uyar("Üzerinde araç olan müşteri silinemez."); return;
                }
            if (JOptionPane.showConfirmDialog(pencere, m + " silinsin mi?", "Onay",
                    JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            veri.musteriler.remove(i);
            kaydet(); yenile();
        });
        return sayfa(form(ekle, "Ad Soyad", ad, "Telefon", tel, "Ehliyet No", ehliyet), t, sil);
    }

    // Kiralama ve teslim sayfası
    static JPanel kiraSayfasi() {
        JSpinner gun = new JSpinner(new SpinnerNumberModel(1, 1, 365, 1));
        JTable t = tablo(kiraModel);
        // Araç ve müşteri seçiliyse ve araç müsaitse kiralanır
        JButton kirala = buton("Kirala", () -> {
            Arac a = (Arac) aracSec.getSelectedItem();
            Musteri m = (Musteri) musteriSec.getSelectedItem();
            if (a == null) { uyar("Müsait araç yok."); return; }
            if (m == null) { uyar("Önce Müşteriler sekmesinden müşteri ekle."); return; }
            if (kiradaMi(a)) { uyar("Bu araç şu anda başka bir müşteride."); yenile(); return; }
            Kiralama k = new Kiralama(a, m, (Integer) gun.getValue());
            a.kirada = true;
            veri.kiralamalar.add(k);
            kaydet(); yenile();
            JOptionPane.showMessageDialog(pencere, String.format("Kiralandı. Tutar: %.2f TL", k.tutar));
        });
        // Seçili kiralamayı teslim alır
        JButton teslim = buton("Teslim Al", () -> {
            int i = t.getSelectedRow();
            if (i < 0) { uyar("Listeden bir kiralama seç."); return; }
            Kiralama k = aktifler.get(i);
            LocalDate bugun = LocalDate.now();
            // Geç getirilirse fazladan günler de ücrete eklenir
            // Alıştan bugüne geçen gün planlananı aşarsa fark gecikme sayılır
            int gecen = (int) ChronoUnit.DAYS.between(k.alis, bugun);
            int gecikme = Math.max(0, gecen - k.gun);
            int toplamGun = k.gun + gecikme;
            double tutar = toplamGun * k.gunlukUcret;
            String ozet = String.format("%s%nMüşteri: %s%nGecikme: %d gün%nToplam: %.2f TL%n%nTeslim alınsın mı?",
                    k.arac, k.musteri.adSoyad, gecikme, tutar);
            if (JOptionPane.showConfirmDialog(pencere, ozet, "Teslim Al",
                    JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
            // Kayıt silinmez, teslim tarihi yazılınca geçmişte görünür
            k.teslim = bugun; k.gun = toplamGun; k.tutar = tutar;   // kayıt silinmez, geçmişe geçer
            k.arac.kirada = kiradaMi(k.arac);
            kaydet(); yenile();
        });
        return sayfa(form(kirala, "Müsait Araç", aracSec, "Müşteri", musteriSec, "Gün Sayısı", gun), t, teslim);
    }

    // Tamamlanan kiralamaların listesi
    static JPanel gecmisSayfasi() {
        JLabel aciklama = new JLabel("Teslim alınan kiralamalar (en yeni en üstte)");
        aciklama.setFont(YAZI); aciklama.setForeground(GRI);
        return sayfa(aciklama, tablo(gecmisModel));
    }

    // Ana pencere: solda menü, sağda sayfalar
    static void anaEkran() {
        pencere = new JFrame("Araba Kiralama Otomasyonu");
        pencere.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        pencere.setSize(1150, 720);
        pencere.setLocationRelativeTo(null);

        // CardLayout ile aynı alanda sayfalar arasında geçiş yapılır
        CardLayout kartlar = new CardLayout();
        JPanel icerik = new JPanel(kartlar);
        icerik.setOpaque(false);

        JPanel menu = new JPanel();
        menu.setLayout(new BoxLayout(menu, BoxLayout.Y_AXIS));
        menu.setBackground(KOYU_MAVI);
        menu.setBorder(BorderFactory.createEmptyBorder(24, 14, 24, 14));
        menu.setPreferredSize(new Dimension(210, 0));
        JLabel logo = new JLabel("RentACar");
        logo.setFont(BASLIK); logo.setForeground(BEYAZ);
        logo.setBorder(BorderFactory.createEmptyBorder(0, 10, 28, 0));
        menu.add(logo);

        JLabel sayfaAdi = new JLabel("Araçlar");
        sayfaAdi.setFont(BASLIK); sayfaAdi.setForeground(KOYU_MAVI);

        JPanel ozet = new JPanel(new GridLayout(1, 4, 14, 0));
        String[] adlar = {"Araçlar", "Müşteriler", "Kiralama / Teslim", "Kiralama Geçmişi", "Araç Durumu"};
        JPanel[] sayfalar = {aracSayfasi(), musteriSayfasi(), kiraSayfasi(), gecmisSayfasi(), durumSayfasi()};
        List<JButton> menuButonlari = new ArrayList<>();
        // Her sayfa için bir menü butonu oluşturulur
        for (int i = 0; i < adlar.length; i++) {
            String ad = adlar[i];
            icerik.add(sayfalar[i], ad);
            JButton b = new Buton(ad);
            b.setBackground(i == 0 ? MAVI : KOYU_MAVI);
            b.setHorizontalAlignment(SwingConstants.LEFT);
            b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
            b.addActionListener(e -> {
                for (JButton diger : menuButonlari) diger.setBackground(KOYU_MAVI);
                b.setBackground(MAVI);
                sayfaAdi.setText(ad);
                ozet.setVisible(!ad.equals("Araç Durumu"));
                kartlar.show(icerik, ad);
            });
            menuButonlari.add(b);
            menu.add(b);
            menu.add(Box.createVerticalStrut(6));
        }

        // Üstteki dört özet kartı
        ozet.setOpaque(false);
        ozet.add(ozetKarti("Toplam Araç", toplamSayi));
        ozet.add(ozetKarti("Müsait", musaitSayi));
        ozet.add(ozetKarti("Kirada", kiradaSayi));
        ozet.add(ozetKarti("Toplam Ciro", ciroSayi));

        JPanel ust = new JPanel(new BorderLayout(0, 14));
        ust.setOpaque(false);
        ust.add(sayfaAdi, BorderLayout.NORTH);
        ust.add(ozet, BorderLayout.CENTER);

        JPanel sag = new JPanel(new BorderLayout(0, 14));
        sag.setBackground(ZEMIN);
        sag.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        sag.add(ust, BorderLayout.NORTH);
        sag.add(icerik, BorderLayout.CENTER);

        pencere.add(menu, BorderLayout.WEST);
        pencere.add(sag, BorderLayout.CENTER);
        yenile();
        pencere.setVisible(true);
    }

    // ---------- GİRİŞ EKRANI ----------
    // Yönetici giriş ekranı
    static void girisEkrani() {
        JFrame f = new JFrame("Giriş");
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        JPanel p = new JPanel(new GridLayout(0, 1, 6, 8));
        p.setBackground(BEYAZ);
        p.setBorder(BorderFactory.createEmptyBorder(25, 40, 30, 40));
        JLabel b = new JLabel("Yönetici Girişi", SwingConstants.CENTER);
        b.setFont(BASLIK); b.setForeground(MAVI);
        JTextField kullanici = alan(new JTextField(22));
        JPasswordField sifre = alan(new JPasswordField(22));
        // Kullanıcı adı admin, şifre 1234 ise ana ekran açılır
        JButton giris = buton("Giriş Yap", () -> {
            if (kullanici.getText().equals("admin") && new String(sifre.getPassword()).equals("1234")) {
                f.dispose();
                anaEkran();
            } else {
                JOptionPane.showMessageDialog(f, "Kullanıcı adı veya şifre yanlış.");
            }
        });
        p.add(b);
        p.add(etiket("Kullanıcı Adı")); p.add(kullanici);
        p.add(etiket("Şifre")); p.add(sifre);
        p.add(giris);
        f.add(p);
        f.getRootPane().setDefaultButton(giris);
        f.pack();
        f.setLocationRelativeTo(null);
        f.setVisible(true);
    }

    // Program buradan başlar: veriler yüklenir, giriş ekranı açılır
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            yukle();
            girisEkrani();
        });
    }
}
