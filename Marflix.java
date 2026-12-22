import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;

// Ana pencere sınıfımız. JFrame'den miras alarak masaüstü penceresi oluşturuyoruz.
public class Marflix extends JFrame {

    // Filmleri, kullanıcıları ve o an seçili olan profili tuttuğumuz listeler
    private final List<Movie> allMovies = new ArrayList<>();
    private final List<User> users = new ArrayList<>();
    private User activeUser;

    // Arayüzde sürekli aynı renkleri kullanmak için renk paletini başta tanımladım
    private final Color BG_DARK = new Color(24, 24, 24);
    private final Color BG_SIDE = new Color(17, 17, 17);
    private final Color BG_CARD = new Color(37, 37, 37);
    private final Color NETFLIX_RED = new Color(229, 9, 20);
    private final Color TEXT_WHITE = Color.WHITE;
    private final Color TEXT_GRAY = new Color(180, 180, 180);

    // Diğer metotlardan da erişip güncelleyeceğimiz UI bileşenleri
    private JComboBox<User> userSelector;
    private JComboBox<String> genreFilter;
    private JTextField searchField;
    private JPanel recommendedPanel;
    private JPanel allMoviesPanel;
    private JPanel detailPanel;

    // Constructor: Pencere ilk açıldığında çalışacak ayarlar
    public Marflix() {
        initSampleData(); // Örnek film ve kullanıcı verilerini yükle
        activeUser = users.get(0); // Başlangıçta ilk kullanıcı (Ali) seçili gelsin

        setTitle("MARFLIX - İçerik Öneri Sistemi (Swing)");
        setSize(1200, 740);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE); // Çarpıya basınca program tamamen kapansın
        setLocationRelativeTo(null); // Pencereyi ekranın tam ortasında aç
        setLayout(new BorderLayout()); // Ekranı Sol - Orta - Sağ bölgelere ayırmak için BorderLayout
        getContentPane().setBackground(BG_DARK);

        // Panelleri penceredeki yerlerine yerleştiriyoruz
        add(createSideMenu(), BorderLayout.WEST); // Sol menü
        add(createCenterContent(), BorderLayout.CENTER);// Orta film alanı
        detailPanel = createDetailPanel();
        add(detailPanel, BorderLayout.EAST); // Sağ detay paneli

