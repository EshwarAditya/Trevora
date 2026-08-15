package com.trevora.app.ui.contacts;

import android.content.Context;
import android.graphics.Color;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.trevora.app.R;
import com.trevora.app.data.local.entity.EmergencyContactEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * RecyclerView adapter for displaying Emergency Contacts with category badges, priority levels,
 * and direct action triggers (Call, SMS, Share Location, Edit, Delete).
 */
public class EmergencyContactAdapter extends RecyclerView.Adapter<EmergencyContactAdapter.ContactViewHolder> {

    public interface OnContactActionListener {
        void onCallClick(EmergencyContactEntity contact);
        void onSmsClick(EmergencyContactEntity contact);
        void onShareLocationClick(EmergencyContactEntity contact);
        void onEditClick(EmergencyContactEntity contact);
        void onDeleteClick(EmergencyContactEntity contact);
    }

    private final Context context;
    private final List<EmergencyContactEntity> allItems = new ArrayList<>();
    private final List<EmergencyContactEntity> displayedItems = new ArrayList<>();
    private OnContactActionListener listener;

    public EmergencyContactAdapter(Context context) {
        this.context = context;
    }

    public void setListener(OnContactActionListener listener) {
        this.listener = listener;
    }

    public void setContacts(List<EmergencyContactEntity> newContacts) {
        this.allItems.clear();
        if (newContacts != null) {
            this.allItems.addAll(newContacts);
        }
        filterAndSort("", "All");
    }

    public void filterAndSort(String query, String categoryFilter) {
        displayedItems.clear();
        String q = query != null ? query.trim().toLowerCase() : "";

        for (EmergencyContactEntity item : allItems) {
            boolean matchesQuery = q.isEmpty() ||
                    (item.name != null && item.name.toLowerCase().contains(q)) ||
                    (item.phoneNumber != null && item.phoneNumber.toLowerCase().contains(q));

            boolean matchesCategory = "All".equalsIgnoreCase(categoryFilter) ||
                    (item.relationship != null && item.relationship.equalsIgnoreCase(categoryFilter));

            if (matchesQuery && matchesCategory) {
                displayedItems.add(item);
            }
        }

        Collections.sort(displayedItems, (o1, o2) -> Integer.compare(o1.priority, o2.priority));
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ContactViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_emergency_contact, parent, false);
        return new ContactViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ContactViewHolder holder, int position) {
        EmergencyContactEntity item = displayedItems.get(position);

        holder.tvName.setText(item.name != null ? item.name : "Emergency Contact");
        holder.tvPhone.setText("📞 " + (item.phoneNumber != null ? item.phoneNumber : ""));
        holder.tvRelationship.setText(getCategoryBadge(item.relationship));

        setPriorityBadge(holder.tvPriority, item.priority);

        holder.btnCall.setOnClickListener(v -> {
            if (listener != null) listener.onCallClick(item);
        });

        holder.btnSms.setOnClickListener(v -> {
            if (listener != null) listener.onSmsClick(item);
        });

        holder.btnShareLoc.setOnClickListener(v -> {
            if (listener != null) listener.onShareLocationClick(item);
        });

        holder.btnEdit.setOnClickListener(v -> {
            if (listener != null) listener.onEditClick(item);
        });

        holder.btnDelete.setOnClickListener(v -> {
            if (listener != null) listener.onDeleteClick(item);
        });
    }

    private String getCategoryBadge(String category) {
        if (category == null) return "👤 Family";
        switch (category) {
            case EmergencyContactEntity.CATEGORY_FAMILY: return "👨‍👩‍👧 Family";
            case EmergencyContactEntity.CATEGORY_FRIENDS: return "🤝 Friends";
            case EmergencyContactEntity.CATEGORY_DOCTOR: return "🩺 Doctor";
            case EmergencyContactEntity.CATEGORY_POLICE: return "🚓 Police";
            case EmergencyContactEntity.CATEGORY_AMBULANCE: return "🚑 Ambulance";
            case EmergencyContactEntity.CATEGORY_ROADSIDE: return "🔧 Roadside Assistance";
            default: return "👤 " + category;
        }
    }

    private void setPriorityBadge(TextView tvPriority, int priority) {
        switch (priority) {
            case EmergencyContactEntity.PRIORITY_HIGH:
                tvPriority.setText("🔴 HIGH PRIORITY");
                tvPriority.setTextColor(Color.parseColor("#EF4444"));
                break;
            case EmergencyContactEntity.PRIORITY_MEDIUM:
                tvPriority.setText("🟡 MEDIUM PRIORITY");
                tvPriority.setTextColor(Color.parseColor("#D97706"));
                break;
            case EmergencyContactEntity.PRIORITY_LOW:
            default:
                tvPriority.setText("🟢 LOW PRIORITY");
                tvPriority.setTextColor(Color.parseColor("#10B981"));
                break;
        }
    }

    @Override
    public int getItemCount() {
        return displayedItems.size();
    }

    static class ContactViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvRelationship, tvPriority, tvPhone;
        Button btnCall, btnSms, btnShareLoc;
        ImageButton btnEdit, btnDelete;

        public ContactViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tv_contact_name);
            tvRelationship = itemView.findViewById(R.id.tv_contact_relationship);
            tvPriority = itemView.findViewById(R.id.tv_contact_priority);
            tvPhone = itemView.findViewById(R.id.tv_contact_phone);
            btnCall = itemView.findViewById(R.id.btn_contact_call);
            btnSms = itemView.findViewById(R.id.btn_contact_sms);
            btnShareLoc = itemView.findViewById(R.id.btn_contact_share_loc);
            btnEdit = itemView.findViewById(R.id.btn_contact_edit);
            btnDelete = itemView.findViewById(R.id.btn_contact_delete);
        }
    }
}
