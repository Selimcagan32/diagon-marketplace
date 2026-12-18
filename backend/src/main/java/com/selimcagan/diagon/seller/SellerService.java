package com.selimcagan.diagon.seller;

import com.selimcagan.diagon.common.api.PageResponse;
import com.selimcagan.diagon.common.exception.BusinessException;
import com.selimcagan.diagon.common.exception.NotFoundException;
import com.selimcagan.diagon.common.security.CurrentUser;
import com.selimcagan.diagon.identity.UserRoleApi;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Satıcı başvurusu iş kuralları: kullanıcı başvurur, admin onaylar ya da reddeder.
 * Onayda kullanıcıya Keycloak'ta "seller" rolü atanır.
 */
@Service
public class SellerService implements SellerApi {

    static final String SELLER_ROLE = "seller";

    private static final int MAX_PAGE_SIZE = 50;

    private final SellerRepository sellerRepository;
    private final UserRoleApi userRoleApi;

    public SellerService(SellerRepository sellerRepository, UserRoleApi userRoleApi) {
        this.sellerRepository = sellerRepository;
        this.userRoleApi = userRoleApi;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, String> findStoreNames(Collection<UUID> sellerIds) {
        if (sellerIds.isEmpty()) {
            return Map.of();
        }
        return sellerRepository.findAllById(sellerIds).stream()
                .collect(Collectors.toMap(Seller::getId, Seller::getStoreName));
    }

    @Override
    @Transactional(readOnly = true)
    public long countApproved() {
        return sellerRepository.countByStatus(SellerStatus.APPROVED);
    }

    @Override
    @Transactional(readOnly = true)
    public List<StoreResponse> findApprovedStores() {
        return sellerRepository.findAllByStatusOrderByStoreNameAsc(SellerStatus.APPROVED).stream()
                .map(StoreResponse::from)
                .toList();
    }

    /** Herkese açık mağaza listesi; official true ise yalnız resmî mağazalar. */
    @Transactional(readOnly = true)
    public List<StoreResponse> listStores(boolean officialOnly) {
        return findApprovedStores().stream()
                .filter(store -> !officialOnly || store.official())
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<StoreSummary> findStore(UUID sellerId) {
        return sellerRepository.findById(sellerId)
                .map(seller -> new StoreSummary(seller.getStoreName(), seller.getSlug(), seller.isOfficial(),
                        seller.getLogoUrl()));
    }

    /**
     * İlk başvuruda yeni kayıt açar; reddedilmiş kullanıcı aynı kayıt üzerinden yeniden başvurur.
     * Bekleyen ya da onaylanmış başvurusu olan kullanıcı tekrar başvuramaz (Seller.reapply kontrol eder).
     */
    @Transactional
    public SellerResponse apply(CurrentUser user, SellerApplicationRequest request) {
        UUID userId = user.id();
        // "Koçtaş" ile "Koctas" farklı adlardır ama aynı adrese düşer; ikisi de alınmış sayılır.
        if (sellerRepository.existsByStoreNameIgnoreCaseAndIdNot(request.storeName(), userId)
                || sellerRepository.existsBySlugAndIdNot(Seller.slugOf(request.storeName()), userId)) {
            throw storeNameTaken();
        }

        Seller seller = sellerRepository.findById(userId)
                .map(existing -> {
                    existing.reapply(request.storeName(), request.description(), request.phone());
                    return existing;
                })
                .orElseGet(() -> new Seller(userId, request.storeName(), request.description(), request.phone()));
        seller.recordApplicant(fullName(user), user.email());

        try {
            // Hemen yazılır ki benzersizlik ihlali burada yakalanıp anlamlı bir hataya çevrilebilsin.
            return SellerResponse.from(sellerRepository.saveAndFlush(seller));
        } catch (DataIntegrityViolationException ex) {
            // Kontrolden sonra aynı anda gelen başka bir istek aynı mağaza adını ya da aynı kullanıcıyı yazdı.
            throw storeNameTaken();
        }
    }

    /** Herkese açık mağaza bilgisi; sadece onaylanmış satıcıların mağazası görünür. */
    @Transactional(readOnly = true)
    public StoreResponse getStore(String slug) {
        return sellerRepository.findBySlugAndStatus(slug, SellerStatus.APPROVED)
                .map(StoreResponse::from)
                .orElseThrow(() -> new NotFoundException("Mağaza bulunamadı"));
    }

    /** Satıcının kendi mağazası; satıcı rolü onaylı satıcıya verildiği için kayıt hep vardır. */
    @Transactional(readOnly = true)
    public StoreResponse getOwnStore(UUID sellerId) {
        return StoreResponse.from(findApproved(sellerId));
    }

    @Transactional
    public StoreResponse updateOwnStore(UUID sellerId, StoreSettingsRequest request) {
        Seller seller = findApproved(sellerId);
        seller.updateStore(request.description(), request.city(), request.logoUrl());
        return StoreResponse.from(seller);
    }

    private Seller findApproved(UUID sellerId) {
        return sellerRepository.findById(sellerId)
                .filter(seller -> seller.getStatus() == SellerStatus.APPROVED)
                .orElseThrow(() -> new NotFoundException("Mağaza bulunamadı"));
    }

    @Transactional(readOnly = true)
    public SellerResponse getOwnApplication(UUID userId) {
        return SellerResponse.from(sellerRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Satıcı başvurunuz bulunamadı")));
    }

    @Transactional(readOnly = true)
    public PageResponse<SellerResponse> listApplications(SellerStatus status, String query, int page, int size) {
        // Bekleyenler sıra gibi en eskiden başlar; sonuçlananlarda en yenisi önce gelir.
        Sort sort = status == SellerStatus.PENDING
                ? Sort.by(Sort.Order.asc("createdAt"), Sort.Order.asc("id"))
                : Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        // "İ" dilden bağımsız küçültülünce "i" + nokta işareti olur; veritabanındaki "i" ile eşleşsin diye önce çevrilir.
        String text = query == null ? "" : query.strip().replace('İ', 'i').toLowerCase(Locale.ROOT);
        return PageResponse.from(sellerRepository.searchByStatus(status, text.isEmpty(), "%" + text + "%",
                        PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), sort))
                .map(SellerResponse::from));
    }

    @Transactional(readOnly = true)
    public SellerResponse get(UUID sellerId) {
        return SellerResponse.from(find(sellerId));
    }

    /**
     * Önce veritabanındaki durum değişir ve yazılır, sonra Keycloak'ta rol atanır.
     * Keycloak hata verirse exception transaction'ı geri alır; başvuru PENDING kalır, admin tekrar deneyebilir.
     */
    @Transactional
    public SellerResponse approve(UUID sellerId) {
        Seller seller = find(sellerId);
        seller.approve();
        flush(seller);
        userRoleApi.assignRealmRole(seller.getId(), SELLER_ROLE);
        return SellerResponse.from(seller);
    }

    @Transactional
    public SellerResponse reject(UUID sellerId, SellerRejectRequest request) {
        Seller seller = find(sellerId);
        seller.reject(request.reason());
        flush(seller);
        return SellerResponse.from(seller);
    }

    private Seller find(UUID sellerId) {
        return sellerRepository.findById(sellerId)
                .orElseThrow(() -> new NotFoundException("Satıcı başvurusu bulunamadı"));
    }

    /** İki admin aynı başvuruyu aynı anda değerlendirirse @Version ikincisini burada durdurur. */
    private void flush(Seller seller) {
        try {
            sellerRepository.saveAndFlush(seller);
        } catch (OptimisticLockingFailureException ex) {
            throw new BusinessException("SELLER_CONCURRENT_UPDATE",
                    "Başvuru başka biri tarafından değiştirildi, sayfayı yenileyin");
        }
    }

    private static BusinessException storeNameTaken() {
        return new BusinessException("STORE_NAME_TAKEN", "Bu mağaza adı kullanılıyor");
    }

    /** Token'daki ad ve soyad; ikisi de yoksa null. */
    private static String fullName(CurrentUser user) {
        String name = Stream.of(user.firstName(), user.lastName())
                .filter(part -> part != null && !part.isBlank())
                .collect(Collectors.joining(" "));
        return name.isEmpty() ? null : name;
    }
}
