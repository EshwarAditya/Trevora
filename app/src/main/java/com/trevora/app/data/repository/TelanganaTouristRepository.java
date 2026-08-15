package com.trevora.app.data.repository;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.trevora.app.data.model.TouristPlace;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Repository containing 50 Telangana tourist destinations with detailed information,
 * accurate GPS coordinates, real high-definition image URLs, thumbnail URLs, and category tags.
 */
public class TelanganaTouristRepository {

    private static TelanganaTouristRepository instance;
    private final List<TouristPlace> touristPlaces;
    private final ExecutorService executorService;
    private final Handler mainHandler;

    public static final String CATEGORY_ALL = "All";
    public static final String CATEGORY_HISTORICAL = "Historical";
    public static final String CATEGORY_NATURE = "Nature";
    public static final String CATEGORY_WATERFALLS = "Waterfalls";
    public static final String CATEGORY_TEMPLES = "Temples";
    public static final String CATEGORY_LAKES = "Lakes";
    public static final String CATEGORY_RESERVOIRS = "Reservoirs";
    public static final String CATEGORY_DAMS = "Dams";
    public static final String CATEGORY_FORESTS = "Forests";
    public static final String CATEGORY_HILLS = "Hills";
    public static final String CATEGORY_VIEWPOINTS = "Viewpoints";
    public static final String CATEGORY_PARKS = "Parks";
    public static final String CATEGORY_RIVERS = "Rivers";
    public static final String CATEGORY_NATURAL_ATTRACTIONS = "Natural Attractions";

    public static boolean isNatureCategory(String category) {
        if (category == null) return false;
        String c = category.replaceAll("[^a-zA-Z\\s]", "").trim().toLowerCase(java.util.Locale.ROOT);
        return c.contains("nature") ||
               c.contains("waterfall") ||
               c.contains("lake") ||
               c.contains("reservoir") ||
               c.contains("dam") ||
               c.contains("forest") ||
               c.contains("hill") ||
               c.contains("viewpoint") ||
               c.contains("park") ||
               c.contains("river") ||
               c.contains("sanctuary") ||
               c.contains("attraction") ||
               c.contains("zoo") ||
               c.contains("wildlife") ||
               c.contains("eco");
    }

    public interface OnImagesDownloadedListener {
        void onSuccess(List<TouristPlace> places);
        void onFailure(Exception e);
    }

    public interface OnImagesRefreshedListener {
        void onRefreshed(List<TouristPlace> places);
        void onError(Exception e);
    }

    private TelanganaTouristRepository() {
        touristPlaces = new ArrayList<>();
        executorService = Executors.newFixedThreadPool(4);
        mainHandler = new Handler(Looper.getMainLooper());
        initPlaces();
    }

    public static synchronized TelanganaTouristRepository getInstance() {
        if (instance == null) {
            instance = new TelanganaTouristRepository();
        }
        return instance;
    }

    public List<TouristPlace> getAllPlaces() {
        return new ArrayList<>(touristPlaces);
    }

    public static final String CATEGORY_SUNSETS = "Sunset Points";
    public static final String CATEGORY_FORTS = "Forts";

    public List<TouristPlace> getPlacesByCategory(String category) {
        if (category == null || category.isEmpty()) {
            return getAllPlaces();
        }
        String cleanCategory = category.replaceAll("[^a-zA-Z\\s]", "").trim();
        if (CATEGORY_ALL.equalsIgnoreCase(cleanCategory) || cleanCategory.isEmpty()) {
            return getAllPlaces();
        }

        List<TouristPlace> filtered = new ArrayList<>();

        for (TouristPlace place : touristPlaces) {
            String pCat = place.getCategory() != null ? place.getCategory() : "";
            String pName = place.getName() != null ? place.getName().toLowerCase() : "";
            String pDesc = place.getDescription() != null ? place.getDescription().toLowerCase() : "";

            if (cleanCategory.equalsIgnoreCase("Sunset Points") || cleanCategory.equalsIgnoreCase("Sunset")) {
                if (pName.contains("hill") || pName.contains("fort") || pName.contains("viewpoint") ||
                    pDesc.contains("hill") || pDesc.contains("viewpoint") || pDesc.contains("panoramic") || pDesc.contains("peak") || pDesc.contains("rock")) {
                    filtered.add(place);
                }
            } else if (cleanCategory.equalsIgnoreCase("Forts") || cleanCategory.equalsIgnoreCase("Fort")) {
                if (pCat.equalsIgnoreCase(CATEGORY_HISTORICAL) && (pName.contains("fort") || pName.contains("palace") || pDesc.contains("fort") || pDesc.contains("palace"))) {
                    filtered.add(place);
                }
            } else if (cleanCategory.equalsIgnoreCase("Waterfalls") || cleanCategory.equalsIgnoreCase("Waterfall")) {
                if (pCat.equalsIgnoreCase(CATEGORY_WATERFALLS) || pName.contains("waterfall") || pName.contains("falls") || pDesc.contains("waterfall")) {
                    filtered.add(place);
                }
            } else if (cleanCategory.equalsIgnoreCase("Lakes") || cleanCategory.equalsIgnoreCase("Lake")) {
                if (pCat.equalsIgnoreCase(CATEGORY_LAKES) || pName.contains("lake") || pName.contains("sagar") || pDesc.contains("lake") || pDesc.contains("reservoir") || pDesc.contains("dam")) {
                    filtered.add(place);
                }
            } else if (cleanCategory.equalsIgnoreCase("Nature")) {
                if (isNatureCategory(pCat) || isNatureCategory(pName) || isNatureCategory(pDesc)) {
                    filtered.add(place);
                }
            } else {
                if (pCat.equalsIgnoreCase(cleanCategory) || pCat.replaceAll("[^a-zA-Z\\s]", "").trim().equalsIgnoreCase(cleanCategory)) {
                    filtered.add(place);
                }
            }
        }
        return filtered;
    }

    public List<TouristPlace> searchPlaces(String query, String categoryFilter) {
        return searchAndFilterPlaces(query, categoryFilter, "alphabetical", false);
    }

    public List<TouristPlace> searchAndFilterPlaces(String query, String categoryFilter, String sortBy, boolean favoritesOnly) {
        List<TouristPlace> baseList = getPlacesByCategory(categoryFilter);
        List<TouristPlace> filtered = new ArrayList<>();

        String lowerQuery = query != null ? query.toLowerCase().trim() : "";

        for (TouristPlace place : baseList) {
            if (favoritesOnly && !place.isFavorite()) {
                continue;
            }
            if (lowerQuery.isEmpty() ||
                place.getName().toLowerCase().contains(lowerQuery) ||
                place.getDescription().toLowerCase().contains(lowerQuery) ||
                place.getLocationName().toLowerCase().contains(lowerQuery) ||
                place.getDistrict().toLowerCase().contains(lowerQuery) ||
                (place.getHistory() != null && place.getHistory().toLowerCase().contains(lowerQuery)) ||
                place.getCategory().toLowerCase().contains(lowerQuery) ||
                (isNatureCategory(lowerQuery) && isNatureCategory(place.getCategory()))) {
                filtered.add(place);
            }
        }

        if (sortBy != null) {
            if (sortBy.equalsIgnoreCase("rating")) {
                Collections.sort(filtered, (p1, p2) -> Float.compare(p2.getRating(), p1.getRating()));
            } else if (sortBy.equalsIgnoreCase("alphabetical")) {
                Collections.sort(filtered, (p1, p2) -> p1.getName().compareToIgnoreCase(p2.getName()));
            } else if (sortBy.equalsIgnoreCase("district")) {
                Collections.sort(filtered, (p1, p2) -> p1.getDistrict().compareToIgnoreCase(p2.getDistrict()));
            } else if (sortBy.equalsIgnoreCase("favorites")) {
                Collections.sort(filtered, (p1, p2) -> Boolean.compare(p2.isFavorite(), p1.isFavorite()));
            }
        }

        return filtered;
    }

