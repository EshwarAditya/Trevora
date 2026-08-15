package com.trevora.app.data.model;

import android.os.Parcel;
import android.os.Parcelable;

import java.util.ArrayList;
import java.util.List;

/**
 * Model class representing a tourist place in Telangana.
 * Implements Parcelable for activity navigation.
 * Includes verified official website and official tourism department URLs.
 */
public class TouristPlace implements Parcelable {

    private String id;
    private String name;
    private String description;
    private String history;
    private List<String> interestingFacts;
    private double latitude;
    private double longitude;
    private String category; // Historical, Nature, Waterfalls, Temples, Lakes
    private String imageUrl;
    private String thumbnailUrl;
    private List<String> galleryUrls;
    private String photoCredit;
    private long imageUpdatedAt;
    private String locationName;
    private String district;
    private float rating;
    private String openingHours;
    private String entryFee;
    private String website;
    private String officialWebsite;
    private String officialTourismUrl;
    private String contact;
    private boolean isFavorite;

    public TouristPlace() {
        interestingFacts = new ArrayList<>();
        galleryUrls = new ArrayList<>();
    }

    public TouristPlace(String id, String name, String description, double latitude, double longitude,
                        String category, String imageUrl, String locationName, float rating) {
        this(id, name, description, "Historic landmark with rich Telangana heritage.", new ArrayList<>(),
                latitude, longitude, category, imageUrl, imageUrl, new ArrayList<>(),
                "Public Domain / Official Tourism", System.currentTimeMillis(), locationName, locationName,
                rating, "09:00 AM - 05:30 PM", "Free / Standard Ticket",
                "https://telanganatourism.gov.in", "https://telanganatourism.gov.in", "https://telanganatourism.gov.in",
                "+91 40 23450139", false);
    }

    public TouristPlace(String id, String name, String description,
                        double latitude, double longitude, String category,
                        String imageUrl, String thumbnailUrl, String photoCredit,
                        long imageUpdatedAt, String locationName, String district,
                        float rating, String openingHours, String entryFee,
                        String website, String contact) {
        this(id, name, description,
                description,
                new ArrayList<>(),
                latitude, longitude, category, imageUrl, thumbnailUrl,
                new ArrayList<>(),
                photoCredit, imageUpdatedAt, locationName, district,
                rating, openingHours, entryFee, website, website, "https://telanganatourism.gov.in",
                contact, false);
    }

