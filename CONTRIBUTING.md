# Ekip Çalışma Rehberi

## İlk kurulum (bir kez)

1. GitHub'dan gelen davet e-postasını kabul et.
2. Projeyi indir:
   ```
   git clone https://github.com/elif-tasdelen/CampusLostAndFound.git
   ```
3. IntelliJ IDEA'da **File → Open** ile klasörü aç, Project SDK olarak **JDK 21** (veya üstü) seç.

## Her değişiklikte

1. Güncel kodu al ve kendine bir branch aç:
   ```
   git switch main
   git pull
   git switch -c isim/yapilan-is
   ```
2. Değişikliğini yap, projenin derlendiğini kontrol et (`mvn compile`).
3. Commit'le ve gönder:
   ```
   git add .
   git commit -m "Yaptığın değişikliğin kısa açıklaması"
   git push -u origin HEAD
   ```
4. GitHub'da **Compare & pull request** ile PR aç. Bir arkadaşın baktıktan sonra `main`'e birleştir.

## Dikkat

- Doğrudan `main`'e push yapma.
- Word dosyaları otomatik birleştirilemez. Raporu aynı anda iki kişi düzenlemesin, önce haberleşin.
- `data/`, `target/` ve `.idea/` repoya girmez, herkesin bilgisayarında kendiliğinden oluşur.
