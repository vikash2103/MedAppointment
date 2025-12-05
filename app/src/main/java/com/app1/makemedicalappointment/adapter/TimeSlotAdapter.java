package com.app1.makemedicalappointment.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.app1.makemedicalappointment.R;

import java.util.ArrayList;
import java.util.List;

public class TimeSlotAdapter extends RecyclerView.Adapter<TimeSlotAdapter.ViewHolder> {

    public static class TimeSlot {
        public String label;
        public boolean booked;
        public long startMillis;
        public String bookedByName;
        // True when this slot is in the past for the selected day (time already passed)
        public boolean expired;
    }

    private final List<TimeSlot> slots = new ArrayList<>();
    private Long processingStartMillis = null;

    public interface OnSlotClickListener {
        void onSlotClick(TimeSlot slot);
    }

    private OnSlotClickListener listener;

    public void setOnSlotClickListener(OnSlotClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<TimeSlot> list) {
        slots.clear();
        if (list != null) {
            slots.addAll(list);
        }
        notifyDataSetChanged();
    }

    /** Marks which slot (by start time) is currently being processed for booking. */
    public void setProcessingStartMillis(Long startMillis) {
        this.processingStartMillis = startMillis;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_time_slot, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        TimeSlot slot = slots.get(position);
        holder.tvTimeLabel.setText(slot.label);
        boolean isProcessing = (processingStartMillis != null && slot.startMillis == processingStartMillis);

        if (slot.booked) {
            holder.tvStatus.setText("Booked");
            holder.tvStatus.setTextColor(
                    holder.itemView.getContext().getResources().getColor(R.color.ml_red_600, null));
        } else if (isProcessing) {
            holder.tvStatus.setText("Processing...");
            holder.tvStatus.setTextColor(
                    holder.itemView.getContext().getResources().getColor(R.color.ml_text_secondary, null));
        } else if (slot.expired) {
            holder.tvStatus.setText("Time expired");
            holder.tvStatus.setTextColor(
                    holder.itemView.getContext().getResources().getColor(R.color.ml_text_secondary, null));
        } else {
            holder.tvStatus.setText("Available");
            holder.tvStatus.setTextColor(
                    holder.itemView.getContext().getResources().getColor(R.color.ml_green_600, null));
        }

        holder.itemView.setOnClickListener(v -> {
            // Do not allow clicking booked or expired slots
            if (listener != null && !slot.booked && !slot.expired && !isProcessing) {
                listener.onSlotClick(slot);
            }
        });
    }

    @Override
    public int getItemCount() {
        return slots.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvTimeLabel, tvStatus;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvTimeLabel = itemView.findViewById(R.id.tvTimeLabel);
            tvStatus = itemView.findViewById(R.id.tvStatus);
        }
    }
}