    public TouristPlace(String id, String name, String description, String history, List<String> interestingFacts,
                        double latitude, double longitude, String category, String imageUrl, String thumbnailUrl,
                        List<String> galleryUrls, String photoCredit, long imageUpdatedAt, String locationName,
                        String district, float rating, String openingHours, String entryFee, String website,
                        String officialWebsite, String officialTourismUrl, String contact, boolean isFavorite) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.history = history != null ? history : description;
        this.interestingFacts = interestingFacts != null ? interestingFacts : new ArrayList<>();
        this.latitude = latitude;
        this.longitude = longitude;
        this.category = category;
        this.imageUrl = imageUrl;
        this.thumbnailUrl = thumbnailUrl != null ? thumbnailUrl : imageUrl;
        this.galleryUrls = galleryUrls != null ? galleryUrls : new ArrayList<>();
        this.photoCredit = photoCredit;
        this.imageUpdatedAt = imageUpdatedAt;
        this.locationName = locationName;
        this.district = district != null ? district : locationName;
        this.rating = rating;
        this.openingHours = openingHours;
        this.entryFee = entryFee;
        this.website = website;
        this.officialWebsite = officialWebsite != null ? officialWebsite : website;
        this.officialTourismUrl = officialTourismUrl != null ? officialTourismUrl : "https://telanganatourism.gov.in";
        this.contact = contact;
        this.isFavorite = isFavorite;
    }

    protected TouristPlace(Parcel in) {
        id = in.readString();
        name = in.readString();
        description = in.readString();
        history = in.readString();
        interestingFacts = in.createStringArrayList();
        latitude = in.readDouble();
        longitude = in.readDouble();
        category = in.readString();
        imageUrl = in.readString();
        thumbnailUrl = in.readString();
        galleryUrls = in.createStringArrayList();
        photoCredit = in.readString();
        imageUpdatedAt = in.readLong();
        locationName = in.readString();
        district = in.readString();
        rating = in.readFloat();
        openingHours = in.readString();
        entryFee = in.readString();
        website = in.readString();
        officialWebsite = in.readString();
        officialTourismUrl = in.readString();
        contact = in.readString();
        isFavorite = in.readByte() != 0;
    }

    public static final Creator<TouristPlace> CREATOR = new Creator<TouristPlace>() {
        @Override
        public TouristPlace createFromParcel(Parcel in) {
            return new TouristPlace(in);
        }

        @Override
        public TouristPlace[] newArray(int size) {
            return new TouristPlace[size];
        }
    };

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(id);
        dest.writeString(name);
        dest.writeString(description);
        dest.writeString(history);
        dest.writeStringList(interestingFacts);
        dest.writeDouble(latitude);
        dest.writeDouble(longitude);
        dest.writeString(category);
        dest.writeString(imageUrl);
        dest.writeString(thumbnailUrl);
        dest.writeStringList(galleryUrls);
        dest.writeString(photoCredit);
        dest.writeLong(imageUpdatedAt);
        dest.writeString(locationName);
        dest.writeString(district);
        dest.writeFloat(rating);
        dest.writeString(openingHours);
        dest.writeString(entryFee);
        dest.writeString(website);
        dest.writeString(officialWebsite);
        dest.writeString(officialTourismUrl);
        dest.writeString(contact);
        dest.writeByte((byte) (isFavorite ? 1 : 0));
    }

    // Getters and Setters
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getPlaceId() {
        return id;
    }

    public void setPlaceId(String placeId) {
        this.id = placeId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getHistory() {
        return history != null ? history : description;
    }

    public void setHistory(String history) {
        this.history = history;
    }

    public List<String> getInterestingFacts() {
        return interestingFacts;
    }

    public void setInterestingFacts(List<String> interestingFacts) {
        this.interestingFacts = interestingFacts;
    }

    public double getLatitude() {
        return latitude;
    }

    public void setLatitude(double latitude) {
        this.latitude = latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public void setLongitude(double longitude) {
        this.longitude = longitude;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public String getThumbnailUrl() {
        return thumbnailUrl != null ? thumbnailUrl : imageUrl;
    }

    public void setThumbnailUrl(String thumbnailUrl) {
        this.thumbnailUrl = thumbnailUrl;
    }

    public List<String> getGalleryUrls() {
        return galleryUrls;
    }

    public void setGalleryUrls(List<String> galleryUrls) {
        this.galleryUrls = galleryUrls;
    }

    public String getPhotoCredit() {
        return photoCredit;
    }

    public void setPhotoCredit(String photoCredit) {
        this.photoCredit = photoCredit;
    }

    public long getImageUpdatedAt() {
        return imageUpdatedAt;
    }

    public void setImageUpdatedAt(long imageUpdatedAt) {
        this.imageUpdatedAt = imageUpdatedAt;
    }

    public String getLocationName() {
        return locationName;
    }

    public void setLocationName(String locationName) {
        this.locationName = locationName;
    }

    public String getDistrict() {
        return district != null ? district : locationName;
    }

    public void setDistrict(String district) {
        this.district = district;
    }

    public float getRating() {
        return rating;
    }

    public void setRating(float rating) {
        this.rating = rating;
    }

    public String getOpeningHours() {
        return openingHours;
    }

    public void setOpeningHours(String openingHours) {
        this.openingHours = openingHours;
    }

    public String getEntryFee() {
        return entryFee;
    }

    public void setEntryFee(String entryFee) {
        this.entryFee = entryFee;
    }

    public String getWebsite() {
        return website;
    }

    public void setWebsite(String website) {
        this.website = website;
    }

    public String getOfficialWebsite() {
        return (officialWebsite != null && !officialWebsite.isEmpty()) ? officialWebsite : (website != null ? website : "https://telanganatourism.gov.in");
    }

    public void setOfficialWebsite(String officialWebsite) {
        this.officialWebsite = officialWebsite;
    }

    public String getOfficialTourismUrl() {
        return (officialTourismUrl != null && !officialTourismUrl.isEmpty()) ? officialTourismUrl : "https://telanganatourism.gov.in";
    }

    public void setOfficialTourismUrl(String officialTourismUrl) {
        this.officialTourismUrl = officialTourismUrl;
    }

    public String getContact() {
        return contact;
    }

    public void setContact(String contact) {
        this.contact = contact;
    }

    public boolean isFavorite() {
        return isFavorite;
    }

    public void setFavorite(boolean favorite) {
        isFavorite = favorite;
    }
}
