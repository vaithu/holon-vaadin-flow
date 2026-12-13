package com.holonplatform.vaadin.flow.demo.jewellery;

import java.io.Serializable;
import java.math.BigDecimal;

/** Sample stock bean, not a persistent inventory entity. */
public final class JewelleryPiece implements Serializable {

    private String id;
    private String name;
    private String category;
    private String purity;
    private BigDecimal weight;
    private BigDecimal price;
    private String status;
    private String image;

    public JewelleryPiece() {
    }

    public JewelleryPiece(String id, String name, String category, String purity, String weight,
            String price, String status, String image) {
        this.id = id;
        this.name = name;
        this.category = category;
        this.purity = purity;
        this.weight = new BigDecimal(weight);
        this.price = new BigDecimal(price);
        this.status = status;
        this.image = image;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public String getPurity() { return purity; }
    public BigDecimal getWeight() { return weight; }
    public BigDecimal getPrice() { return price; }
    public String getStatus() { return status; }
    public String getImage() { return image; }
    public void setId(String id) { this.id = id; }
    public void setName(String name) { this.name = name; }
    public void setCategory(String category) { this.category = category; }
    public void setPurity(String purity) { this.purity = purity; }
    public void setWeight(BigDecimal weight) { this.weight = weight; }
    public void setPrice(BigDecimal price) { this.price = price; }
    public void setStatus(String status) { this.status = status; }
    public void setImage(String image) { this.image = image; }

    public BigDecimal metalValue() {
        return weight.multiply(new BigDecimal("92")).setScale(2);
    }

    public BigDecimal craftsmanshipValue() {
        return price.subtract(metalValue());
    }

    public String description() {
        return purity + " gold / " + weight.stripTrailingZeros().toPlainString() + " g";
    }
}
