package com.trevora.app.ui.calendar;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.trevora.app.R;

import java.util.ArrayList;
import java.util.List;

public class PhotoAdapter extends RecyclerView.Adapter<PhotoAdapter.PhotoViewHolder> {

    private final Context context;
    private final List<String> photoUrls;
    private OnPhotoClickListener listener;

    public interface OnPhotoClickListener {
        void onPhotoClick(String photoUrl);
    }

    public PhotoAdapter(Context context, OnPhotoClickListener listener) {
        this.context = context;
        this.photoUrls = new ArrayList<>();
        this.listener = listener;
    }

    public void setPhotos(List<String> photos) {
        this.photoUrls.clear();
        if (photos != null) {
            this.photoUrls.addAll(photos);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public PhotoViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_trip_photo, parent, false);
        return new PhotoViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull PhotoViewHolder holder, int position) {
        String url = photoUrls.get(position);
        holder.bind(url);
    }

    @Override
    public int getItemCount() {
        return photoUrls.size();
    }

    public class PhotoViewHolder extends RecyclerView.ViewHolder {
        private final ImageView ivPhoto;

        public PhotoViewHolder(@NonNull View itemView) {
            super(itemView);
            ivPhoto = itemView.findViewById(R.id.iv_trip_photo);
        }

        public void bind(String url) {
            Glide.with(context)
                    .load(url)
                    .centerCrop()
                    .placeholder(R.drawable.ic_calendar)
                    .into(ivPhoto);

            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onPhotoClick(url);
                }
            });
        }
    }
}
