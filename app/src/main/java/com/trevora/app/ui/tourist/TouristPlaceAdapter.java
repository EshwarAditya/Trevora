package com.trevora.app.ui.tourist;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.CircularProgressDrawable;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.request.RequestOptions;
import com.trevora.app.R;
import com.trevora.app.data.model.TouristPlace;
import com.trevora.app.data.repository.TelanganaTouristRepository;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter for displaying Telangana tourist places in a modern RecyclerView list
 * with favorite toggling, Glide caching, lazy loading, and interactive detail navigation.
 */
public class TouristPlaceAdapter extends RecyclerView.Adapter<TouristPlaceAdapter.PlaceViewHolder> {

    private final Context context;
    private final List<TouristPlace> placeList;
    private final OnPlaceClickListener listener;

    public interface OnPlaceClickListener {
        void onPlaceClick(TouristPlace place, View sharedImageView);
    }

    public TouristPlaceAdapter(Context context, OnPlaceClickListener listener) {
        this.context = context;
        this.placeList = new ArrayList<>();
        this.listener = listener;
    }

    public void setPlaces(List<TouristPlace> newPlaces) {
        this.placeList.clear();
        if (newPlaces != null) {
            this.placeList.addAll(newPlaces);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public PlaceViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_tourist_place, parent, false);
        if (parent.getId() == R.id.rv_nearby_places) {
            ViewGroup.LayoutParams lp = view.getLayoutParams();
            if (lp != null) {
                float density = context.getResources().getDisplayMetrics().density;
                lp.width = (int) (270 * density);
                if (lp instanceof ViewGroup.MarginLayoutParams) {
                    ((ViewGroup.MarginLayoutParams) lp).setMargins(0, 0, (int) (12 * density), 0);
                }
                view.setLayoutParams(lp);
            }
        }
        return new PlaceViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PlaceViewHolder holder, int position) {
        TouristPlace place = placeList.get(position);
        holder.bind(place);
    }

    @Override
    public int getItemCount() {
        return placeList.size();
    }

    public class PlaceViewHolder extends RecyclerView.ViewHolder {
        private final ImageView ivImage;
        private final TextView tvCategory;
        private final TextView tvDistrict;
        private final TextView tvRating;
        private final TextView tvName;
        private final TextView tvLocation;
        private final TextView tvDescription;
        private final View btnViewDetails;
        private final com.google.android.material.button.MaterialButton btnFavoriteToggle;

        public PlaceViewHolder(@NonNull View itemView) {
            super(itemView);
            ivImage = itemView.findViewById(R.id.iv_place_image);
            tvCategory = itemView.findViewById(R.id.tv_place_category);
            tvDistrict = itemView.findViewById(R.id.tv_place_district);
            tvRating = itemView.findViewById(R.id.tv_place_rating);
            tvName = itemView.findViewById(R.id.tv_place_name);
            tvLocation = itemView.findViewById(R.id.tv_place_location);
            tvDescription = itemView.findViewById(R.id.tv_place_description);
            btnViewDetails = itemView.findViewById(R.id.btn_view_details);
            btnFavoriteToggle = itemView.findViewById(R.id.btn_favorite_toggle);
        }

        public void bind(TouristPlace place) {
            tvName.setText(place.getName());
            tvCategory.setText(place.getCategory().toUpperCase());
            tvDistrict.setText(place.getDistrict());
            tvRating.setText(String.valueOf(place.getRating()));
            tvLocation.setText(place.getLocationName());
            tvDescription.setText(place.getDescription());

            updateFavoriteIcon(place.isFavorite());

            if (btnFavoriteToggle != null) {
                btnFavoriteToggle.setOnClickListener(v -> {
                    boolean newStatus = !place.isFavorite();
                    place.setFavorite(newStatus);
                    TelanganaTouristRepository.getInstance().toggleFavorite(context, place.getId(), newStatus);
                    updateFavoriteIcon(newStatus);
                    Toast.makeText(context, newStatus ? "Added to Favorites" : "Removed from Favorites", Toast.LENGTH_SHORT).show();
                });
            }

            CircularProgressDrawable progressDrawable = new CircularProgressDrawable(context);
            progressDrawable.setStrokeWidth(5f);
            progressDrawable.setCenterRadius(28f);
            progressDrawable.start();

            RequestOptions options = new RequestOptions()
                    .placeholder(progressDrawable)
                    .error(R.drawable.ic_place)
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .skipMemoryCache(false);

            String displayUrl = (place.getThumbnailUrl() != null && !place.getThumbnailUrl().isEmpty())
                    ? place.getThumbnailUrl()
                    : place.getImageUrl();

            com.bumptech.glide.RequestBuilder<android.graphics.drawable.Drawable> requestBuilder = Glide.with(context)
                    .load(displayUrl)
                    .apply(options)
                    .override(800, 500)
                    .centerCrop();

            if (place.getImageUrl() != null && !place.getImageUrl().equals(displayUrl)) {
                com.bumptech.glide.RequestBuilder<android.graphics.drawable.Drawable> fallbackRequest = Glide.with(context)
                        .load(place.getImageUrl())
                        .apply(options)
                        .override(800, 500)
                        .centerCrop();
                requestBuilder = requestBuilder.error(fallbackRequest);
            }

            requestBuilder.into(ivImage);

            View.OnClickListener clickListener = v -> {
                if (listener != null) {
                    listener.onPlaceClick(place, ivImage);
                }
            };

            itemView.setOnClickListener(clickListener);
            if (btnViewDetails != null) {
                btnViewDetails.setOnClickListener(clickListener);
            }
        }

        private void updateFavoriteIcon(boolean isFav) {
            if (btnFavoriteToggle != null) {
                btnFavoriteToggle.setIconResource(isFav ? android.R.drawable.btn_star_big_on : android.R.drawable.btn_star_big_off);
            }
        }
    }
}
