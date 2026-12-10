package com.kkudaero.server.domain.order.service;

import java.util.List;
import java.util.Optional;

import com.kkudaero.server.domain.notification.entity.NotificationSituation;
import com.kkudaero.server.domain.notification.entity.NotificationType;
import com.kkudaero.server.domain.notification.service.NotificationService;
import com.kkudaero.server.domain.notification.service.NotificationSettingService;
import com.kkudaero.server.domain.order.dto.OrderListResponse;
import com.kkudaero.server.domain.order.dto.OrderRequest;
import com.kkudaero.server.domain.order.dto.OrderResponse;
import com.kkudaero.server.domain.order.entity.CombinedTaxationKey;
import com.kkudaero.server.domain.order.entity.Order;
import com.kkudaero.server.domain.order.entity.OrderStatus;
import com.kkudaero.server.domain.order.error.OrderErrorCode;
import com.kkudaero.server.domain.order.repository.OrderRepository;
import com.kkudaero.server.global.error.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OrderService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private static final String SAME_SUPPLIER_MESSAGE_FORMAT =
            "'%s' 주문과 수취인, 해외 판매자, 구매일이 같은 주문이 %d건 더 있습니다. "
                    + "합산과세될 수 있으니 확인하세요.";
    private static final String POSSIBLY_SAME_SUPPLIER_MESSAGE_FORMAT =
            "'%s' 주문과 수취인, 구매처, 구매일이 같은 주문이 %d건 더 있습니다. "
                    + "해외 판매자까지 같으면 합산과세될 수 있으니 확인하세요.";

    private final OrderRepository orderRepository;
    private final NotificationService notificationService;
    private final NotificationSettingService notificationSettingService;

    @Transactional
    public OrderResponse createOrder(Long sellerId, OrderRequest request) {
        Order order = orderRepository.save(Order.create(sellerId, request.toDetails()));
        findCombinedTaxationMatch(order).ifPresent(match -> createCombinedTaxationWarning(order, match));
        return OrderResponse.from(order);
    }

    @Transactional(readOnly = true)
    public OrderListResponse getOrders(Long sellerId, OrderStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, NEWEST_FIRST);
        Slice<Order> orders = status == null
                ? orderRepository.findBySellerId(sellerId, pageable)
                : orderRepository.findBySellerIdAndStatus(sellerId, status, pageable);
        return OrderListResponse.from(orders);
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(Long sellerId, Long orderId) {
        return OrderResponse.from(findOwnOrder(sellerId, orderId));
    }

    @Transactional
    public OrderResponse updateOrder(Long sellerId, Long orderId, OrderRequest request) {
        Order order = findOwnOrder(sellerId, orderId);
        Optional<CombinedTaxationMatch> previousMatch = findCombinedTaxationMatch(order);
        order.update(request.toDetails());
        orderRepository.saveAndFlush(order);
        findCombinedTaxationMatch(order)
                .filter(match -> !previousMatch.equals(Optional.of(match)))
                .ifPresent(match -> createCombinedTaxationWarning(order, match));
        return OrderResponse.from(order);
    }

    @Transactional
    public OrderResponse updateOrderStatus(Long sellerId, Long orderId, OrderStatus status) {
        Order order = findOwnOrder(sellerId, orderId);
        order.updateStatus(status);
        return OrderResponse.from(orderRepository.saveAndFlush(order));
    }

    @Transactional
    public void deleteOrder(Long sellerId, Long orderId) {
        orderRepository.delete(findOwnOrder(sellerId, orderId));
    }

    private Optional<CombinedTaxationMatch> findCombinedTaxationMatch(Order order) {
        return order.findCombinedTaxationKey().flatMap(key -> findCombinedTaxationMatch(order, key));
    }

    private Optional<CombinedTaxationMatch> findCombinedTaxationMatch(Order order, CombinedTaxationKey key) {
        List<CombinedTaxationKey> otherKeys = orderRepository
                .findBySellerIdAndPurchaseDateAndPurchaseSource(
                        order.getSellerId(), key.purchaseDate(), key.purchaseSource()
                )
                .stream()
                .filter(other -> !other.getId().equals(order.getId()))
                .flatMap(other -> other.findCombinedTaxationKey().stream())
                .toList();
        long sameSupplierCount = otherKeys.stream().filter(key::isSameSupplier).count();
        if (sameSupplierCount > 0) {
            return Optional.of(new CombinedTaxationMatch(key, true, sameSupplierCount));
        }
        long possiblySameSupplierCount = otherKeys.stream().filter(key::isPossiblySameSupplier).count();
        return possiblySameSupplierCount > 0
                ? Optional.of(new CombinedTaxationMatch(key, false, possiblySameSupplierCount))
                : Optional.empty();
    }

    private void createCombinedTaxationWarning(Order order, CombinedTaxationMatch match) {
        Long sellerId = order.getSellerId();
        if (!notificationSettingService.isSituationEnabled(sellerId, NotificationSituation.COMBINED_TAXATION)) {
            return;
        }
        String format = match.isSameSupplier() ? SAME_SUPPLIER_MESSAGE_FORMAT : POSSIBLY_SAME_SUPPLIER_MESSAGE_FORMAT;
        notificationService.createNotification(
                sellerId,
                order.getId(),
                NotificationType.COMBINED_TAXATION_WARNING,
                format.formatted(order.getProductName(), match.otherOrderCount())
        );
    }

    private Order findOwnOrder(Long sellerId, Long orderId) {
        return orderRepository.findByIdAndSellerId(orderId, sellerId)
                .orElseThrow(() -> new BusinessException(OrderErrorCode.ORDER_NOT_FOUND));
    }

    private record CombinedTaxationMatch(
            CombinedTaxationKey key,
            boolean isSameSupplier,
            long otherOrderCount
    ) {
    }
}
