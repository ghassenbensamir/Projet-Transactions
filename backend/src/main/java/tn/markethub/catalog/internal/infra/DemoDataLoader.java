package tn.markethub.catalog.internal.infra;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tn.markethub.catalog.internal.service.CatalogModels.CategoryView;
import tn.markethub.catalog.internal.service.CatalogModels.RentalItemView;
import tn.markethub.catalog.internal.service.CatalogModels.ShopView;
import tn.markethub.catalog.internal.service.CatalogService;
import tn.markethub.identity.UserAdminService;
import tn.markethub.identity.UserInfo;
import tn.markethub.identity.UserRole;
import tn.markethub.identity.UserStatus;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Seeds demonstration accounts, a shop, products and rental items when the "demo" profile is active.
 */
@Component
@Profile("demo")
public class DemoDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataLoader.class);
    private static final String DEMO_PASSWORD = "Demo1234!";

    private final UserAdminService userAdminService;
    private final CatalogService catalogService;

    public DemoDataLoader(UserAdminService userAdminService, CatalogService catalogService) {
        this.userAdminService = userAdminService;
        this.catalogService = catalogService;
    }

    @Override
    public void run(ApplicationArguments args) {
        Map<String, UserInfo> existing = userAdminService.list().stream()
                .collect(Collectors.toMap(UserInfo::email, Function.identity(), (a, b) -> a));
        UserInfo buyer = ensureUser(existing, "buyer@markethub.local", "Acheteur Démo", Set.of(UserRole.BUYER));
        UserInfo seller = ensureUser(existing, "seller@markethub.local", "Vendeur Démo",
                Set.of(UserRole.SELLER, UserRole.BUYER));
        UserInfo lender = ensureUser(existing, "lender@markethub.local", "Loueur Démo",
                Set.of(UserRole.LENDER, UserRole.BUYER));

        ShopView shop = catalogService.myShops(seller.id()).stream().findFirst()
                .orElseGet(() -> catalogService.createShop(seller.id(), "Boutique Démo",
                        "Produits de démonstration pour MarketHub"));

        List<CategoryView> categories = catalogService.categories();
        Map<String, CategoryView> bySlug = categories.stream()
                .collect(Collectors.toMap(CategoryView::slug, Function.identity(), (a, b) -> a));
        UUID electronics = categoryId(bySlug, "electronique");
        UUID home = categoryId(bySlug, "maison");
        UUID sport = categoryId(bySlug, "sport");
        UUID tools = categoryId(bySlug, "outils");

        ensureProduct(seller.id(), shop.id(), electronics, "Casque audio sans fil",
                "Casque Bluetooth à réduction de bruit, autonomie 30 heures.", 7990, 10);
        ensureProduct(seller.id(), shop.id(), electronics, "Montre connectée",
                "Montre connectée étanche avec suivi d'activité.", 14900, 5);
        ensureProduct(seller.id(), shop.id(), home, "Lampe de chevet design",
                "Lampe LED à intensité réglable pour la chambre.", 3490, 20);
        ensureProduct(seller.id(), shop.id(), sport, "Ballon de football",
                "Ballon officiel taille 5, toutes surfaces.", 2490, 15);

        ensureRentalItem(lender.id(), electronics, "Appareil photo reflex",
                "Reflex 24 Mpx avec objectif 18-55 mm, sac inclus.", 2500, 30000);
        ensureRentalItem(lender.id(), sport, "Tente de camping 2 places",
                "Tente légère 2 places, montage rapide, housse incluse.", 1500, 10000);
        ensureRentalItem(lender.id(), tools, "Perceuse sans fil",
                "Perceuse-visseuse 18 V avec deux batteries et coffret.", 1200, 8000);
        log.info("Demo data ready: buyer/seller/lender accounts with password {}", DEMO_PASSWORD);
    }

    private UserInfo ensureUser(Map<String, UserInfo> existing, String email, String name, Set<UserRole> roles) {
        UserInfo user = existing.get(email);
        if (user != null) {
            return user;
        }
        UserInfo created = userAdminService.create(new UserAdminService.CreateUserCommand(
                email, name, DEMO_PASSWORD, roles, UserStatus.ACTIVE));
        existing.put(email, created);
        return created;
    }

    private UUID categoryId(Map<String, CategoryView> bySlug, String slug) {
        CategoryView category = bySlug.get(slug);
        return category == null ? null : category.id();
    }

    private void ensureProduct(UUID sellerId, UUID shopId, UUID categoryId, String title,
                               String description, long priceCents, int stock) {
        boolean exists = catalogService.sellerProducts(sellerId).stream()
                .anyMatch(p -> p.title().equals(title));
        if (!exists) {
            catalogService.createProduct(sellerId, shopId, categoryId, title, description, priceCents, stock, null);
        }
    }

    private void ensureRentalItem(UUID lenderId, UUID categoryId, String title,
                                  String description, long dailyPriceCents, long depositCents) {
        boolean exists = catalogService.myRentalItems(lenderId).stream()
                .anyMatch(i -> i.title().equals(title));
        if (!exists) {
            catalogService.createRentalItem(lenderId, categoryId, title, description,
                    dailyPriceCents, depositCents, null);
        }
    }
}
