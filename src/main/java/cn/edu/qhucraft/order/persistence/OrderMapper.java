package cn.edu.qhucraft.order.persistence;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.springframework.context.annotation.Profile;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
@Profile("mysql")
public interface OrderMapper {

    String ORDER_COLS = "id, user_id, order_no, idempotency_key, request_hash, status, total_amount, "
            + "contact_name, contact_phone, customer_note, payment_mode, paid_amount, paid_at, paid_by, "
            + "completed_at, cancelled_at, cancel_reason, created_at, updated_at";

    @Select("SELECT " + ORDER_COLS + " FROM mall_order WHERE user_id = #{userId} AND order_no = #{orderNo}")
    OrderRow findMineByNo(@Param("userId") long userId, @Param("orderNo") String orderNo);

    @Select("SELECT " + ORDER_COLS + " FROM mall_order WHERE order_no = #{orderNo}")
    OrderRow findByNo(@Param("orderNo") String orderNo);

    @Select("SELECT " + ORDER_COLS + " FROM mall_order WHERE id = #{id}")
    OrderRow findById(@Param("id") long id);

    @Select("SELECT " + ORDER_COLS + " FROM mall_order WHERE user_id = #{userId} AND idempotency_key = #{key}")
    OrderRow findByRequest(@Param("userId") long userId, @Param("key") String key);

    @Select("<script>SELECT " + ORDER_COLS + " FROM mall_order WHERE user_id = #{userId}"
            + "<if test='status != null and status != \"\"'> AND status = #{status}</if>"
            + " ORDER BY created_at DESC, id DESC LIMIT #{size} OFFSET #{offset}</script>")
    List<OrderRow> listMine(@Param("userId") long userId, @Param("status") String status,
                            @Param("offset") long offset, @Param("size") int size);

    @Select("<script>SELECT COUNT(*) FROM mall_order WHERE user_id = #{userId}"
            + "<if test='status != null and status != \"\"'> AND status = #{status}</if></script>")
    long countMine(@Param("userId") long userId, @Param("status") String status);

    @Select("<script>SELECT o.id, o.user_id, o.order_no, o.idempotency_key, o.request_hash, o.status, o.total_amount, "
            + "o.contact_name, o.contact_phone, o.customer_note, o.payment_mode, o.paid_amount, o.paid_at, o.paid_by, "
            + "o.completed_at, o.cancelled_at, o.cancel_reason, o.created_at, o.updated_at "
            + "FROM mall_order o WHERE "
            + "<if test='pointId != null'>EXISTS (SELECT 1 FROM pickup_reservation r JOIN pickup_slot s ON s.id = r.slot_id "
            + "WHERE r.order_id = o.id AND s.point_id = #{pointId})</if>"
            + "<if test='pointId == null'>1=1</if>"
            + "<if test='status != null and status != \"\"'> AND o.status = #{status}</if>"
            + " ORDER BY o.created_at DESC, o.id DESC LIMIT #{size} OFFSET #{offset}</script>")
    List<OrderRow> listForStaff(@Param("pointId") Long pointId, @Param("status") String status,
                                @Param("offset") long offset, @Param("size") int size);

    @Select("<script>SELECT COUNT(*) FROM mall_order o WHERE "
            + "<if test='pointId != null'>EXISTS (SELECT 1 FROM pickup_reservation r JOIN pickup_slot s ON s.id = r.slot_id "
            + "WHERE r.order_id = o.id AND s.point_id = #{pointId})</if>"
            + "<if test='pointId == null'>1=1</if>"
            + "<if test='status != null and status != \"\"'> AND o.status = #{status}</if></script>")
    long countForStaff(@Param("pointId") Long pointId, @Param("status") String status);

    @Select("SELECT id, order_id, sku_id, product_name_snapshot, sku_spec_snapshot, image_url_snapshot, "
            + "unit_price, quantity, line_amount FROM order_item WHERE order_id = #{orderId} ORDER BY id")
    List<OrderItemRow> items(@Param("orderId") long orderId);

