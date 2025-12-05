package com.app1.makemedicalappointment.adapter;

import android.graphics.Color;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.app1.makemedicalappointment.R;
import com.app1.makemedicalappointment.model.DoctorModel;
import com.app1.makemedicalappointment.util.DoctorNameFormatter;

import java.util.ArrayList;
import java.util.List;

public class DoctorSelectAdapter extends RecyclerView.Adapter<DoctorSelectAdapter.ViewHolder> {

    public interface OnDoctorClickListener {
        void onDoctorSelected(DoctorModel doctor);
    }

    public interface OnAddressClickListener {
        void onAddressClick(String address);
    }

    private final List<DoctorModel> doctors = new ArrayList<>();
    private OnDoctorClickListener listener;
    private OnAddressClickListener addressListener;

    public void setOnDoctorClickListener(OnDoctorClickListener listener) {
        this.listener = listener;
    }

    public void setOnAddressClickListener(OnAddressClickListener listener) {
        this.addressListener = listener;
    }

    public void submitList(List<DoctorModel> list) {
        doctors.clear();
        if (list != null) doctors.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_doctor_select, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        DoctorModel doctor = doctors.get(position);
        
        // Format doctor name: remove Mr./Mrs. if present, add Dr. prefix, keep (Specialist) in brackets
        String displayName = doctor.name;
        String specialist = doctor.specialization;
        
        // Ensure specialist is in brackets in the name
        if (displayName != null) {
            // Remove Mr./Mrs. prefix if present
            if (displayName.startsWith("Mr. ")) {
                displayName = displayName.substring(4);
            } else if (displayName.startsWith("Mrs. ")) {
                displayName = displayName.substring(5);
            }
            
            // If name doesn't already have specialist in brackets, add it
            if (!displayName.contains("(") && specialist != null && !specialist.isEmpty()) {
                displayName = displayName + " (" + specialist + ")";
            }
            
            // Add Dr. prefix if not present
            if (!displayName.startsWith("Dr.") && !displayName.startsWith("Dr ")) {
                displayName = "Dr. " + displayName;
            }
        }
        
        // Format with verified badge
        SpannableString formattedName = DoctorNameFormatter.formatDoctorNameWithBadge(holder.itemView.getContext(), displayName);
        
        // Add "Sorry unavailable for today" text if doctor is on leave or it's their day off today
        if (doctor.isOnLeave || doctor.isDayOffToday) {
            String nameText = formattedName.toString();
            String unavailableText = nameText + "  -  Sorry unavailable for today";
            SpannableString spannable = new SpannableString(unavailableText);
            
            // Copy spans from original formattedName
            Object[] spans = formattedName.getSpans(0, formattedName.length(), Object.class);
            for (Object span : spans) {
                int start = formattedName.getSpanStart(span);
                int end = formattedName.getSpanEnd(span);
                int flags = formattedName.getSpanFlags(span);
                spannable.setSpan(span, start, end, flags);
            }
            
            // Make "Sorry unavailable for today" red
            int unavailableStart = nameText.length() + 1; // +1 for space
            int unavailableEnd = unavailableText.length();
            spannable.setSpan(new ForegroundColorSpan(Color.parseColor("#F44336")),
                    unavailableStart, unavailableEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            holder.tvName.setText(spannable);
        } else {
            holder.tvName.setText(formattedName);
        }
        
        // TextView should render ImageSpan automatically
        // Hide specialization field since it's now in the name
        holder.tvSpecialization.setVisibility(View.GONE);
        
        // Set address
        String address = doctor.address != null ? doctor.address : "Address not available";
        if (holder.tvAddress != null) {
            holder.tvAddress.setText(address);
            // Make address clickable (blue color)
            SpannableString addressSpannable = new SpannableString(address);
            addressSpannable.setSpan(new ForegroundColorSpan(
                    holder.itemView.getContext().getResources().getColor(R.color.ml_orange_600, null)),
                    0, address.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            holder.tvAddress.setText(addressSpannable);
            
            // Click on address opens maps
            holder.tvAddress.setOnClickListener(v -> {
                if (addressListener != null && doctor.address != null) {
                    addressListener.onAddressClick(doctor.address);
                }
            });
        }
        
        // Disable click if doctor is on leave or it's their day off today
        boolean disabled = doctor.isOnLeave || doctor.isDayOffToday;
        holder.itemView.setEnabled(!disabled);
        holder.itemView.setAlpha(disabled ? 0.6f : 1.0f);

        holder.itemView.setOnClickListener(v -> {
            if (doctor.isOnLeave || doctor.isDayOffToday) {
                android.widget.Toast.makeText(v.getContext(),
                        "Sorry, this doctor is unavailable for today. Please select another doctor.",
                        android.widget.Toast.LENGTH_LONG).show();
                return;
            }
            if (listener != null) {
                listener.onDoctorSelected(doctor);
            }
        });
    }

    @Override
    public int getItemCount() {
        return doctors.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvSpecialization, tvAddress;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvDoctorName);
            tvSpecialization = itemView.findViewById(R.id.tvDoctorSpecialization);
            tvAddress = itemView.findViewById(R.id.tvDoctorAddress);
        }
    }
}

