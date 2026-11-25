package cn.edu.qhucraft.cart.persistence.row;

/**
 * SKU + 商品快照读取结果。使用可变 JavaBean 以便 MyBatis 默认映射。
 */
public class SkuSnapshotRow {

    private Long skuId;
    private Long productId;
    private String productName;
    private String specLabel;
    private String color;
    private String sizeLabel;
    private Integer capacityMl;

    public Long getSkuId() {
        return skuId;
    }

    public void setSkuId(Long skuId) {
        this.skuId = skuId;
    }

    public Long getProductId() {
        return productId;
    }

    public void setProductId(Long productId) {
        this.productId = productId;
    }

    public String getProductName() {
        return productName;
    }

    public void setProductName(String productName) {
        this.productName = productName;
    }

    public String getSpecLabel() {
        return specLabel;
    }

    public void setSpecLabel(String specLabel) {
        this.specLabel = specLabel;
    }

    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public String getSizeLabel() {
        return sizeLabel;
    }

    public void setSizeLabel(String sizeLabel) {
        this.sizeLabel = sizeLabel;
    }

    public Integer getCapacityMl() {
        return capacityMl;
    }

    public void setCapacityMl(Integer capacityMl) {
        this.capacityMl = capacityMl;
    }

    public long skuId() {
        return skuId == null ? 0L : skuId;
    }

    public long productId() {
        return productId == null ? 0L : productId;
    }
}