    @Select("SELECT r.slot_id AS slot_id, r.pickup_code AS pickup_code, r.status AS status, "
            + "s.point_id AS point_id, r.point_name_snapshot AS point_name, r.point_address_snapshot AS point_address, "
            + "r.starts_at_snapshot AS starts_at, r.ends_at_snapshot AS ends_at "
            + "FROM pickup_reservation r JOIN pickup_slot s ON s.id = r.slot_id WHERE r.order_id = #{orderId}")
    OrderReservationRow reservation(@Param("orderId") long orderId);

    @Select("SELECT event_type, from_status, to_status, old_slot_id, new_slot_id, reason, created_at "
            + "FROM order_event WHERE order_id = #{orderId} ORDER BY created_at, id")
    List<OrderEventRow> events(@Param("orderId") long orderId);

    // ---- write methods (order-owned) ----

    @Select("SELECT " + ORDER_COLS + " FROM mall_order WHERE order_no = #{orderNo} FOR UPDATE")
    OrderRow lockByNo(@Param("orderNo") String orderNo);

    @Select("SELECT " + ORDER_COLS + " FROM mall_order WHERE id = #{id} FOR UPDATE")
    OrderRow lockById(@Param("id") long id);

    @Select("SELECT " + ORDER_COLS + " FROM mall_order WHERE user_id = #{userId} AND idempotency_key = #{key} FOR UPDATE")
    OrderRow lockByRequest(@Param("userId") long userId, @Param("key") String key);

    @Insert("INSERT INTO mall_order (order_no, user_id, idempotency_key, request_hash, status, total_amount, "
            + "contact_name, contact_phone, customer_note, payment_mode) VALUES (#{orderNo}, #{userId}, "
            + "#{idempotencyKey}, #{requestHash}, 'PLACED', #{totalAmount}, #{contactName}, #{contactPhone}, "
            + "#{customerNote}, 'PAY_AT_PICKUP')")
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "id")
    int insertOrder(OrderRow row);

    @Insert("INSERT INTO order_item (order_id, sku_id, product_name_snapshot, sku_spec_snapshot, "
            + "image_url_snapshot, unit_price, quantity) VALUES (#{orderId}, #{skuId}, #{productNameSnapshot}, "
            + "#{skuSpecSnapshot}, #{imageUrlSnapshot}, #{unitPrice}, #{quantity})")
    int insertItem(OrderItemRow item);

    @Insert("INSERT INTO order_event (order_id, actor_id, event_type, from_status, to_status, old_slot_id, "
            + "new_slot_id, reason, created_at) VALUES (#{orderId}, #{actorId}, #{type}, #{fromStatus}, "
            + "#{toStatus}, #{oldSlotId}, #{newSlotId}, #{reason}, #{now})")
    int insertEvent(@Param("orderId") long orderId, @Param("actorId") Long actorId, @Param("type") String type,
                    @Param("fromStatus") String fromStatus, @Param("toStatus") String toStatus,
                    @Param("oldSlotId") Long oldSlotId, @Param("newSlotId") Long newSlotId,
                    @Param("reason") String reason, @Param("now") LocalDateTime now);

    @Update("UPDATE mall_order SET status = 'READY' WHERE id = #{id} AND status = 'PLACED'")
    int setReady(@Param("id") long id);

    @Update("UPDATE mall_order SET status = 'CANCELLED', cancelled_at = #{now}, cancel_reason = #{reason} "
            + "WHERE id = #{id} AND status IN ('PLACED','READY')")
    int setCancelled(@Param("id") long id, @Param("reason") String reason, @Param("now") LocalDateTime now);

    @Update("UPDATE mall_order SET status = 'COMPLETED', paid_amount = total_amount, paid_at = #{now}, "
            + "paid_by = #{actorId}, completed_at = #{now} WHERE id = #{id} AND status = 'READY'")
    int setCompleted(@Param("id") long id, @Param("actorId") long actorId, @Param("now") LocalDateTime now);
}
