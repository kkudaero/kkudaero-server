package com.kkudaero.server.domain.order.service;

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

    private static final String COMBINED_TAXATION_MESSAGE_FORMAT =
            "'%s' 주문과 수취인, 구매처, 구매일이 같은 주문이 %d건 더 있습니다. "
                    + "해외 판매자까지 같으면 합산과세될 수 있으니 확인하세요.";

    private final OrderRepository orderRepository;
    private final NotificationService notificationService;
    private final NotificationSettingService notificationSettingService;

    @Transactional
    public OrderResponse createOrder(Long sellerId, OrderRequest request) {
        Order order = orderRepository.save(Order.create(sellerId, request.toDetails()));
        order.findCombinedTaxationKey().ifPresent(key -> createCombinedTaxationWarning(order, key));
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
        Optional<CombinedTaxationKey> previousKey = order.findCombinedTaxationKey();
        order.update(request.toDetails());
        orderRepository.saveAndFlush(order);
        order.findCombinedTaxationKey()
                .filter(key -> !previousKey.equals(Optional.of(key)))
                .ifPresent(key -> createCombinedTaxationWarning(order, key));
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

    private void createCombinedTaxationWarning(Order order, CombinedTaxationKey key) {
        Long sellerId = order.getSellerId();
        long otherOrderCount = orderRepository
                .findBySellerIdAndPurchaseDateAndPurchaseSource(sellerId, key.purchaseDate(), key.purchaseSource())
                .stream()
                .filter(other -> !other.getId().equals(order.getId()))
                .filter(other -> other.findCombinedTaxationKey().equals(Optional.of(key)))
                .count();
        if (otherOrderCount == 0
                || !notificationSettingService.isSituationEnabled(sellerId, NotificationSituation.COMBINED_TAXATION)) {
            return;
        }
        notificationService.createNotification(
                sellerId,
                order.getId(),
                NotificationType.COMBINED_TAXATION_WARNING,
                COMBINED_TAXATION_MESSAGE_FORMAT.formatted(order.getProductName(), otherOrderCount)
        );
    }

    private Order findOwnOrder(Long sellerId, Long orderId) {
        return orderRepository.findByIdAndSellerId(orderId, sellerId)
                .orElseThrow(() -> new BusinessException(OrderErrorCode.ORDER_NOT_FOUND));
    }
}