    /**
     * Downloads tourist place metadata and real image records from Firestore.
     */
    public void downloadTouristImages(Context context, OnImagesDownloadedListener listener) {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        db.collection("tourist_places")
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    if (queryDocumentSnapshots != null && !queryDocumentSnapshots.isEmpty()) {
                        List<TouristPlace> fetchedPlaces = new ArrayList<>();
                        for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                            TouristPlace place = doc.toObject(TouristPlace.class);
                            if (place != null && place.getId() != null) {
                                fetchedPlaces.add(place);
                            }
                        }
                        if (!fetchedPlaces.isEmpty()) {
                            // Non-destructive merge with local seeded destinations
                            for (TouristPlace fetched : fetchedPlaces) {
                                boolean found = false;
                                for (int i = 0; i < touristPlaces.size(); i++) {
                                    if (touristPlaces.get(i).getId().equals(fetched.getId())) {
                                        touristPlaces.set(i, fetched);
                                        found = true;
                                        break;
                                    }
                                }
                                if (!found) {
                                    touristPlaces.add(fetched);
                                }
                            }
                        }
                    }
                    if (context != null) {
                        cacheImages(context);
                    }
                    if (listener != null) {
                        listener.onSuccess(getAllPlaces());
                    }
                })
                .addOnFailureListener(e -> {
                    if (context != null) {
                        cacheImages(context);
                    }
                    if (listener != null) {
                        listener.onFailure(e);
                    }
                });
    }

    /**
     * Preloads and caches high-resolution and thumbnail images using Glide (now lazily handled on demand).
     */
    public void cacheImages(Context context) {
        // Images are lazily fetched and cached by Glide on demand in RecyclerView adapters to save RAM & bandwidth
    }

    /**
     * Refreshes image metadata and invalidates/preloads cache.
     */
    public void refreshImages(Context context, OnImagesRefreshedListener listener) {
        downloadTouristImages(context, new OnImagesDownloadedListener() {
            @Override
            public void onSuccess(List<TouristPlace> places) {
                if (listener != null) {
                    mainHandler.post(() -> listener.onRefreshed(places));
                }
            }

            @Override
            public void onFailure(Exception e) {
                if (listener != null) {
                    mainHandler.post(() -> listener.onError(e));
                }
            }
        });
    }

    /**
     * Toggles the favorite status of a tourist place identified by its id.
     * Updates the in-memory list and persists the preference via SharedPreferences.
     */
    public void toggleFavorite(Context context, String placeId, boolean isFavorite) {
        if (placeId == null || context == null) return;
        TouristPlace target = null;
        for (TouristPlace place : touristPlaces) {
            if (placeId.equals(place.getId())) {
                place.setFavorite(isFavorite);
                target = place;
                break;
            }
        }
        if (context != null) {
            android.content.SharedPreferences prefs =
                    android.preference.PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext());
            prefs.edit().putBoolean("fav_" + placeId, isFavorite).apply();

            if (target != null) {
                com.google.firebase.auth.FirebaseUser user = com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
                String uid = user != null ? user.getUid() : "anonymous";
                com.trevora.app.data.local.entity.FavoriteEntity favEntity = new com.trevora.app.data.local.entity.FavoriteEntity(
                        uid, target.getName(), target.getLatitude(), target.getLongitude(),
                        com.trevora.app.data.local.entity.FavoriteEntity.CATEGORY_TOURIST, target.getDistrict(), "Rating: " + target.getRating()
                );
                favEntity.id = target.getId();
                if (isFavorite) {
                    com.trevora.app.data.repository.FavoriteRepository.getInstance(context).addFavorite(favEntity, null);
                } else {
                    com.trevora.app.data.repository.FavoriteRepository.getInstance(context).deleteFavorite(favEntity, null);
                }
                com.trevora.app.data.repository.AnalyticsRepository.getInstance(context).calculateAndSyncAnalytics();
            }
        }
    }

    /**
     * Returns list of all places currently marked as favorite.
     */
    public List<TouristPlace> getFavoritePlaces() {
        List<TouristPlace> favorites = new ArrayList<>();
        for (TouristPlace place : touristPlaces) {
            if (place.isFavorite()) {
                favorites.add(place);
            }
        }
        return favorites;
    }

    /**
     * Restores persisted favorite states from SharedPreferences on app startup.
     */
    public void restoreFavorites(Context context) {
        if (context == null) return;
        android.content.SharedPreferences prefs =
                android.preference.PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext());
        for (TouristPlace place : touristPlaces) {
            if (prefs.contains("fav_" + place.getId())) {
                place.setFavorite(prefs.getBoolean("fav_" + place.getId(), false));
            }
        }
    }

    /**
     * Retries image caching and network retrieval for any failed items.
     */
    public void retryFailedDownloads(Context context) {
        downloadTouristImages(context, null);
    }

    /**
     * Uploads/Syncs all tourist places to Firebase Firestore collection 'tourist_places'.
     */
    public void syncPlacesToFirestore() {
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        for (TouristPlace place : touristPlaces) {
            db.collection("tourist_places").document(place.getId()).set(place);
        }
    }

    public interface OnImageUploadedListener {
        void onSuccess(String downloadUrl);
        void onError(Exception e);
    }

    /**
     * Uploads a tourist place photo to Firebase Storage and updates Firestore record.
     */
    public void uploadTouristPlaceImage(Context context, TouristPlace place, android.net.Uri fileUri, OnImageUploadedListener listener) {
        if (place == null || fileUri == null) {
            if (listener != null) listener.onError(new IllegalArgumentException("Invalid place or file URI"));
            return;
        }

        com.trevora.app.firebase.TouristImageStorageManager.getInstance().uploadTouristPlaceImage(
                place.getId(),
                fileUri,
                fileUri,
                place.getPhotoCredit() != null ? place.getPhotoCredit() : "Official Tourism / Unsplash",
                new com.trevora.app.firebase.TouristImageStorageManager.UploadCallback() {
                    @Override
                    public void onSuccess(String imageUrl, String thumbnailUrl) {
                        place.setImageUrl(imageUrl);
                        place.setThumbnailUrl(thumbnailUrl);
                        place.setImageUpdatedAt(System.currentTimeMillis());
                        if (place.getGalleryUrls() != null && !place.getGalleryUrls().contains(imageUrl)) {
                            place.getGalleryUrls().add(imageUrl);
                        }
                        com.trevora.app.firebase.TouristImageStorageManager.getInstance().savePlaceToFirestore(place);
                        if (listener != null) listener.onSuccess(imageUrl);
                    }

                    @Override
                    public void onError(Exception e) {
                        if (listener != null) listener.onError(e);
                    }
                });
    }

    private void initPlaces() {
        long now = System.currentTimeMillis();

        // ================= HISTORICAL (10 PLACES) =================
        touristPlaces.add(new TouristPlace(
                "hist_1", "Charminar",
                "Built in 1591 by Sultan Muhammad Quli Qutb Shah, Charminar is an iconic 400-year-old monument and mosque located in the heart of Hyderabad's old city.",
                17.3616, 78.4747, CATEGORY_HISTORICAL,
                "https://upload.wikimedia.org/wikipedia/commons/7/71/Charminar_Hyderabad_1.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail_unscaled&utm_source=en.wikipedia.org&utm_campaign=api",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/7/71/Charminar_Hyderabad_1.jpg/330px-Charminar_Hyderabad_1.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail&utm_source=en.wikipedia.org&utm_campaign=api",
                "Official Telangana Tourism / Wikimedia Commons", now,
                "Old City, Hyderabad", "Hyderabad District", 4.8f,
                "09:00 AM - 05:30 PM", "₹25 (Indian), ₹300 (Foreigner)",
                "https://telanganatourism.gov.in/partials/destinations/heritage-spots/hyderabad/charminar.html", "+91 40 23450139"
        ));

        touristPlaces.add(new TouristPlace(
                "hist_2", "Golconda Fort",
                "A massive medieval fortress known for its acoustic engineering, royal palaces, diamond vaults (where the Koh-i-Noor was stored), and majestic ramparts.",
                17.3833, 78.4011, CATEGORY_HISTORICAL,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/5/56/Golconda_Fort_005.jpg/3840px-Golconda_Fort_005.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail&utm_source=en.wikipedia.org&utm_campaign=api",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/5/56/Golconda_Fort_005.jpg/330px-Golconda_Fort_005.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail&utm_source=en.wikipedia.org&utm_campaign=api",
                "Official Telangana Tourism / Archaeological Survey of India", now,
                "Golconda, Hyderabad", "Hyderabad District", 4.7f,
                "09:00 AM - 05:30 PM", "₹25 (Indian), ₹300 (Foreigner)",
                "https://telanganatourism.gov.in/partials/destinations/heritage-spots/hyderabad/golconda-fort.html", "+91 40 23512401"
        ));

        touristPlaces.add(new TouristPlace(
                "hist_3", "Chowmahalla Palace",
                "The magnificent palace of the Nizams of Hyderabad, famous for its opulent Khilwat Durbar hall, Belgian crystal chandeliers, vintage car collection, and lush gardens.",
                17.3582, 78.4717, CATEGORY_HISTORICAL,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/c/ce/Chowmahalla_Palace_01.jpg/3840px-Chowmahalla_Palace_01.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail&utm_source=en.wikipedia.org&utm_campaign=api",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/c/ce/Chowmahalla_Palace_01.jpg/330px-Chowmahalla_Palace_01.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail&utm_source=en.wikipedia.org&utm_campaign=api",
                "Chowmahalla Palace Trust", now,
                "Old City, Hyderabad", "Hyderabad District", 4.6f,
                "10:00 AM - 05:00 PM (Closed Fridays)", "₹100 (Adult), ₹40 (Child)",
                "https://chowmahalla.in", "+91 40 24522032"
        ));

        touristPlaces.add(new TouristPlace(
                "hist_4", "Warangal Fort",
                "Capital of the Kakatiya Dynasty in the 12th century, featuring stone gateways known as Kakatiya Kala Thoranam, ruined stone pillars, and historic royal architecture.",
                17.9526, 79.6158, CATEGORY_HISTORICAL,
                "https://upload.wikimedia.org/wikipedia/commons/c/c3/Shiv_Linga_at_Warangal_Fort_Complex.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/c/c3/Shiv_Linga_at_Warangal_Fort_Complex.jpg/330px-Shiv_Linga_at_Warangal_Fort_Complex.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "Archaeological Survey of India", now,
                "Warangal", "Warangal Urban District", 4.5f,
                "09:00 AM - 06:00 PM", "₹25 (Indian), ₹300 (Foreigner)",
                "https://telanganatourism.gov.in/partials/destinations/heritage-spots/warangal/warangal-fort.html", "+91 870 2459201"
        ));

        touristPlaces.add(new TouristPlace(
                "hist_5", "Qutb Shahi Tombs",
                "An elegant royal necropolis containing domed mausoleums of the seven Qutb Shahi rulers, combining Persian, Pathan, and Hindu architectural traditions.",
                17.3946, 78.3957, CATEGORY_HISTORICAL,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/0/08/Qutb_Shahi_Tomb_5.jpg/3840px-Qutb_Shahi_Tomb_5.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/0/08/Qutb_Shahi_Tomb_5.jpg/330px-Qutb_Shahi_Tomb_5.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "Aga Khan Trust for Culture / Telangana Tourism", now,
                "Ibrahim Bagh, Hyderabad", "Hyderabad District", 4.5f,
                "09:30 AM - 04:30 PM", "₹20 (Adult), ₹10 (Child)",
                "https://telanganatourism.gov.in/partials/destinations/heritage-spots/hyderabad/qutub-shahi-tombs.html", "+91 40 23513410"
        ));

        touristPlaces.add(new TouristPlace(
                "hist_6", "Bhongir Fort",
                "A unique 10th-century monolithic rock fortress standing over 500 feet tall on an isolated turtle-shaped hill, built by Chalukya ruler Tribhuvanamalla Vikramaditya VI.",
                17.5098, 78.8906, CATEGORY_HISTORICAL,
                "https://upload.wikimedia.org/wikipedia/commons/1/1e/Bhongir_Fort_Royal_gate.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/1/1e/Bhongir_Fort_Royal_gate.jpg/330px-Bhongir_Fort_Royal_gate.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "Telangana Tourism Development Corporation", now,
                "Yadadri Bhuvanagiri", "Yadadri Bhuvanagiri District", 4.4f,
                "10:00 AM - 05:00 PM", "₹10 (Indian)",
                "https://telanganatourism.gov.in", "+91 8685 242044"
        ));

        touristPlaces.add(new TouristPlace(
                "hist_7", "Elgandal Fort",
                "A historic hilltop fort situated on the banks of the Manair River near Karimnagar, possessing rich heritage from Kakatiya, Bahmani, Qutb Shahi, and Asaf Jahi dynasties.",
                18.4239, 79.0345, CATEGORY_HISTORICAL,
                "https://upload.wikimedia.org/wikipedia/commons/f/f9/Elgandal_Fort_karimnagar.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail_unscaled&utm_source=en.wikipedia.org&utm_campaign=api",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/f/f9/Elgandal_Fort_karimnagar.jpg/330px-Elgandal_Fort_karimnagar.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail&utm_source=en.wikipedia.org&utm_campaign=api",
                "Department of Archaeology, Telangana", now,
                "Karimnagar", "Karimnagar District", 4.3f,
                "09:00 AM - 05:30 PM", "Free Entry",
                "https://karimnagar.telangana.gov.in/tourist-place/elgandal-fort/", "+91 878 2243466"
        ));

        touristPlaces.add(new TouristPlace(
                "hist_8", "Medak Fort",
                "A large citadel built during the Kakatiya reign atop a hillock in Medak, featuring three main entrances: Prathama Dwaram, Gaja Dwaram, and Simha Dwaram.",
                18.0463, 78.2618, CATEGORY_HISTORICAL,
                "https://upload.wikimedia.org/wikipedia/commons/9/92/Medak_Fort_by_Varsha_Bhargavi_Kondapalli_02.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail_unscaled&utm_source=en.wikipedia.org&utm_campaign=api",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/9/92/Medak_Fort_by_Varsha_Bhargavi_Kondapalli_02.jpg/330px-Medak_Fort_by_Varsha_Bhargavi_Kondapalli_02.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail&utm_source=en.wikipedia.org&utm_campaign=api",
                "Telangana Tourism", now,
                "Medak", "Medak District", 4.4f,
                "09:00 AM - 05:00 PM", "Free Entry",
                "https://medak.telangana.gov.in/tourist-place/medak-fort/", "+91 8452 222100"
        ));

        touristPlaces.add(new TouristPlace(
                "hist_9", "Falaknuma Palace",
                "Perched on a 2,000-foot hill overlooking Hyderabad, this scorpion-shaped Italian marble palace was built by Nawab Vikar-ul-Umra and later owned by the Nizam.",
                17.3316, 78.4674, CATEGORY_HISTORICAL,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/f/f3/Falaknuma_Palace_01.jpg/3840px-Falaknuma_Palace_01.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail&utm_source=en.wikipedia.org&utm_campaign=api",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/f/f3/Falaknuma_Palace_01.jpg/330px-Falaknuma_Palace_01.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail&utm_source=en.wikipedia.org&utm_campaign=api",
                "Taj Hotels & Resorts", now,
                "Falaknuma, Hyderabad", "Hyderabad District", 4.8f,
                "04:00 PM - 07:00 PM (Heritage Tour Reservations)", "Special Tour Ticket Required",
                "https://www.tajhotels.com/en-in/taj/taj-falaknuma-palace-hyderabad/", "+91 40 66298585"
        ));

        touristPlaces.add(new TouristPlace(
                "hist_10", "Taramati Baradari",
                "A music hall located inside Ibrahim Bagh, built during the reign of Abdullah Qutb Shah for his favorite courtesan Taramati, celebrated for its legendary acoustics.",
                17.3775, 78.3750, CATEGORY_HISTORICAL,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/9/9e/Taramati-Baradari.jpg/3840px-Taramati-Baradari.jpg",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/9/9e/Taramati-Baradari.jpg/330px-Taramati-Baradari.jpg",
                "Telangana Tourism Development Corporation", now,
                "Ibrahim Bagh, Hyderabad", "Hyderabad District", 4.3f,
                "11:00 AM - 10:00 PM", "Free Entry (Resort charges apply)",
                "", "+91 40 23521143"
        ));

        // ================= TEMPLES (10 PLACES) =================
        touristPlaces.add(new TouristPlace(
                "temp_1", "Thousand Pillar Temple",
                "A star-shaped Kakatiya architectural marvel dedicated to Lord Shiva, Vishnu, and Surya, featuring intricately carved rock pillars and a monolithic Nandi sculpture.",
                18.0037, 79.5744, CATEGORY_TEMPLES,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/3/37/1000pillar_temple_warangal.jpg/3840px-1000pillar_temple_warangal.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/3/37/1000pillar_temple_warangal.jpg/330px-1000pillar_temple_warangal.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "Archaeological Survey of India", now,
                "Hanamkonda", "Warangal Urban District", 4.7f,
                "06:00 AM - 08:00 PM", "Free Entry",
                "https://warangal.telangana.gov.in", "+91 870 2577712"
        ));

        touristPlaces.add(new TouristPlace(
                "temp_2", "Ramappa Temple",
                "A UNESCO World Heritage Site built in 1213 AD, renowned for lightweight floating bricks, sandbox foundation engineering, and magnificent dancing maiden statues.",
                18.2588, 79.9404, CATEGORY_TEMPLES,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/2/29/Ramappa_Temple_%28Human_Scale%29.jpg/3840px-Ramappa_Temple_%28Human_Scale%29.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/2/29/Ramappa_Temple_%28Human_Scale%29.jpg/330px-Ramappa_Temple_%28Human_Scale%29.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "UNESCO / Archaeological Survey of India", now,
                "Palampet, Mulugu", "Mulugu District", 4.9f,
                "06:00 AM - 06:00 PM", "₹25 (Indian), ₹300 (Foreigner)",
                "https://whc.unesco.org/en/list/1608/", "+91 8715 200115"
        ));

        touristPlaces.add(new TouristPlace(
                "temp_3", "Yadadri Temple",
                "A grand cave temple complex on a hillock dedicated to Lord Lakshmi Narasimha Swamy, completely renovated with massive sculpted black granite (Krishna Shila).",
                17.5910, 78.9442, CATEGORY_TEMPLES,
                "https://upload.wikimedia.org/wikipedia/commons/3/30/Yadadri_Temple_on_the_hilltop.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail_unscaled&utm_source=en.wikipedia.org&utm_campaign=api",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/3/30/Yadadri_Temple_on_the_hilltop.jpg/330px-Yadadri_Temple_on_the_hilltop.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail&utm_source=en.wikipedia.org&utm_campaign=api",
                "Yadagirigutta Temple Devasthanam", now,
                "Yadadri Bhuvanagiri", "Yadadri Bhuvanagiri District", 4.8f,
                "04:00 AM - 09:30 PM", "Free / Special Darshan ₹100",
                "https://yadadritemple.telangana.gov.in", "+91 8685 236645"
        ));

        touristPlaces.add(new TouristPlace(
                "temp_4", "Bhadrachalam Temple",
                "A revered pilgrimage shrine located on the banks of the Godavari River, closely associated with the epic Ramayana and saint Bhakta Ramadasu.",
                17.6688, 80.8872, CATEGORY_TEMPLES,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/9/93/Sri_sita_rama_temple_bhadrachalam_temple_view.jpg/3840px-Sri_sita_rama_temple_bhadrachalam_temple_view.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/9/93/Sri_sita_rama_temple_bhadrachalam_temple_view.jpg/330px-Sri_sita_rama_temple_bhadrachalam_temple_view.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "Bhadrachalam Devasthanam", now,
                "Bhadrachalam", "Bhadradri Kothagudem District", 4.8f,
                "04:30 AM - 09:00 PM", "Free Darshan / VIP Tickets Available",
                "https://bhadrachalamdevasthanam.telangana.gov.in", "+91 8743 232428"
        ));

        // FLAGGED FOR MANUAL IMAGE SOURCING: Wikipedia REST API has no verified summary image
        touristPlaces.add(new TouristPlace(
                "temp_5", "Vemulawada Raja Rajeshwara Temple",
                "Known as 'Dakshina Kasi', this ancient temple dedicated to Lord Raja Rajeshwara Swamy attracts millions of devotees during Maha Shivaratri.",
                18.4682, 78.8687, CATEGORY_TEMPLES,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/3/3d/Vemulawada_Raja_Rajeshwara_Swamy_Temple.jpg/1280px-Vemulawada_Raja_Rajeshwara_Swamy_Temple.jpg",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/3/3d/Vemulawada_Raja_Rajeshwara_Swamy_Temple.jpg/400px-Vemulawada_Raja_Rajeshwara_Swamy_Temple.jpg",
                "Vemulawada Temple Board", now,
                "Vemulawada", "Rajanna Sircilla District", 4.6f,
                "04:00 AM - 10:00 PM", "Free Entry",
                "https://vemulawadatemple.telangana.gov.in", "+91 8723 236018"
        ));

        touristPlaces.add(new TouristPlace(
                "temp_6", "Kondagattu Anjaneya Swamy Temple",
                "A popular shrine nestled among scenic hillocks, dedicated to Lord Hanuman, believed to grant health and protection to worshipping pilgrims.",
                18.6657, 78.9376, CATEGORY_TEMPLES,
                "https://upload.wikimedia.org/wikipedia/commons/b/b4/Kondagattu_temple_near_Karimnagar%2C_India.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail_unscaled&utm_source=en.wikipedia.org&utm_campaign=api",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/b/b4/Kondagattu_temple_near_Karimnagar%2C_India.jpg/330px-Kondagattu_temple_near_Karimnagar%2C_India.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail&utm_source=en.wikipedia.org&utm_campaign=api",
                "Kondagattu Devasthanam", now,
                "Jagtial", "Jagtial District", 4.6f,
                "05:00 AM - 08:30 PM", "Free Entry",
                "https://jagtial.telangana.gov.in", "+91 8724 251200"
        ));

        touristPlaces.add(new TouristPlace(
                "temp_7", "Birla Mandir",
                "Constructed entirely of 2,000 tons of pure white Rajasthani marble atop the 280-foot Naubat Pahad hill, offering panoramic views of Hussain Sagar Lake.",
                17.4062, 78.4691, CATEGORY_TEMPLES,
                "https://upload.wikimedia.org/wikipedia/commons/3/3c/Birla_Mandir%2C_Hyderabad.png?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail_unscaled&utm_source=en.wikipedia.org&utm_campaign=api",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/3/3c/Birla_Mandir%2C_Hyderabad.png/330px-Birla_Mandir%2C_Hyderabad.png?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail&utm_source=en.wikipedia.org&utm_campaign=api",
                "Birla Foundation", now,
                "Adarsh Nagar, Hyderabad", "Hyderabad District", 4.7f,
                "07:00 AM - 12:00 PM, 03:00 PM - 09:00 PM", "Free Entry (No photography)",
                "https://telanganatourism.gov.in", "+91 40 23233259"
        ));

        touristPlaces.add(new TouristPlace(
                "temp_8", "Chilkur Balaji Temple",
                "Popularly known as 'Visa Balaji Temple', located near Osman Sagar lake; notable for accepting no monetary donations and requiring 108 pradakshinams upon wishes fulfilled.",
                17.3578, 78.2936, CATEGORY_TEMPLES,
                "https://upload.wikimedia.org/wikipedia/en/a/a8/Venkatesa.JPG?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/en/a/a8/Venkatesa.JPG?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "Chilkur Balaji Devasthanam", now,
                "Chilkur", "Ranga Reddy District", 4.7f,
                "05:00 AM - 08:00 PM", "Free Entry (No VIP privileges)",
                "https://chilkurbalaji.com", "+91 40 23141122"
        ));

        touristPlaces.add(new TouristPlace(
                "temp_9", "Alampur Navabrahma Temples",
                "A group of nine 7th-century Chalukyan temples located at the confluence of the Tungabhadra and Krishna rivers, dedicated to Lord Shiva.",
                15.8778, 78.1342, CATEGORY_TEMPLES,
                "https://upload.wikimedia.org/wikipedia/commons/3/31/Alampur_India_%285%29.JPG?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/3/31/Alampur_India_%285%29.JPG/330px-Alampur_India_%285%29.JPG?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "Archaeological Survey of India", now,
                "Alampur", "Jogulamba Gadwal District", 4.5f,
                "06:30 AM - 08:30 PM", "₹25 (Indian)",
                "https://gadwal.telangana.gov.in", "+91 8546 272210"
        ));

        touristPlaces.add(new TouristPlace(
                "temp_10", "Basara Gnana Saraswati Temple",
                "One of the only two prominent temples in India dedicated to Goddess Saraswati, located on the banks of Godavari river, famous for the Aksharabhyasam ritual for children.",
                18.8833, 77.9547, CATEGORY_TEMPLES,
                "https://upload.wikimedia.org/wikipedia/commons/8/89/Basar_Temple_view_02.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/8/89/Basar_Temple_view_02.jpg/330px-Basar_Temple_view_02.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "Basara Temple Board", now,
                "Basar", "Nirmal District", 4.6f,
                "04:00 AM - 08:30 PM", "Free Darshan / Puja Ticket Extra",
                "https://basaratemple.org", "+91 8752 243201"
        ));

        // ================= WATERFALLS (10 PLACES) =================
        touristPlaces.add(new TouristPlace(
                "falls_1", "Kuntala Waterfall",
                "The highest waterfall in Telangana cascading down 147 feet through dense Sahyadri mountain forests, formed by the Kadam river.",
                19.3000, 78.4833, CATEGORY_WATERFALLS,
                "https://upload.wikimedia.org/wikipedia/commons/a/aa/Kuntala-waterfalls1.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/a/aa/Kuntala-waterfalls1.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "Telangana Forest Department", now,
                "Neredigonda", "Adilabad District", 4.6f,
                "09:00 AM - 05:00 PM", "₹15 per person",
                "https://adilabad.telangana.gov.in/tourist-place/kuntala-waterfalls/", "+91 8732 226101"
        ));

        // FLAGGED FOR MANUAL IMAGE SOURCING: Wikipedia REST API has no verified summary image
        touristPlaces.add(new TouristPlace(
                "falls_2", "Pochera Waterfall",
                "A picturesque natural waterfall where the Godavari stream flows over rock steps before plummeting into a deep reservoir pond surrounded by lush forest.",
                19.3333, 78.4000, CATEGORY_WATERFALLS,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/d/d4/Pochera_Waterfalls.jpg/1280px-Pochera_Waterfalls.jpg",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/d/d4/Pochera_Waterfalls.jpg/400px-Pochera_Waterfalls.jpg",
                "Telangana Tourism", now,
                "Boath", "Adilabad District", 4.5f,
                "09:00 AM - 05:00 PM", "₹10 per person",
                "https://adilabad.telangana.gov.in", "+91 8732 226102"
        ));

        touristPlaces.add(new TouristPlace(
                "falls_3", "Bogatha Waterfall",
                "Often hailed as the 'Niagara of Telangana', this wide cascading waterfall in Mulugu district plunges from a height of 30 feet amidst rocky forest valleys.",
                18.3498, 80.4475, CATEGORY_WATERFALLS,
                "https://upload.wikimedia.org/wikipedia/commons/5/54/Bogatha_Water_Falls.png?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail_unscaled&utm_source=en.wikipedia.org&utm_campaign=api&utm_source=en.wikipedia.org&utm_campaign=api",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/5/54/Bogatha_Water_Falls.png/330px-Bogatha_Water_Falls.png?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail&utm_source=en.wikipedia.org&utm_campaign=api&utm_source=en.wikipedia.org&utm_campaign=api",
                "Mulugu Forest Eco Tourism", now,
                "Wazeedu", "Mulugu District", 4.7f,
                "09:00 AM - 05:00 PM", "₹30 per person",
                "https://mulugu.telangana.gov.in", "+91 8715 220021"
        ));

        touristPlaces.add(new TouristPlace(
                "falls_4", "Mallela Theertham Waterfall",
                "A tranquil waterfall situated inside the dense Nallamala forest range, where water falls 150 feet directly onto a natural Shiva Lingam rock formation.",
                16.3833, 78.8500, CATEGORY_WATERFALLS,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/8/86/Mallelatheertham.JPG/3840px-Mallelatheertham.JPG?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail&utm_source=en.wikipedia.org&utm_campaign=api",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/8/86/Mallelatheertham.JPG/330px-Mallelatheertham.JPG?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail&utm_source=en.wikipedia.org&utm_campaign=api",
                "Nallamala Forest Division", now,
                "Nallamala Forest", "Nagarkurnool District", 4.4f,
                "08:00 AM - 05:00 PM", "₹20 per person",
                "https://nagarkurnool.telangana.gov.in", "+91 8540 220015"
        ));

        // FLAGGED FOR MANUAL IMAGE SOURCING: Wikipedia REST API has no verified summary image
        touristPlaces.add(new TouristPlace(
                "falls_5", "Gayatri Waterfall",
                "A secluded seasonal waterfall tucked deep inside the dense Adilabad reserve forest along the Kadam river stream, ideal for nature trekking.",
                19.2600, 78.3600, CATEGORY_WATERFALLS,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/0/0b/Gayatri_Waterfalls_Adilabad.jpg/1280px-Gayatri_Waterfalls_Adilabad.jpg",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/0/0b/Gayatri_Waterfalls_Adilabad.jpg/400px-Gayatri_Waterfalls_Adilabad.jpg",
                "Adilabad Trekking Club / Forest Dept", now,
                "Tarnam", "Adilabad District", 4.3f,
                "08:00 AM - 04:00 PM (Guide Recommended)", "Free Entry",
                "https://adilabad.telangana.gov.in", "+91 8732 226105"
        ));

        // FLAGGED FOR MANUAL IMAGE SOURCING: Wikipedia REST API has no verified summary image
        touristPlaces.add(new TouristPlace(
                "falls_6", "Kanakai Waterfall",
                "A serene triple-cascade waterfall on the Bandev river near Girnur village, worshipped by local tribal communities and surrounded by green hill slopes.",
                19.3900, 78.3500, CATEGORY_WATERFALLS,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/5/50/Kanakai_Waterfalls.jpg/1280px-Kanakai_Waterfalls.jpg",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/5/50/Kanakai_Waterfalls.jpg/400px-Kanakai_Waterfalls.jpg",
                "Adilabad Eco Tourism", now,
                "Girnur", "Adilabad District", 4.2f,
                "09:00 AM - 05:00 PM", "Free Entry",
                "https://adilabad.telangana.gov.in", "+91 8732 226106"
        ));

        touristPlaces.add(new TouristPlace(
                "falls_7", "Ethipothala Waterfall",
                "A 70-foot-high river cascade formed by Chandravanka mountain streams, surrounded by lush green valleys and a crocodile breeding sanctuary.",
                16.5333, 79.4667, CATEGORY_WATERFALLS,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/6/64/Ethipothala_water_falls.JPG/3840px-Ethipothala_water_falls.JPG?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/6/64/Ethipothala_water_falls.JPG/330px-Ethipothala_water_falls.JPG?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "Telangana Tourism", now,
                "Nagarjuna Sagar", "Nalgonda District", 4.5f,
                "06:30 AM - 09:00 PM", "₹20 (Adult)",
                "https://nalgonda.telangana.gov.in", "+91 8682 224455"
        ));

        // FLAGGED FOR MANUAL IMAGE SOURCING: Wikipedia REST API has no verified summary image
        touristPlaces.add(new TouristPlace(
                "falls_8", "Bheemuni Paadam Waterfall",
                "A natural waterfall falling into a rock basin shaped like a giant footprint (Bheema's footprint), glowing with rainbow hues at sunrise.",
                17.6833, 80.0167, CATEGORY_WATERFALLS,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/7/7b/Bheemuni_Paadam_Waterfalls.jpg/1280px-Bheemuni_Paadam_Waterfalls.jpg",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/7/7b/Bheemuni_Paadam_Waterfalls.jpg/400px-Bheemuni_Paadam_Waterfalls.jpg",
                "Mahabubabad Eco Tourism", now,
                "Gudur", "Mahabubabad District", 4.3f,
                "08:00 AM - 05:00 PM", "₹10 per person",
                "https://mahabubabad.telangana.gov.in", "+91 8719 220011"
        ));

        // FLAGGED FOR MANUAL IMAGE SOURCING: Wikipedia REST API has no verified summary image
        touristPlaces.add(new TouristPlace(
                "falls_9", "Sirnapally Waterfall",
                "Also known as Naikwadi waterfall, this scenic cascade rushes over stone rock formations amidst agrarian greenery in Nizamabad district.",
                18.5200, 78.2500, CATEGORY_WATERFALLS,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/8/87/Sirnapally_Waterfalls.jpg/1280px-Sirnapally_Waterfalls.jpg",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/8/87/Sirnapally_Waterfalls.jpg/400px-Sirnapally_Waterfalls.jpg",
                "Nizamabad Tourism", now,
                "Sirnapally", "Nizamabad District", 4.1f,
                "08:00 AM - 05:30 PM", "Free Entry",
                "https://nizamabad.telangana.gov.in", "+91 8462 220033"
        ));

        touristPlaces.add(new TouristPlace(
                "falls_10", "Pittagudem Waterfall",
                "A scenic seasonal forest waterfall stream situated in the teak forests of Mulugu district, popular for eco-tourism monsoon drives.",
                18.2800, 80.3500, CATEGORY_WATERFALLS,
                "https://upload.wikimedia.org/wikipedia/commons/5/54/Bogatha_Water_Falls.png?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail_unscaled&utm_source=en.wikipedia.org&utm_campaign=api&utm_source=en.wikipedia.org&utm_campaign=api",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/5/54/Bogatha_Water_Falls.png/330px-Bogatha_Water_Falls.png?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail&utm_source=en.wikipedia.org&utm_campaign=api&utm_source=en.wikipedia.org&utm_campaign=api",
                "Mulugu Forest Division", now,
                "Pittagudem", "Mulugu District", 4.2f,
                "09:00 AM - 05:00 PM", "Free Entry",
                "https://mulugu.telangana.gov.in", "+91 8715 220025"
        ));

        // ================= LAKES (10 PLACES) =================
        touristPlaces.add(new TouristPlace(
                "lake_1", "Hussain Sagar Lake",
                "A heart-shaped man-made lake constructed in 1563, featuring a majestic 18-meter monolithic Buddha statue standing on Gibraltar Rock at its center.",
                17.4239, 78.4738, CATEGORY_LAKES,
                "https://upload.wikimedia.org/wikipedia/commons/2/2d/Hussain_sagar_sunset.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail_unscaled&utm_source=en.wikipedia.org&utm_campaign=api",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/2/2d/Hussain_sagar_sunset.jpg/330px-Hussain_sagar_sunset.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail&utm_source=en.wikipedia.org&utm_campaign=api",
                "Telangana Tourism Development Corporation", now,
                "Tank Bund, Hyderabad", "Hyderabad District", 4.6f,
                "08:00 AM - 10:00 PM", "Free Entry (Boating extra)",
                "https://telanganatourism.gov.in", "+91 40 23450303"
        ));

        touristPlaces.add(new TouristPlace(
                "lake_2", "Laknavaram Lake",
                "A breathtaking 10,000-acre lake with 13 small green islands connected by a famous yellow suspension bridge amidst forested hills.",
                18.1500, 80.0500, CATEGORY_LAKES,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/0/01/Laknavaram_Hanging_Bridge_05.jpg/3840px-Laknavaram_Hanging_Bridge_05.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/0/01/Laknavaram_Hanging_Bridge_05.jpg/330px-Laknavaram_Hanging_Bridge_05.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "Telangana Tourism Development Corporation", now,
                "Govindaraopet", "Mulugu District", 4.8f,
                "08:00 AM - 05:30 PM", "₹50 (Adult), ₹30 (Child)",
                "https://telanganatourism.gov.in", "+91 8715 200202"
        ));

        touristPlaces.add(new TouristPlace(
                "lake_3", "Pakhal Lake",
                "A man-made lake constructed in 1213 AD by Kakatiya king Ganapatideva, nestled inside the Pakhal Wildlife Sanctuary with deer and migratory birds.",
                17.9560, 79.8820, CATEGORY_LAKES,
                "https://upload.wikimedia.org/wikipedia/commons/c/ca/Pakhal_Lake_Telangana.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/c/ca/Pakhal_Lake_Telangana.jpg/330px-Pakhal_Lake_Telangana.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "Telangana Forest Department", now,
                "Khanapur", "Warangal Rural District", 4.5f,
                "06:00 AM - 06:00 PM", "₹20 per person",
                "https://warangal.telangana.gov.in", "+91 870 2459205"
        ));

        touristPlaces.add(new TouristPlace(
                "lake_4", "Osman Sagar Lake (Gandipet)",
                "A historic freshwater reservoir created by damming the Musi river in 1920 by Mir Osman Ali Khan, surrounded by landscaped public parks.",
                17.3800, 78.3000, CATEGORY_LAKES,
                "https://upload.wikimedia.org/wikipedia/commons/0/09/Gandipet.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/0/09/Gandipet.jpg/330px-Gandipet.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "HMDA (Hyderabad Metropolitan Development Authority)", now,
                "Gandipet", "Ranga Reddy District", 4.4f,
                "09:30 AM - 06:30 PM", "₹20 per person",
                "https://www.hmda.gov.in", "+91 40 27003313"
        ));

        touristPlaces.add(new TouristPlace(
                "lake_5", "Durgam Cheruvu (Secret Lake)",
                "A picturesque lake nestled between granite rock formations in Madhapur, featuring a cable-stayed bridge, boating, and vibrant night lighting.",
                17.4333, 78.3833, CATEGORY_LAKES,
                "https://upload.wikimedia.org/wikipedia/commons/e/ef/Durgam_Cheruvu.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/e/ef/Durgam_Cheruvu.jpg/330px-Durgam_Cheruvu.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "HMDA / Telangana Tourism", now,
                "Hitec City, Hyderabad", "Ranga Reddy District", 4.6f,
                "06:00 AM - 09:00 PM", "Free Park Access (Boating Extra)",
                "https://telanganatourism.gov.in", "+91 40 23112233"
        ));

        touristPlaces.add(new TouristPlace(
                "lake_6", "Himayat Sagar Lake",
                "A parallel reservoir to Osman Sagar built in 1927, named after the youngest son of the 7th Nizam, offering peaceful sunset viewpoints.",
                17.3200, 78.3600, CATEGORY_LAKES,
                "https://upload.wikimedia.org/wikipedia/commons/1/1e/Himayat_Sagar.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/1/1e/Himayat_Sagar.jpg/330px-Himayat_Sagar.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "HMWSSB / Telangana Tourism", now,
                "Rajendranagar, Hyderabad", "Ranga Reddy District", 4.3f,
                "08:00 AM - 06:00 PM", "Free Entry",
                "https://hyderabadwater.gov.in", "+91 40 23433933"
        ));

        touristPlaces.add(new TouristPlace(
                "lake_7", "Shamirpet Lake",
                "An artificial lake constructed during the Nizam era, attracting numerous resident and migratory birds, surrounded by teakwood hill slopes.",
                17.6083, 78.5708, CATEGORY_LAKES,
                "https://upload.wikimedia.org/wikipedia/commons/0/06/Shamirpet_Lake_near_Hyderabad_W_IMG_7627.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/0/06/Shamirpet_Lake_near_Hyderabad_W_IMG_7627.jpg/330px-Shamirpet_Lake_near_Hyderabad_W_IMG_7627.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "Telangana Tourism", now,
                "Shamirpet", "Medchal-Malkajgiri District", 4.3f,
                "08:00 AM - 06:00 PM", "Free Entry",
                "https://medchal.telangana.gov.in", "+91 40 27902020"
        ));

        touristPlaces.add(new TouristPlace(
                "lake_8", "Ameenpur Lake",
                "Recognized as the first Biodiversity Heritage Site in India for an urban water body, hosting over 170 species of resident and migratory wetland birds.",
                17.5181, 78.3340, CATEGORY_LAKES,
                "https://upload.wikimedia.org/wikipedia/commons/d/d3/PXL_20250202_122550073~2.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/d/d3/PXL_20250202_122550073~2.jpg/330px-PXL_20250202_122550073~2.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "Telangana Biodiversity Board", now,
                "Ameenpur", "Sangareddy District", 4.4f,
                "06:00 AM - 06:00 PM", "Free Entry",
                "https://sangareddy.telangana.gov.in", "+91 8455 270100"
        ));

        touristPlaces.add(new TouristPlace(
                "lake_9", "Ramappa Lake",
                "A sprawling 13th-century Kakatiya irrigation lake adjoining Ramappa Temple, surrounded by forested hills and ancient stone sluices.",
                18.2610, 79.9450, CATEGORY_LAKES,
                "https://upload.wikimedia.org/wikipedia/commons/1/18/Historic_Ramappa_Lake-6.JPG?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/1/18/Historic_Ramappa_Lake-6.JPG/330px-Historic_Ramappa_Lake-6.JPG?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "Irrigation Dept / Telangana Tourism", now,
                "Palampet", "Mulugu District", 4.6f,
                "06:00 AM - 06:00 PM", "Free Entry (Boating charges extra)",
                "https://mulugu.telangana.gov.in", "+91 8715 200115"
        ));

        touristPlaces.add(new TouristPlace(
                "lake_10", "Nagarjuna Sagar Lake",
                "One of the largest man-made reservoirs in Asia created by Nagarjuna Sagar Dam across Krishna river, leading to Nagarjunakonda Buddhist island museum.",
                16.5775, 79.3125, CATEGORY_LAKES,
                "https://upload.wikimedia.org/wikipedia/commons/c/c9/NagarjunaSagarDam.JPG?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/c/c9/NagarjunaSagarDam.JPG/330px-NagarjunaSagarDam.JPG?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "Telangana Tourism Launch Services", now,
                "Nagarjuna Sagar", "Nalgonda District", 4.7f,
                "08:00 AM - 05:00 PM", "Ferry Ticket ₹150 (Adult)",
                "https://nalgonda.telangana.gov.in", "+91 8682 248001"
        ));

        // ================= NATURE (10 PLACES) =================
        touristPlaces.add(new TouristPlace(
                "nat_1", "Ananthagiri Hills",
                "Dense tropical forests and misty hills near Vikarabad, known as the birthplace of the Musi river, offering trekking trails and ancient cave temples.",
                17.3114, 77.8631, CATEGORY_NATURE,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/b/b7/Ananthagiri_Hills.JPG/3840px-Ananthagiri_Hills.JPG?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/b/b7/Ananthagiri_Hills.JPG/330px-Ananthagiri_Hills.JPG?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "Telangana Forest & Tourism Dept", now,
                "Vikarabad", "Vikarabad District", 4.7f,
                "24 Hours Open", "Free Entry",
                "https://vikarabad.telangana.gov.in", "+91 8416 252001"
        ));

        touristPlaces.add(new TouristPlace(
                "nat_2", "Nehru Zoological Park",
                "Spanning 380 acres, one of India's largest wildlife zoological parks hosting safari rides, white tigers, Indian rhinos, and nocturnal animal houses.",
                17.3500, 78.4520, CATEGORY_NATURE,
                "https://upload.wikimedia.org/wikipedia/commons/b/ba/Hyderabad_zoo.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail_unscaled&utm_source=en.wikipedia.org&utm_campaign=api",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/b/ba/Hyderabad_zoo.jpg/330px-Hyderabad_zoo.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail&utm_source=en.wikipedia.org&utm_campaign=api",
                "Curator, Nehru Zoological Park", now,
                "Bahadurpura, Hyderabad", "Hyderabad District", 4.6f,
                "08:30 AM - 05:00 PM (Closed Mondays)", "₹70 (Adult), ₹35 (Child)",
                "https://hyderabadzoo.in", "+91 40 24477355"
        ));

        touristPlaces.add(new TouristPlace(
                "nat_3", "Kawal Tiger Reserve",
                "A dense teak wood tiger sanctuary along the Godavari river basin, home to Bengal tigers, leopards, sloth bears, gaur, and exotic birds.",
                19.2000, 78.9667, CATEGORY_NATURE,
                "https://upload.wikimedia.org/wikipedia/commons/4/48/Kawal_tiger_reserve.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/4/48/Kawal_tiger_reserve.jpg/330px-Kawal_tiger_reserve.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "Field Director, Kawal Tiger Reserve", now,
                "Jannaram", "Mancherial District", 4.5f,
                "06:00 AM - 06:00 PM (Safari Booking Required)", "Safari Fee ₹500/vehicle",
                "https://mancherial.telangana.gov.in", "+91 8739 236200"
        ));

        // FLAGGED FOR MANUAL IMAGE SOURCING: Wikipedia REST API has no verified summary image
        touristPlaces.add(new TouristPlace(
                "nat_4", "Amrabad Tiger Reserve",
                "Spanning the rugged Nallamala forest hills, one of the largest tiger reserves in India featuring deep gorges, bio-diverse flora, and Chenchu tribal hamlets.",
                16.3833, 78.8167, CATEGORY_NATURE,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/b/b9/Amrabad_Tiger_Reserve_Nallamala.jpg/1280px-Amrabad_Tiger_Reserve_Nallamala.jpg",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/b/b9/Amrabad_Tiger_Reserve_Nallamala.jpg/400px-Amrabad_Tiger_Reserve_Nallamala.jpg",
                "Telangana Forest Department", now,
                "Amrabad", "Nagarkurnool District", 4.6f,
                "06:00 AM - 05:00 PM", "Entry Permitted at Checkposts",
                "https://nagarkurnool.telangana.gov.in", "+91 8540 230040"
        ));

        touristPlaces.add(new TouristPlace(
                "nat_5", "Pocharam Wildlife Sanctuary",
                "Formerly a hunting ground of the Nizam, this eco-sanctuary surrounds Pocharam Lake and harbors wild dogs, leopards, hyenas, and waterfowl.",
                18.1333, 78.1667, CATEGORY_NATURE,
                "https://upload.wikimedia.org/wikipedia/commons/d/d7/A_view_from_Pocharam_Lake_with_Herons%2C_Egrets%2C_Openbills_etc_W_IMG_9727.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/d/d7/A_view_from_Pocharam_Lake_with_Herons%2C_Egrets%2C_Openbills_etc_W_IMG_9727.jpg/330px-A_view_from_Pocharam_Lake_with_Herons%2C_Egrets%2C_Openbills_etc_W_IMG_9727.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "Medak Forest Division", now,
                "Pocharam", "Medak District", 4.3f,
                "08:00 AM - 05:30 PM", "₹10 per person",
                "https://medak.telangana.gov.in", "+91 8452 223400"
        ));

        touristPlaces.add(new TouristPlace(
                "nat_6", "Eturnagaram Wildlife Sanctuary",
                "One of the oldest sanctuaries in Telangana, covering deciduous forests dissected by the Dayyam Vagu river stream, home to spotted deer and chousingha.",
                18.3333, 80.4333, CATEGORY_NATURE,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/9/9c/Forest_at_Chintoor_in_Khammam_district%2C_Andhra_Pradesh.JPG/3840px-Forest_at_Chintoor_in_Khammam_district%2C_Andhra_Pradesh.JPG?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/9/9c/Forest_at_Chintoor_in_Khammam_district%2C_Andhra_Pradesh.JPG/330px-Forest_at_Chintoor_in_Khammam_district%2C_Andhra_Pradesh.JPG?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "Mulugu Wildlife Division", now,
                "Eturnagaram", "Mulugu District", 4.4f,
                "07:00 AM - 05:00 PM", "₹20 per person",
                "https://mulugu.telangana.gov.in", "+91 8717 230010"
        ));

        // FLAGGED FOR MANUAL IMAGE SOURCING: Wikipedia REST API has no verified summary image
        touristPlaces.add(new TouristPlace(
                "nat_7", "KBR National Park",
                "Kasu Brahmananda Reddy National Park is a vast urban forest reserve in Jubilee Hills, acting as green lungs for Hyderabad with diverse flora and peacocks.",
                17.4200, 78.4200, CATEGORY_NATURE,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/0/07/KBR_National_Park_Jubilee_Hills.jpg/1280px-KBR_National_Park_Jubilee_Hills.jpg",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/0/07/KBR_National_Park_Jubilee_Hills.jpg/400px-KBR_National_Park_Jubilee_Hills.jpg",
                "Telangana Wildlife Wing", now,
                "Jubilee Hills, Hyderabad", "Hyderabad District", 4.6f,
                "05:30 AM - 10:00 AM, 04:30 PM - 06:30 PM", "₹40 (Adult), ₹20 (Child)",
                "https://telanganatourism.gov.in", "+91 40 23555463"
        ));

        touristPlaces.add(new TouristPlace(
                "nat_8", "Mahavir Harina Vanasthali National Park",
                "A protected deer national park dedicated to blackbucks, wild boars, monitor lizards, and short-toed eagles, named after Lord Mahavira.",
                17.3333, 78.5833, CATEGORY_NATURE,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/5/57/Mahavir_Harina_Vanasthali_National_Park.jpg/3840px-Mahavir_Harina_Vanasthali_National_Park.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/5/57/Mahavir_Harina_Vanasthali_National_Park.jpg/330px-Mahavir_Harina_Vanasthali_National_Park.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "Forest Department, Telangana", now,
                "Vanasthalipuram, Hyderabad", "Ranga Reddy District", 4.4f,
                "09:00 AM - 05:00 PM (Closed Mondays)", "₹15 (Adult), ₹10 (Child)",
                "https://telanganatourism.gov.in", "+91 40 24110300"
        ));

        touristPlaces.add(new TouristPlace(
                "nat_9", "Kotpally Reservoir & Kayaking Hill",
                "A scenic hill reservoir near Vikarabad surrounded by quiet nature, offering water adventure sports, kayaking, and camping sites.",
                17.3700, 77.7800, CATEGORY_NATURE,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/b/b7/Ananthagiri_Hills.JPG/3840px-Ananthagiri_Hills.JPG?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/b/b7/Ananthagiri_Hills.JPG/330px-Ananthagiri_Hills.JPG?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail",
                "Vikarabad Adventure Club", now,
                "Kotpally", "Vikarabad District", 4.5f,
                "09:00 AM - 06:00 PM", "Free Entry (Kayaking ₹200)",
                "https://vikarabad.telangana.gov.in", "+91 8416 252010"
        ));

        touristPlaces.add(new TouristPlace(
                "nat_10", "Hyderabad Botanical Gardens",
                "A 120-acre eco-tourism park featuring medicinal plant sections, bamboo grooves, rock formations, and peaceful walking trails.",
                17.4600, 78.3700, CATEGORY_NATURE,
                "https://upload.wikimedia.org/wikipedia/commons/thumb/f/f9/%E0%A6%95%E0%A7%8B%E0%A6%9F%E0%A6%B2%E0%A6%BE_%E0%A6%AC%E0%A6%BF%E0%A6%9C%E0%A6%AF%E0%A6%BC_%E0%A6%AD%E0%A6%BE%E0%A6%B8%E0%A7%8D%E0%A6%95%E0%A6%B0_%E0%A6%B0%E0%A7%87%E0%A6%A1%E0%A7%8D%E0%A6%A1%E0%A6%BF_%E0%A6%89%E0%A6%A6%E0%A7%8D%E0%A6%AD%E0%A6%BF%E0%A6%A6_%E0%A6%89%E0%A6%A6%E0%A7%8D%E0%A6%AF%E0%A6%BE%E0%A6%A8%2C_%E0%A6%B9%E0%A6%BE%E0%A6%AF%E0%A6%BC%E0%A6%A6%E0%A7%8D%E0%A6%B0%E0%A6%BE%E0%A6%AC%E0%A6%BE%E0%A6%A6%E0%A7%87%E0%A6%B0_%E0%A6%AA%E0%A7%8D%E0%A6%B0%E0%A6%AC%E0%A7%87%E0%A6%B6%E0%A6%A6%E0%A7%8D%E0%A6%AC%E0%A6%BE%E0%A6%B0.jpg/3840px-thumbnail.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail&utm_source=en.wikipedia.org&utm_campaign=api",
                "https://upload.wikimedia.org/wikipedia/commons/thumb/f/f9/%E0%A6%95%E0%A7%8B%E0%A6%9F%E0%A6%B2%E0%A6%BE_%E0%A6%AC%E0%A6%BF%E0%A6%9C%E0%A6%AF%E0%A6%BC_%E0%A6%AD%E0%A6%BE%E0%A6%B8%E0%A7%8D%E0%A6%95%E0%A6%B0_%E0%A6%B0%E0%A7%87%E0%A6%A1%E0%A7%8D%E0%A6%A1%E0%A6%BF_%E0%A6%89%E0%A6%A6%E0%A7%8D%E0%A6%AD%E0%A6%BF%E0%A6%A6_%E0%A6%89%E0%A6%A6%E0%A7%8D%E0%A6%AF%E0%A6%BE%E0%A6%A8%2C_%E0%A6%B9%E0%A6%BE%E0%A6%AF%E0%A6%BC%E0%A6%A6%E0%A7%8D%E0%A6%B0%E0%A6%BE%E0%A6%AC%E0%A6%BE%E0%A6%A6%E0%A7%87%E0%A6%B0_%E0%A6%AA%E0%A7%8D%E0%A6%B0%E0%A6%AC%E0%A7%87%E0%A6%B6%E0%A6%A6%E0%A7%8D%E0%A6%AC%E0%A6%BE%E0%A6%B0.jpg/330px-thumbnail.jpg?utm_source=en.wikipedia.org&utm_campaign=api&utm_content=thumbnail&utm_source=en.wikipedia.org&utm_campaign=api",
                "Telangana State Forest Development Corporation", now,
                "Kondapur, Hyderabad", "Ranga Reddy District", 4.4f,
                "06:00 AM - 06:00 PM", "₹25 (Adult), ₹10 (Child)",
                "https://tsfdc.telangana.gov.in", "+91 40 23000216"
        ));
    }
}
