package cn.edu.qhucraft.cart.persistence.row;

/**
 * 购物车行锁定结果。使用可变 JavaBean 以便 MyBatis 默认映射。
 */
public class CartLineRow {

    private Long id;
    private Long skuId;
    private Integer quantity;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getSkuId() {
        return skuId;
    }

    public void setSkuId(Long skuId) {
        this.skuId = skuId;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public long id() {
        return id == null ? 0L : id;
    }

    public long skuId() {
        return skuId == null ? 0L : skuId;
    }

    public int quantity() {
        return quantity == null ? 0 : quantity;
    }
}
