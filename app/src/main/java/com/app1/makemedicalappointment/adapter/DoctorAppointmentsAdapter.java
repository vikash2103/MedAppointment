package com.app1.makemedicalappointment.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.app1.makemedicalappointment.R;
import com.app1.makemedicalappointment.model.AppointmentModel;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class DoctorAppointmentsAdapter extends RecyclerView.Adapter<DoctorAppointmentsAdapter.ViewHolder> {

    public interface OnAppointmentClickListener {
        void onAppointmentClick(AppointmentModel appointment);
    }

    public interface OnDeleteClickListener {
        void onDeleteClick(AppointmentModel appointment);
    }

    public interface OnItemSelectedListener {
        void onItemSelected(AppointmentModel appointment, boolean isSelected);
    }

    private final List<AppointmentModel> items = new ArrayList<>();
    private OnAppointmentClickListener listener;
    private OnDeleteClickListener deleteListener;
    private OnItemSelectedListener itemSelectedListener;
    private final SimpleDateFormat format = new SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault());
    private boolean showDeleteButton = false;
    private boolean multiSelectMode = false;
    private final java.util.Set<String> selectedIds = new java.util.HashSet<>();

    public void setOnAppointmentClickListener(OnAppointmentClickListener listener) {
        this.listener = listener;
    }

    public void setOnDeleteClickListener(OnDeleteClickListener listener) {
        this.deleteListener = listener;
    }

    public void setOnItemSelectedListener(OnItemSelectedListener listener) {
        this.itemSelectedListener = listener;
    }

    public void setShowDeleteButton(boolean show) {
        this.showDeleteButton = show;
        notifyDataSetChanged();
    }

    public void setMultiSelectMode(boolean enabled) {
        this.multiSelectMode = enabled;
        selectedIds.clear();
        notifyDataSetChanged();
    }

    public void submitList(List<AppointmentModel> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_doctor_appointment, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        AppointmentModel model = items.get(position);
        
        // Check if this is a leave item or message item
        // Messages use labels like "Admin Message" or "Admin Message - ✅ APPROVED"
        boolean isLeave = "Leave Application".equals(model.patientName);
        boolean isMessage = model.patientName != null && model.patientName.startsWith("Admin Message");
        
        String status;
        if (isLeave) {
            holder.tvPatientName.setText("Leave Application");
            holder.tvReason.setText(model.reason != null ? model.reason : "No reason provided");
            long time = model.createdAt;
            holder.tvTimestamp.setText(format.format(new Date(time)));
            
            status = model.status != null ? model.status : "PENDING";
            holder.tvStatus.setText(status.toUpperCase(Locale.getDefault()));
        } else if (isMessage) {
            holder.tvPatientName.setText("Admin Message");
            holder.tvReason.setText(model.reason != null ? model.reason : "No message");
            long time = model.createdAt;
            holder.tvTimestamp.setText(format.format(new Date(time)));
            
            status = model.status != null ? model.status : "UNREAD";
            holder.tvStatus.setText(status.toUpperCase(Locale.getDefault()));
        } else {
            holder.tvPatientName.setText(model.patientName);
            // If there is a deletionMessage (e.g., patient cancelled), show it under the reason
            if (model.deletionMessage != null && !model.deletionMessage.trim().isEmpty()) {
                String baseReason = model.reason != null ? model.reason : "";
                holder.tvReason.setText(baseReason + "\n" + model.deletionMessage);
            } else {
                holder.tvReason.setText(model.reason);
            }
            // Show patient-selected time clearly for pending visit requests so doctor
            // can see it without opening the dialog.
            long time;
            if ("PENDING".equalsIgnoreCase(model.status)
                    && !model.prescriptionOnly
                    && model.requestedAvailability != null) {
                // Use the requestedAvailability chosen by the patient
                time = model.requestedAvailability;
                String label = "Requested: ";
                String full = label + format.format(new Date(time));
                android.text.SpannableString span = new android.text.SpannableString(full);
                int green = holder.itemView.getContext().getResources().getColor(R.color.ml_green_600);
                span.setSpan(new android.text.style.ForegroundColorSpan(green),
                        0, label.length(),
                        android.text.Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
                holder.tvTimestamp.setText(span);
            } else {
                // For other statuses or prescription-only items, show visit time with
                // an extra "Next day visit" tag when the appointment is tomorrow.
                time = model.scheduledTime != null ? model.scheduledTime : model.createdAt;

                long dayMillis = 24L * 60L * 60L * 1000L;
                java.util.Calendar cal = java.util.Calendar.getInstance();
                cal.set(java.util.Calendar.HOUR_OF_DAY, 0);
                cal.set(java.util.Calendar.MINUTE, 0);
                cal.set(java.util.Calendar.SECOND, 0);
                cal.set(java.util.Calendar.MILLISECOND, 0);
                long todayStart = cal.getTimeInMillis();
                long todayEnd = todayStart + dayMillis;
                long tomorrowStart = todayEnd;
                long tomorrowEnd = tomorrowStart + dayMillis;

                String prefix = "";
                if (time >= tomorrowStart && time < tomorrowEnd) {
                    prefix = "Next day visit • ";
                }

                holder.tvTimestamp.setText(prefix + format.format(new Date(time)));
            }

            status = model.status != null ? model.status : "PENDING";
            String displayStatus = status.toUpperCase(Locale.getDefault());
            if ("CANCELLED_BY_PATIENT".equalsIgnoreCase(status)) {
                displayStatus = "CANCELLED BY PATIENT";
            }
            holder.tvStatus.setText(displayStatus);
        }

        int bg;
        String statusUpper = status.toUpperCase(Locale.getDefault());
        switch (statusUpper) {
            case "APPROVED":
                bg = R.drawable.bg_status_approved;
                break;
            case "CANCELLED":
            case "CANCELLED_BY_PATIENT":
                bg = R.drawable.bg_status_cancelled;
                break;
            case "READ":
                bg = R.drawable.bg_status_approved; // Use approved style for read messages
                break;
            case "UNREAD":
                bg = R.drawable.bg_status_pending; // Use pending style for unread messages
                break;
            default:
                bg = R.drawable.bg_status_pending;
                break;
        }
        holder.tvStatus.setBackgroundResource(bg);

        // Always show delete button (bin icon) for all item types - positioned before the item
        if (holder.btnDelete != null) {
            holder.btnDelete.setVisibility(View.VISIBLE); // Always visible
            holder.btnDelete.setOnClickListener(v -> {
                if (deleteListener != null) {
                    deleteListener.onDeleteClick(model);
                }
            });
        }

        // Handle item click (no multi-select, no long press)
        holder.itemView.setOnClickListener(v -> {
            if (!isLeave && !isMessage && listener != null) {
                listener.onAppointmentClick(model);
            }
        });
        
        // Remove long press listener - no multi-select
        holder.itemView.setOnLongClickListener(null);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvPatientName, tvReason, tvTimestamp, tvStatus;
        ImageButton btnDelete;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvPatientName = itemView.findViewById(R.id.tvPatientName);
            tvReason = itemView.findViewById(R.id.tvReason);
            tvTimestamp = itemView.findViewById(R.id.tvTimestamp);
            tvStatus = itemView.findViewById(R.id.tvStatus);
            btnDelete = itemView.findViewById(R.id.btnDelete);
        }
    }
}

