package com.trevora.app.ui.tourist;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.CircularProgressDrawable;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.trevora.app.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter for displaying multi-photo image gallery carousel in TouristPlaceDetailsActivity.
 */
public class ImageCarouselAdapter extends RecyclerView.Adapter<ImageCarouselAdapter.CarouselViewHolder> {

    private final Context context;
    private final List<String> imageUrls;
    private final OnImageClickListener listener;

    public interface OnImageClickListener {
        void onImageClick(String imageUrl);
    }

    public ImageCarouselAdapter(Context context, List<String> imageUrls, OnImageClickListener listener) {
        this.context = context;
        this.imageUrls = imageUrls != null ? imageUrls : new ArrayList<>();
        this.listener = listener;
    }

    @NonNull
    @Override
    public CarouselViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_image_carousel, parent, false);
        return new CarouselViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CarouselViewHolder holder, int position) {
        String url = imageUrls.get(position);
        holder.bind(url);
    }

    @Override
    public int getItemCount() {
        return imageUrls.size();
    }

    public class CarouselViewHolder extends RecyclerView.ViewHolder {
        private final ImageView ivPhoto;

        public CarouselViewHolder(@NonNull View itemView) {
            super(itemView);
            ivPhoto = itemView.findViewById(R.id.iv_carousel_photo);
        }

        public void bind(String url) {
            CircularProgressDrawable progressDrawable = new CircularProgressDrawable(context);
            progressDrawable.setStrokeWidth(4f);
            progressDrawable.setCenterRadius(24f);
            progressDrawable.start();

            Glide.with(context)
                    .load(url)
                    .placeholder(progressDrawable)
                    .error(R.drawable.ic_place)
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .centerCrop()
                    .into(ivPhoto);

            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onImageClick(url);
                }
            });
        }
    }
}
