package cn.edu.qhucraft.config;

import cn.edu.qhucraft.catalog.application.InventoryPort;
import cn.edu.qhucraft.common.NotImplementedFeature;
import cn.edu.qhucraft.auth.ActorDirectory;
import cn.edu.qhucraft.order.application.OrderCartPort;
import cn.edu.qhucraft.order.application.OrderCommands;
import cn.edu.qhucraft.order.application.OrderDtos.CancelRequest;
import cn.edu.qhucraft.order.application.OrderDtos.CreateOrderRequest;
import cn.edu.qhucraft.order.application.OrderDtos.CreateOutcome;
import cn.edu.qhucraft.order.application.OrderDtos.OrderView;
import cn.edu.qhucraft.order.application.OrderDtos.ReservationRequest;
import cn.edu.qhucraft.order.application.OrderDtos.VerifyPickupRequest;
import cn.edu.qhucraft.order.application.OrderPickupPort;
import cn.edu.qhucraft.order.application.TransactionalOrderCommands;
import cn.edu.qhucraft.order.persistence.OrderMapper;
import cn.edu.qhucraft.pickup.application.PickupPolicy;
import cn.edu.qhucraft.pickup.application.SlotCapacityPort;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.transaction.PlatformTransactionManager;

import java.time.Clock;

/**
 * Wires the order coordinator lazily so mysql startup succeeds while teammate
 * adapters are absent. Missing adapters surface as 501 at command time.
 */
@Configuration
@Profile("mysql")
public class OrderCommandConfiguration {

    @Bean
    public OrderCommands orderCommands(OrderMapper mapper, ActorDirectory actors, Clock clock,
                                       PlatformTransactionManager txManager,
                                       ObjectProvider<InventoryPort> inventory,
                                       ObjectProvider<SlotCapacityPort> capacity,
                                       ObjectProvider<PickupPolicy> policy,
                                       ObjectProvider<OrderCartPort> cart,
                                       ObjectProvider<OrderPickupPort> pickup) {
        return new LazyOrderCommands(mapper, actors, clock, txManager, inventory, capacity, policy, cart, pickup);
    }

    private static final class LazyOrderCommands implements OrderCommands {
        private final OrderMapper mapper;
        private final ActorDirectory actors;
        private final Clock clock;
        private final PlatformTransactionManager txManager;
        private final ObjectProvider<InventoryPort> inventory;
        private final ObjectProvider<SlotCapacityPort> capacity;
        private final ObjectProvider<PickupPolicy> policy;
        private final ObjectProvider<OrderCartPort> cart;
        private final ObjectProvider<OrderPickupPort> pickup;

        LazyOrderCommands(OrderMapper mapper, ActorDirectory actors, Clock clock,
                          PlatformTransactionManager txManager, ObjectProvider<InventoryPort> inventory,
                          ObjectProvider<SlotCapacityPort> capacity, ObjectProvider<PickupPolicy> policy,
                          ObjectProvider<OrderCartPort> cart, ObjectProvider<OrderPickupPort> pickup) {
            this.mapper = mapper;
            this.actors = actors;
            this.clock = clock;
            this.txManager = txManager;
            this.inventory = inventory;
            this.capacity = capacity;
            this.policy = policy;
            this.cart = cart;
            this.pickup = pickup;
        }

        private TransactionalOrderCommands delegate() {
            InventoryPort inv = inventory.getIfAvailable();
            OrderCartPort crt = cart.getIfAvailable();
            if (inv == null || crt == null) {
                throw new NotImplementedFeature("WRH", "订单库存/购物车接入");
            }
            SlotCapacityPort cap = capacity.getIfAvailable();
            PickupPolicy pol = policy.getIfAvailable();
            OrderPickupPort pk = pickup.getIfAvailable();
            if (cap == null || pol == null || pk == null) {
                throw new NotImplementedFeature("MZC", "订单时段/预约接入");
            }
            return new TransactionalOrderCommands(mapper, actors, inv, cap, pol, crt, pk, txManager, clock);
        }

        @Override
        public OrderView create(long userId, String idempotencyKey, CreateOrderRequest request) {
            return delegate().create(userId, idempotencyKey, request);
        }

        @Override
        public CreateOutcome createWithOutcome(long userId, String idempotencyKey, CreateOrderRequest request) {
            return delegate().createWithOutcome(userId, idempotencyKey, request);
        }

        @Override
        public OrderView cancel(long userId, String orderNo, CancelRequest request) {
            return delegate().cancel(userId, orderNo, request);
        }

        @Override
        public OrderView reschedule(long userId, String orderNo, ReservationRequest request) {
            return delegate().reschedule(userId, orderNo, request);
        }

        @Override
        public OrderView markReady(long actorId, String orderNo) {
            return delegate().markReady(actorId, orderNo);
        }

        @Override
        public OrderView cancelByStaff(long actorId, String orderNo, CancelRequest request) {
            return delegate().cancelByStaff(actorId, orderNo, request);
        }

        @Override
        public OrderView verify(long actorId, VerifyPickupRequest request) {
            return delegate().verify(actorId, request);
        }
    }
}