        refreshUI(); // Önerileri ve film kartlarını ekrana çiz
        log("[SİSTEM] MARFLIX başlatıldı.");
    }

    // --- SOL MENÜ (Profil seçimi, tür filtresi ve arama) ---
    private JPanel createSideMenu() {
        JPanel menu = new JPanel();
        // Bileşenleri alt alta dizmek için BoxLayout (Y_AXIS) kullandım
        menu.setLayout(new BoxLayout(menu, BoxLayout.Y_AXIS));
        menu.setBackground(BG_SIDE);
        menu.setPreferredSize(new Dimension(230, 0));
        menu.setBorder(new EmptyBorder(20, 15, 20, 15)); // Kenarlardan iç boşluk (padding)

        JLabel logo = new JLabel("MARFLIX");
        logo.setFont(new Font("Arial", Font.BOLD, 28));
        logo.setForeground(NETFLIX_RED);
        logo.setAlignmentX(Component.LEFT_ALIGNMENT);

        menu.add(logo);
        menu.add(Box.createRigidArea(new Dimension(0, 25))); // Elemanlar arası dikey boşluk

        // Kullanıcı profili seçme kutusu
        JLabel userLbl = createStyledLabel("Aktif Profil:", TEXT_GRAY, 13, Font.BOLD);
        userSelector = new JComboBox<>(users.toArray(new User[0]));
        userSelector.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        userSelector.setAlignmentX(Component.LEFT_ALIGNMENT);
        // Profil değiştirildiğinde çalışacak olay (Event Listener)
        userSelector.addActionListener(e -> {
            activeUser = (User) userSelector.getSelectedItem();
            log("[PROFİL] Değiştirildi: " + activeUser.name);
            refreshUI(); // Yeni profile göre önerileri baştan hesapla
        });

        menu.add(userLbl);
        menu.add(Box.createRigidArea(new Dimension(0, 6)));
        menu.add(userSelector);
        menu.add(Box.createRigidArea(new Dimension(0, 20)));

        // Tür filtreleme kutusu
        JLabel genreLbl = createStyledLabel("Tür Filtresi:", TEXT_GRAY, 13, Font.BOLD);
        String[] genres = { "Tümü", "Bilim Kurgu", "Aksiyon", "Dram", "Gerilim", "Komedi" };
        genreFilter = new JComboBox<>(genres);
        genreFilter.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        genreFilter.setAlignmentX(Component.LEFT_ALIGNMENT);
        genreFilter.addActionListener(e -> refreshAllMoviesGrid()); // Seçim değişince alt kataloğu yenile

        menu.add(genreLbl);
        menu.add(Box.createRigidArea(new Dimension(0, 6)));
        menu.add(genreFilter);
        menu.add(Box.createRigidArea(new Dimension(0, 20)));

        // Arama kutusu (her harf yazıldığında anlık filtreler)
        JLabel searchLbl = createStyledLabel("Film Ara:", TEXT_GRAY, 13, Font.BOLD);
        searchField = new JTextField();
        searchField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        searchField.setAlignmentX(Component.LEFT_ALIGNMENT);
        searchField.getDocument().addDocumentListener(new javax.swing.event.DocumentListener() {
            public void insertUpdate(javax.swing.event.DocumentEvent e) {
                refreshAllMoviesGrid();
            }

            public void removeUpdate(javax.swing.event.DocumentEvent e) {
                refreshAllMoviesGrid();
            }

            public void changedUpdate(javax.swing.event.DocumentEvent e) {
                refreshAllMoviesGrid();
            }
        });

        menu.add(searchLbl);
        menu.add(Box.createRigidArea(new Dimension(0, 6)));
        menu.add(searchField);

        return menu;
    }

    // --- ORTA PANEL (Üstte önerilen 4 film, altta tüm katalog) ---
    private JScrollPane createCenterContent() {
        JPanel center = new JPanel();
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
        center.setBackground(BG_DARK);
        center.setBorder(new EmptyBorder(20, 20, 20, 20));

        // Öneriler için yan yana dizilen FlowLayout panel
        JLabel recTitle = createStyledLabel("Sana Özel Öneriler (İlk 4)", TEXT_WHITE, 18, Font.BOLD);
        recommendedPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 10));
        recommendedPanel.setBackground(BG_DARK);
        recommendedPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        // Tüm filmler için 3 sütunlu ızgara (GridLayout)
        JLabel allTitle = createStyledLabel("Tüm Katalog", TEXT_WHITE, 18, Font.BOLD);
        allMoviesPanel = new JPanel(new GridLayout(0, 3, 12, 12));
        allMoviesPanel.setBackground(BG_DARK);
        allMoviesPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        center.add(recTitle);
        center.add(recommendedPanel);
        center.add(Box.createRigidArea(new Dimension(0, 20)));
        center.add(allTitle);
        center.add(Box.createRigidArea(new Dimension(0, 10)));
        center.add(allMoviesPanel);

        // Ekran sığmazsa kaydırmak için ScrollPane içine aldım
        JScrollPane scroll = new JScrollPane(center);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(16); // Fare tekerleği daha akıcı kaysın
        return scroll;
    }

    // --- SAĞ DETAY PANELİ (İlk açılışta boş bilgi mesajı gösterir) ---
    private JPanel createDetailPanel() {
        JPanel pane = new JPanel();
        pane.setLayout(new BoxLayout(pane, BoxLayout.Y_AXIS));
        pane.setBackground(new Color(30, 30, 30));
        pane.setPreferredSize(new Dimension(260, 0));
        pane.setBorder(new EmptyBorder(20, 15, 20, 15));

        JLabel info = createStyledLabel("<html>Detayları görmek ve puan<br>vermek için bir filme tıkla.</html>",
                TEXT_GRAY, 13, Font.PLAIN);
        pane.add(info);
        return pane;
    }

    // --- EKRANI YENİLEME METODU (Profil değişince veya puan verilince çağrılır)
    // ---
    private void refreshUI() {
        recommendedPanel.removeAll(); // Önceki kartları temizle
        // Algoritmadan gelen ilk 4 öneriyi ekrana kart olarak ekle
        for (ScoredMovie sm : getRecommendations(activeUser, 4)) {
            recommendedPanel.add(createMovieCard(sm.movie, sm.reason, true));
        }
        // Swing'de panel güncellendikten sonra bu iki metot çağrılmalı ki ekran yeniden
        // çizilsin
        recommendedPanel.revalidate();
        recommendedPanel.repaint();
        refreshAllMoviesGrid();
    }

    // Alt katalogtaki filmleri arama ve tür filtresine göre yeniden çizer
    private void refreshAllMoviesGrid() {
        allMoviesPanel.removeAll();
        String selectedGenre = (String) genreFilter.getSelectedItem();
        String query = searchField.getText().toLowerCase().trim();

        for (Movie m : allMovies) {
            boolean matchesGenre = "Tümü".equals(selectedGenre) || m.genre.equals(selectedGenre);
            boolean matchesSearch = query.isEmpty() || m.title.toLowerCase().contains(query);

            if (matchesGenre && matchesSearch) {
                // Kullanıcı bu filme daha önce puan verdiyse kartta onun puanını göster, yoksa
                // IMDb puanını
                Integer r = activeUser.ratings.get(m.id);
                String badge = (r != null) ? "Puanın: " + r + "/5" : "IMDb: " + m.imdbRating;
                allMoviesPanel.add(createMovieCard(m, badge, false));
            }
        }
        allMoviesPanel.revalidate();
        allMoviesPanel.repaint();
    }

    // Tek bir film kartı oluşturan yardımcı metot (Kod tekrarını önlemek için)
    private JPanel createMovieCard(Movie m, String subText, boolean isRecommended) {
        JPanel card = new JPanel(new BorderLayout(5, 5));
        card.setPreferredSize(new Dimension(160, 115));
        card.setBackground(BG_CARD);
        // Önerilen filmse çerçeve kalın kırmızı, normal katalogsa ince gri olsun
        card.setBorder(BorderFactory.createCompoundBorder(
                new LineBorder(isRecommended ? NETFLIX_RED : new Color(60, 60, 60), isRecommended ? 2 : 1, true),
                new EmptyBorder(10, 10, 10, 10)));
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); // Üzerine gelince el işareti çıksın

        JLabel title = new JLabel("<html>" + m.title + "</html>");
        title.setFont(new Font("Arial", Font.BOLD, 13));
        title.setForeground(TEXT_WHITE);

        JLabel genre = new JLabel(m.genre + " • " + m.year);
        genre.setFont(new Font("Arial", Font.PLAIN, 11));
        genre.setForeground(TEXT_GRAY);

        JLabel badge = new JLabel("<html>" + subText + "</html>");
        badge.setFont(new Font("Arial", Font.BOLD, 11));
        badge.setForeground(isRecommended ? new Color(255, 107, 107) : Color.ORANGE);

        JPanel top = new JPanel(new BorderLayout());
        top.setBackground(BG_CARD);
        top.add(title, BorderLayout.NORTH);
        top.add(genre, BorderLayout.SOUTH);

        card.add(top, BorderLayout.NORTH);
        card.add(badge, BorderLayout.SOUTH);

        // Karta tıklandığında sağdaki detay panelini aç
        card.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                showMovieDetails(m);
            }
        });
        return card;
    }

    // Sağ panelde seçilen filmin özetini ve puanlama butonunu gösterir
    private void showMovieDetails(Movie m) {
        detailPanel.removeAll();

        JLabel title = createStyledLabel("<html>" + m.title + "</html>", TEXT_WHITE, 18, Font.BOLD);
        JLabel meta = createStyledLabel(m.genre + " | " + m.year + " | IMDb: " + m.imdbRating, Color.ORANGE, 12,
                Font.BOLD);
        JLabel desc = createStyledLabel("<html><body style='width:200px'>" + m.description + "</body></html>",
                TEXT_GRAY, 13, Font.PLAIN);

        JLabel rateLbl = createStyledLabel("Bu filme puan ver (1-5):", TEXT_WHITE, 13, Font.BOLD);
        Integer[] ratings = { 1, 2, 3, 4, 5 };
        JComboBox<Integer> ratingBox = new JComboBox<>(ratings);
        // Daha önce puan verildiyse onu seçili getir, verilmediyse 5 gelsin
        ratingBox.setSelectedItem(activeUser.ratings.getOrDefault(m.id, 5));
        ratingBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
        ratingBox.setAlignmentX(Component.LEFT_ALIGNMENT);

        JButton btn = new JButton("Puanla & Önerileri Yenile");
        btn.setBackground(NETFLIX_RED);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setFont(new Font("Arial", Font.BOLD, 12));
        btn.setAlignmentX(Component.LEFT_ALIGNMENT);
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        // Butona basınca puanı kullanıcının Map'ine kaydet ve önerileri tekrar hesapla
        btn.addActionListener(e -> {
            int score = (Integer) ratingBox.getSelectedItem();
            activeUser.ratings.put(m.id, score);
            log("[PUAN] " + activeUser.name + " -> \"" + m.title + "\" = " + score + "/5");
            refreshUI();
            showMovieDetails(m);
        });

        detailPanel.add(title);
        detailPanel.add(Box.createRigidArea(new Dimension(0, 8)));
        detailPanel.add(meta);
        detailPanel.add(Box.createRigidArea(new Dimension(0, 15)));
        detailPanel.add(desc);
        detailPanel.add(Box.createRigidArea(new Dimension(0, 25)));
        detailPanel.add(rateLbl);
        detailPanel.add(Box.createRigidArea(new Dimension(0, 8)));
        detailPanel.add(ratingBox);
        detailPanel.add(Box.createRigidArea(new Dimension(0, 12)));
        detailPanel.add(btn);

        detailPanel.revalidate();
        detailPanel.repaint();
    }

    // --- ÖNERİ ALGORİTMASI (İçerik Tabanlı Filtreleme + Cold Start) ---
    private List<ScoredMovie> getRecommendations(User user, int limit) {
        // 1. Cold Start (Soğuk Başlangıç): Kullanıcının hiç puanı yoksa en yüksek
        // IMDb'li filmleri öner
        if (user.ratings.isEmpty()) {
            log("[ALGORİTMA] " + user.name + " -> Cold Start (IMDb sıralaması).");
            return allMovies.stream()
                    .sorted((a, b) -> Double.compare(b.imdbRating, a.imdbRating))
                    .limit(limit)
                    .map(m -> new ScoredMovie(m, m.imdbRating, "Popüler (IMDb: " + m.imdbRating + ")"))
                    .collect(Collectors.toList());
        }

        // 2. Kullanıcının beğendiği (3 ve üzeri puan verdiği) türlerin toplam
        // ağırlığını hesapla
        Map<String, Double> genreScores = new HashMap<>();
        for (Map.Entry<Integer, Integer> entry : user.ratings.entrySet()) {
            Movie m = allMovies.stream().filter(mv -> mv.id == entry.getKey()).findFirst().orElse(null);
            if (m != null && entry.getValue() >= 3) {
                genreScores.put(m.genre, genreScores.getOrDefault(m.genre, 0.0) + entry.getValue());
            }
        }
        log("[PROFİL] " + user.name + " tür ağırlıkları: " + genreScores);

        // 3. Kullanıcının henüz izlemediği (puanlamadığı) her filme bir öneri skoru ver
        List<ScoredMovie> scored = new ArrayList<>();
        for (Movie m : allMovies) {
            if (!user.ratings.containsKey(m.id)) {
                double gScore = genreScores.getOrDefault(m.genre, 0.0);
                // %75 kullanıcının tür uyumu + %25 filmin genel IMDb puanı
                double finalScore = (gScore * 0.75) + (m.imdbRating * 0.25);
                String reason = (gScore > 0)
                        ? m.genre + " (Skor: " + String.format("%.1f", finalScore) + ")"
                        : "Keşfet (IMDb: " + m.imdbRating + ")";
                scored.add(new ScoredMovie(m, finalScore, reason));
            }
        }

        // En yüksek skordan en düşüğe sırala ve ilk 'limit' (4) tanesini döndür
        scored.sort((a, b) -> Double.compare(b.score, a.score));
        return scored.stream().limit(limit).collect(Collectors.toList());
    }

    // Aynı özellikte JLabel üretmek için yardımcı metot
    private JLabel createStyledLabel(String text, Color color, int size, int style) {
        JLabel lbl = new JLabel(text);
        lbl.setForeground(color);
        lbl.setFont(new Font("Arial", style, size));
        lbl.setAlignmentX(Component.LEFT_ALIGNMENT);
        return lbl;
    }

    // Logları arayüzü kalabalıklaştırmadan terminale yazdırır
    private void log(String msg) {
        System.out.println(msg);
    }

    // Örnek film kataloğunu ve test kullanıcılarını oluşturduğumuz yer
    private void initSampleData() {
        allMovies.add(new Movie(1, "Interstellar", "Bilim Kurgu", 2014, 8.7,
                "İnsanlığın geleceği için uzayda yeni bir yuva arayan astronotların hikayesi."));
        allMovies.add(new Movie(2, "Inception", "Bilim Kurgu", 2010, 8.8,
                "Rüyaların içine girerek fikir çalan bir hırsızın son görevi."));
        allMovies.add(new Movie(3, "The Matrix", "Bilim Kurgu", 1999, 8.7,
                "Gerçek dünyanın aslında bir simülasyon olduğunu keşfeden Neo'nun mücadelesi."));
        allMovies.add(new Movie(4, "Dune", "Bilim Kurgu", 2021, 8.0,
                "Evrenin en değerli maddesini kontrol etmek için verilen büyük savaş."));
        allMovies.add(new Movie(5, "John Wick", "Aksiyon", 2014, 7.4,
                "Emekli bir suikastçının intikam için yeraltı dünyasına dönüşü."));
        allMovies.add(new Movie(6, "Mad Max: Fury Road", "Aksiyon", 2015, 8.1,
                "Kıyamet sonrası çorak topraklarda geçen soluksuz bir kaçış hikayesi."));
        allMovies.add(new Movie(7, "Gladiator", "Aksiyon", 2000, 8.5,
                "İhanete uğrayan Romalı bir generalin arenadaki intikam mücadelesi."));
        allMovies.add(new Movie(8, "The Dark Knight", "Aksiyon", 2008, 9.0,
                "Batman ve Joker arasındaki unutulmaz psikolojik ve fiziksel savaş."));
        allMovies.add(new Movie(9, "Shawshank Redemption", "Dram", 1994, 9.3,
                "Haksız yere hapse atılan bir bankacının umut ve özgürlük öyküsü."));
        allMovies.add(new Movie(10, "Forrest Gump", "Dram", 1994, 8.8,
                "Saf kalpli bir adamın Amerikan tarihine tanıklık eden yaşamı."));
        allMovies.add(new Movie(11, "Se7en", "Gerilim", 1995, 8.6,
                "Yedi ölümcül günahı işleyenleri hedef alan bir seri katilin izinde iki dedektif."));
        allMovies.add(new Movie(12, "Shutter Island", "Gerilim", 2010, 8.2,
                "Bir akıl hastanesindeki kayıp vakasını araştıran dedektifin gizemli yolculuğu."));
        allMovies.add(new Movie(13, "The Hangover", "Komedi", 2009, 7.7,
                "Las Vegas'taki bekarlığa veda partisi sonrası damadı arayan arkadaşların maceraları."));
        allMovies.add(new Movie(14, "Superbad", "Komedi", 2007, 7.6,
                "Liseden mezun olmadan önce unutulmaz bir gece yaşamak isteyen iki yakın arkadaş."));
        allMovies.add(new Movie(15, "Gibi", "Komedi", 2021, 9.0,
                "Yılmaz ve İlkkan, sürekli birbirleriyle kavga eden iki arkadaştır. En belirgin özellikleri, sıradan hayatlarını alt üst edecek bir şey yapabilme yetenekleridir.."));

        User ali = new User("Ali (Bilim Kurgu)");
        ali.ratings.put(1, 5);
        ali.ratings.put(2, 4);

        User ayse = new User("Ayşe (Aksiyon)");
        ayse.ratings.put(5, 5);
        ayse.ratings.put(6, 5);

        User yeni = new User("Yeni Kullanıcı (Cold Start)");
        users.addAll(Arrays.asList(ali, ayse, yeni));
    }

    // Film verilerini tutan model sınıfı
    static class Movie {
        int id, year;
        String title, genre, description;
        double imdbRating;

        Movie(int id, String title, String genre, int year, double imdbRating, String description) {
            this.id = id;
            this.title = title;
            this.genre = genre;
            this.year = year;
            this.imdbRating = imdbRating;
            this.description = description;
        }
    }

    // Kullanıcı adını ve verdiği puanları (filmId -> puan) tutan model sınıfı
    static class User {
        String name;
        Map<Integer, Integer> ratings = new HashMap<>();

        User(String name) {
            this.name = name;
        }

        @Override
        public String toString() {
            return name;
        } // ComboBox'ta kullanıcı adı görünsün diye
    }

    // Öneri algoritmasının hesapladığı skoru ve öneri sebebini filmle birlikte
    // taşıyan sınıf
    static class ScoredMovie {
        Movie movie;
        double score;
        String reason;

        ScoredMovie(Movie movie, double score, String reason) {
            this.movie = movie;
            this.score = score;
            this.reason = reason;
        }
    }

    // Programın başlangıç noktası
    public static void main(String[] args) {
        // Arayüz bileşenlerinin güvenli thread'de (EDT) başlaması için invokeLater
        // kullandım
        SwingUtilities.invokeLater(() -> new Marflix().setVisible(true));
    }
}

//Mehmet Hakan Toker-170725018
//Berkin Kaygısız-170725020
