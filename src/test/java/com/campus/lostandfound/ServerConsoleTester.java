package com.campus.lostandfound;

import com.campus.lostandfound.exception.InvalidItemDataException;
import com.campus.lostandfound.model.FoundItem;
import com.campus.lostandfound.model.Item;
import com.campus.lostandfound.model.ItemCategory;
import com.campus.lostandfound.model.ItemStatus;
import com.campus.lostandfound.model.LostItem;
import com.campus.lostandfound.model.OwnershipClaim;
import com.campus.lostandfound.model.User;
import com.campus.lostandfound.network.NetworkClient;

import java.io.IOException;
import java.util.List;
import java.util.Scanner;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Yeni giriş ekranı hazır olmadan server'ı elle denemek için konsol programı.
 * Önce ServerMain'i, sonra her kullanıcı için bu programı bir kez çalıştırın.
 */
public class ServerConsoleTester {
    private static final Scanner INPUT = new Scanner(System.in);
    private static final List<Item> ITEMS = new CopyOnWriteArrayList<>();

    private static int port = 5555;
    private static NetworkClient client;
    private static volatile User me;

    public static void main(String[] args) {
        if (args.length > 0) {
            port = Integer.parseInt(args[0]);
        }
        while (true) {
            System.out.println("\n1 Giriş | 2 Listele | 3 İlan ver | 4 İstek gönder | 5 Onayla | 6 Reddet | 7 Durum değiştir | 8 Sil | 9 Teslim et | 10 Gizli soru | 0 Çıkış");
            String choice = ask("Seçim");
            if (choice.equals("0")) {
                break;
            }
            try {
                run(choice);
                Thread.sleep(700); // cevabın menüden önce yazılması için
            } catch (IOException e) {
                System.out.println("Server'a bağlanılamadı. Önce ServerMain'i başlatın.");
            } catch (IllegalArgumentException | IndexOutOfBoundsException | InvalidItemDataException e) {
                System.out.println("Geçersiz giriş: " + e.getMessage());
            } catch (InterruptedException e) {
                break;
            }
        }
        if (client != null) {
            client.disconnect();
        }
    }

    private static void run(String choice) throws IOException {
        if (choice.equals("1")) {
            login();
            return;
        }
        if (client == null) {
            System.out.println("Önce giriş yapın.");
            return;
        }
        switch (choice) {
            case "2" -> printItems();
            case "3" -> client.sendNewItem(readNewItem());
            case "4" -> {
                Item item = askItem();
                client.sendOwnershipClaim(item.getId(),
                        new OwnershipClaim(item.getId(), currentUser(), ask("Sahiplik kanıtı"), ask("İletişim notu"),
                                item instanceof FoundItem found && found.getSecretQuestion() != null ? ask(found.getSecretQuestion()) : ""));
            }
            case "5" -> client.sendApproveClaim(askItem().getId(), ask("İstek kodu"));
            case "6" -> client.sendRejectClaim(askItem().getId(), ask("İstek kodu"));
            case "7" -> client.sendStatusUpdate(askItem().getId(),
                    ItemStatus.valueOf(ask("Yeni durum (LOST, FOUND, RETURNED)").toUpperCase(java.util.Locale.ROOT)));
            case "10" -> client.sendSecretQuestion(askItem().getId(), ask("Gizli soru"), ask("Doğru cevap"));
            case "9" -> client.sendHandover(askItem().getId(), ask("İstek kodu"), ask("Eşya ID'si (6 rakam)"));
            case "8" -> client.sendDeleteItem(askItem().getId());
            default -> System.out.println("Menüden bir sayı seçin.");
        }
    }

    private static void login() throws IOException {
        String studentId = ask("Öğrenci no");
        String password = ask("Şifre");
        boolean admin = ask("Admin girişi mi? (e/h)").equalsIgnoreCase("e");

        if (client != null) {
            client.disconnect();
        }
        ITEMS.clear();
        me = null;
        client = new NetworkClient("localhost", port, studentId, Runnable::run);
        client.setOnLoginSuccess((user, role) -> {
            me = user;
            System.out.println("GİRİŞ BAŞARILI: " + user + " - " + role);
        });
        client.setOnLoginFailed(reason -> System.out.println("GİRİŞ REDDEDİLDİ: " + reason));
        client.setOnClaimAccepted(() -> System.out.println("İSTEK KABUL EDİLDİ, admin onayı bekleniyor."));
        client.setOnClaimRefused(reason -> System.out.println("İSTEK KABUL EDİLMEDİ: " + reason));
        client.setOnAllItemsReceived(items -> {
            ITEMS.clear();
            ITEMS.addAll(items);
            System.out.println("Liste geldi: " + items.size() + " ilan");
        });
        client.setOnItemAdded(ServerConsoleTester::updateItem);
        client.setOnItemUpdated(ServerConsoleTester::updateItem);
        client.setOnItemDeleted(id -> ITEMS.removeIf(item -> item.getId().equals(id)));
        client.setOnNotification(text -> System.out.println("BİLDİRİM: " + text));
        client.setOnError(text -> System.out.println("HATA: " + text));
        client.setOnDisconnected(() -> System.out.println("Bağlantı kapandı."));
        client.connect();
        client.login(studentId, password, admin);
    }

    private static void updateItem(Item updated) {
        int index = ITEMS.indexOf(updated);
        if (index >= 0) {
            ITEMS.set(index, updated);
        } else {
            ITEMS.add(0, updated);
        }
    }

    private static void printItems() {
        if (ITEMS.isEmpty()) {
            System.out.println("Liste boş.");
        }
        for (int i = 0; i < ITEMS.size(); i++) {
            Item item = ITEMS.get(i);
            System.out.println((i + 1) + ") " + item.getReportSummary()
                    + " | Eşya ID: " + item.getPickupId());
            for (OwnershipClaim claim : item.getClaims()) {
                System.out.println("      istek " + claim + " | kanıt: " + claim.getProofDescription()
                        + " | iletişim: " + claim.getContactNote() + " | cevap: " + claim.getQuestionAnswer());
            }
        }
    }

    private static Item readNewItem() {
        boolean found = ask("Tür: 1 kayıp, 2 bulunan").equals("2");
        String name = ask("Eşya adı");
        String description = ask("Açıklama");
        String location = ask("Konum");
        // Bildiren kişiyi server, giriş yapan kullanıcıdan alır.
        return found
                ? new FoundItem(name, ItemCategory.OTHER, description, location, currentUser(), ask("Nerede saklanıyor"), false)
                : new LostItem(name, ItemCategory.OTHER, description, location, currentUser(), ask("Son görülme"), "");
    }

    private static Item askItem() {
        return ITEMS.get(Integer.parseInt(ask("İlan sırası (listedeki numara)")) - 1);
    }

    private static User currentUser() {
        // Giriş yapılmadıysa da istek gönderilebilsin ki server'ın reddettiği görülsün.
        return me != null ? me : new User("Giriş yok", "-", "-@-", "");
    }

    private static String ask(String question) {
        System.out.print(question + ": ");
        return INPUT.hasNextLine() ? INPUT.nextLine().trim() : "0";
    }
}
