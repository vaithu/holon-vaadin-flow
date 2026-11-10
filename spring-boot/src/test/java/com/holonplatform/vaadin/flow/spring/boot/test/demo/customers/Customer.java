package com.holonplatform.vaadin.flow.spring.boot.test.demo.customers;

import java.text.NumberFormat;
import java.util.Locale;

import com.holonplatform.core.i18n.Caption;

import com.iyensoft.vaadin.flow.components.StatusBadge;

/**
 * Customer bean for the Acme CRM mockup demo.
 */
public class Customer {

	private String id;
	@Caption("Customer #")
	private String number;
	@Caption("Legal name")
	private String name;
	@Caption("Display name")
	private String brand;
	private String tradingAs;
	@Caption("DUNS")
	private String duns;
	private boolean starred;
	private String street;
	private String postalCode;
	private String city;
	@Caption("State / Region")
	private String state;
	private String country;
	private String region;
	private String area;
	@Caption("VAT / Tax ID")
	private String vat;
	private String tier;
	private String owner;
	private double openAr;
	private int openOrders;
	private double arr;
	private String status;
	private String statusText;
	private String lastActivity;
	private String industry;
	private String paymentTerms;
	@Caption("SEPA mandate")
	private String sepaMandate;
	private String source;
	private String website;
	private int contacts;

	public Customer() {
	}

	public Customer(String id, String name, boolean starred, String city, String country, String region, String area, String vat,
			String tier, String owner, double openAr, int openOrders, double arr, String status, String statusText, String lastActivity,
			String industry, int contacts) {
		this.id = id;
		this.number = "C-2026-" + String.format("%04d", Integer.parseInt(id));
		this.name = name;
		this.starred = starred;
		this.street = "Landsberger Straße " + (100 + Integer.parseInt(id) * 13);
		this.postalCode = String.valueOf(81000 + Integer.parseInt(id) * 11);
		this.city = city;
		this.country = country;
		this.region = region;
		this.area = area;
		this.vat = vat;
		this.tier = tier;
		this.owner = owner;
		this.openAr = openAr;
		this.openOrders = openOrders;
		this.arr = arr;
		this.status = status;
		this.statusText = statusText;
		this.lastActivity = lastActivity;
		this.industry = industry;
		this.paymentTerms = "Net 30";
		this.sepaMandate = vat.replaceAll("[^A-Z0-9]", "");
		this.source = "Inbound · referral";
		this.website = "https://" + name.toLowerCase(Locale.ROOT).split(" ")[0].replaceAll("[^a-z]", "") + ".com";
		this.contacts = contacts;
		this.brand = getShortName();
		this.duns = "31-" + (700 + Integer.parseInt(id)) + "-9912";
	}

	public String getDisplayName() {
		return starred ? name + " ★" : name;
	}

	/** Name without the legal-form suffix ({@code SE}, {@code AG}, ...). */
	public String getShortName() {
		return name == null ? "" : name.replaceAll(" (SE|AG|AB|BV|Ltd|Inc|Pte|s\\.r\\.o\\.)$", "");
	}

	public String getLocation() {
		return region + " · " + area;
	}

	public String getInitials() {
		String[] w = (name == null ? "" : name.trim()).split("\\s+");
		if (w[0].isEmpty()) {
			return "?";
		}
		return (w[0].substring(0, 1) + (w.length > 1 ? w[1].substring(0, 1) : w[0].substring(Math.min(1, w[0].length() - 1), Math.min(2, w[0].length())))).toUpperCase(Locale.ROOT);
	}

	public String getOpenArPlain() {
		return plain(openAr);
	}

	public String getArrPlain() {
		return arr == 0 ? "—" : plain(arr);
	}

	public String getTierText() {
		return "Prospect".equals(tier) ? tier : "★ " + tier;
	}

	static String plain(double value) {
		return NumberFormat.getIntegerInstance(Locale.US).format(value);
	}

	public String getOpenArText() {
		return money(openAr);
	}

	public String getArrText() {
		return money(arr);
	}

	public StatusBadge.Variant getStatusVariant() {
		return switch (status) {
		case "Active" -> StatusBadge.Variant.SUCCESS;
		case "Overdue" -> StatusBadge.Variant.WARNING;
		case "Churn-risk" -> StatusBadge.Variant.DANGER;
		case "Trial" -> StatusBadge.Variant.VIOLET;
		case "Onboarding" -> StatusBadge.Variant.INFO;
		default -> StatusBadge.Variant.WARNING;
		};
	}

	public static String money(double value) {
		if (value >= 1_000_000) {
			return String.format(Locale.ROOT, "€%.2fM", value / 1_000_000);
		}
		if (value >= 1_000) {
			return String.format(Locale.ROOT, "€%.1fK", value / 1_000);
		}
		return String.format(Locale.ROOT, "€%.0f", value);
	}

	public String getId() { return id; }
	public void setId(String id) { this.id = id; }
	public String getNumber() { return number; }
	public void setNumber(String number) { this.number = number; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public String getBrand() { return brand; }
	public void setBrand(String brand) { this.brand = brand; }
	public String getTradingAs() { return tradingAs; }
	public void setTradingAs(String tradingAs) { this.tradingAs = tradingAs; }
	public String getDuns() { return duns; }
	public void setDuns(String duns) { this.duns = duns; }
	public String getState() { return state; }
	public void setState(String state) { this.state = state; }
	public boolean isStarred() { return starred; }
	public void setStarred(boolean starred) { this.starred = starred; }
	public String getStreet() { return street; }
	public void setStreet(String street) { this.street = street; }
	public String getPostalCode() { return postalCode; }
	public void setPostalCode(String postalCode) { this.postalCode = postalCode; }
	public String getCity() { return city; }
	public void setCity(String city) { this.city = city; }
	public String getCountry() { return country; }
	public void setCountry(String country) { this.country = country; }
	public String getArea() { return area; }
	public void setArea(String area) { this.area = area; }
	public String getStatusText() { return statusText != null ? statusText : status; }
	public void setStatusText(String statusText) { this.statusText = statusText; }
	public String getRegion() { return region; }
	public void setRegion(String region) { this.region = region; }
	public String getVat() { return vat; }
	public void setVat(String vat) { this.vat = vat; }
	public String getTier() { return tier; }
	public void setTier(String tier) { this.tier = tier; }
	public String getOwner() { return owner; }
	public void setOwner(String owner) { this.owner = owner; }
	public double getOpenAr() { return openAr; }
	public void setOpenAr(double openAr) { this.openAr = openAr; }
	public int getOpenOrders() { return openOrders; }
	public void setOpenOrders(int openOrders) { this.openOrders = openOrders; }
	public double getArr() { return arr; }
	public void setArr(double arr) { this.arr = arr; }
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public String getLastActivity() { return lastActivity; }
	public void setLastActivity(String lastActivity) { this.lastActivity = lastActivity; }
	public String getIndustry() { return industry; }
	public void setIndustry(String industry) { this.industry = industry; }
	public String getPaymentTerms() { return paymentTerms; }
	public void setPaymentTerms(String paymentTerms) { this.paymentTerms = paymentTerms; }
	public String getSepaMandate() { return sepaMandate; }
	public void setSepaMandate(String sepaMandate) { this.sepaMandate = sepaMandate; }
	public String getSource() { return source; }
	public void setSource(String source) { this.source = source; }
	public String getWebsite() { return website; }
	public void setWebsite(String website) { this.website = website; }
	public int getContacts() { return contacts; }
	public void setContacts(int contacts) { this.contacts = contacts; }
}
